package com.pulselink.app.monitoring

import android.content.Context
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pulselink.app.MainActivity
import com.pulselink.app.PulseLinkApplication
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MonitoringServiceTest {
    @Test fun foregroundSessionSurvivesBackgroundAndStops() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Context>() as PulseLinkApplication
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            scenario.onActivity { assertTrue(it.sessionController.start()); assertTrue(it.sessionController.start()) }
            withTimeout(15_000) { app.sessionController.mode.first { it == ForegroundSession.RUNNING } }
            // Let the fake client complete its asynchronous connection before backgrounding.
            delay(2_000)
            scenario.moveToState(Lifecycle.State.CREATED)
            delay(1_500) // ProcessLifecycleOwner deliberately delays ON_STOP across configuration changes.
            assertEquals(ForegroundSession.RUNNING, app.sessionController.mode.value)
            scenario.moveToState(Lifecycle.State.RESUMED)
            scenario.onActivity { it.sessionController.requestStop() }
            withTimeout(15_000) { app.sessionController.mode.first { it == ForegroundSession.STOPPED } }
        } finally {
            scenario.onActivity { it.sessionController.requestStop() }
            scenario.close()
        }
        Unit
    }
}
