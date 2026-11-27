package com.pulselink.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [SensorReadingEntity::class, RemoteReceipt::class], version = 3, exportSchema = true)
abstract class PulseLinkDatabase : RoomDatabase() {
    abstract fun sensorReadingDao(): SensorReadingDao

    companion object {
        /** Educational v1 schema has the same columns and indexes except for synced. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS fake_remote_receipts (readingId INTEGER NOT NULL, PRIMARY KEY(readingId))")
            }
        }
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sensor_readings ADD COLUMN synced INTEGER NOT NULL DEFAULT 0")
            }
        }
    }
}
