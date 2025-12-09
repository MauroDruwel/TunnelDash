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

    private val _isTokenValid = MutableStateFlow<Boolean?>(null)
    val isTokenValid: StateFlow<Boolean?> = _isTokenValid.asStateFlow()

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

    init {
        // Initialize the app state
        viewModelScope.launch {
            // Wait for preferences to load
            preferences.firstSetupComplete.first()
            _isInitialized.value = true
        }
    }

    fun onGetStarted() {
        _setupStep.value = SetupStep.TERMUX_INSTRUCTIONS
    }

    fun onTermuxStepComplete() {
        _setupStep.value = SetupStep.API_TOKEN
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
        }
    }

    // Tunnel functions
    fun loadTunnels() {
        viewModelScope.launch {
            // Read directly from DataStore to ensure we have the latest value
            val token = preferences.cloudflareApiToken.first()
            val accountId = preferences.selectedAccountId.first()
            
            Log.d("MainViewModel", "loadTunnels() called - Token: ${if (token != null) "present" else "missing"}, AccountId: ${if (accountId != null) accountId else "missing"}")
            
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
