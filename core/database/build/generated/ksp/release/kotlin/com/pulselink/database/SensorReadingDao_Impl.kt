package com.pulselink.database

import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.appendPlaceholders
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.getTotalChangedRows
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import javax.`annotation`.processing.Generated
import kotlin.Boolean
import kotlin.Double
import kotlin.Int
import kotlin.Long
import kotlin.String
import kotlin.Suppress
import kotlin.collections.List
import kotlin.collections.MutableList
import kotlin.collections.mutableListOf
import kotlin.reflect.KClass
import kotlin.text.StringBuilder
import kotlinx.coroutines.flow.Flow

@Generated(value = ["androidx.room.RoomProcessor"])
@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
public class SensorReadingDao_Impl(
  __db: RoomDatabase,
) : SensorReadingDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfSensorReadingEntity: EntityInsertAdapter<SensorReadingEntity>

  private val __insertAdapterOfRemoteReceipt: EntityInsertAdapter<RemoteReceipt>
  init {
    this.__db = __db
    this.__insertAdapterOfSensorReadingEntity = object : EntityInsertAdapter<SensorReadingEntity>() {
      protected override fun createQuery(): String = "INSERT OR ABORT INTO `sensor_readings` (`id`,`deviceId`,`heartRateBpm`,`batteryPercent`,`rssi`,`timestampMillis`,`synced`) VALUES (nullif(?, 0),?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: SensorReadingEntity) {
        statement.bindLong(1, entity.id)
        statement.bindText(2, entity.deviceId)
        statement.bindLong(3, entity.heartRateBpm.toLong())
        statement.bindLong(4, entity.batteryPercent.toLong())
        statement.bindLong(5, entity.rssi.toLong())
        statement.bindLong(6, entity.timestampMillis)
        val _tmp: Int = if (entity.synced) 1 else 0
        statement.bindLong(7, _tmp.toLong())
      }
    }
    this.__insertAdapterOfRemoteReceipt = object : EntityInsertAdapter<RemoteReceipt>() {
      protected override fun createQuery(): String = "INSERT OR IGNORE INTO `fake_remote_receipts` (`readingId`) VALUES (?)"

      protected override fun bind(statement: SQLiteStatement, entity: RemoteReceipt) {
        statement.bindLong(1, entity.readingId)
      }
    }
  }

  public override suspend fun insert(reading: SensorReadingEntity): Long = performSuspending(__db, false, true) { _connection ->
    val _result: Long = __insertAdapterOfSensorReadingEntity.insertAndReturnId(_connection, reading)
    _result
  }

  public override suspend fun insertBatch(readings: List<SensorReadingEntity>): List<Long> = performSuspending(__db, false, true) { _connection ->
    val _result: List<Long> = __insertAdapterOfSensorReadingEntity.insertAndReturnIdsList(_connection, readings)
    _result
  }

  public override suspend fun insertReceipts(receipts: List<RemoteReceipt>): List<Long> = performSuspending(__db, false, true) { _connection ->
    val _result: List<Long> = __insertAdapterOfRemoteReceipt.insertAndReturnIdsList(_connection, receipts)
    _result
  }

  public override suspend fun latest(): SensorReadingEntity? {
    val _sql: String = "SELECT * FROM sensor_readings ORDER BY timestampMillis DESC, id DESC LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfDeviceId: Int = getColumnIndexOrThrow(_stmt, "deviceId")
        val _columnIndexOfHeartRateBpm: Int = getColumnIndexOrThrow(_stmt, "heartRateBpm")
        val _columnIndexOfBatteryPercent: Int = getColumnIndexOrThrow(_stmt, "batteryPercent")
        val _columnIndexOfRssi: Int = getColumnIndexOrThrow(_stmt, "rssi")
        val _columnIndexOfTimestampMillis: Int = getColumnIndexOrThrow(_stmt, "timestampMillis")
        val _columnIndexOfSynced: Int = getColumnIndexOrThrow(_stmt, "synced")
        val _result: SensorReadingEntity?
        if (_stmt.step()) {
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpDeviceId: String
          _tmpDeviceId = _stmt.getText(_columnIndexOfDeviceId)
          val _tmpHeartRateBpm: Int
          _tmpHeartRateBpm = _stmt.getLong(_columnIndexOfHeartRateBpm).toInt()
          val _tmpBatteryPercent: Int
          _tmpBatteryPercent = _stmt.getLong(_columnIndexOfBatteryPercent).toInt()
          val _tmpRssi: Int
          _tmpRssi = _stmt.getLong(_columnIndexOfRssi).toInt()
          val _tmpTimestampMillis: Long
          _tmpTimestampMillis = _stmt.getLong(_columnIndexOfTimestampMillis)
          val _tmpSynced: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfSynced).toInt()
          _tmpSynced = _tmp != 0
          _result = SensorReadingEntity(_tmpId,_tmpDeviceId,_tmpHeartRateBpm,_tmpBatteryPercent,_tmpRssi,_tmpTimestampMillis,_tmpSynced)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeAll(): Flow<List<SensorReadingEntity>> {
    val _sql: String = "SELECT * FROM sensor_readings ORDER BY timestampMillis DESC, id DESC"
    return createFlow(__db, false, arrayOf("sensor_readings")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfDeviceId: Int = getColumnIndexOrThrow(_stmt, "deviceId")
        val _columnIndexOfHeartRateBpm: Int = getColumnIndexOrThrow(_stmt, "heartRateBpm")
        val _columnIndexOfBatteryPercent: Int = getColumnIndexOrThrow(_stmt, "batteryPercent")
        val _columnIndexOfRssi: Int = getColumnIndexOrThrow(_stmt, "rssi")
        val _columnIndexOfTimestampMillis: Int = getColumnIndexOrThrow(_stmt, "timestampMillis")
        val _columnIndexOfSynced: Int = getColumnIndexOrThrow(_stmt, "synced")
        val _result: MutableList<SensorReadingEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: SensorReadingEntity
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpDeviceId: String
          _tmpDeviceId = _stmt.getText(_columnIndexOfDeviceId)
          val _tmpHeartRateBpm: Int
          _tmpHeartRateBpm = _stmt.getLong(_columnIndexOfHeartRateBpm).toInt()
          val _tmpBatteryPercent: Int
          _tmpBatteryPercent = _stmt.getLong(_columnIndexOfBatteryPercent).toInt()
          val _tmpRssi: Int
          _tmpRssi = _stmt.getLong(_columnIndexOfRssi).toInt()
          val _tmpTimestampMillis: Long
          _tmpTimestampMillis = _stmt.getLong(_columnIndexOfTimestampMillis)
          val _tmpSynced: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfSynced).toInt()
          _tmpSynced = _tmp != 0
          _item = SensorReadingEntity(_tmpId,_tmpDeviceId,_tmpHeartRateBpm,_tmpBatteryPercent,_tmpRssi,_tmpTimestampMillis,_tmpSynced)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeRecent(limit: Int): Flow<List<SensorReadingEntity>> {
    val _sql: String = "SELECT * FROM sensor_readings ORDER BY timestampMillis DESC, id DESC LIMIT ?"
    return createFlow(__db, false, arrayOf("sensor_readings")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, limit.toLong())
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfDeviceId: Int = getColumnIndexOrThrow(_stmt, "deviceId")
        val _columnIndexOfHeartRateBpm: Int = getColumnIndexOrThrow(_stmt, "heartRateBpm")
        val _columnIndexOfBatteryPercent: Int = getColumnIndexOrThrow(_stmt, "batteryPercent")
        val _columnIndexOfRssi: Int = getColumnIndexOrThrow(_stmt, "rssi")
        val _columnIndexOfTimestampMillis: Int = getColumnIndexOrThrow(_stmt, "timestampMillis")
        val _columnIndexOfSynced: Int = getColumnIndexOrThrow(_stmt, "synced")
        val _result: MutableList<SensorReadingEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: SensorReadingEntity
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpDeviceId: String
          _tmpDeviceId = _stmt.getText(_columnIndexOfDeviceId)
          val _tmpHeartRateBpm: Int
          _tmpHeartRateBpm = _stmt.getLong(_columnIndexOfHeartRateBpm).toInt()
          val _tmpBatteryPercent: Int
          _tmpBatteryPercent = _stmt.getLong(_columnIndexOfBatteryPercent).toInt()
          val _tmpRssi: Int
          _tmpRssi = _stmt.getLong(_columnIndexOfRssi).toInt()
          val _tmpTimestampMillis: Long
          _tmpTimestampMillis = _stmt.getLong(_columnIndexOfTimestampMillis)
          val _tmpSynced: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfSynced).toInt()
          _tmpSynced = _tmp != 0
          _item = SensorReadingEntity(_tmpId,_tmpDeviceId,_tmpHeartRateBpm,_tmpBatteryPercent,_tmpRssi,_tmpTimestampMillis,_tmpSynced)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeRange(start: Long, end: Long): Flow<List<SensorReadingEntity>> {
    val _sql: String = "SELECT * FROM sensor_readings WHERE timestampMillis >= ? AND timestampMillis < ? ORDER BY timestampMillis DESC, id DESC"
    return createFlow(__db, false, arrayOf("sensor_readings")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, start)
        _argIndex = 2
        _stmt.bindLong(_argIndex, end)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfDeviceId: Int = getColumnIndexOrThrow(_stmt, "deviceId")
        val _columnIndexOfHeartRateBpm: Int = getColumnIndexOrThrow(_stmt, "heartRateBpm")
        val _columnIndexOfBatteryPercent: Int = getColumnIndexOrThrow(_stmt, "batteryPercent")
        val _columnIndexOfRssi: Int = getColumnIndexOrThrow(_stmt, "rssi")
        val _columnIndexOfTimestampMillis: Int = getColumnIndexOrThrow(_stmt, "timestampMillis")
        val _columnIndexOfSynced: Int = getColumnIndexOrThrow(_stmt, "synced")
        val _result: MutableList<SensorReadingEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: SensorReadingEntity
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpDeviceId: String
          _tmpDeviceId = _stmt.getText(_columnIndexOfDeviceId)
          val _tmpHeartRateBpm: Int
          _tmpHeartRateBpm = _stmt.getLong(_columnIndexOfHeartRateBpm).toInt()
          val _tmpBatteryPercent: Int
          _tmpBatteryPercent = _stmt.getLong(_columnIndexOfBatteryPercent).toInt()
          val _tmpRssi: Int
          _tmpRssi = _stmt.getLong(_columnIndexOfRssi).toInt()
          val _tmpTimestampMillis: Long
          _tmpTimestampMillis = _stmt.getLong(_columnIndexOfTimestampMillis)
          val _tmpSynced: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfSynced).toInt()
          _tmpSynced = _tmp != 0
          _item = SensorReadingEntity(_tmpId,_tmpDeviceId,_tmpHeartRateBpm,_tmpBatteryPercent,_tmpRssi,_tmpTimestampMillis,_tmpSynced)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeStatistics(start: Long, end: Long): Flow<ReadingStatistics> {
    val _sql: String = "SELECT COUNT(*) AS count, AVG(heartRateBpm) AS average, MIN(heartRateBpm) AS minimum, MAX(heartRateBpm) AS maximum FROM sensor_readings WHERE timestampMillis >= ? AND timestampMillis < ?"
    return createFlow(__db, false, arrayOf("sensor_readings")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, start)
        _argIndex = 2
        _stmt.bindLong(_argIndex, end)
        val _columnIndexOfCount: Int = 0
        val _columnIndexOfAverage: Int = 1
        val _columnIndexOfMinimum: Int = 2
        val _columnIndexOfMaximum: Int = 3
        val _result: ReadingStatistics
        if (_stmt.step()) {
          val _tmpCount: Int
          _tmpCount = _stmt.getLong(_columnIndexOfCount).toInt()
          val _tmpAverage: Double?
          if (_stmt.isNull(_columnIndexOfAverage)) {
            _tmpAverage = null
          } else {
            _tmpAverage = _stmt.getDouble(_columnIndexOfAverage)
          }
          val _tmpMinimum: Int?
          if (_stmt.isNull(_columnIndexOfMinimum)) {
            _tmpMinimum = null
          } else {
            _tmpMinimum = _stmt.getLong(_columnIndexOfMinimum).toInt()
          }
          val _tmpMaximum: Int?
          if (_stmt.isNull(_columnIndexOfMaximum)) {
            _tmpMaximum = null
          } else {
            _tmpMaximum = _stmt.getLong(_columnIndexOfMaximum).toInt()
          }
          _result = ReadingStatistics(_tmpCount,_tmpAverage,_tmpMinimum,_tmpMaximum)
        } else {
          error("The query result was empty, but expected a single row to return a NON-NULL object of type 'com.pulselink.database.ReadingStatistics'.")
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun unsyncedBatch(limit: Int): List<SensorReadingEntity> {
    val _sql: String = "SELECT * FROM sensor_readings WHERE synced = 0 ORDER BY id ASC LIMIT ?"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, limit.toLong())
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfDeviceId: Int = getColumnIndexOrThrow(_stmt, "deviceId")
        val _columnIndexOfHeartRateBpm: Int = getColumnIndexOrThrow(_stmt, "heartRateBpm")
        val _columnIndexOfBatteryPercent: Int = getColumnIndexOrThrow(_stmt, "batteryPercent")
        val _columnIndexOfRssi: Int = getColumnIndexOrThrow(_stmt, "rssi")
        val _columnIndexOfTimestampMillis: Int = getColumnIndexOrThrow(_stmt, "timestampMillis")
        val _columnIndexOfSynced: Int = getColumnIndexOrThrow(_stmt, "synced")
        val _result: MutableList<SensorReadingEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: SensorReadingEntity
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpDeviceId: String
          _tmpDeviceId = _stmt.getText(_columnIndexOfDeviceId)
          val _tmpHeartRateBpm: Int
          _tmpHeartRateBpm = _stmt.getLong(_columnIndexOfHeartRateBpm).toInt()
          val _tmpBatteryPercent: Int
          _tmpBatteryPercent = _stmt.getLong(_columnIndexOfBatteryPercent).toInt()
          val _tmpRssi: Int
          _tmpRssi = _stmt.getLong(_columnIndexOfRssi).toInt()
          val _tmpTimestampMillis: Long
          _tmpTimestampMillis = _stmt.getLong(_columnIndexOfTimestampMillis)
          val _tmpSynced: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfSynced).toInt()
          _tmpSynced = _tmp != 0
          _item = SensorReadingEntity(_tmpId,_tmpDeviceId,_tmpHeartRateBpm,_tmpBatteryPercent,_tmpRssi,_tmpTimestampMillis,_tmpSynced)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observePendingCount(): Flow<Int> {
    val _sql: String = "SELECT COUNT(*) FROM sensor_readings WHERE synced = 0"
    return createFlow(__db, false, arrayOf("sensor_readings")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _result: Int
        if (_stmt.step()) {
          val _tmp: Int
          _tmp = _stmt.getLong(0).toInt()
          _result = _tmp
        } else {
          _result = 0
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun receiptCount(): Int {
    val _sql: String = "SELECT COUNT(*) FROM fake_remote_receipts"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _result: Int
        if (_stmt.step()) {
          val _tmp: Int
          _tmp = _stmt.getLong(0).toInt()
          _result = _tmp
        } else {
          _result = 0
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun markSynced(ids: List<Long>): Int {
    val _stringBuilder: StringBuilder = StringBuilder()
    _stringBuilder.append("UPDATE sensor_readings SET synced = 1 WHERE id IN (")
    val _inputSize: Int = ids.size
    appendPlaceholders(_stringBuilder, _inputSize)
    _stringBuilder.append(")")
    val _sql: String = _stringBuilder.toString()
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        for (_item: Long in ids) {
          _stmt.bindLong(_argIndex, _item)
          _argIndex++
        }
        _stmt.step()
        getTotalChangedRows(_connection)
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteOlderThan(cutoff: Long): Int {
    val _sql: String = "DELETE FROM sensor_readings WHERE timestampMillis < ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, cutoff)
        _stmt.step()
        getTotalChangedRows(_connection)
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun clear() {
    val _sql: String = "DELETE FROM sensor_readings"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public companion object {
    public fun getRequiredConverters(): List<KClass<*>> = emptyList()
  }
}
