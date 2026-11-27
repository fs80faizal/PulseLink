package com.pulselink.history

import androidx.lifecycle.viewModelScope
import com.pulselink.domain.*
import java.time.LocalDate
import java.time.Instant
import java.util.TimeZone
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModelTest {
    @Test fun usesLocalDayBoundariesAcrossDaylightSavingAndAllowsRetry() = runTest {
        val previousZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val repo = FakeRepository()
        val vm = HistoryViewModel(repo)
        try {
            backgroundScope.launch { vm.uiState.collect {} }; runCurrent()
            vm.selectDate(LocalDate.of(2025, 3, 9)); runCurrent()
            assertEquals(23 * 60 * 60 * 1000L, repo.end - repo.start)
            assertFalse(vm.uiState.value.loading)
            assertEquals(LocalDate.of(2025, 3, 9), vm.uiState.value.date)
            vm.toggleSort(); runCurrent(); assertFalse(vm.uiState.value.newestFirst)
            repo.fail = true; vm.retry(); runCurrent()
            assertEquals("Could not load history. Please retry.", vm.uiState.value.error)
            repo.fail = false; vm.retry(); runCurrent()
            assertNull(vm.uiState.value.error)
        } finally { vm.viewModelScope.cancel(); runCurrent(); Dispatchers.resetMain(); TimeZone.setDefault(previousZone) }
    }
    @Test fun trendSamplingBoundsDrawingAndKeepsEndpoints() {
        val readings = (1..1000).map { SensorReading("device", it, 80, -50, Instant.EPOCH, it.toLong()) }
        val result = trendSamples(readings.asReversed(), newestFirst = true)
        assertEquals(120, result.size)
        assertEquals(1f, result.first())
        assertEquals(1000f, result.last())
    }
    private class FakeRepository : MonitoringRepository {
        override val connection = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
        override val recentReadings = MutableStateFlow<List<SensorReading>>(emptyList())
        override val storageError = MutableStateFlow<String?>(null)
        var start = 0L; var end = 0L; var fail = false
        override fun observeHistory(startMillis: Long, endMillis: Long): Flow<List<SensorReading>> {
            start = startMillis; end = endMillis
            return flow { if (fail) error("query failed"); emit(emptyList()) }
        }
        override fun observeStatistics(startMillis: Long, endMillis: Long) = flowOf(HeartRateStatistics(0, null, null, null))
        override fun scan() = emptyFlow<SimulatedDevice>()
        override suspend fun connect(deviceId: String) = Unit
        override suspend fun disconnect() = Unit
        override suspend fun clearHistory() = Unit
    }
}
