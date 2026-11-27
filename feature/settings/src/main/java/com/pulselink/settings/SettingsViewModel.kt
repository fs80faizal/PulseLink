package com.pulselink.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulselink.domain.*
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class SettingsUiState(val settings: AppSettings = AppSettings(), val loading: Boolean = true, val error: String? = null, val connected: Boolean = false, val message: String? = null, val sync: SyncStatus = SyncStatus())

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferences: SettingsRepository,
    private val monitoring: MonitoringRepository,
    private val simulator: SimulatorControls,
    private val storageDebug: DebugStorageControls,
    private val scheduler: SyncScheduler,
    private val syncDebug: SyncDebugControls,
) : ViewModel() {
    private val refresh = MutableStateFlow(0)
    private val feedback = MutableStateFlow<String?>(null)
    private val settingsState = refresh.flatMapLatest {
        preferences.settings.map { SettingsUiState(settings = it, loading = false) }
            .catch { if (it is CancellationException) throw it; emit(SettingsUiState(loading = false, error = "Could not load settings.")) }
    }
    val uiState = combine(settingsState, monitoring.connection, feedback, scheduler.status.catch { emit(SyncStatus(workState = "Unavailable")) }) { state, connection, message, sync ->
        state.copy(connected = connection is ConnectionState.Connected, message = message, sync = sync)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun retry() { refresh.update { it + 1 } }
    fun theme(value: ThemeMode) = run { preferences.setTheme(value) }
    fun interval(value: Int) = run { preferences.setIntervalSeconds(value) }
    fun notifications(value: Boolean) = run { preferences.setNotificationsEnabled(value) }
    fun reconnect(value: Boolean) = run { preferences.setAutoReconnect(value) }
    fun developer(value: Boolean) = run { preferences.setDeveloperMode(value) }
    fun battery(value: Int) = run { preferences.setBatteryPercent(value); simulator.setBattery(value) }
    fun clearHistory() = run("History cleared.") { monitoring.clearHistory() }
    fun pause() = run("Readings paused.") { simulator.pauseReadings() }
    fun resume() = run("Readings resumed.") { simulator.resumeReadings() }
    fun generate() = run("Reading requested.") { simulator.generateReading() }
    fun forceDisconnect() = run("Link loss requested.") { simulator.forceDisconnect() }
    fun timeout() = run("The next connection attempt will time out.") { simulator.timeoutNextConnection() }
    fun sensorError() = run("Sensor error requested.") { simulator.sensorError() }
    fun syncNow() = run("Sync requested.") { scheduler.syncNow() }
    fun periodic(value: Boolean) = run { if (value) scheduler.enablePeriodic() else scheduler.disablePeriodic() }
    fun syncError() = run("The next upload will fail and be retried.") { syncDebug.failNextUpload() }
    fun dbError() = run("The next database insert will fail.") { storageDebug.failNextInsert() }
    fun reset() = run("Simulator reset and disconnected.") { simulator.reset(); storageDebug.resetFaults(); syncDebug.resetFaults(); preferences.setBatteryPercent(84) }
    private fun run(success: String? = null, block: suspend () -> Unit) {
        viewModelScope.launch {
            feedback.value = null
            try { block(); feedback.value = success }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { feedback.value = "Action failed. Please try again." }
        }
    }
}
