package com.pulselink.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pulselink.designsystem.*
import com.pulselink.domain.ThemeMode

@Composable
fun SettingsScreen(state: SettingsUiState, vm: SettingsViewModel, foregroundStatus: String, foregroundActive: Boolean, foregroundError: String?, onStartForeground: () -> Unit, onStopForeground: () -> Unit, onRequestNotifications: () -> Unit) {
    var confirmClear by remember { mutableStateOf(false) }
    if (confirmClear) AlertDialog(onDismissRequest = { confirmClear = false }, title = { Text("Clear reading history?") },
        text = { Text("This permanently deletes saved readings from this device.") },
        confirmButton = { TextButton(onClick = { confirmClear = false; vm.clearHistory() }) { Text("Clear history") } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } })
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { ScreenHeader("Settings", "Personalize the offline simulator") }
        if (state.loading) item { CircularProgressIndicator() }
        state.error?.let { message -> item { PulseCard { Text(message, color = MaterialTheme.colorScheme.error); TextButton(onClick = vm::retry) { Text("Retry") } } } }
        state.message?.let { message -> item { Text(message, color = MaterialTheme.colorScheme.primary) } }
        if (!state.loading && state.error == null) {
            item {
                PulseCard {
                    Text("Appearance", style = MaterialTheme.typography.titleMedium)
                    Text("Theme")
                    ThemeMode.entries.forEach { theme ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RadioButton(selected = state.settings.theme == theme, onClick = { vm.theme(theme) })
                            Text(theme.name.lowercase().replaceFirstChar { it.uppercase() }, modifier = Modifier.padding(top = 12.dp))
                        }
                    }
                }
            }
            item {
                PulseCard {
                    Text("Monitoring", style = MaterialTheme.typography.titleMedium)
                    Text("Reading interval: ${state.settings.intervalSeconds} seconds")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2, 5, 10, 30).forEach { seconds ->
                            FilterChip(selected = state.settings.intervalSeconds == seconds, onClick = { vm.interval(seconds) }, label = { Text("${seconds}s") })
                        }
                    }
                    Text("Interval and auto reconnect apply to the next connection.", style = MaterialTheme.typography.bodySmall)
                    ToggleRow("Auto reconnect", state.settings.autoReconnect, vm::reconnect)
                    ToggleRow("Notifications", state.settings.notificationsEnabled) { enabled ->
                        vm.notifications(enabled)
                        if (enabled) onRequestNotifications()
                    }
                    Text("Enables optional connection alerts. Foreground monitoring always requires a service notification.", style = MaterialTheme.typography.bodySmall)
                    Text("Background monitoring: ${foregroundStatus.lowercase()}")
                    foregroundError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    Text("Start only while the app is visible. Android may still stop the service.", style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = if (foregroundActive) onStopForeground else onStartForeground) {
                        Text(if (foregroundActive) "Stop background monitoring" else "Start background monitoring")
                    }
                    Text("Simulated starting battery: ${state.settings.batteryPercent}%")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { vm.battery((state.settings.batteryPercent - 10).coerceAtLeast(0)) }) { Text("− 10%") }
                        OutlinedButton(onClick = { vm.battery((state.settings.batteryPercent + 10).coerceAtMost(100)) }) { Text("+ 10%") }
                    }
                }
            }
            item {
                PulseCard {
                    Text("Offline synchronization", style = MaterialTheme.typography.titleMedium)
                    Text("${state.sync.pendingCount} readings pending · ${state.sync.workState}")
                    Text("Uploads go to an on-device fake service. No network is required.", style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = vm::syncNow) { Text("Sync now") }
                    ToggleRow("Periodic sync (about 15 min or later)", state.sync.periodicEnabled, vm::periodic)
                }
            }
            item {
                PulseCard {
                    Text("Data & simulator", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(onClick = { confirmClear = true }) { Text("Clear history") }
                    OutlinedButton(onClick = vm::reset) { Text("Reset simulated device") }
                    ToggleRow("Developer mode", state.settings.developerMode, vm::developer)
                }
            }
            if (state.settings.developerMode) item {
                PulseCard {
                    Text("Developer controls", style = MaterialTheme.typography.titleMedium)
                    Text(if (state.connected) "Connected: controls apply to the active simulated session." else "Connect a device to use reading and link controls.", style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = vm::generate, enabled = state.connected) { Text("Generate reading") }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = vm::pause, enabled = state.connected) { Text("Pause") }
                        OutlinedButton(onClick = vm::resume, enabled = state.connected) { Text("Resume") }
                    }
                    OutlinedButton(onClick = vm::forceDisconnect, enabled = state.connected) { Text("Force link loss") }
                    OutlinedButton(onClick = vm::timeout) { Text("Timeout next connection attempt") }
                    OutlinedButton(onClick = { vm.battery(10) }) { Text("Simulate low battery") }
                    OutlinedButton(onClick = vm::sensorError, enabled = state.connected) { Text("Simulate sensor error") }
                    OutlinedButton(onClick = vm::dbError) { Text("Fail next database insert") }
                    OutlinedButton(onClick = vm::syncError) { Text("Fail next sync upload") }
                    OutlinedButton(onClick = vm::reset) { Text("Reset simulation") }
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, modifier = Modifier.padding(top = 12.dp)); Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
