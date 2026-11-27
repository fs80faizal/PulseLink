package com.pulselink.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

data class HeartRateStatistics(val count: Int, val average: Double?, val minimum: Int?, val maximum: Int?)

interface MonitoringRepository {
    val connection: StateFlow<ConnectionState>
    val recentReadings: Flow<List<SensorReading>>
    /** Most recent write failure, or null after a successful write. */
    val storageError: StateFlow<String?>
    fun observeHistory(startMillis: Long, endMillis: Long): Flow<List<SensorReading>>
    fun observeStatistics(startMillis: Long, endMillis: Long): Flow<HeartRateStatistics>
    fun scan(): Flow<SimulatedDevice>
    suspend fun connect(deviceId: String)
    suspend fun disconnect()
    suspend fun clearHistory()
}
