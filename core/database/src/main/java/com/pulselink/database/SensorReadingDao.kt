package com.pulselink.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SensorReadingDao {
    @Insert suspend fun insert(reading: SensorReadingEntity): Long
    @Insert suspend fun insertBatch(readings: List<SensorReadingEntity>): List<Long>
    @Query("SELECT * FROM sensor_readings ORDER BY timestampMillis DESC, id DESC LIMIT 1")
    suspend fun latest(): SensorReadingEntity?
    @Query("SELECT * FROM sensor_readings ORDER BY timestampMillis DESC, id DESC")
    fun observeAll(): Flow<List<SensorReadingEntity>>
    @Query("SELECT * FROM sensor_readings ORDER BY timestampMillis DESC, id DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<SensorReadingEntity>>
    @Query("SELECT * FROM sensor_readings WHERE timestampMillis >= :start AND timestampMillis < :end ORDER BY timestampMillis DESC, id DESC")
    fun observeRange(start: Long, end: Long): Flow<List<SensorReadingEntity>>
    @Query("SELECT COUNT(*) AS count, AVG(heartRateBpm) AS average, MIN(heartRateBpm) AS minimum, MAX(heartRateBpm) AS maximum FROM sensor_readings WHERE timestampMillis >= :start AND timestampMillis < :end")
    fun observeStatistics(start: Long, end: Long): Flow<ReadingStatistics>
    @Query("SELECT * FROM sensor_readings WHERE synced = 0 ORDER BY id ASC LIMIT :limit")
    suspend fun unsyncedBatch(limit: Int): List<SensorReadingEntity>
    @Query("SELECT COUNT(*) FROM sensor_readings WHERE synced = 0")
    fun observePendingCount(): Flow<Int>
    @Query("UPDATE sensor_readings SET synced = 1 WHERE id IN (:ids)")
    suspend fun markSynced(ids: List<Long>): Int
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertReceipts(receipts: List<RemoteReceipt>): List<Long>
    @Query("SELECT COUNT(*) FROM fake_remote_receipts")
    suspend fun receiptCount(): Int
    @Query("DELETE FROM sensor_readings WHERE timestampMillis < :cutoff") suspend fun deleteOlderThan(cutoff: Long): Int
    @Query("DELETE FROM sensor_readings") suspend fun clear()
}
