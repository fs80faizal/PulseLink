package com.pulselink.app.sync

import android.content.Context
import androidx.work.*
import com.pulselink.database.SensorReadingDao
import com.pulselink.domain.SyncScheduler
import com.pulselink.domain.SyncStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.combine

@Singleton
class WorkSyncScheduler @Inject constructor(@ApplicationContext context: Context, dao: SensorReadingDao) : SyncScheduler {
    private val manager = WorkManager.getInstance(context)
    override val status = combine(
        dao.observePendingCount(),
        manager.getWorkInfosForUniqueWorkFlow(NOW),
        manager.getWorkInfosForUniqueWorkFlow(PERIODIC),
    ) { pending, once, periodic ->
        val current = once.lastOrNull()
        val periodicActive = periodic.any { !it.state.isFinished }
        SyncStatus(pending, current?.state?.name ?: "Not scheduled", periodicActive)
    }

    override fun syncNow(requireNetwork: Boolean) {
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(constraints(requireNetwork))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        manager.enqueueUniqueWork(NOW, ExistingWorkPolicy.KEEP, request)
    }
    override fun enablePeriodic(requireNetwork: Boolean) {
        val request = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints(requireNetwork))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        manager.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
    }
    override fun disablePeriodic() { manager.cancelUniqueWork(PERIODIC) }
    private fun constraints(requireNetwork: Boolean) = Constraints.Builder()
        .setRequiredNetworkType(if (requireNetwork) NetworkType.CONNECTED else NetworkType.NOT_REQUIRED)
        .build()
    private companion object { const val NOW = "pulselink-sync-now"; const val PERIODIC = "pulselink-sync-periodic" }
}
