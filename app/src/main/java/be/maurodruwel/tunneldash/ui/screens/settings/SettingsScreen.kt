package be.maurodruwel.tunneldash.ui.screens.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import be.maurodruwel.tunneldash.ui.theme.SuccessGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    apiToken: String?,
    accountId: String?,
    isTokenValid: Boolean?,
    isLoading: Boolean,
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
    contentPadding: PaddingValues = PaddingValues(),
    modifier: Modifier = Modifier
) {
    var showClearDataDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.padding(bottom = contentPadding.calculateBottomPadding()),
        topBar = {
            TopAppBar(
                title = { Text("Settings") }
            )
        }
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

            Spacer(modifier = Modifier.height(32.dp))
            
            DisplayOptionsSection(
                hideHttpProtocols = hideHttpProtocols,
                hideIpInfo = hideIpInfo,
                hideOfflineTunnels = hideOfflineTunnels,
                onHideHttpProtocolsChange = onHideHttpProtocolsChange,
                onHideIpInfoChange = onHideIpInfoChange,
                onHideOfflineTunnelsChange = onHideOfflineTunnelsChange
            )

            Spacer(modifier = Modifier.height(32.dp))
            
            PortRangeSection(
                portRangeStart = portRangeStart,
                onPortRangeStartChange = onPortRangeStartChange,
                onSyncMetadata = onSyncMetadata,
                isLoading = isLoading
            )

            Spacer(modifier = Modifier.height(32.dp))

            DangerZone(onClearData = { showClearDataDialog = true })
            
            Spacer(modifier = Modifier.height(32.dp))
            
            // App version footer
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
        title = { Text("Clear All Data?") },
        text = { Text("All your data will be permanently deleted. This action cannot be undone.") },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text("Clear Data")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}


