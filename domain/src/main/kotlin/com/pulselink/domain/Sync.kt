package com.pulselink.domain

import kotlinx.coroutines.flow.Flow

/** Work status is informational; persisted Room rows remain the source of truth. */
data class SyncStatus(val pendingCount: Int = 0, val workState: String = "Not scheduled", val periodicEnabled: Boolean = false)
interface SyncScheduler {
    val status: Flow<SyncStatus>
    fun syncNow(requireNetwork: Boolean = false)
    fun enablePeriodic(requireNetwork: Boolean = false)
    fun disablePeriodic()
}
interface SyncDebugControls { fun failNextUpload(); fun resetFaults() }
