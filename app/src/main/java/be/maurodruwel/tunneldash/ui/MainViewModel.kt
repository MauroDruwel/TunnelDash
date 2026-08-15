package be.maurodruwel.tunneldash.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import be.maurodruwel.tunneldash.AppContainer
import be.maurodruwel.tunneldash.data.model.TunnelInfo
import be.maurodruwel.tunneldash.data.preferences.AppPreferences
import be.maurodruwel.tunneldash.data.repository.CloudflareRepository
import be.maurodruwel.tunneldash.data.repository.InvalidTokenException
import be.maurodruwel.tunneldash.ui.screens.setup.SetupStep
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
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

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    // One-shot user-facing messages (snackbars, success toasts)
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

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

    private var loadJob: Job? = null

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

    val enabledProtocols = preferences.enabledProtocols.stateIn(
        viewModelScope, SharingStarted.Lazily, emptyMap()
    )

    val portRangeStart = preferences.portRangeStart.stateIn(
        viewModelScope, SharingStarted.Lazily, null
    )

    init {
        viewModelScope.launch {
            val setupComplete = preferences.firstSetupComplete.first()
            _isInitialized.value = true

            if (setupComplete) {
                loadCachedTunnels()
                loadTunnels()
                fetchLatestCloudflaredVersion()
            }
        }
    }

    private fun fetchLatestCloudflaredVersion() {
        viewModelScope.launch {
            cloudflareRepository.getLatestCloudflaredVersion()
                .onSuccess { preferences.setLatestCloudflaredVersion(it) }
        }
    }

    private suspend fun loadCachedTunnels() {
        try {
            val cachedJson = preferences.cachedTunnelsJson.first() ?: return
            val cachedTunnels = tunnelListAdapter.fromJson(cachedJson)
            if (cachedTunnels != null) {
                _tunnels.value = cachedTunnels
            }
            preferences.lastRefreshTimestamp.first()?.let { _lastRefreshTime.value = it }
        } catch (e: Exception) {
            // Corrupt cache is non-fatal: fresh data replaces it on load.
        }
    }

    private suspend fun saveTunnelsToCache(tunnels: List<TunnelInfo>) {
        try {
            val json = tunnelListAdapter.toJson(tunnels)
            preferences.setCachedTunnelsJson(json)
            val now = System.currentTimeMillis()
            preferences.setLastRefreshTimestamp(now)
            _lastRefreshTime.value = now
        } catch (e: Exception) {
            // Cache write failures are non-fatal.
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

            cloudflareRepository.getAccounts(token)
                .onSuccess { accounts ->
                    preferences.setCloudflareApiToken(token)
                    accounts.firstOrNull()?.let { preferences.setSelectedAccountId(it.id) }
                    _tokenVerified.value = true
                    delay(800)
                    _setupStep.value = SetupStep.COMPLETE
                }
                .onFailure { _error.value = it.userMessage() }

            _isLoading.value = false
        }
    }

    fun completeSetup() {
        viewModelScope.launch {
            preferences.setFirstSetupComplete(true)
            loadTunnels()
            fetchLatestCloudflaredVersion()
        }
    }

    fun loadTunnels() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val token = preferences.cloudflareApiToken.first()
            val accountId = preferences.selectedAccountId.first()
            val portRangeStart = preferences.portRangeStart.first()

            when {
                token == null -> {
                    _error.value = "API token is not configured. Please set it in Settings."
                    return@launch
                }
                accountId == null -> {
                    _error.value = "Account ID is missing. Please reconfigure your API token in Settings."
                    return@launch
                }
            }

            _isLoading.value = true
            _error.value = null

            cloudflareRepository.discoverTunnelEndpoints(token, accountId, portRangeStart)
                .onSuccess { tunnelList ->
                    _tunnels.value = tunnelList
                    saveTunnelsToCache(tunnelList)
                }
                .onFailure { _error.value = it.userMessage() }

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

            cloudflareRepository.getAccounts(token)
                .onSuccess { accounts ->
                    _isTokenValid.value = true
                    preferences.setCloudflareApiToken(token)
                    accounts.firstOrNull()?.let { preferences.setSelectedAccountId(it.id) }
                    _messages.tryEmit("Token verified successfully")
                }
                .onFailure {
                    _error.value = it.userMessage()
                    _isTokenValid.value = false
                }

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
        viewModelScope.launch { preferences.setHideHttpProtocols(hide) }
    }

    fun setHideIpInfo(hide: Boolean) {
        viewModelScope.launch { preferences.setHideIpInfo(hide) }
    }

    fun setHideOfflineTunnels(hide: Boolean) {
        viewModelScope.launch { preferences.setHideOfflineTunnels(hide) }
    }

    fun setProtocolEnabled(key: String, enabled: Boolean) {
        viewModelScope.launch {
            preferences.setEnabledProtocols(enabledProtocols.value + (key to enabled))
        }
    }

    fun setPortRangeStart(portStart: String) {
        viewModelScope.launch {
            preferences.setPortRangeStart(portStart)
        }
    }

    fun syncPortsToMetadata() {
        viewModelScope.launch {
            val token = preferences.cloudflareApiToken.first()
            val accountId = preferences.selectedAccountId.first()

            when {
                token == null || accountId == null -> {
                    _error.value = "API token or account ID is missing"
                    return@launch
                }
                _tunnels.value.isEmpty() -> {
                    _error.value = "No tunnels to sync"
                    return@launch
                }
            }

            _isSyncing.value = true
            _error.value = null

            cloudflareRepository.syncPortsToMetadata(token, accountId, _tunnels.value)
                .onSuccess { updatedCount ->
                    _messages.tryEmit("Successfully synced $updatedCount tunnel(s)")
                    // Reload to surface the updated metadata.
                    _isSyncing.value = false
                    loadTunnels()
                    return@onSuccess
                }
                .onFailure { _error.value = it.userMessage() }

            _isSyncing.value = false
        }
    }

    fun isVersionOutdated(currentVersion: String?, latestVersion: String?): Boolean {
        return cloudflareRepository.isVersionOutdated(currentVersion, latestVersion)
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(
                preferences = AppContainer.getPreferences(context),
                cloudflareRepository = AppContainer.getCloudflareRepository()
            ) as T
        }
    }
}

private fun Throwable.userMessage(): String = when (this) {
    is InvalidTokenException -> "Invalid or expired API token. Please re-enter it in Settings."
    is be.maurodruwel.tunneldash.data.repository.CloudflareApiException -> message ?: "Cloudflare API error"
    is java.net.UnknownHostException, is java.net.ConnectException -> "No network connection. Check your connection and try again."
    is java.net.SocketTimeoutException -> "Request timed out. Try again."
    else -> message ?: "Something went wrong"
}
