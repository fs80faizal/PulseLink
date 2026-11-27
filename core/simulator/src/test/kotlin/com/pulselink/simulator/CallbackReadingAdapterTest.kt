package com.pulselink.simulator

import app.cash.turbine.test
import com.pulselink.domain.SensorReading
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class CallbackReadingAdapterTest {
    @Test fun cancellationUnregistersAndErrorPropagates() = runTest {
        val source = Source()
        source.readingFlow().test {
            assertEquals(1, source.registered)
            source.listener!!.onReading(SensorReading("d", 70, 80, -50, Instant.EPOCH, 1))
            assertEquals(70, awaitItem().heartRateBpm)
            val error = IllegalStateException("sensor error")
            source.listener!!.onError(error)
            val actual = awaitError()
            assertTrue(actual is IllegalStateException)
            assertEquals(error.message, actual.message)
        }
        assertEquals(1, source.unregistered)
        source.readingFlow().test { cancelAndIgnoreRemainingEvents() }
        assertEquals(2, source.unregistered)
    }
    private class Source : CallbackReadingSource {
        var listener: CallbackReadingSource.Listener? = null
        var registered = 0
        var unregistered = 0
        override fun register(listener: CallbackReadingSource.Listener) { this.listener = listener; registered++ }
        override fun unregister(listener: CallbackReadingSource.Listener) { assertSame(this.listener, listener); this.listener = null; unregistered++ }
    }
}
