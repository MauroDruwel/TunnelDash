package be.maurodruwel.tunneldash.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import be.maurodruwel.tunneldash.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    apiToken: String?,
    accountId: String?,
    isTokenValid: Boolean?,
    isLoading: Boolean,
    isSyncing: Boolean,
    error: String?,
    hideHttpProtocols: Boolean,
    hideIpInfo: Boolean,
    hideOfflineTunnels: Boolean,
    portRangeStart: String?,
    onApiTokenChange: (String) -> Unit,
    onApiTokenInputChanged: () -> Unit,
    onVerifyApiToken: (String) -> Unit,
    onClearData: () -> Unit,
    onHideHttpProtocolsChange: (Boolean) -> Unit,
    onHideIpInfoChange: (Boolean) -> Unit,
    onHideOfflineTunnelsChange: (Boolean) -> Unit,
    onPortRangeStartChange: (String) -> Unit,
    onSyncMetadata: () -> Unit,
    clearError: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    var showClearDataDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            ApiTokenSection(
                apiToken = apiToken,
                accountId = accountId,
                isTokenValid = isTokenValid,
                isLoading = isLoading,
                error = error,
                onApiTokenChange = onApiTokenChange,
                onApiTokenInputChanged = onApiTokenInputChanged,
                onVerifyApiToken = onVerifyApiToken,
                clearError = clearError
            )

            Spacer(modifier = Modifier.height(28.dp))

            DisplayOptionsSection(
                hideHttpProtocols = hideHttpProtocols,
                hideIpInfo = hideIpInfo,
                hideOfflineTunnels = hideOfflineTunnels,
                onHideHttpProtocolsChange = onHideHttpProtocolsChange,
                onHideIpInfoChange = onHideIpInfoChange,
                onHideOfflineTunnelsChange = onHideOfflineTunnelsChange
            )

            Spacer(modifier = Modifier.height(28.dp))

            PortRangeSection(
                portRangeStart = portRangeStart,
                onPortRangeStartChange = onPortRangeStartChange,
                onSyncMetadata = onSyncMetadata,
                isSyncing = isSyncing
            )

            Spacer(modifier = Modifier.height(28.dp))

            DangerZone(onClearData = { showClearDataDialog = true })

            Spacer(modifier = Modifier.height(28.dp))

            AppVersionFooter()
        }

        if (showClearDataDialog) {
            ClearDataDialog(
                onDismiss = { showClearDataDialog = false },
                onConfirm = {
                    onClearData()
                    showClearDataDialog = false
                }
            )
        }
    }
}

@Composable
private fun ClearDataDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_clear_data_title)) },
        text = { Text(stringResource(R.string.settings_clear_data_message)) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text(stringResource(R.string.settings_clear_data))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.settings_cancel))
            }
        }
    )
}
