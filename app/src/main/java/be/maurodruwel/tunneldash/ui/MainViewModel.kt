package be.maurodruwel.tunneldash.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import be.maurodruwel.tunneldash.data.model.CloudflaredVersion
import be.maurodruwel.tunneldash.data.model.TunnelInfo
import be.maurodruwel.tunneldash.data.preferences.AppPreferences
import be.maurodruwel.tunneldash.data.repository.CloudflareRepository
import be.maurodruwel.tunneldash.data.repository.CloudflaredDetails
import be.maurodruwel.tunneldash.data.repository.CloudflaredRepository
import be.maurodruwel.tunneldash.ui.screens.setup.SetupStep
import be.maurodruwel.tunneldash.util.TunnelRunner
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class MainViewModel(
    private val preferences: AppPreferences,
    private val cloudflaredRepository: CloudflaredRepository,
    private val cloudflareRepository: CloudflareRepository,
    private val tunnelRunner: TunnelRunner
) : ViewModel() {
    
    // Setup state
    private val _setupStep = MutableStateFlow(SetupStep.WELCOME)
    val setupStep: StateFlow<SetupStep> = _setupStep.asStateFlow()
    
    private val _cloudflaredVersion = MutableStateFlow<CloudflaredVersion?>(null)
    val cloudflaredVersion: StateFlow<CloudflaredVersion?> = _cloudflaredVersion.asStateFlow()
    
    private val _downloadProgress = MutableStateFlow(0f)
    val downloadProgress: StateFlow<Float> = _downloadProgress.asStateFlow()
    
    // General state
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()
    
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()
    
    // Tunnels state
    private val _tunnels = MutableStateFlow<List<TunnelInfo>>(emptyList())
    val tunnels: StateFlow<List<TunnelInfo>> = _tunnels.asStateFlow()
    
    // Settings state
    private val _cloudflaredDetails = MutableStateFlow<CloudflaredDetails?>(null)
    val cloudflaredDetails: StateFlow<CloudflaredDetails?> = _cloudflaredDetails.asStateFlow()
    
    private val _latestVersion = MutableStateFlow<String?>(null)
    val latestVersion: StateFlow<String?> = _latestVersion.asStateFlow()
    
    private val _isCheckingUpdate = MutableStateFlow(false)
    val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()
    
    // Preferences flows
    val apiToken = preferences.cloudflareApiToken.stateIn(
        viewModelScope, SharingStarted.Lazily, null
    )
    
    val autoCheckUpdates = preferences.autoCheckUpdates.stateIn(
        viewModelScope, SharingStarted.Lazily, true
    )
    
    val firstSetupComplete = preferences.firstSetupComplete.stateIn(
        viewModelScope, SharingStarted.Lazily, false
    )
    
    val selectedAccountId = preferences.selectedAccountId.stateIn(
        viewModelScope, SharingStarted.Lazily, null
    )
    
    // Running tunnels
    val runningTunnels: StateFlow<Set<String>> = tunnelRunner.runningTunnels
        .map { it.keys }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptySet())
    
    init {
        viewModelScope.launch {
            // Check if cloudflared is installed
            if (cloudflaredRepository.isCloudflaredInstalled()) {
                loadCloudflaredDetails()
            }
        }
    }
    
    // Setup functions
    fun checkForCloudflaredVersion() {
        viewModelScope.launch {
            _setupStep.value = SetupStep.CHECKING_VERSION
            _error.value = null
            
            val result = cloudflaredRepository.getLatestVersion()
            result.fold(
                onSuccess = { version ->
                    _cloudflaredVersion.value = version
                    _setupStep.value = SetupStep.DOWNLOAD_CLOUDFLARED
                },
                onFailure = { e ->
                    _error.value = e.message ?: "Failed to check version"
                    _setupStep.value = SetupStep.DOWNLOAD_CLOUDFLARED
                }
            )
        }
    }
    
    fun downloadCloudflared() {
        val version = _cloudflaredVersion.value ?: return
        
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            _downloadProgress.value = 0f
            
            val result = cloudflaredRepository.downloadCloudflared(
                downloadUrl = version.downloadUrl,
                onProgress = { progress ->
                    _downloadProgress.value = progress
                }
            )
            
            result.fold(
                onSuccess = { file ->
                    preferences.setInstalledCloudflaredVersion(version.version)
                    loadCloudflaredDetails()
                    _setupStep.value = SetupStep.API_TOKEN
                },
                onFailure = { e ->
                    _error.value = e.message ?: "Download failed"
                }
            )
            
            _isLoading.value = false
        }
    }
    
    fun verifyAndSaveApiToken(token: String) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            
            // Verify token by trying to get accounts
            val result = cloudflareRepository.getAccounts(token)
            
            result.fold(
                onSuccess = { accounts ->
                    preferences.setCloudflareApiToken(token)
                    if (accounts.isNotEmpty()) {
                        preferences.setSelectedAccountId(accounts.first().id)
                    }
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
        }
    }
    
    // Tunnel functions
    fun loadTunnels() {
        val token = apiToken.value ?: return
        val accountId = selectedAccountId.value ?: return
        
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            
            val result = cloudflareRepository.discoverTunnelEndpoints(token, accountId)
            
            result.fold(
                onSuccess = { tunnelList ->
                    _tunnels.value = tunnelList
                },
                onFailure = { e ->
                    _error.value = e.message ?: "Failed to load tunnels"
                }
            )
            
            _isLoading.value = false
        }
    }
    
    fun connectTunnel(tunnel: TunnelInfo, port: Int) {
        viewModelScope.launch {
            val result = tunnelRunner.startTunnel(
                hostname = tunnel.hostname,
                localPort = port,
                service = tunnel.service
            )
            
            result.fold(
                onSuccess = { /* Tunnel started */ },
                onFailure = { e ->
                    _error.value = e.message ?: "Failed to connect"
                }
            )
        }
    }
    
    fun disconnectTunnel(hostname: String) {
        viewModelScope.launch {
            tunnelRunner.stopTunnel(hostname)
        }
    }
    
    // Settings functions
    fun updateApiToken(token: String) {
        viewModelScope.launch {
            preferences.setCloudflareApiToken(token)
        }
    }
    
    fun updateAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setAutoCheckUpdates(enabled)
        }
    }
    
    fun checkForUpdates() {
        viewModelScope.launch {
            _isCheckingUpdate.value = true
            
            val result = cloudflaredRepository.getLatestVersion()
            
            result.fold(
                onSuccess = { version ->
                    _latestVersion.value = version.version
                    _cloudflaredVersion.value = version
                },
                onFailure = { /* Ignore */ }
            )
            
            _isCheckingUpdate.value = false
        }
    }
    
    fun updateCloudflared() {
        downloadCloudflared()
    }
    
    fun clearAllData() {
        viewModelScope.launch {
            tunnelRunner.stopAllTunnels()
            preferences.clearAll()
        }
    }
    
    private suspend fun loadCloudflaredDetails() {
        val details = cloudflaredRepository.getDetailedVersionInfo()
        _cloudflaredDetails.value = details
    }
    
    fun clearError() {
        _error.value = null
    }
    
    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val preferences = AppPreferences(context)
            val cloudflaredRepository = CloudflaredRepository(context)
            val cloudflareRepository = CloudflareRepository()
            val tunnelRunner = TunnelRunner(context)
            
            return MainViewModel(
                preferences = preferences,
                cloudflaredRepository = cloudflaredRepository,
                cloudflareRepository = cloudflareRepository,
                tunnelRunner = tunnelRunner
            ) as T
        }
    }
}
