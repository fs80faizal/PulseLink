package com.pulselink.dashboard

import com.pulselink.domain.*
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.cancel
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelTest {
    @Test fun showsConnectedDeviceReadingsAndForwardsCommands() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repo = FakeRepository()
            val vm = DashboardViewModel(repo)
            val collector = backgroundScope.launch { vm.uiState.collect {} }
            runCurrent()
            vm.start(); runCurrent()
            assertEquals("PL-1042", repo.connectedId)
            repo.connection.value = ConnectionState.Connected(SimulatedDevice("PL-1042", "One", -50, 90))
            repo.recentReadings.value = listOf(SensorReading("other", 80, 90, -50, Instant.EPOCH, 1), SensorReading("PL-1042", 72, 90, -50, Instant.EPOCH, 2))
            runCurrent()
            assertEquals(listOf(72), vm.uiState.value.readings.map { it.heartRateBpm })
            vm.stop(); runCurrent()
            assertNull(repo.connectedId)
            collector.cancel()
            vm.viewModelScope.cancel()
            runCurrent()
        } finally { Dispatchers.resetMain() }
    }

    private class FakeRepository : MonitoringRepository {
        override val connection = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
        override val recentReadings = MutableStateFlow<List<SensorReading>>(emptyList())
        override val storageError = MutableStateFlow<String?>(null)
        override fun observeHistory(startMillis: Long, endMillis: Long) = recentReadings
        override fun observeStatistics(startMillis: Long, endMillis: Long) = kotlinx.coroutines.flow.flowOf(HeartRateStatistics(0, null, null, null))
        var connectedId: String? = null
        override fun scan() = emptyFlow<SimulatedDevice>()
        override suspend fun connect(deviceId: String) { connectedId = deviceId }
        override suspend fun disconnect() { connectedId = null }
        override suspend fun clearHistory() { }
    }
}
