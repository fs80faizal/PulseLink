package com.pulselink.datastore

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pulselink.domain.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class PreferencesSettingsRepositoryTest {
    @Test fun preferencesPersistAcrossRecreation() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = File(context.cacheDir, "settings-${UUID.randomUUID()}.preferences_pb")
        val firstJob = Job()
        val first = PreferencesSettingsRepository(PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + firstJob), produceFile = { file }))
        assertEquals(ThemeMode.SYSTEM, first.settings.first().theme)
        first.setTheme(ThemeMode.DARK); first.setIntervalSeconds(10); first.setAutoReconnect(false)
        first.setNotificationsEnabled(true); first.setBatteryPercent(20); first.setDeveloperMode(true)
        firstJob.cancelAndJoin()
        val secondJob = Job()
        try {
            val second = PreferencesSettingsRepository(PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + secondJob), produceFile = { file }))
            val restored = second.settings.first()
            assertEquals(ThemeMode.DARK, restored.theme)
            assertEquals(10, restored.intervalSeconds)
            assertFalse(restored.autoReconnect); assertTrue(restored.notificationsEnabled)
            assertEquals(20, restored.batteryPercent); assertTrue(restored.developerMode)
        } finally { secondJob.cancelAndJoin(); file.delete() }
        Unit
    }
}
