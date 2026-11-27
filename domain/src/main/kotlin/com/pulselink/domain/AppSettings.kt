package com.pulselink.domain

import kotlinx.coroutines.flow.Flow

enum class ThemeMode { SYSTEM, LIGHT, DARK }
data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val intervalSeconds: Int = 2,
    val notificationsEnabled: Boolean = false,
    val autoReconnect: Boolean = true,
    val batteryPercent: Int = 84,
    val developerMode: Boolean = false,
)
interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun setTheme(value: ThemeMode)
    suspend fun setIntervalSeconds(value: Int)
    suspend fun setNotificationsEnabled(value: Boolean)
    suspend fun setAutoReconnect(value: Boolean)
    suspend fun setBatteryPercent(value: Int)
    suspend fun setDeveloperMode(value: Boolean)
}

/** Simulator-only controls. Results are transient and do not survive process death. */
interface SimulatorControls {
    suspend fun pauseReadings()
    suspend fun resumeReadings()
    suspend fun generateReading()
    suspend fun forceDisconnect()
    suspend fun timeoutNextConnection()
    suspend fun sensorError()
    suspend fun setBattery(percent: Int)
    suspend fun reset()
}
interface DebugStorageControls { fun failNextInsert(); fun resetFaults() }
