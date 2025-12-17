package be.maurodruwel.tunneldash.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import be.maurodruwel.tunneldash.data.model.TunnelInfo
import be.maurodruwel.tunneldash.data.preferences.AppPreferences
import be.maurodruwel.tunneldash.data.repository.CloudflareRepository
import be.maurodruwel.tunneldash.ui.screens.setup.SetupStep
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(
    private val preferences: AppPreferences,
    private val cloudflareRepository: CloudflareRepository
) : ViewModel() {

    // Initialization state - prevents setup screen flash
    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    // Setup state
    private val _setupStep = MutableStateFlow(SetupStep.WELCOME)
    val setupStep: StateFlow<SetupStep> = _setupStep.asStateFlow()

    // Token verification success state
    private val _tokenVerified = MutableStateFlow(false)
    val tokenVerified: StateFlow<Boolean> = _tokenVerified.asStateFlow()

    // General state
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    // Tunnels state
    private val _tunnels = MutableStateFlow<List<TunnelInfo>>(emptyList())
    val tunnels: StateFlow<List<TunnelInfo>> = _tunnels.asStateFlow()

    private val _lastRefreshTime = MutableStateFlow<Long?>(null)
    val lastRefreshTime: StateFlow<Long?> = _lastRefreshTime.asStateFlow()

    private val _isTokenValid = MutableStateFlow<Boolean?>(null)
    val isTokenValid: StateFlow<Boolean?> = _isTokenValid.asStateFlow()

    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()
    
    private val tunnelListType = Types.newParameterizedType(List::class.java, TunnelInfo::class.java)
    private val tunnelListAdapter = moshi.adapter<List<TunnelInfo>>(tunnelListType)

    // Preferences flows
    val apiToken = preferences.cloudflareApiToken.stateIn(
        viewModelScope, SharingStarted.Lazily, null
    )

    val firstSetupComplete = preferences.firstSetupComplete.stateIn(
        viewModelScope, SharingStarted.Eagerly, false
    )

    val selectedAccountId = preferences.selectedAccountId.stateIn(
        viewModelScope, SharingStarted.Lazily, null
    )

    val hideHttpProtocols = preferences.hideHttpProtocols.stateIn(
        viewModelScope, SharingStarted.Lazily, false
    )

    val hideIpInfo = preferences.hideIpInfo.stateIn(
        viewModelScope, SharingStarted.Lazily, false
    )

    val hideOfflineTunnels = preferences.hideOfflineTunnels.stateIn(
        viewModelScope, SharingStarted.Lazily, false
    )

    val latestCloudflaredVersion = preferences.latestCloudflaredVersion.stateIn(
        viewModelScope, SharingStarted.Lazily, null
    )

    val enabledProtocolsJson = preferences.enabledProtocolsJson.stateIn(
        viewModelScope, SharingStarted.Lazily, null
    )

    val portRangeStart = preferences.portRangeStart.stateIn(
        viewModelScope, SharingStarted.Lazily, null
    )

    init {
        // Initialize the app state
        viewModelScope.launch {
            // Wait for preferences to load
            val setupComplete = preferences.firstSetupComplete.first()
            _isInitialized.value = true
            
            // If setup is complete, load cached tunnels and auto-refresh
            if (setupComplete) {
                loadCachedTunnels()
                loadTunnels() // Auto-refresh in background
                fetchLatestCloudflaredVersion() // Fetch latest version in background
            }
        }
    }

    private fun fetchLatestCloudflaredVersion() {
        viewModelScope.launch {
            val result = cloudflareRepository.getLatestCloudflaredVersion()
            result.fold(
                onSuccess = { version ->
                    preferences.setLatestCloudflaredVersion(version)
                },
                onFailure = { e ->
                    Log.e("MainViewModel", "Failed to fetch latest cloudflared version", e)
                }
            )
        }
    }

    private suspend fun loadCachedTunnels() {
        try {
            val cachedJson = preferences.cachedTunnelsJson.first()
            val lastRefresh = preferences.lastRefreshTimestamp.first()
            
            if (cachedJson != null) {
                val cachedTunnels = tunnelListAdapter.fromJson(cachedJson)
                if (cachedTunnels != null) {
                    _tunnels.value = cachedTunnels
                    Log.d("MainViewModel", "Loaded ${cachedTunnels.size} cached tunnels")
                }
            }
            
            if (lastRefresh != null) {
                _lastRefreshTime.value = lastRefresh
            }
        } catch (e: Exception) {
            Log.e("MainViewModel", "Error loading cached tunnels", e)
        }
    }

    private suspend fun saveTunnelsToCache(tunnels: List<TunnelInfo>) {
        try {
            val json = tunnelListAdapter.toJson(tunnels)
            preferences.setCachedTunnelsJson(json)
            val now = System.currentTimeMillis()
            preferences.setLastRefreshTimestamp(now)
            _lastRefreshTime.value = now
            Log.d("MainViewModel", "Cached ${tunnels.size} tunnels")
        } catch (e: Exception) {
            Log.e("MainViewModel", "Error caching tunnels", e)
        }
    }

    fun onGetStarted() {
        _setupStep.value = SetupStep.TERMUX_INSTRUCTIONS
    }

    fun onTermuxStepComplete() {
        _setupStep.value = SetupStep.PORT_RANGE
    }

    fun onPortRangeSet(portStart: String) {
        viewModelScope.launch {
            preferences.setPortRangeStart(portStart)
            _setupStep.value = SetupStep.API_TOKEN
        }
    }

    fun verifyAndSaveApiToken(token: String) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            _tokenVerified.value = false

            // Verify token by trying to get accounts
            val result = cloudflareRepository.getAccounts(token)

            result.fold(
                onSuccess = { accounts ->
                    preferences.setCloudflareApiToken(token)
                    if (accounts.isNotEmpty()) {
                        preferences.setSelectedAccountId(accounts.first().id)
                    }
                    _tokenVerified.value = true
                    // Brief delay to show success message before moving to next step
                    kotlinx.coroutines.delay(800)
                    _setupStep.value = SetupStep.COMPLETE
                },
                onFailure = { e ->
                    _error.value = e.message ?: "Invalid API token"
                }
            )

            _isLoading.value = false
        }
    }

    fun completeSetup() {
        viewModelScope.launch {
            preferences.setFirstSetupComplete(true)
            // Trigger initial tunnel load after setup completes
            loadTunnels()
            fetchLatestCloudflaredVersion()
        }
    }

    // Tunnel functions
    fun loadTunnels() {
        viewModelScope.launch {
            // Read directly from DataStore to ensure we have the latest value
            val token = preferences.cloudflareApiToken.first()
            val accountId = preferences.selectedAccountId.first()
            val portRangeStart = preferences.portRangeStart.first()
            
            Log.d("MainViewModel", "loadTunnels() called - Token: ${if (token != null) "present" else "missing"}, AccountId: ${if (accountId != null) accountId else "missing"}, PortRangeStart: $portRangeStart")
            
            if (token == null) {
                _error.value = "API token is not configured. Please set it in Settings."
                return@launch
            }
            
            if (accountId == null) {
                _error.value = "Account ID is missing. Please reconfigure your API token in Settings."
                return@launch
            }

            _isLoading.value = true
            _error.value = null

            val result = cloudflareRepository.discoverTunnelEndpoints(token, accountId, portRangeStart)

            result.fold(
                onSuccess = { tunnelList ->
                    _tunnels.value = tunnelList
                    // Cache the tunnels for next app open
                    saveTunnelsToCache(tunnelList)
                },
                onFailure = { e ->
                    _error.value = e.message ?: "Failed to load tunnels"
                }
            )

            _isLoading.value = false
        }
    }

    // Settings functions
    fun updateApiToken(token: String) {
        viewModelScope.launch {
            preferences.setCloudflareApiToken(token)
            _isTokenValid.value = null
        }
    }

    fun onApiTokenInputChanged() {
        _isTokenValid.value = null
        _error.value = null
    }

    fun verifyApiToken(token: String) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            _isTokenValid.value = null

            val result = cloudflareRepository.getAccounts(token)

            result.fold(
                onSuccess = { accounts ->
                    _isTokenValid.value = true
                    preferences.setCloudflareApiToken(token)
                    if (accounts.isNotEmpty()) {
                        preferences.setSelectedAccountId(accounts.first().id)
                    }
                },
                onFailure = { e ->
                    _error.value = e.message ?: "Invalid API token"
                    _isTokenValid.value = false
                }
            )
            _isLoading.value = false
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            preferences.clearAll()
            _setupStep.value = SetupStep.WELCOME
            _isLoading.value = false
            _error.value = null
            _tunnels.value = emptyList()
            _isTokenValid.value = null
            _tokenVerified.value = false
        }
    }

    fun clearError() {
        _error.value = null
    }

    // Filter preference setters
    fun setHideHttpProtocols(hide: Boolean) {
        viewModelScope.launch {
            preferences.setHideHttpProtocols(hide)
        }
    }

    fun setHideIpInfo(hide: Boolean) {
        viewModelScope.launch {
            preferences.setHideIpInfo(hide)
        }
    }

    fun setHideOfflineTunnels(hide: Boolean) {
        viewModelScope.launch {
            preferences.setHideOfflineTunnels(hide)
        }
    }

    fun saveEnabledProtocols(enabledProtocols: Map<String, Boolean>) {
        viewModelScope.launch {
            try {
                val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
                val type = Types.newParameterizedType(Map::class.java, String::class.java, Boolean::class.javaObjectType)
                val adapter = moshi.adapter<Map<String, Boolean>>(type)
                val json = adapter.toJson(enabledProtocols)
                preferences.setEnabledProtocolsJson(json)
            } catch (e: Exception) {
                Log.e("MainViewModel", "Error saving enabled protocols", e)
            }
        }
    }

    fun setPortRangeStart(portStart: String) {
        viewModelScope.launch {
            preferences.setPortRangeStart(portStart)
        }
    }

    /**
     * Manually sync all current port assignments to Cloudflare metadata.
     * This forces an update of all hostname->port mappings to the tunnel metadata.
     */
    fun syncPortsToMetadata() {
        viewModelScope.launch {
            val token = preferences.cloudflareApiToken.first()
            val accountId = preferences.selectedAccountId.first()
            
            if (token == null || accountId == null) {
                _error.value = "API token or account ID is missing"
                return@launch
            }
            
            val currentTunnels = _tunnels.value
            if (currentTunnels.isEmpty()) {
                _error.value = "No tunnels to sync"
                return@launch
            }
            
            _isLoading.value = true
            _error.value = null
            
            val result = cloudflareRepository.syncPortsToMetadata(token, accountId, currentTunnels)
            
            result.fold(
                onSuccess = { updatedCount ->
                    _error.value = "✅ Successfully synced $updatedCount tunnel(s)"
                    // Reload tunnels to get the updated metadata
                    loadTunnels()
                },
                onFailure = { e ->
                    _error.value = "Failed to sync metadata: ${e.message}"
                }
            )
            
            _isLoading.value = false
        }
    }

    fun isVersionOutdated(currentVersion: String?, latestVersion: String?): Boolean {
        return cloudflareRepository.isVersionOutdated(currentVersion, latestVersion)
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val preferences = AppPreferences(context)
            val cloudflareRepository = CloudflareRepository()

            return MainViewModel(
                preferences = preferences,
                cloudflareRepository = cloudflareRepository
            ) as T
        }
    }
}
