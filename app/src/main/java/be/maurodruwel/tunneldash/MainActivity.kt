package be.maurodruwel.tunneldash

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()

    if (!firstSetupComplete) {
        SetupScreen(
            currentStep = setupStep,
            isLoading = isLoading,
            error = error,
            onGetStarted = { viewModel.onGetStarted() },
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
    val apiToken by viewModel.apiToken.collectAsState()
    val isTokenValid by viewModel.isTokenValid.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.loadTunnels()
    }

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            AppDestinations.values().forEach { destination ->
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
                    isLoading = isLoading,
                    error = error,
                    onRefresh = viewModel::loadTunnels
                )
            }
            AppDestinations.SETTINGS -> {
                SettingsScreen(
                    apiToken = apiToken,
                    isTokenValid = isTokenValid,
                    isLoading = isLoading,
                    error = error,
                    onApiTokenChange = viewModel::updateApiToken,
                    onApiTokenInputChanged = viewModel::onApiTokenInputChanged,
                    onVerifyApiToken = viewModel::verifyApiToken,
                    onClearData = viewModel::clearAllData,
                    clearError = viewModel::clearError
                )
            }
        }
    }
}

enum class AppDestinations(
    val label: String,
    val icon: ImageVector,
) {
    TUNNELS("Tunnels", Icons.Default.AccountBalance),
    SETTINGS("Settings", Icons.Default.Settings),
}