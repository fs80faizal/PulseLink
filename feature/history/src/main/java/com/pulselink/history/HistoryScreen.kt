package com.pulselink.history

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pulselink.designsystem.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(state: HistoryUiState, onSelectDate: (LocalDate) -> Unit, onToggleSort: () -> Unit, onRetry: () -> Unit) {
    var showDatePicker by remember { mutableStateOf(false) }
    if (showDatePicker) {
        val picker = rememberDatePickerState(initialSelectedDateMillis = state.date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(onDismissRequest = { showDatePicker = false }, confirmButton = {
            TextButton(onClick = {
                picker.selectedDateMillis?.let { onSelectDate(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                showDatePicker = false
            }) { Text("Select") }
        }, dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }) { DatePicker(state = picker) }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { ScreenHeader("History", "Saved synthetic readings · not for medical use") }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                OutlinedButton(onClick = { showDatePicker = true }) { Text(state.date.toString()) }
                TextButton(onClick = onToggleSort) { Text(if (state.newestFirst) "Newest first" else "Oldest first") }
            }
        }
        state.error?.let { message -> item {
            PulseCard { Text(message, color = MaterialTheme.colorScheme.error); TextButton(onClick = onRetry) { Text("Retry") } }
        } }
        if (state.loading) item { CircularProgressIndicator() }
        else {
            state.statistics?.let { stats -> item {
                PulseCard {
                    Text("Daily statistics · ${stats.count} readings", style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Metric("Average", stats.average?.let { "${it.toInt()} bpm" } ?: "—")
                        Metric("Minimum", stats.minimum?.let { "$it bpm" } ?: "—")
                        Metric("Maximum", stats.maximum?.let { "$it bpm" } ?: "—")
                    }
                    if (state.readings.size > 1) {
                        val values = remember(state.readings, state.newestFirst) { trendSamples(state.readings, state.newestFirst) }
                        TrendLine(values, Modifier.fillMaxWidth().height(64.dp))
                    }
                }
            } }
            if (state.readings.isEmpty() && state.error == null) item { Text("No readings saved for this date.") }
            items(state.readings, key = { it.id }) { reading ->
                PulseCard { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(reading.timestamp.atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm:ss")))
                    Text("${reading.heartRateBpm} bpm", style = MaterialTheme.typography.titleSmall)
                }; Text(reading.deviceId, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}
