package com.pulselink.database

import androidx.room.Entity
import androidx.room.PrimaryKey

/** This table simulates acknowledgements by an offline fake remote, not a real server. */
@Entity(tableName = "fake_remote_receipts")
data class RemoteReceipt(@PrimaryKey val readingId: Long)
