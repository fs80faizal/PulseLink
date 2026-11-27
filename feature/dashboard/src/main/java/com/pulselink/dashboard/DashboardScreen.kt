package com.pulselink.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pulselink.designsystem.*
import com.pulselink.domain.ConnectionState
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun DashboardScreen(state: DashboardUiState, onStart: () -> Unit, onStop: () -> Unit) {
    val connected = state.connection as? ConnectionState.Connected
    val latest = state.readings.firstOrNull()
    val active = state.connection is ConnectionState.Connecting || state.connection is ConnectionState.DiscoveringServices || state.connection is ConnectionState.Reconnecting || connected != null
    LazyColumn(contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxSize()) {
        item { ScreenHeader("Dashboard", "Synthetic readings · not for medical use") }
        item {
            PulseCard {
                Text("HEART RATE", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(latest?.let { "${it.heartRateBpm} bpm" } ?: "— bpm", style = MaterialTheme.typography.displayMedium)
                Text(if (latest == null) "Connect a device and wait for a reading" else "Live simulated trend", style = MaterialTheme.typography.bodySmall)
                if (state.readings.size > 1) TrendLine(state.readings.asReversed().map { it.heartRateBpm.toFloat() }, Modifier.fillMaxWidth().height(80.dp))
                val values = state.readings.map { it.heartRateBpm }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Metric("Average", values.takeIf { it.isNotEmpty() }?.average()?.let { "${it.toInt()} bpm" } ?: "—")
                    Metric("Minimum", values.minOrNull()?.let { "$it bpm" } ?: "—")
                    Metric("Maximum", values.maxOrNull()?.let { "$it bpm" } ?: "—")
                }
                Text("Statistics use up to 30 recent saved readings.", style = MaterialTheme.typography.bodySmall)
            }
        }
        item {
            PulseCard {
                Text("Device status", style = MaterialTheme.typography.titleMedium)
                Text(connectionLabel(state.connection))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                    Metric("Battery", connected?.device?.batteryPercent?.let { "$it%" } ?: "—")
                    Metric("Last reading", latest?.timestamp?.atZone(ZoneId.systemDefault())?.format(DateTimeFormatter.ofPattern("HH:mm:ss")) ?: "—")
                }
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(onClick = if (active) onStop else onStart, modifier = Modifier.fillMaxWidth()) { Text(if (active) "Stop monitoring" else "Start monitoring · PulseLink One") }
            }
        }
        item { Text("Recent readings", style = MaterialTheme.typography.titleLarge) }
        if (state.readings.isEmpty()) item { Text("No live readings yet.") }
        itemsIndexed(state.readings, key = { _, reading -> reading.id }) { _, reading ->
            PulseCard { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(reading.timestamp.atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm:ss")))
                Text("${reading.heartRateBpm} bpm", style = MaterialTheme.typography.titleSmall)
            } }
        }
    }
}

private fun connectionLabel(state: ConnectionState): String = when (state) {
    ConnectionState.Disconnected -> "Disconnected"
    is ConnectionState.Connecting -> "Connecting · attempt ${state.attempt}"
    is ConnectionState.DiscoveringServices -> "Discovering services"
    is ConnectionState.Connected -> "Connected · ${state.device.name}"
    is ConnectionState.Reconnecting -> "Reconnecting · ${state.reason}"
    is ConnectionState.Failed -> "Connection failed · ${state.reason}"
}
