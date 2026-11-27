package com.pulselink.devices

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulselink.domain.ConnectionState
import com.pulselink.domain.MonitoringRepository
import com.pulselink.domain.SimulatedDevice
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ScanState(val devices: List<SimulatedDevice> = emptyList(), val scanning: Boolean = false, val error: String? = null)
data class DevicesUiState(val scan: ScanState = ScanState(), val connection: ConnectionState = ConnectionState.Disconnected)

@HiltViewModel
class DevicesViewModel @Inject constructor(private val repository: MonitoringRepository) : ViewModel() {
    private val scan = MutableStateFlow(ScanState())
    private var scanJob: Job? = null
    val uiState = combine(scan, repository.connection, ::DevicesUiState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DevicesUiState())

    fun scan() {
        if (scanJob?.isActive == true) return
        scan.value = ScanState(scanning = true)
        scanJob = viewModelScope.launch {
            try {
                repository.scan().collect { device -> scan.update { it.copy(devices = it.devices.filterNot { old -> old.id == device.id } + device) } }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { scan.update { it.copy(error = "Scan failed. Please try again.") } }
            finally { scan.update { it.copy(scanning = false) } }
        }
    }
    fun connect(id: String) = command { repository.connect(id) }
    fun disconnect() = command { repository.disconnect() }
    private fun command(action: suspend () -> Unit) {
        viewModelScope.launch {
            try { action() } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { scan.update { it.copy(error = "Could not change connection.") } }
        }
    }
}
