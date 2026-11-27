package com.pulselink.data

import com.pulselink.database.*
import com.pulselink.domain.*
import java.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LiveMonitoringRepositoryTest {
    @Test fun persistsReadingsAndMapsDatabaseIds() = runTest {
        val client = FakeClient()
        val dao = FakeDao()
        val repository = LiveMonitoringRepository(client, dao, backgroundScope)
        client.mutableReadings.emit(SensorReading("id", 72, 80, -50, Instant.EPOCH, 99))
        runCurrent()
        val saved = repository.recentReadings.first().single()
        assertEquals(1L, saved.id)
        assertEquals(72, saved.heartRateBpm)
        repository.connect("id")
        assertEquals("id", client.connectedId)
        repository.disconnect()
        assertNull(client.connectedId)
    }
    @Test fun failedInsertReportsErrorAndNextReadingCanBeSaved() = runTest {
        val client = FakeClient(); val dao = FakeDao(); val repository = LiveMonitoringRepository(client, dao, backgroundScope)
        repository.failNextInsert()
        val reading = SensorReading("id", 72, 80, -50, Instant.EPOCH, 99)
        client.mutableReadings.emit(reading); runCurrent()
        assertNotNull(repository.storageError.value)
        client.mutableReadings.emit(reading); runCurrent()
        assertNull(repository.storageError.value)
        assertEquals(1, repository.recentReadings.first().size)
    }
    private class FakeClient : BleDeviceClient {
        override val connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
        val mutableReadings = MutableSharedFlow<SensorReading>()
        override val readings = mutableReadings
        var connectedId: String? = null
        override fun scanDevices() = emptyFlow<SimulatedDevice>()
        override suspend fun connect(deviceId: String) { connectedId = deviceId }
        override suspend fun disconnect() { connectedId = null }
    }
    private class FakeDao : SensorReadingDao {
        val values = MutableStateFlow<List<SensorReadingEntity>>(emptyList())
        var failNext = false
        override suspend fun insert(reading: SensorReadingEntity): Long {
            if (failNext) { failNext = false; error("database unavailable") }
            val id = values.value.size + 1L
            values.value = listOf(reading.copy(id = id)) + values.value
            return id
        }
        override suspend fun insertBatch(readings: List<SensorReadingEntity>) = readings.map { insert(it) }
        override suspend fun latest() = values.value.firstOrNull()
        override fun observeAll(): Flow<List<SensorReadingEntity>> = values
        override fun observeRecent(limit: Int): Flow<List<SensorReadingEntity>> = values.map { it.take(limit) }
        override fun observeRange(start: Long, end: Long): Flow<List<SensorReadingEntity>> = values.map { list -> list.filter { it.timestampMillis in start until end } }
        override fun observeStatistics(start: Long, end: Long): Flow<ReadingStatistics> = flowOf(ReadingStatistics(0, null, null, null))
        override suspend fun unsyncedBatch(limit: Int) = values.value.filterNot { it.synced }.take(limit)
        override fun observePendingCount(): Flow<Int> = values.map { rows -> rows.count { !it.synced } }
        override suspend fun markSynced(ids: List<Long>): Int { values.value = values.value.map { if (it.id in ids) it.copy(synced = true) else it }; return ids.size }
        override suspend fun insertReceipts(receipts: List<RemoteReceipt>) = receipts.map { it.readingId }
        override suspend fun receiptCount() = 0
        override suspend fun deleteOlderThan(cutoff: Long): Int { val old = values.value.size; values.value = values.value.filter { it.timestampMillis >= cutoff }; return old - values.value.size }
        override suspend fun clear() { values.value = emptyList() }
    }
}
