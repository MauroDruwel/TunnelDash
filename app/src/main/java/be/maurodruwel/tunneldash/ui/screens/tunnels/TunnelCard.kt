package be.maurodruwel.tunneldash.ui.screens.tunnels

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Monitor
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import be.maurodruwel.tunneldash.R
import be.maurodruwel.tunneldash.data.model.Protocol
import be.maurodruwel.tunneldash.data.model.TunnelInfo
import kotlinx.coroutines.launch

@Composable
internal fun TunnelCard(
    tunnel: TunnelInfo,
    hideHttpProtocols: Boolean,
    hideIpInfo: Boolean,
    latestCloudflaredVersion: String?,
    isVersionOutdated: (String?, String?) -> Boolean,
    snackbarHostState: SnackbarHostState,
    enabledProtocols: Map<String, Boolean>,
    onSetProtocolEnabled: (String, Boolean) -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Tunnel header with name and status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        tunnel.tunnel.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))

                    if (!hideIpInfo && tunnel.connectionInfo != null) {
                        Text(
                            tunnel.connectionInfo,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (tunnel.cloudflaredVersion != null) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.tunnel_cloudflared_version,
                                    tunnel.cloudflaredVersion
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val firstVersion = tunnel.cloudflaredVersion.split(",").firstOrNull()?.trim()
                            if (isVersionOutdated(firstVersion, latestCloudflaredVersion)) {
                                Icon(
                                    Icons.Default.Error,
                                    contentDescription = stringResource(R.string.tunnel_status_outdated),
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                StatusBadge(isConnected = tunnel.isConnected)
            }

            if (tunnel.protocols.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    stringResource(R.string.tunnel_protocols),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(8.dp))

                val sortedProtocols = tunnel.protocols.sortedBy { protocol ->
                    val serviceType = protocol.serviceUrl.substringBefore("://").lowercase()
                    if (serviceType == "http" || serviceType == "https") 1 else 0
                }

                val filteredProtocols = if (hideHttpProtocols) {
                    sortedProtocols.filter { protocol ->
                        val serviceType = protocol.serviceUrl.substringBefore("://").lowercase()
                        serviceType != "http" && serviceType != "https"
                    }
                } else {
                    sortedProtocols
                }

                filteredProtocols.forEachIndexed { index, protocol ->
                    val protocolKey = "${tunnel.tunnel.id}_${protocol.hostname}_${protocol.serviceUrl}"
                    val copiedMessage = stringResource(R.string.tunnels_copied_command, protocol.name)

                    ProtocolRow(
                        tunnel = tunnel,
                        protocol = protocol,
                        enabled = enabledProtocols[protocolKey] ?: false,
                        onToggle = { enabled -> onSetProtocolEnabled(protocolKey, enabled) },
                        onCopy = { command ->
                            copyToClipboard(context, command)
                            scope.launch {
                                snackbarHostState.showSnackbar(copiedMessage)
                            }
                        }
                    )

                    if (index < filteredProtocols.lastIndex) {
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    stringResource(R.string.tunnel_no_protocols),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StatusBadge(isConnected: Boolean) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (isConnected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.errorContainer
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                if (isConnected) Icons.Default.CheckCircle else Icons.Default.CloudOff,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = if (isConnected) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onErrorContainer
                }
            )
            Text(
                text = stringResource(
                    if (isConnected) R.string.tunnel_status_online else R.string.tunnel_status_offline
                ),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (isConnected) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onErrorContainer
                }
            )
        }
    }
}

@Composable
internal fun ProtocolRow(
    tunnel: TunnelInfo,
    protocol: Protocol,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    onCopy: (String) -> Unit
) {
    val command = buildCloudflaredCommand(tunnel, protocol)
    val hostnameDisplay = protocol.hostname ?: protocol.serviceUrl
    val portToUse = protocol.port ?: tunnel.port ?: 8080

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (enabled) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (enabled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Icon(
                        protocolIcon(protocol.name),
                        contentDescription = null,
                        modifier = Modifier.padding(8.dp).size(20.dp),
                        tint = if (enabled) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                Column {
                    Text(
                        protocol.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "$hostnameDisplay:$portToUse",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(onClick = { onCopy(command) }) {
                    Icon(
                        Icons.Default.ContentCopy,
                        contentDescription = stringResource(R.string.tunnel_copy_command),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggle
                )
            }
        }
    }
}

internal fun buildCloudflaredCommand(tunnel: TunnelInfo, protocol: Protocol): String {
    val serviceType = when (protocol.name.lowercase()) {
        "rdp" -> "rdp"
        "ssh" -> "ssh"
        else -> "tcp"
    }
    val hostnameToUse = protocol.hostname ?: tunnel.hostname
    val portToUse = protocol.port ?: tunnel.port ?: 8080
    return "cloudflared access $serviceType --hostname $hostnameToUse --url localhost:$portToUse"
}

private fun protocolIcon(name: String): ImageVector = when (name.lowercase()) {
    "rdp" -> Icons.Filled.Monitor
    "ssh" -> Icons.Filled.Terminal
    "http", "https" -> Icons.Filled.Language
    "tcp" -> Icons.Filled.Lan
    else -> Icons.Filled.Dns
}

internal fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = ClipData.newPlainText("Cloudflared Commands", text)
    clipboard.setPrimaryClip(clip)
}
