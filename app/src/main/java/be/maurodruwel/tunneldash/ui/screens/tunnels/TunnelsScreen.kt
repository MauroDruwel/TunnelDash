package be.maurodruwel.tunneldash.ui.screens.tunnels

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import be.maurodruwel.tunneldash.data.model.TunnelInfo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TunnelsScreen(
    tunnels: List<TunnelInfo>,
    runningTunnels: Set<String>,
    isLoading: Boolean,
    error: String?,
    onRefresh: () -> Unit,
    onConnect: (TunnelInfo, Int) -> Unit,
    onDisconnect: (String) -> Unit
) {
    var showPortDialog by remember { mutableStateOf<TunnelInfo?>(null) }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tunnels") },
                actions = {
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
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when {
                isLoading && tunnels.isEmpty() -> {
                    LoadingState()
                }
                error != null && tunnels.isEmpty() -> {
                    ErrorState(error = error, onRetry = onRefresh)
                }
                tunnels.isEmpty() -> {
                    EmptyState(onRefresh = onRefresh)
                }
                else -> {
                    TunnelsList(
                        tunnels = tunnels,
                        runningTunnels = runningTunnels,
                        onConnect = { tunnel ->
                            if (tunnel.port != null) {
                                onConnect(tunnel, tunnel.port)
                            } else {
                                showPortDialog = tunnel
                            }
                        },
                        onDisconnect = onDisconnect
                    )
                }
            }
            
            // Error snackbar when there are tunnels but refresh failed
            AnimatedVisibility(
                visible = error != null && tunnels.isNotEmpty(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
            ) {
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
        }
    }
    
    // Port input dialog
    if (showPortDialog != null) {
        PortInputDialog(
            tunnel = showPortDialog!!,
            onDismiss = { showPortDialog = null },
            onConfirm = { port ->
                onConnect(showPortDialog!!, port)
                showPortDialog = null
            }
        )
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
            Text(
                text = "Loading tunnels...",
                style = MaterialTheme.typography.bodyLarge
            )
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
                text = "Failed to load tunnels",
                style = MaterialTheme.typography.titleLarge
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
                text = "No tunnels found",
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Create a tunnel in your Cloudflare dashboard to get started",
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
    runningTunnels: Set<String>,
    onConnect: (TunnelInfo) -> Unit,
    onDisconnect: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(tunnels, key = { "${it.tunnel.id}_${it.hostname}" }) { tunnel ->
            TunnelCard(
                tunnel = tunnel,
                isRunning = runningTunnels.contains(tunnel.hostname),
                onConnect = { onConnect(tunnel) },
                onDisconnect = { onDisconnect(tunnel.hostname) }
            )
        }
    }
}

@Composable
private fun TunnelCard(
    tunnel: TunnelInfo,
    isRunning: Boolean,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit
) {
    val containerColor by animateColorAsState(
        targetValue = if (isRunning) 
            MaterialTheme.colorScheme.primaryContainer 
        else MaterialTheme.colorScheme.surfaceVariant,
        label = "containerColor"
    )
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        when (tunnel.service.lowercase()) {
                            "rdp" -> Icons.Default.Computer
                            "ssh" -> Icons.Default.Terminal
                            "http", "https" -> Icons.Default.Web
                            else -> Icons.Default.Lan
                        },
                        contentDescription = null,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = tunnel.service,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = tunnel.tunnel.name,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                
                // Status indicator
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = if (isRunning) 
                        MaterialTheme.colorScheme.primary 
                    else if (tunnel.isConnected)
                        MaterialTheme.colorScheme.tertiary
                    else MaterialTheme.colorScheme.outline
                ) {
                    Text(
                        text = when {
                            isRunning -> "Connected"
                            tunnel.isConnected -> "Active"
                            else -> "Inactive"
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isRunning || tunnel.isConnected)
                            MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.surface
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            // Hostname
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Link,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = tunnel.hostname,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            
            // Port if available
            if (tunnel.port != null || isRunning) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Router,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "localhost:${tunnel.port ?: "?"}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Connect/Disconnect button
            if (isRunning) {
                Button(
                    onClick = onDisconnect,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Icon(Icons.Default.LinkOff, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Disconnect")
                }
            } else {
                Button(
                    onClick = onConnect,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Connect")
                }
            }
        }
    }
}

@Composable
private fun PortInputDialog(
    tunnel: TunnelInfo,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var port by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }
    
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Router, contentDescription = null) },
        title = { Text("Enter Local Port") },
        text = {
            Column {
                Text(
                    text = "No port found in DNS record description. Please enter the local port to forward to:",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = port,
                    onValueChange = { 
                        port = it.filter { c -> c.isDigit() }
                        isError = false
                    },
                    label = { Text("Port") },
                    isError = isError,
                    supportingText = if (isError) {
                        { Text("Please enter a valid port number (1-65535)") }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val portNum = port.toIntOrNull()
                    if (portNum != null && portNum in 1..65535) {
                        onConfirm(portNum)
                    } else {
                        isError = true
                    }
                }
            ) {
                Text("Connect")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
