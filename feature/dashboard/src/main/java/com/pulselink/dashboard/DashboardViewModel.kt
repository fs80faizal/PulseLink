package com.pulselink.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulselink.domain.ConnectionState
import com.pulselink.domain.MonitoringRepository
import com.pulselink.domain.SensorReading
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardUiState(
    val connection: ConnectionState = ConnectionState.Disconnected,
    val readings: List<SensorReading> = emptyList(),
    val error: String? = null,
)

@HiltViewModel
class DashboardViewModel @Inject constructor(private val repository: MonitoringRepository) : ViewModel() {
    private val error = MutableStateFlow<String?>(null)
    private val readings = repository.recentReadings.catch { failure ->
        if (failure is CancellationException) throw failure
        error.value = "Could not load saved readings. Reopen the dashboard to retry."
        emit(emptyList())
    }
    val uiState = combine(repository.connection, readings, error, repository.storageError) { connection, readings, message, storageError ->
        val deviceId = (connection as? ConnectionState.Connected)?.device?.id
        DashboardUiState(connection, if (deviceId == null) emptyList() else readings.filter { it.deviceId == deviceId }, message ?: storageError)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardUiState())

    fun start() = command { repository.connect("PL-1042") }
    fun stop() = command { repository.disconnect() }
    private fun command(action: suspend () -> Unit) {
        viewModelScope.launch {
            try { action() } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { error.value = "Unable to update monitoring. Please try again." }
        }
    }
}
