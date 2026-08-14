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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import be.maurodruwel.tunneldash.R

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
            text = stringResource(R.string.settings_display_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.settings_display_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                SettingToggleRow(
                    title = stringResource(R.string.settings_hide_http),
                    description = stringResource(R.string.settings_hide_http_desc),
                    checked = hideHttpProtocols,
                    onCheckedChange = onHideHttpProtocolsChange
                )

                Spacer(modifier = Modifier.height(16.dp))

                SettingToggleRow(
                    title = stringResource(R.string.settings_hide_ip),
                    description = stringResource(R.string.settings_hide_ip_desc),
                    checked = hideIpInfo,
                    onCheckedChange = onHideIpInfoChange
                )

                Spacer(modifier = Modifier.height(16.dp))

                SettingToggleRow(
                    title = stringResource(R.string.settings_hide_offline),
                    description = stringResource(R.string.settings_hide_offline_desc),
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
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
