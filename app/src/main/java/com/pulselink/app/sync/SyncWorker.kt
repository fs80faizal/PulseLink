package com.pulselink.app.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.pulselink.database.SensorReadingDao
import com.pulselink.database.SensorReadingEntity
import com.pulselink.database.RemoteReceipt
import com.pulselink.domain.SyncDebugControls
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

fun interface RemoteSyncService { suspend fun upload(readings: List<SensorReadingEntity>) }

/** Offline fake remote; receipt keys are local to this demo installation/database. */
@Singleton
class FakeRemoteSyncService @Inject constructor(private val dao: SensorReadingDao) : RemoteSyncService, SyncDebugControls {
    private val failNext = AtomicBoolean(false)
    private val requests = AtomicInteger(0)
    override fun failNextUpload() { failNext.set(true) }
    override fun resetFaults() { failNext.set(false) }
    override suspend fun upload(readings: List<SensorReadingEntity>) {
        delay(400)
        val request = requests.incrementAndGet()
        if (failNext.getAndSet(false) || request % 7 == 0) throw IOException("Simulated transient sync failure")
        // INSERT IGNORE models idempotent acceptance even after a crash before local acknowledgement.
        dao.insertReceipts(readings.map { RemoteReceipt(it.id) })
    }
}

class SyncCoordinator @Inject constructor(private val dao: SensorReadingDao, private val remote: RemoteSyncService) {
    /** Limit work per run. A retry drains further batches without an unbounded worker. */
    suspend fun sync(): Boolean {
        repeat(10) {
            val batch = dao.unsyncedBatch(50)
            if (batch.isEmpty()) return true
            remote.upload(batch)
            dao.markSynced(batch.map { it.id })
        }
        return false
    }
}

@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted parameters: WorkerParameters,
    private val coordinator: SyncCoordinator,
) : CoroutineWorker(appContext, parameters) {
    override suspend fun doWork(): Result = try {
        if (coordinator.sync()) Result.success() else Result.retry()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: IOException) {
        Result.retry()
    } catch (_: Exception) {
        Result.failure()
    }
}
