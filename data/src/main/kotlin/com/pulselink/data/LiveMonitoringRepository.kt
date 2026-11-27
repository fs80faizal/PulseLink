package com.pulselink.data

import com.pulselink.database.SensorReadingDao
import com.pulselink.database.SensorReadingEntity
import com.pulselink.domain.*
import java.time.Instant
import javax.inject.Inject
import javax.inject.Qualifier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

/** Room is the source of truth; one process-owned collector persists live events. */
@javax.inject.Singleton
class LiveMonitoringRepository @Inject constructor(
    private val client: BleDeviceClient,
    private val dao: SensorReadingDao,
    @ApplicationScope scope: CoroutineScope,
) : MonitoringRepository, DebugStorageControls {
    private val failInsert = AtomicBoolean(false)
    override fun failNextInsert() { failInsert.set(true) }
    override fun resetFaults() { failInsert.set(false) }
    override val connection = client.connectionState
    private val mutableStorageError = MutableStateFlow<String?>(null)
    override val storageError = mutableStorageError.asStateFlow()
    override val recentReadings = dao.observeRecent(30).map { entities -> entities.map(SensorReadingEntity::toDomain) }
    override fun observeHistory(startMillis: Long, endMillis: Long) = dao.observeRange(startMillis, endMillis).map { list -> list.map(SensorReadingEntity::toDomain) }
    override fun observeStatistics(startMillis: Long, endMillis: Long) = dao.observeStatistics(startMillis, endMillis).map {
        HeartRateStatistics(it.count, it.average, it.minimum, it.maximum)
    }
    init {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            client.readings.collect { reading ->
                try {
                    if (failInsert.getAndSet(false)) error("Simulated database write failure")
                    dao.insert(reading.toEntity())
                    mutableStorageError.value = null
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { mutableStorageError.value = "A reading could not be saved. Future readings will still be attempted." }
            }
        }
    }
    override fun scan() = client.scanDevices()
    override suspend fun connect(deviceId: String) = client.connect(deviceId)
    override suspend fun disconnect() = client.disconnect()
    override suspend fun clearHistory() = dao.clear()
}

private fun SensorReading.toEntity() = SensorReadingEntity(deviceId = deviceId, heartRateBpm = heartRateBpm,
    batteryPercent = batteryPercent, rssi = rssi, timestampMillis = timestamp.toEpochMilli())
private fun SensorReadingEntity.toDomain() = SensorReading(deviceId, heartRateBpm, batteryPercent, rssi,
    Instant.ofEpochMilli(timestampMillis), id)
