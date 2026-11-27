package com.pulselink.app.di

import com.pulselink.data.ApplicationScope
import com.pulselink.data.LiveMonitoringRepository
import com.pulselink.domain.BleDeviceClient
import com.pulselink.domain.MonitoringRepository
import com.pulselink.simulator.FakeBleDeviceClient
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import androidx.datastore.preferences.preferencesDataStore

@Module
@InstallIn(SingletonComponent::class)
abstract class MonitoringBindings {
    @Binds @Singleton abstract fun bindSettings(implementation: com.pulselink.datastore.PreferencesSettingsRepository): com.pulselink.domain.SettingsRepository
    @Binds abstract fun bindDebugStorage(implementation: LiveMonitoringRepository): com.pulselink.domain.DebugStorageControls
    @Binds @Singleton abstract fun bindRepository(implementation: LiveMonitoringRepository): MonitoringRepository
}

@Module
@InstallIn(SingletonComponent::class)
object MonitoringProviders {
    @Provides @Singleton @ApplicationScope
    fun applicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Provides @Singleton
    fun fakeClient(@ApplicationScope scope: CoroutineScope, settings: com.pulselink.domain.SettingsRepository): FakeBleDeviceClient =
        FakeBleDeviceClient(scope, settingsProvider = { settings.settings.first() })
    @Provides fun bleClient(client: FakeBleDeviceClient): BleDeviceClient = client
    @Provides fun simulatorControls(client: FakeBleDeviceClient): com.pulselink.domain.SimulatorControls = client
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseProviders {
    @Provides @Singleton
    fun database(@dagger.hilt.android.qualifiers.ApplicationContext context: android.content.Context): com.pulselink.database.PulseLinkDatabase =
        androidx.room.Room.databaseBuilder(context, com.pulselink.database.PulseLinkDatabase::class.java, "pulselink.db")
            .addMigrations(com.pulselink.database.PulseLinkDatabase.MIGRATION_1_2, com.pulselink.database.PulseLinkDatabase.MIGRATION_2_3)
            .build()

    @Provides fun readingsDao(database: com.pulselink.database.PulseLinkDatabase): com.pulselink.database.SensorReadingDao = database.sensorReadingDao()
}

private val android.content.Context.pulseSettings by preferencesDataStore(name = "pulse_settings")

@Module
@InstallIn(SingletonComponent::class)
object SettingsProviders {
    @Provides @Singleton
    fun store(@dagger.hilt.android.qualifiers.ApplicationContext context: android.content.Context): androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences> = context.pulseSettings
}

@Module
@InstallIn(SingletonComponent::class)
abstract class SyncBindings {
    @Binds abstract fun remote(implementation: com.pulselink.app.sync.FakeRemoteSyncService): com.pulselink.app.sync.RemoteSyncService
    @Binds abstract fun debug(implementation: com.pulselink.app.sync.FakeRemoteSyncService): com.pulselink.domain.SyncDebugControls
    @Binds abstract fun scheduler(implementation: com.pulselink.app.sync.WorkSyncScheduler): com.pulselink.domain.SyncScheduler
}
