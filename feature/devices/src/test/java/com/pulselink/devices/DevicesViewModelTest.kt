package com.pulselink.devices

import androidx.lifecycle.viewModelScope
import com.pulselink.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DevicesViewModelTest {
    @Test fun duplicateScanIsIgnoredAndResultsReachUi() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val repo = FakeRepository()
        val vm = DevicesViewModel(repo)
        try {
            val collector = backgroundScope.launch { vm.uiState.collect {} }
            runCurrent()
            vm.scan(); vm.scan(); runCurrent()
            assertTrue(vm.uiState.value.scan.scanning)
            assertEquals(1, repo.scanCount)
            assertEquals(listOf("one"), vm.uiState.value.scan.devices.map { it.id })
            advanceTimeBy(1_000); runCurrent()
            assertFalse(vm.uiState.value.scan.scanning)
            assertEquals(listOf("one", "two"), vm.uiState.value.scan.devices.map { it.id })
            vm.connect("two"); runCurrent(); assertEquals("two", repo.selected)
            collector.cancel()
        } finally { vm.viewModelScope.cancel(); runCurrent(); Dispatchers.resetMain() }
    }
    @Test fun scanFailureIsVisibleAndCanBeRetried() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val repo = FakeRepository().apply { fail = true }
        val vm = DevicesViewModel(repo)
        try {
            backgroundScope.launch { vm.uiState.collect {} }; runCurrent()
            vm.scan(); runCurrent()
            assertEquals("Scan failed. Please try again.", vm.uiState.value.scan.error)
            assertFalse(vm.uiState.value.scan.scanning)
            repo.fail = false; vm.scan(); runCurrent()
            assertNull(vm.uiState.value.scan.error)
            assertEquals(2, repo.scanCount)
        } finally { vm.viewModelScope.cancel(); runCurrent(); Dispatchers.resetMain() }
    }
    private class FakeRepository : MonitoringRepository {
        override val connection = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
        override val recentReadings = MutableStateFlow<List<SensorReading>>(emptyList())
        override val storageError = MutableStateFlow<String?>(null)
        var scanCount = 0; var fail = false; var selected: String? = null
        override fun scan(): Flow<SimulatedDevice> = flow {
            scanCount++
            if (fail) error("scan failure")
            emit(SimulatedDevice("one", "One", -50, 80)); delay(1_000)
            emit(SimulatedDevice("two", "Two", -60, 70))
        }
        override fun observeHistory(startMillis: Long, endMillis: Long) = recentReadings
        override fun observeStatistics(startMillis: Long, endMillis: Long) = flowOf(HeartRateStatistics(0, null, null, null))
        override suspend fun connect(deviceId: String) { selected = deviceId }
        override suspend fun disconnect() { selected = null }
        override suspend fun clearHistory() = Unit
    }
}
