package com.pulselink.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "sensor_readings", indices = [Index(value = ["timestampMillis"]), Index(value = ["deviceId", "timestampMillis"])])
data class SensorReadingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val deviceId: String,
    val heartRateBpm: Int,
    val batteryPercent: Int,
    val rssi: Int,
    val timestampMillis: Long,
    @androidx.room.ColumnInfo(defaultValue = "0") val synced: Boolean = false,
)

data class ReadingStatistics(val count: Int, val average: Double?, val minimum: Int?, val maximum: Int?)
