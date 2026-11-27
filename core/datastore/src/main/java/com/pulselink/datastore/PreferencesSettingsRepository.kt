package com.pulselink.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import com.pulselink.domain.AppSettings
import com.pulselink.domain.SettingsRepository
import com.pulselink.domain.ThemeMode
import javax.inject.Inject
import kotlinx.coroutines.flow.map

class PreferencesSettingsRepository @Inject constructor(private val store: DataStore<Preferences>) : SettingsRepository {
    private object Keys {
        val theme = stringPreferencesKey("theme")
        val interval = intPreferencesKey("interval_seconds")
        val notifications = booleanPreferencesKey("notifications_enabled")
        val reconnect = booleanPreferencesKey("auto_reconnect")
        val battery = intPreferencesKey("battery_percent")
        val developer = booleanPreferencesKey("developer_mode")
    }
    override val settings = store.data.map { prefs ->
        AppSettings(
            theme = ThemeMode.entries.firstOrNull { it.name == prefs[Keys.theme] } ?: ThemeMode.SYSTEM,
            intervalSeconds = (prefs[Keys.interval] ?: 2).coerceIn(1, 60),
            notificationsEnabled = prefs[Keys.notifications] ?: false,
            autoReconnect = prefs[Keys.reconnect] ?: true,
            batteryPercent = (prefs[Keys.battery] ?: 84).coerceIn(0, 100),
            developerMode = prefs[Keys.developer] ?: false,
        )
    }
    override suspend fun setTheme(value: ThemeMode) { store.edit { it[Keys.theme] = value.name } }
    override suspend fun setIntervalSeconds(value: Int) { require(value in 1..60); store.edit { it[Keys.interval] = value } }
    override suspend fun setNotificationsEnabled(value: Boolean) { store.edit { it[Keys.notifications] = value } }
    override suspend fun setAutoReconnect(value: Boolean) { store.edit { it[Keys.reconnect] = value } }
    override suspend fun setBatteryPercent(value: Int) { require(value in 0..100); store.edit { it[Keys.battery] = value } }
    override suspend fun setDeveloperMode(value: Boolean) { store.edit { it[Keys.developer] = value } }
}
