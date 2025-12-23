package be.maurodruwel.tunneldash.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@Composable
internal fun PortRangeSection(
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