package com.pulselink.database

import androidx.room.InvalidationTracker
import androidx.room.RoomOpenDelegate
import androidx.room.migration.AutoMigrationSpec
import androidx.room.migration.Migration
import androidx.room.util.TableInfo
import androidx.room.util.TableInfo.Companion.read
import androidx.room.util.dropFtsSyncTriggers
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import javax.`annotation`.processing.Generated
import kotlin.Lazy
import kotlin.String
import kotlin.Suppress
import kotlin.collections.List
import kotlin.collections.Map
import kotlin.collections.MutableList
import kotlin.collections.MutableMap
import kotlin.collections.MutableSet
import kotlin.collections.Set
import kotlin.collections.mutableListOf
import kotlin.collections.mutableMapOf
import kotlin.collections.mutableSetOf
import kotlin.reflect.KClass

@Generated(value = ["androidx.room.RoomProcessor"])
@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
public class PulseLinkDatabase_Impl : PulseLinkDatabase() {
  private val _sensorReadingDao: Lazy<SensorReadingDao> = lazy {
    SensorReadingDao_Impl(this)
  }

  protected override fun createOpenDelegate(): RoomOpenDelegate {
    val _openDelegate: RoomOpenDelegate = object : RoomOpenDelegate(3, "78c42d11713185c6e5f056c6f753d082", "6f9aaf36c58266c16df3faf1acd92c60") {
      public override fun createAllTables(connection: SQLiteConnection) {
        connection.execSQL("CREATE TABLE IF NOT EXISTS `sensor_readings` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `deviceId` TEXT NOT NULL, `heartRateBpm` INTEGER NOT NULL, `batteryPercent` INTEGER NOT NULL, `rssi` INTEGER NOT NULL, `timestampMillis` INTEGER NOT NULL, `synced` INTEGER NOT NULL DEFAULT 0)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_sensor_readings_timestampMillis` ON `sensor_readings` (`timestampMillis`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_sensor_readings_deviceId_timestampMillis` ON `sensor_readings` (`deviceId`, `timestampMillis`)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `fake_remote_receipts` (`readingId` INTEGER NOT NULL, PRIMARY KEY(`readingId`))")
        connection.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
        connection.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '78c42d11713185c6e5f056c6f753d082')")
      }

      public override fun dropAllTables(connection: SQLiteConnection) {
        connection.execSQL("DROP TABLE IF EXISTS `sensor_readings`")
        connection.execSQL("DROP TABLE IF EXISTS `fake_remote_receipts`")
      }

      public override fun onCreate(connection: SQLiteConnection) {
      }

      public override fun onOpen(connection: SQLiteConnection) {
        internalInitInvalidationTracker(connection)
      }

      public override fun onPreMigrate(connection: SQLiteConnection) {
        dropFtsSyncTriggers(connection)
      }

      public override fun onPostMigrate(connection: SQLiteConnection) {
      }

      public override fun onValidateSchema(connection: SQLiteConnection): RoomOpenDelegate.ValidationResult {
        val _columnsSensorReadings: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsSensorReadings.put("id", TableInfo.Column("id", "INTEGER", true, 1, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsSensorReadings.put("deviceId", TableInfo.Column("deviceId", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsSensorReadings.put("heartRateBpm", TableInfo.Column("heartRateBpm", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsSensorReadings.put("batteryPercent", TableInfo.Column("batteryPercent", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsSensorReadings.put("rssi", TableInfo.Column("rssi", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsSensorReadings.put("timestampMillis", TableInfo.Column("timestampMillis", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsSensorReadings.put("synced", TableInfo.Column("synced", "INTEGER", true, 0, "0", TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysSensorReadings: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesSensorReadings: MutableSet<TableInfo.Index> = mutableSetOf()
        _indicesSensorReadings.add(TableInfo.Index("index_sensor_readings_timestampMillis", false, listOf("timestampMillis"), listOf("ASC")))
        _indicesSensorReadings.add(TableInfo.Index("index_sensor_readings_deviceId_timestampMillis", false, listOf("deviceId", "timestampMillis"), listOf("ASC", "ASC")))
        val _infoSensorReadings: TableInfo = TableInfo("sensor_readings", _columnsSensorReadings, _foreignKeysSensorReadings, _indicesSensorReadings)
        val _existingSensorReadings: TableInfo = read(connection, "sensor_readings")
        if (!_infoSensorReadings.equals(_existingSensorReadings)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |sensor_readings(com.pulselink.database.SensorReadingEntity).
              | Expected:
              |""".trimMargin() + _infoSensorReadings + """
              |
              | Found:
              |""".trimMargin() + _existingSensorReadings)
        }
        val _columnsFakeRemoteReceipts: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsFakeRemoteReceipts.put("readingId", TableInfo.Column("readingId", "INTEGER", true, 1, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysFakeRemoteReceipts: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesFakeRemoteReceipts: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoFakeRemoteReceipts: TableInfo = TableInfo("fake_remote_receipts", _columnsFakeRemoteReceipts, _foreignKeysFakeRemoteReceipts, _indicesFakeRemoteReceipts)
        val _existingFakeRemoteReceipts: TableInfo = read(connection, "fake_remote_receipts")
        if (!_infoFakeRemoteReceipts.equals(_existingFakeRemoteReceipts)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |fake_remote_receipts(com.pulselink.database.RemoteReceipt).
              | Expected:
              |""".trimMargin() + _infoFakeRemoteReceipts + """
              |
              | Found:
              |""".trimMargin() + _existingFakeRemoteReceipts)
        }
        return RoomOpenDelegate.ValidationResult(true, null)
      }
    }
    return _openDelegate
  }

  protected override fun createInvalidationTracker(): InvalidationTracker {
    val _shadowTablesMap: MutableMap<String, String> = mutableMapOf()
    val _viewTables: MutableMap<String, Set<String>> = mutableMapOf()
    return InvalidationTracker(this, _shadowTablesMap, _viewTables, "sensor_readings", "fake_remote_receipts")
  }

  public override fun clearAllTables() {
    super.performClear(false, "sensor_readings", "fake_remote_receipts")
  }

  protected override fun getRequiredTypeConverterClasses(): Map<KClass<*>, List<KClass<*>>> {
    val _typeConvertersMap: MutableMap<KClass<*>, List<KClass<*>>> = mutableMapOf()
    _typeConvertersMap.put(SensorReadingDao::class, SensorReadingDao_Impl.getRequiredConverters())
    return _typeConvertersMap
  }

  public override fun getRequiredAutoMigrationSpecClasses(): Set<KClass<out AutoMigrationSpec>> {
    val _autoMigrationSpecsSet: MutableSet<KClass<out AutoMigrationSpec>> = mutableSetOf()
    return _autoMigrationSpecsSet
  }

  public override fun createAutoMigrations(autoMigrationSpecs: Map<KClass<out AutoMigrationSpec>, AutoMigrationSpec>): List<Migration> {
    val _autoMigrations: MutableList<Migration> = mutableListOf()
    return _autoMigrations
  }

  public override fun sensorReadingDao(): SensorReadingDao = _sensorReadingDao.value
}
