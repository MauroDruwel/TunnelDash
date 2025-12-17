package be.maurodruwel.tunneldash.ui.screens.tunnels

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import be.maurodruwel.tunneldash.data.model.Protocol
import be.maurodruwel.tunneldash.data.model.TunnelInfo
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TunnelsScreen(
    tunnels: List<TunnelInfo>,
    isLoading: Boolean,
    error: String?,
    lastRefreshTime: Long?,
    hideHttpProtocols: Boolean,
    hideIpInfo: Boolean,
    hideOfflineTunnels: Boolean,
    latestCloudflaredVersion: String?,
    enabledProtocolsJson: String?,
    isVersionOutdated: (String?, String?) -> Boolean,
    onRefresh: () -> Unit,
    onSaveEnabledProtocols: (Map<String, Boolean>) -> Unit,
    contentPadding: PaddingValues = PaddingValues()
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    
    // Track enabled protocols: Map<"tunnelId_protocolName", Boolean>
    val enabledProtocols = remember { mutableStateMapOf<String, Boolean>() }
    
    // Load saved enabled protocols on first composition
    androidx.compose.runtime.LaunchedEffect(enabledProtocolsJson) {
        if (enabledProtocolsJson != null && enabledProtocols.isEmpty()) {
            try {
                val moshi = com.squareup.moshi.Moshi.Builder()
                    .add(com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory())
                    .build()
                val type = com.squareup.moshi.Types.newParameterizedType(
                    Map::class.java, 
                    String::class.java, 
                    Boolean::class.javaObjectType
                )
                val adapter = moshi.adapter<Map<String, Boolean>>(type)
                val savedProtocols = adapter.fromJson(enabledProtocolsJson)
                if (savedProtocols != null) {
                    enabledProtocols.putAll(savedProtocols)
                }
            } catch (e: Exception) {
                android.util.Log.e("TunnelsScreen", "Error loading enabled protocols", e)
            }
        }
    }

    Scaffold(
        modifier = Modifier.padding(bottom = contentPadding.calculateBottomPadding()),
        topBar = {
            TopAppBar(
                title = { Text("Your Tunnels") },
                actions = {
                    // Copy all enabled commands button
                    if (tunnels.isNotEmpty() && enabledProtocols.values.any { it }) {
                        IconButton(onClick = {
                            val commands = buildCombinedCommands(tunnels, enabledProtocols)
                            if (commands.isNotBlank()) {
                                copyToClipboard(context, commands)
                                scope.launch {
                                    snackbarHostState.showSnackbar("Copied all commands!")
                                }
                            } else {
                                scope.launch {
                                    snackbarHostState.showSnackbar("No commands to copy!")
                                }
                            }
                        }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy All")
                        }
                    }
                    IconButton(onClick = onRefresh, enabled = !isLoading) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when {
                isLoading && tunnels.isEmpty() -> LoadingState()
                error != null && tunnels.isEmpty() -> ErrorState(error = error, onRetry = onRefresh)
                tunnels.isEmpty() -> EmptyState(onRefresh = onRefresh)
                else -> TunnelsList(
                    tunnels,
                    lastRefreshTime,
                    hideHttpProtocols,
                    hideIpInfo,
                    hideOfflineTunnels,
                    latestCloudflaredVersion,
                    isVersionOutdated,
                    snackbarHostState,
                    enabledProtocols,
                    onSaveEnabledProtocols,
                )
            }

            AnimatedVisibility(
                visible = error != null && tunnels.isNotEmpty(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
            ) {
                ErrorCard(error = error)
            }
        }
    }
}

@Composable
private fun LoadingState() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(modifier = Modifier.height(16.dp))
            Text("Loading tunnels...", style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun ErrorState(error: String, onRetry: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Default.CloudOff,
                contentDescription = null,
                modifier = Modifier.size(80.dp),
                tint = MaterialTheme.colorScheme.error
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                "Failed to load tunnels",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = error,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(24.dp))
            Button(onClick = onRetry) {
                Icon(Icons.Default.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Retry")
            }
        }
    }
}

@Composable
private fun EmptyState(onRefresh: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Default.Dns,
                contentDescription = null,
                modifier = Modifier.size(80.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                "No tunnels found",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Create a tunnel in your Cloudflare dashboard to get started.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(24.dp))
            OutlinedButton(onClick = onRefresh) {
                Icon(Icons.Default.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Refresh")
            }
        }
    }
}

@Composable
private fun TunnelsList(
    tunnels: List<TunnelInfo>,
    lastRefreshTime: Long?,
    hideHttpProtocols: Boolean,
    hideIpInfo: Boolean,
    hideOfflineTunnels: Boolean,
    latestCloudflaredVersion: String?,
    isVersionOutdated: (String?, String?) -> Boolean,
    snackbarHostState: SnackbarHostState,
    enabledProtocols: MutableMap<String, Boolean>,
    onSaveEnabledProtocols: (Map<String, Boolean>) -> Unit
) {
    // Filter tunnels based on settings
    val filteredTunnels = remember(tunnels, hideOfflineTunnels) {
        if (hideOfflineTunnels) {
            tunnels.filter { it.isConnected }
        } else {
            tunnels
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(filteredTunnels, key = { it.tunnel.id }) { tunnel ->
            androidx.compose.animation.AnimatedVisibility(
                visible = true,
                enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(initialScale = 0.95f),
                exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.scaleOut()
            ) {
                TunnelCard(
                    tunnel = tunnel,
                    hideHttpProtocols = hideHttpProtocols,
                    hideIpInfo = hideIpInfo,
                    latestCloudflaredVersion = latestCloudflaredVersion,
                    isVersionOutdated = isVersionOutdated,
                    snackbarHostState = snackbarHostState,
                    enabledProtocols = enabledProtocols,
                    onSaveEnabledProtocols = onSaveEnabledProtocols
                )
            }
        }
        
        // Last refresh timestamp at bottom
        if (lastRefreshTime != null) {
            item {
                LastRefreshIndicator(lastRefreshTime)
            }
        }
    }
}

@Composable
private fun LastRefreshIndicator(lastRefreshTime: Long) {
    val currentTime = remember { mutableStateOf(System.currentTimeMillis()) }
    
    // Update current time every minute
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(60000) // Update every minute
            currentTime.value = System.currentTimeMillis()
        }
    }
    
    val timeAgo = getTimeAgo(lastRefreshTime, currentTime.value)
    
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "Last refreshed: $timeAgo",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun getTimeAgo(timestamp: Long, currentTime: Long): String {
    val diff = currentTime - timestamp
    val seconds = diff / 1000
    val minutes = seconds / 60
    val hours = minutes / 60
    val days = hours / 24
    
    return when {
        days > 0 -> "$days day${if (days > 1) "s" else ""} ago"
        hours > 0 -> "$hours hour${if (hours > 1) "s" else ""} ago"
        minutes > 0 -> "$minutes minute${if (minutes > 1) "s" else ""} ago"
        else -> "Just now"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TunnelCard(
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
                androidx.compose.ui.graphics.Color(0xFF4CAF50).copy(alpha = 0.2f)  // Vibrant Green 600
            else
                androidx.compose.ui.graphics.Color(0xFFF44336).copy(alpha = 0.15f)  // Vibrant Red 600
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
                            androidx.compose.ui.graphics.Color(0xFF1B5E20).copy(alpha = 0.9f)  // Dark green
                        else androidx.compose.ui.graphics.Color(0xFFC62828).copy(alpha = 0.9f)  // Dark red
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
                            tint = androidx.compose.ui.graphics.Color.White
                        )
                        Text(
                            text = if (tunnel.isConnected) "Online" else "Offline",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = androidx.compose.ui.graphics.Color.White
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
            } else {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "⚠️ Configure tunneldashPort in metadata",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            
            // Protocols section
            if (tunnel.protocols.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                Divider()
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
                    
                    androidx.compose.animation.AnimatedVisibility(
                        visible = true,
                        enter = androidx.compose.animation.fadeIn() + 
                                androidx.compose.animation.expandVertically(),
                        exit = androidx.compose.animation.fadeOut() + 
                               androidx.compose.animation.shrinkVertically()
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
private fun ProtocolRow(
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
                
                val scale = androidx.compose.animation.core.animateFloatAsState(
                    targetValue = if (enabled) 1.05f else 1f,
                    animationSpec = androidx.compose.animation.core.spring(
                        dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
                        stiffness = androidx.compose.animation.core.Spring.StiffnessLow
                    ),
                    label = "switch_scale"
                )
                
                Box(
                    modifier = Modifier.graphicsLayer {
                        scaleX = scale.value
                        scaleY = scale.value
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

private fun buildCombinedCommands(
    tunnels: List<TunnelInfo>,
    enabledProtocols: Map<String, Boolean>
): String {
    return tunnels.flatMap { tunnel ->
        tunnel.protocols.mapNotNull { protocol ->
            val key = "${tunnel.tunnel.id}_${protocol.hostname}_${protocol.serviceUrl}"
            if (enabledProtocols.getOrDefault(key, false)) {
                val serviceType = when (protocol.name.lowercase()) {
                    "rdp" -> "rdp"
                    "ssh" -> "ssh"
                    else -> "tcp"
                }
                val hostnameToUse = protocol.hostname ?: tunnel.hostname
                "cloudflared access $serviceType --hostname $hostnameToUse --url localhost:${tunnel.port ?: 8080}"
            } else null
        }
    }.joinToString(" && ")
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = ClipData.newPlainText("Cloudflared Commands", text)
    clipboard.setPrimaryClip(clip)
}

@Composable
fun ErrorCard(error: String?) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.Error,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = error ?: "",
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
