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
private fun ApiTokenSection(
    apiToken: String?,
    accountId: String?,
    isTokenValid: Boolean?,
    isLoading: Boolean,
    error: String?,
    onApiTokenChange: (String) -> Unit,
    onApiTokenInputChanged: () -> Unit,
    onVerifyApiToken: (String) -> Unit,
    clearError: () -> Unit
) {
    var token by remember(apiToken) { mutableStateOf(apiToken ?: "") }
    var showToken by remember { mutableStateOf(false) }
    val hasTokenChanged = token != apiToken

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                "Cloudflare API Token",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            OutlinedTextField(
                value = token,
                onValueChange = {
                    token = it
                    onApiTokenInputChanged()
                    clearError()
                },
                label = { Text("API Token") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AnimatedVisibility(
                            visible = isTokenValid == true,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = "Token is valid",
                                tint = SuccessGreen
                            )
                        }
                        IconButton(onClick = { showToken = !showToken }) {
                            Icon(
                                if (showToken) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showToken) "Hide token" else "Show token"
                            )
                        }
                    }
                },
                isError = error != null || isTokenValid == false
            )

            AnimatedVisibility(
                visible = error != null || isTokenValid == false,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Text(
                    text = error ?: "Invalid API token. Please check and try again.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp)
                )
            }
            
            AnimatedVisibility(
                visible = isTokenValid == true,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Text(
                    text = "Token verified successfully!",
                    color = SuccessGreen,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp)
                )
            }
            
            // Show account ID if available (read-only)
            if (!accountId.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = accountId,
                    onValueChange = {},  // Read-only
                    label = { Text("Account ID") },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = false,
                    singleLine = true,
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        disabledTextColor = MaterialTheme.colorScheme.onSurface,
                        disabledBorderColor = MaterialTheme.colorScheme.outline,
                        disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = { onVerifyApiToken(token) },
                enabled = !isLoading && token.isNotBlank(),  // Always enabled if token is not blank
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Verifying...")
                } else {
                    Icon(Icons.Default.Key, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    // Show different text based on whether token has changed
                    Text(if (hasTokenChanged) "Save and Verify Token" else "Verify Token")
                }
            }
        }
    }
}

@Composable
private fun DangerZone(onClearData: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
        )
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                "Danger Zone",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.error
            )
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Text(
                "Clear All Data",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            
            Spacer(modifier = Modifier.height(4.dp))
            
            Text(
                "This will remove all your data from the app, including your API token. You will need to go through the setup process again.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Button(
                onClick = onClearData,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.align(Alignment.End)
            ) {
                Icon(Icons.Default.Delete, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Clear Data")
            }
        }
    }
}

@Composable
private fun DisplayOptionsSection(
    hideHttpProtocols: Boolean,
    hideIpInfo: Boolean,
    hideOfflineTunnels: Boolean,
    onHideHttpProtocolsChange: (Boolean) -> Unit,
    onHideIpInfoChange: (Boolean) -> Unit,
    onHideOfflineTunnelsChange: (Boolean) -> Unit
) {
    Column {
        Text(
            text = "Display Options",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Customize what information is shown",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))
        
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                SettingToggleRow(
                    title = "Hide HTTP/HTTPS protocols",
                    description = "Filter out HTTP and HTTPS protocols from tunnel cards",
                    checked = hideHttpProtocols,
                    onCheckedChange = onHideHttpProtocolsChange
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                SettingToggleRow(
                    title = "Hide IP address info",
                    description = "Hide connection details (colo_name, origin_ip)",
                    checked = hideIpInfo,
                    onCheckedChange = onHideIpInfoChange
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                SettingToggleRow(
                    title = "Hide offline tunnels",
                    description = "Only show connected and active tunnels",
                    checked = hideOfflineTunnels,
                    onCheckedChange = onHideOfflineTunnelsChange
                )
            }
        }
    }
}

@Composable
private fun PortRangeSection(
    portRangeStart: String?,
    onPortRangeStartChange: (String) -> Unit,
    onSyncMetadata: () -> Unit,
    isLoading: Boolean
) {
    var portInput by remember(portRangeStart) { mutableStateOf(portRangeStart ?: "50000") }
    val hasPortChanged = portInput != (portRangeStart ?: "50000")
    
    Column {
        Text(
            text = "Port Range Configuration",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Configure the starting port for auto-assignment and sync to Cloudflare",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))
        
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                OutlinedTextField(
                    value = portInput,
                    onValueChange = { 
                        portInput = it
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Port Range Start") },
                    placeholder = { Text("50000") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    supportingText = {
                        Text(
                            "Hostnames without metadata will be assigned ports starting from this number",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                )
                
                Spacer(modifier = Modifier.height(12.dp))
                
                Button(
                    onClick = { 
                        val port = portInput.toIntOrNull()
                        if (port != null && port in 1024..65535) {
                            onPortRangeStartChange(portInput)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = hasPortChanged && (portInput.toIntOrNull()?.let { it in 1024..65535 } ?: false),
                    colors = if (hasPortChanged) {
                        ButtonDefaults.buttonColors()
                    } else {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                ) {
                    Text(if (hasPortChanged) "Save Port Range" else "Port Range Saved")
                }
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Button(
                    onClick = onSyncMetadata,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isLoading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary
                    )
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onSecondary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text("Sync Ports to Cloudflare Metadata")
                }
                
                Text(
                    text = "Force sync all port assignments to Cloudflare tunnel metadata. Use this if ports are not persisting across devices.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        androidx.compose.material3.Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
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

@Composable
private fun AppVersionFooter() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "TunnelDash",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Version ${be.maurodruwel.tunneldash.BuildConfig.VERSION_NAME} (${be.maurodruwel.tunneldash.BuildConfig.VERSION_CODE})",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
