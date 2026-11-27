package com.pulselink.domain

import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

data class SimulatedDevice(val id: String, val name: String, val rssi: Int, val batteryPercent: Int)
data class SensorReading(val deviceId: String, val heartRateBpm: Int, val batteryPercent: Int, val rssi: Int, val timestamp: Instant, val id: Long)

sealed interface ConnectionState {
    data object Disconnected : ConnectionState
    data class Connecting(val deviceId: String, val attempt: Int) : ConnectionState
    data class DiscoveringServices(val deviceId: String) : ConnectionState
    data class Connected(val device: SimulatedDevice) : ConnectionState
    data class Reconnecting(val deviceId: String, val nextAttempt: Int, val delayMillis: Long, val reason: FailureReason) : ConnectionState
    data class Failed(val deviceId: String, val reason: FailureReason) : ConnectionState
}

enum class FailureReason { UNKNOWN_DEVICE, CONNECTION_FAILED, TIMEOUT, LINK_LOST, SENSOR_ERROR, INTERNAL_ERROR }

/** A connect request starts a session; completion or failure is observed through [connectionState]. */
interface BleDeviceClient {
    val connectionState: StateFlow<ConnectionState>
    /** Live, best-effort events: no replay and slow subscribers may miss readings. */
    val readings: SharedFlow<SensorReading>
    fun scanDevices(): Flow<SimulatedDevice>
    suspend fun connect(deviceId: String)
    suspend fun disconnect()
}
