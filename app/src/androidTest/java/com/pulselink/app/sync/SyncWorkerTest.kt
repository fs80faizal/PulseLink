package com.pulselink.app.sync

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import com.pulselink.app.PulseLinkApplication
import com.pulselink.database.PulseLinkDatabase
import com.pulselink.database.SensorReadingEntity
import java.io.IOException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.CancellationException
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SyncWorkerTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = Room.inMemoryDatabaseBuilder(context, PulseLinkDatabase::class.java).build()
    private val dao = database.sensorReadingDao()
    @After fun close() { database.close() }

    @Test fun hiltFactoryCreatesTheWorker() {
        val app = context.applicationContext as PulseLinkApplication
        val result = TestListenableWorkerBuilder<SyncWorker>(context).setWorkerFactory(app.workerFactory).build()
        assertTrue(result is SyncWorker)
    }
    @Test fun successfulWorkerMarksReadings() = runBlocking {
        dao.insert(reading())
        val remote = RemoteSyncService { }
        assertEquals(ListenableWorker.Result.success(), worker(SyncCoordinator(dao, remote)).doWork())
        assertTrue(dao.unsyncedBatch(50).isEmpty())
    }
    @Test fun transientFailureRetriesAndLeavesRowsPending() = runBlocking {
        dao.insert(reading())
        val remote = RemoteSyncService { throw IOException("offline") }
        assertEquals(ListenableWorker.Result.retry(), worker(SyncCoordinator(dao, remote)).doWork())
        assertEquals(1, dao.unsyncedBatch(50).size)
    }
    @Test fun retryAfterRemoteAcknowledgementDoesNotDuplicateReceipt() = runBlocking {
        dao.insert(reading())
        val remote = FakeRemoteSyncService(dao)
        remote.upload(dao.unsyncedBatch(50)) // crash before markSynced
        assertEquals(1, dao.receiptCount())
        assertEquals(ListenableWorker.Result.success(), worker(SyncCoordinator(dao, remote)).doWork())
        assertEquals(1, dao.receiptCount())
        assertTrue(dao.unsyncedBatch(50).isEmpty())
    }
    @Test fun overlappingWorkersAcceptEachReceiptOnce() = runBlocking {
        dao.insertBatch(listOf(reading(), reading()))
        val remote = FakeRemoteSyncService(dao)
        val coordinator = SyncCoordinator(dao, remote)
        val results = listOf(async { worker(coordinator).doWork() }, async { worker(coordinator).doWork() }).awaitAll()
        assertEquals(listOf(ListenableWorker.Result.success(), ListenableWorker.Result.success()), results)
        assertEquals(2, dao.receiptCount())
        assertTrue(dao.unsyncedBatch(50).isEmpty())
    }
    @Test fun cancellationIsNotConvertedToRetry() = runBlocking {
        dao.insert(reading())
        val remote = RemoteSyncService { throw CancellationException("cancelled") }
        try {
            worker(SyncCoordinator(dao, remote)).doWork()
            fail("cancellation must propagate")
        } catch (_: CancellationException) { }
        assertEquals(1, dao.unsyncedBatch(50).size)
    }
    private fun worker(coordinator: SyncCoordinator): SyncWorker {
        val factory = object : WorkerFactory() {
            override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters): ListenableWorker? =
                if (workerClassName == SyncWorker::class.java.name) SyncWorker(appContext, workerParameters, coordinator) else null
        }
        return TestListenableWorkerBuilder<SyncWorker>(context).setWorkerFactory(factory).build()
    }
    private fun reading() = SensorReadingEntity(deviceId = "test", heartRateBpm = 72, batteryPercent = 80, rssi = -50, timestampMillis = 100)
}
