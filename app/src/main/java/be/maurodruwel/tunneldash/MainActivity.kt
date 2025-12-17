package be.maurodruwel.tunneldash

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import be.maurodruwel.tunneldash.ui.MainViewModel
import be.maurodruwel.tunneldash.ui.screens.settings.SettingsScreen
import be.maurodruwel.tunneldash.ui.screens.setup.SetupScreen
import be.maurodruwel.tunneldash.ui.screens.tunnels.TunnelsScreen
import be.maurodruwel.tunneldash.ui.theme.TunnelDashTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TunnelDashTheme {
                TunnelDashApp()
            }
        }
    }
}

@Composable
fun TunnelDashApp() {
    val context = LocalContext.current
    val viewModel: MainViewModel = viewModel(factory = MainViewModel.Factory(context))

    val firstSetupComplete by viewModel.firstSetupComplete.collectAsState()
    val isInitialized by viewModel.isInitialized.collectAsState()
    val setupStep by viewModel.setupStep.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    val tokenVerified by viewModel.tokenVerified.collectAsState()

    // Show loading until we know the setup state
    if (!isInitialized) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        return
    }

    if (!firstSetupComplete) {
        SetupScreen(
            currentStep = setupStep,
            isLoading = isLoading,
            error = error,
            tokenVerified = tokenVerified,
            onGetStarted = viewModel::onGetStarted,
            onTermuxStepComplete = viewModel::onTermuxStepComplete,
            onPortRangeSet = viewModel::onPortRangeSet,
            onApiTokenEntered = viewModel::verifyAndSaveApiToken,
            onSetupComplete = viewModel::completeSetup,
            clearError = viewModel::clearError
        )
    } else {
        MainAppContent(viewModel = viewModel)
    }
}

@Composable
private fun MainAppContent(viewModel: MainViewModel) {
    var currentDestination by rememberSaveable { mutableStateOf(AppDestinations.TUNNELS) }

    val tunnels by viewModel.tunnels.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    val lastRefreshTime by viewModel.lastRefreshTime.collectAsState()
    val apiToken by viewModel.apiToken.collectAsState()
    val accountId by viewModel.selectedAccountId.collectAsState()
    val isTokenValid by viewModel.isTokenValid.collectAsState()
    val hideHttpProtocols by viewModel.hideHttpProtocols.collectAsState()
    val hideIpInfo by viewModel.hideIpInfo.collectAsState()
    val hideOfflineTunnels by viewModel.hideOfflineTunnels.collectAsState()
    val latestCloudflaredVersion by viewModel.latestCloudflaredVersion.collectAsState()
    val enabledProtocolsJson by viewModel.enabledProtocolsJson.collectAsState()
    val portRangeStart by viewModel.portRangeStart.collectAsState()

    Scaffold(
        bottomBar = {
            NavigationBar {
                AppDestinations.entries.forEach { destination ->
                    val isSelected = destination == currentDestination
                    val scale by animateFloatAsState(
                        targetValue = if (isSelected) 1.15f else 1.0f,
                        animationSpec = spring(
                            dampingRatio = 0.6f,
                            stiffness = 300f
                        ),
                        label = "icon_scale"
                    )
                    
                    NavigationBarItem(
                        icon = {
                            Icon(
                                destination.icon,
                                contentDescription = destination.label,
                                modifier = Modifier.graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale
                                )
                            )
                        },
                        label = { Text(destination.label) },
                        selected = isSelected,
                        onClick = { currentDestination = destination }
                    )
                }
            }
        }
    ) { paddingValues ->
        when (currentDestination) {
            AppDestinations.TUNNELS -> {
                TunnelsScreen(
                    tunnels = tunnels,
                    isLoading = isLoading,
                    error = error,
                    lastRefreshTime = lastRefreshTime,
                    hideHttpProtocols = hideHttpProtocols,
                    hideIpInfo = hideIpInfo,
                    hideOfflineTunnels = hideOfflineTunnels,
                    latestCloudflaredVersion = latestCloudflaredVersion,
                    enabledProtocolsJson = enabledProtocolsJson,
                    isVersionOutdated = viewModel::isVersionOutdated,
                    onRefresh = viewModel::loadTunnels,
                    onSaveEnabledProtocols = viewModel::saveEnabledProtocols,
                    contentPadding = paddingValues
                )
            }
            AppDestinations.SETTINGS -> {
                SettingsScreen(
                    apiToken = apiToken,
                    accountId = accountId,
                    isTokenValid = isTokenValid,
                    isLoading = isLoading,
                    error = error,
                    hideHttpProtocols = hideHttpProtocols,
                    hideIpInfo = hideIpInfo,
                    hideOfflineTunnels = hideOfflineTunnels,
                    portRangeStart = portRangeStart,
                    onApiTokenChange = viewModel::updateApiToken,
                    onApiTokenInputChanged = viewModel::onApiTokenInputChanged,
                    onVerifyApiToken = viewModel::verifyApiToken,
                    onClearData = viewModel::clearAllData,
                    onHideHttpProtocolsChange = viewModel::setHideHttpProtocols,
                    onHideIpInfoChange = viewModel::setHideIpInfo,
                    onHideOfflineTunnelsChange = viewModel::setHideOfflineTunnels,
                    onPortRangeStartChange = viewModel::setPortRangeStart,
                    onSyncMetadata = viewModel::syncPortsToMetadata,
                    clearError = viewModel::clearError,
                    contentPadding = paddingValues
                )
            }
        }
    }
}

enum class AppDestinations(
    val label: String,
    val icon: ImageVector,
) {
    TUNNELS("Tunnels", Icons.Default.Cloud),
    SETTINGS("Settings", Icons.Default.Settings),
}