package be.maurodruwel.tunneldash.ui.screens.tunnels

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
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import be.maurodruwel.tunneldash.R
import be.maurodruwel.tunneldash.data.model.TunnelInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.minutes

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
    enabledProtocols: Map<String, Boolean>,
    isVersionOutdated: (String?, String?) -> Boolean,
    onRefresh: () -> Unit,
    onSetProtocolEnabled: (String, Boolean) -> Unit,
    snackbarHostState: SnackbarHostState,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val copiedAllMessage = stringResource(R.string.tunnels_copied_all)
    val noCommandsMessage = stringResource(R.string.tunnels_no_commands)

    val anyProtocolEnabled = remember(enabledProtocols) { enabledProtocols.values.any { it } }

    Scaffold(
        modifier = Modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.tunnels_title)) },
                actions = {
                    if (tunnels.isNotEmpty() && anyProtocolEnabled) {
                        IconButton(onClick = {
                            val commands = buildCombinedCommands(tunnels, enabledProtocols)
                            if (commands.isNotBlank()) {
                                copyToClipboard(context, commands)
                                scope.launch { snackbarHostState.showSnackbar(copiedAllMessage) }
                            } else {
                                scope.launch { snackbarHostState.showSnackbar(noCommandsMessage) }
                            }
                        }) {
                            Icon(
                                Icons.Default.ContentCopy,
                                contentDescription = stringResource(R.string.tunnels_copy_all)
                            )
                        }
                    }
                    IconButton(onClick = onRefresh, enabled = !isLoading) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(size = 24.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = stringResource(R.string.tunnels_refresh)
                            )
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { paddingValues ->
        PullToRefreshBox(
            isRefreshing = isLoading,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                when {
                    isLoading && tunnels.isEmpty() -> LoadingState()
                    (error != null) && tunnels.isEmpty() -> ErrorState(error = error, onRetry = onRefresh)
                    tunnels.isEmpty() -> EmptyState(onRefresh = onRefresh)
                    else -> TunnelsList(
                        tunnels = tunnels,
                        lastRefreshTime = lastRefreshTime,
                        hideHttpProtocols = hideHttpProtocols,
                        hideIpInfo = hideIpInfo,
                        hideOfflineTunnels = hideOfflineTunnels,
                        latestCloudflaredVersion = latestCloudflaredVersion,
                        isVersionOutdated = isVersionOutdated,
                        snackbarHostState = snackbarHostState,
                        enabledProtocols = enabledProtocols,
                        onSetProtocolEnabled = onSetProtocolEnabled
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
            Text(stringResource(R.string.tunnels_loading), style = MaterialTheme.typography.bodyLarge)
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
                stringResource(R.string.tunnels_failed_title),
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
                Text(stringResource(R.string.tunnels_retry))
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
                stringResource(R.string.tunnels_empty_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                stringResource(R.string.tunnels_empty_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(24.dp))
            OutlinedButton(onClick = onRefresh) {
                Icon(Icons.Default.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.tunnels_refresh))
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
    enabledProtocols: Map<String, Boolean>,
    onSetProtocolEnabled: (String, Boolean) -> Unit
) {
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
            TunnelCard(
                tunnel = tunnel,
                hideHttpProtocols = hideHttpProtocols,
                hideIpInfo = hideIpInfo,
                latestCloudflaredVersion = latestCloudflaredVersion,
                isVersionOutdated = isVersionOutdated,
                snackbarHostState = snackbarHostState,
                enabledProtocols = enabledProtocols,
                onSetProtocolEnabled = onSetProtocolEnabled
            )
        }

        if (lastRefreshTime != null) {
            item {
                LastRefreshIndicator(lastRefreshTime)
            }
        }
    }
}

@Composable
private fun LastRefreshIndicator(lastRefreshTime: Long) {
    var currentTime by remember { androidx.compose.runtime.mutableLongStateOf(System.currentTimeMillis()) }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) {
            delay(1.minutes)
            currentTime = System.currentTimeMillis()
        }
    }

    val timeAgo = remember(lastRefreshTime, currentTime) {
        computeTimeAgo(lastRefreshTime, currentTime)
    }

    val timeAgoText = when {
        timeAgo.days > 0 -> pluralStringResource(
            R.plurals.time_days_ago,
            timeAgo.days.toInt(),
            timeAgo.days
        )
        timeAgo.hours > 0 -> pluralStringResource(
            R.plurals.time_hours_ago,
            timeAgo.hours.toInt(),
            timeAgo.hours
        )
        timeAgo.minutes > 0 -> pluralStringResource(
            R.plurals.time_minutes_ago,
            timeAgo.minutes.toInt(),
            timeAgo.minutes
        )
        else -> stringResource(R.string.time_just_now)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(R.string.tunnels_last_refreshed, timeAgoText),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private data class TimeAgo(val days: Long, val hours: Long, val minutes: Long)

private fun computeTimeAgo(timestamp: Long, currentTime: Long): TimeAgo {
    val diff = currentTime - timestamp
    val minutes = diff / 60_000
    return TimeAgo(
        days = minutes / (60 * 24),
        hours = (minutes / 60) % 24,
        minutes = minutes % 60
    )
}

private fun buildCombinedCommands(
    tunnels: List<TunnelInfo>,
    enabledProtocols: Map<String, Boolean>,
): String {
    return tunnels.asSequence().flatMap { tunnel ->
        tunnel.protocols.asSequence().mapNotNull { protocol ->
            val key = "${tunnel.tunnel.id}_${protocol.hostname}_${protocol.serviceUrl}"
            if (enabledProtocols.getOrDefault(key, defaultValue = false)) {
                buildCloudflaredCommand(tunnel, protocol)
            } else null
        }
    }.joinToString(" && ")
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
