package be.maurodruwel.tunneldash.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
internal fun DisplayOptionsSection(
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