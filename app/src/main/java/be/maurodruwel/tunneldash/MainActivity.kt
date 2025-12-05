package be.maurodruwel.tunneldash

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tunnel
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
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
    val setupStep by viewModel.setupStep.collectAsState()
    val cloudflaredVersion by viewModel.cloudflaredVersion.collectAsState()
    val downloadProgress by viewModel.downloadProgress.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    
    if (!firstSetupComplete) {
        SetupScreen(
            currentStep = setupStep,
            cloudflaredVersion = cloudflaredVersion,
            downloadProgress = downloadProgress,
            isLoading = isLoading,
            error = error,
            onCheckVersion = viewModel::checkForCloudflaredVersion,
            onDownloadCloudflared = viewModel::downloadCloudflared,
            onApiTokenEntered = viewModel::verifyAndSaveApiToken,
            onSetupComplete = viewModel::completeSetup
        )
    } else {
        MainAppContent(viewModel = viewModel)
    }
}

@Composable
private fun MainAppContent(viewModel: MainViewModel) {
    var currentDestination by rememberSaveable { mutableStateOf(AppDestinations.TUNNELS) }
    
    // Load tunnels when first displayed
    val tunnels by viewModel.tunnels.collectAsState()
    val runningTunnels by viewModel.runningTunnels.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    val apiToken by viewModel.apiToken.collectAsState()
    val autoCheckUpdates by viewModel.autoCheckUpdates.collectAsState()
    val cloudflaredDetails by viewModel.cloudflaredDetails.collectAsState()
    val latestVersion by viewModel.latestVersion.collectAsState()
    val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsState()
    
    // Load tunnels on first composition
    LaunchedEffect(Unit) {
        viewModel.loadTunnels()
        if (autoCheckUpdates) {
            viewModel.checkForUpdates()
        }
    }
    
    NavigationSuiteScaffold(
        navigationSuiteItems = {
            AppDestinations.entries.forEach { destination ->
                item(
                    icon = {
                        Icon(
                            destination.icon,
                            contentDescription = destination.label
                        )
                    },
                    label = { Text(destination.label) },
                    selected = destination == currentDestination,
                    onClick = { currentDestination = destination }
                )
            }
        }
    ) {
        when (currentDestination) {
            AppDestinations.TUNNELS -> {
                TunnelsScreen(
                    tunnels = tunnels,
                    runningTunnels = runningTunnels,
                    isLoading = isLoading,
                    error = error,
                    onRefresh = viewModel::loadTunnels,
                    onConnect = { tunnel, port -> viewModel.connectTunnel(tunnel, port) },
                    onDisconnect = viewModel::disconnectTunnel
                )
            }
            AppDestinations.SETTINGS -> {
                SettingsScreen(
                    apiToken = apiToken,
                    autoCheckUpdates = autoCheckUpdates,
                    cloudflaredDetails = cloudflaredDetails,
                    latestVersion = latestVersion,
                    isCheckingUpdate = isCheckingUpdate,
                    onApiTokenChange = viewModel::updateApiToken,
                    onAutoCheckUpdatesChange = viewModel::updateAutoCheckUpdates,
                    onCheckForUpdates = viewModel::checkForUpdates,
                    onUpdateCloudflared = viewModel::updateCloudflared,
                    onClearData = viewModel::clearAllData
                )
            }
        }
    }
}

enum class AppDestinations(
    val label: String,
    val icon: ImageVector,
) {
    TUNNELS("Tunnels", Icons.Default.Tunnel),
    SETTINGS("Settings", Icons.Default.Settings),
}