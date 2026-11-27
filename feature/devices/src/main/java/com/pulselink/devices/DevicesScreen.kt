package com.pulselink.devices

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pulselink.designsystem.*
import com.pulselink.domain.ConnectionState

@Composable
fun DevicesScreen(state: DevicesUiState, onScan: () -> Unit, onConnect: (String) -> Unit, onDisconnect: () -> Unit) {
    val current = state.connection as? ConnectionState.Connected
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { ScreenHeader("Devices", "Simulated devices · no Bluetooth hardware needed") }
        item {
            OutlinedButton(onClick = onScan, enabled = !state.scan.scanning, modifier = Modifier.fillMaxWidth()) {
                if (state.scan.scanning) { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp); Spacer(Modifier.width(8.dp)) }
                Text(if (state.scan.scanning) "Scanning…" else "Scan for devices")
            }
        }
        state.scan.error?.let { message -> item { Text(message, color = MaterialTheme.colorScheme.error) } }
        item { Text(when (val connection = state.connection) {
            ConnectionState.Disconnected -> "Disconnected"
            is ConnectionState.Connecting -> "Connecting to ${connection.deviceId}…"
            is ConnectionState.DiscoveringServices -> "Discovering services…"
            is ConnectionState.Connected -> "Connected to ${connection.device.name}"
            is ConnectionState.Reconnecting -> "Reconnecting: ${connection.reason}"
            is ConnectionState.Failed -> "Connection failed: ${connection.reason}"
        }) }
        if (state.scan.devices.isEmpty() && !state.scan.scanning) item { Text("Scan to discover simulated devices.") }
        items(state.scan.devices, key = { it.id }) { device ->
            val selected = current?.device?.id == device.id
            val shown = if (selected) current.device else device
            PulseCard {
                Text(shown.name, style = MaterialTheme.typography.titleLarge)
                Text("ID ${shown.id} · ${if (selected) "Connected" else "Disconnected"}", style = MaterialTheme.typography.bodyMedium)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                    Metric("Signal", "${shown.rssi} dBm"); Metric("Battery", "${shown.batteryPercent}%")
                }
                OutlinedButton(onClick = { if (selected) onDisconnect() else onConnect(device.id) }) { Text(if (selected) "Disconnect" else "Connect") }
            }
        }
    }
}
