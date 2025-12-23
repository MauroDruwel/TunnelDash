package be.maurodruwel.tunneldash.ui.screens.tunnels

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Error
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
    enabledProtocols: MutableMap<String, Boolean>,
    onSaveEnabledProtocols: (Map<String, Boolean>) -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (tunnel.isConnected)
                Color(0xFF4CAF50).copy(alpha = 0.2f)  // Vibrant Green 600
            else
                Color(0xFFF44336).copy(alpha = 0.15f)  // Vibrant Red 600
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Tunnel header with name and status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            tunnel.tunnel.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))

                        // Show connection info (colo_name - origin_ip) if not hidden
                        if (!hideIpInfo && tunnel.connectionInfo != null) {
                            Text(
                                tunnel.connectionInfo,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Show cloudflared version if available
                        if (tunnel.cloudflaredVersion != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    "Cloudflared: ${tunnel.cloudflaredVersion}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                // Show warning icon if version is outdated
                                val firstVersion = tunnel.cloudflaredVersion.split(",").firstOrNull()?.trim()
                                if (isVersionOutdated(firstVersion, latestCloudflaredVersion)) {
                                    Icon(
                                        Icons.Default.Error,
                                        contentDescription = "Outdated version",
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }

                // Status indicator with dark green/red colors
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (tunnel.isConnected)
                            Color(0xFF1B5E20).copy(alpha = 0.9f)  // Dark green
                        else Color(0xFFC62828).copy(alpha = 0.9f)  // Dark red
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            if (tunnel.isConnected) Icons.Default.CheckCircle else Icons.Default.CloudOff,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = Color.White
                        )
                        Text(
                            text = if (tunnel.isConnected) "Online" else "Offline",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
            }

            // Port info if configured
            if (tunnel.port != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Local Port: ${tunnel.port}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            // Note: Ports are now configured per protocol/hostname in metadata, not as a single tunnel port

            // Protocols section
            if (tunnel.protocols.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                androidx.compose.material3.HorizontalDivider()
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    "Protocols",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Sort protocols: non-HTTP first (RDP, SSH, TCP, etc.), then HTTP at bottom
                val sortedProtocols = tunnel.protocols.sortedBy { protocol ->
                    val serviceType = protocol.serviceUrl.substringBefore("://").lowercase()
                    if (serviceType == "http" || serviceType == "https") 1 else 0
                }

                // Filter out HTTP/HTTPS if setting is enabled
                val filteredProtocols = if (hideHttpProtocols) {
                    sortedProtocols.filter { protocol ->
                        val serviceType = protocol.serviceUrl.substringBefore("://").lowercase()
                        serviceType != "http" && serviceType != "https"
                    }
                } else {
                    sortedProtocols
                }

                filteredProtocols.forEachIndexed { index, protocol ->
                    // Create unique key based on tunnel ID, protocol hostname, and service URL
                    // This ensures each specific ingress rule can be toggled independently
                    val protocolKey = "${tunnel.tunnel.id}_${protocol.hostname}_${protocol.serviceUrl}"

                    AnimatedVisibility(
                        visible = true,
                        enter = fadeIn() +
                                expandVertically(),
                        exit = fadeOut() +
                               shrinkVertically()
                    ) {
                        ProtocolRow(
                            tunnel = tunnel,
                            protocol = protocol,
                            enabled = enabledProtocols.getOrDefault(protocolKey, false),
                            onToggle = { enabled ->
                                enabledProtocols[protocolKey] = enabled
                                // Save to preferences
                                onSaveEnabledProtocols(enabledProtocols.toMap())
                            },
                            onCopy = { command ->
                                copyToClipboard(context, command)
                                scope.launch {
                                    snackbarHostState.showSnackbar("Copied ${protocol.name} command!")
                                }
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            } else {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "No protocols configured",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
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
    val serviceType = when (protocol.name.lowercase()) {
        "rdp" -> "rdp"
        "ssh" -> "ssh"
        else -> "tcp"
    }
    // Use the protocol's hostname if available, otherwise use tunnel's hostname
    val hostnameToUse = protocol.hostname ?: tunnel.hostname
    // Use per-protocol port if available, otherwise use tunnel's fallback port
    val portToUse = protocol.port ?: tunnel.port ?: 8080
    val command = "cloudflared access $serviceType --hostname $hostnameToUse --url localhost:$portToUse"

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (enabled)
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
            else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    protocol.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                // Show the actual hostname with port from ingress rule
                val hostnameDisplay = protocol.hostname ?: protocol.serviceUrl
                Text(
                    "$hostnameDisplay:$portToUse",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = { onCopy(command) }) {
                    Icon(
                        Icons.Default.ContentCopy,
                        contentDescription = "Copy command",
                        modifier = Modifier.size(20.dp)
                    )
                }

                val scale by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = if (enabled) 1.05f else 1f,
                    animationSpec = androidx.compose.animation.core.spring(
                        dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
                        stiffness = androidx.compose.animation.core.Spring.StiffnessLow
                    ),
                    label = "switch_scale"
                )

                Box(
                    modifier = Modifier.graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                ) {
                    Switch(
                        checked = enabled,
                        onCheckedChange = onToggle
                    )
                }
            }
        }
    }
}

internal fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = ClipData.newPlainText("Cloudflared Commands", text)
    clipboard.setPrimaryClip(clip)
}