package com.pulselink.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PulseLinkDatabaseTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private var database: PulseLinkDatabase? = null
    private val name = "migration-test.db"
    @After fun cleanup() { database?.close(); context.deleteDatabase(name) }

    @Test fun insertQueryFilterStatisticsAndDelete() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, PulseLinkDatabase::class.java).build().also { database = it }
        val dao = db.sensorReadingDao()
        dao.insertBatch(listOf(entity(100, 60), entity(200, 80), entity(300, 100)))
        assertEquals(100, dao.latest()?.heartRateBpm)
        assertEquals(listOf(80, 60), dao.observeRange(100, 300).first().map { it.heartRateBpm })
        val stats = dao.observeStatistics(100, 300).first()
        assertEquals(2, stats.count); assertEquals(70.0, stats.average!!, 0.001)
        assertEquals(1, dao.deleteOlderThan(200))
        assertEquals(2, dao.observeAll().first().size)
        dao.clear(); assertTrue(dao.observeAll().first().isEmpty())
    }

    @Test fun roomFlowEmitsAfterInsert() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, PulseLinkDatabase::class.java).build().also { database = it }
        val dao = db.sensorReadingDao()
        val emissions = Channel<List<SensorReadingEntity>>(Channel.UNLIMITED)
        val job = launch { dao.observeAll().collect { emissions.send(it) } }
        assertTrue(emissions.receive().isEmpty())
        dao.insert(entity(100, 70))
        assertEquals(70, emissions.receive().single().heartRateBpm)
        job.cancelAndJoin()
        emissions.close()
        Unit
    }

    @Test fun migrationAddsSyncFlagAndPreservesData() {
        context.deleteDatabase(name)
        val file = context.getDatabasePath(name); file.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE IF NOT EXISTS sensor_readings (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, deviceId TEXT NOT NULL, heartRateBpm INTEGER NOT NULL, batteryPercent INTEGER NOT NULL, rssi INTEGER NOT NULL, timestampMillis INTEGER NOT NULL)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_sensor_readings_timestampMillis ON sensor_readings(timestampMillis)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_sensor_readings_deviceId_timestampMillis ON sensor_readings(deviceId, timestampMillis)")
            db.execSQL("INSERT INTO sensor_readings (deviceId, heartRateBpm, batteryPercent, rssi, timestampMillis) VALUES ('old', 70, 90, -50, 100)")
            db.version = 1
        }
        val db = Room.databaseBuilder(context, PulseLinkDatabase::class.java, name)
            .addMigrations(PulseLinkDatabase.MIGRATION_1_2, PulseLinkDatabase.MIGRATION_2_3).build().also { database = it }
        runBlocking { val row = db.sensorReadingDao().latest()!!; assertEquals("old", row.deviceId); assertFalse(row.synced) }
    }
    @Test fun migrationFromVersionTwoKeepsRowsAndAddsReceipts() {
        context.deleteDatabase(name)
        val file = context.getDatabasePath(name); file.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE IF NOT EXISTS sensor_readings (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, deviceId TEXT NOT NULL, heartRateBpm INTEGER NOT NULL, batteryPercent INTEGER NOT NULL, rssi INTEGER NOT NULL, timestampMillis INTEGER NOT NULL, synced INTEGER NOT NULL DEFAULT 0)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_sensor_readings_timestampMillis ON sensor_readings(timestampMillis)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_sensor_readings_deviceId_timestampMillis ON sensor_readings(deviceId, timestampMillis)")
            db.execSQL("INSERT INTO sensor_readings (deviceId, heartRateBpm, batteryPercent, rssi, timestampMillis, synced) VALUES ('v2', 75, 80, -55, 100, 0)")
            db.version = 2
        }
        val db = Room.databaseBuilder(context, PulseLinkDatabase::class.java, name)
            .addMigrations(PulseLinkDatabase.MIGRATION_2_3).build().also { database = it }
        runBlocking {
            assertEquals("v2", db.sensorReadingDao().latest()!!.deviceId)
            assertEquals(0, db.sensorReadingDao().receiptCount())
        }
    }
    private fun entity(time: Long, bpm: Int) = SensorReadingEntity(deviceId = "id", heartRateBpm = bpm, batteryPercent = 80, rssi = -50, timestampMillis = time)
}
