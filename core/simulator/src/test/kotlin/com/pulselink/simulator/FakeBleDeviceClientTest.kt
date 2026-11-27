package com.pulselink.simulator

import com.pulselink.domain.*

import app.cash.turbine.test
import app.cash.turbine.testIn
import app.cash.turbine.turbineScope
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.random.Random
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FakeBleDeviceClientTest {
    private val config = SimulationConfig(scanIntervalMillis = 100, connectionTimeoutMillis = 2_000,
        discoveryMillis = 200, readingIntervalMillis = 1_000, batteryDrainEveryReadings = 2)

    @Test fun scanIsDelayedAndCancellationIsIndependent() = runTest {
        val client = FakeBleDeviceClient(backgroundScope, config)
        client.scanDevices().test {
            expectNoEvents()
            advanceTimeBy(100); runCurrent()
            assertEquals("PL-1042", awaitItem().id)
            cancelAndIgnoreRemainingEvents()
        }
        val scan = async { client.scanDevices().toList() }
        advanceTimeBy(201); runCurrent()
        assertEquals(2, scan.await().size)
        client.close()
    }

    @Test fun oneSessionBroadcastsSameReadingsToMultipleSubscribersAndDrainsBattery() = runTest {
        val client = FakeBleDeviceClient(backgroundScope, config, generator = SensorGenerator(Random(7)),
            clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC))
        client.connect("PL-1042")
        advanceTimeBy(701); runCurrent()
        assertTrue(client.connectionState.value is ConnectionState.Connected)
        turbineScope {
        val first = client.readings.testIn(backgroundScope)
        val second = client.readings.testIn(backgroundScope)
        runCurrent()
        advanceTimeBy(1_000); runCurrent()
        val reading = first.awaitItem()
        assertEquals(reading, second.awaitItem())
        assertEquals(84, reading.batteryPercent)
        assertEquals(Instant.parse("2026-01-01T00:00:00Z"), reading.timestamp)
        advanceTimeBy(1_000); runCurrent()
        assertEquals(83, first.awaitItem().batteryPercent)
        assertEquals(83, second.awaitItem().batteryPercent)
        first.cancelAndIgnoreRemainingEvents()
        second.cancelAndIgnoreRemainingEvents()
        }
        client.close()
    }

    @Test fun timeoutRetriesWithCappedBackoffAndStops() = runTest {
        val client = FakeBleDeviceClient(backgroundScope, config.copy(maxReconnectAttempts = 1),
            scenario = ConnectionScenario { _, _ -> AttemptOutcome.TIMEOUT }, backoff = ExponentialBackoff(100, 200))
        client.connect("PL-1042")
        advanceTimeBy(2_000); runCurrent()
        assertEquals(ConnectionState.Reconnecting("PL-1042", 2, 100, FailureReason.TIMEOUT), client.connectionState.value)
        advanceTimeBy(2_100); runCurrent()
        assertEquals(ConnectionState.Failed("PL-1042", FailureReason.TIMEOUT), client.connectionState.value)
        client.close()
    }

    @Test fun disconnectCancelsSessionAndLinkLossReconnects() = runTest {
        val client = FakeBleDeviceClient(backgroundScope, config, backoff = ExponentialBackoff(100, 200))
        client.connect("PL-1042")
        advanceTimeBy(701); runCurrent()
        client.simulateLinkLoss(); runCurrent()
        assertTrue(client.connectionState.value is ConnectionState.Reconnecting)
        advanceTimeBy(801); runCurrent()
        assertTrue(client.connectionState.value is ConnectionState.Connected)
        client.disconnect()
        advanceTimeBy(10_000); runCurrent()
        assertEquals(ConnectionState.Disconnected, client.connectionState.value)
        client.close()
    }

    @Test fun failureThenSuccessAndUnknownDeviceReplaceSession() = runTest {
        val client = FakeBleDeviceClient(backgroundScope, config,
            scenario = ConnectionScenario { _, attempt -> if (attempt == 1) AttemptOutcome.FAILURE else AttemptOutcome.SUCCESS },
            backoff = ExponentialBackoff(100, 200))
        client.connect("PL-1042")
        advanceTimeBy(500); runCurrent()
        assertEquals(ConnectionState.Reconnecting("PL-1042", 2, 100, FailureReason.CONNECTION_FAILED), client.connectionState.value)
        advanceTimeBy(800); runCurrent()
        assertTrue(client.connectionState.value is ConnectionState.Connected)
        client.connect("missing")
        assertEquals(ConnectionState.Failed("missing", FailureReason.UNKNOWN_DEVICE), client.connectionState.value)
        advanceTimeBy(5_000); runCurrent()
        assertEquals(ConnectionState.Failed("missing", FailureReason.UNKNOWN_DEVICE), client.connectionState.value)
        client.close()
    }

    @Test fun unexpectedScenarioErrorBecomesFailureAndCloseIsTerminal() = runTest {
        val client = FakeBleDeviceClient(backgroundScope, config, scenario = ConnectionScenario { _, _ -> error("fault") })
        client.connect("PL-1042"); runCurrent()
        assertEquals(ConnectionState.Failed("PL-1042", FailureReason.INTERNAL_ERROR), client.connectionState.value)
        client.close()
        try { client.connect("PL-1042"); fail("closed client must reject connections") } catch (_: IllegalStateException) { }
    }

    @Test fun pauseManualReadingResumeAndLiveBattery() = runTest {
        val client = FakeBleDeviceClient(backgroundScope, config)
        client.connect("PL-1042")
        advanceTimeBy(701); runCurrent()
        turbineScope {
            val readings = client.readings.testIn(backgroundScope)
            runCurrent()
            client.pauseReadings(); runCurrent()
            advanceTimeBy(3_000); runCurrent()
            readings.expectNoEvents()
            client.setBattery(10); client.generateReading(); runCurrent()
            assertEquals(10, readings.awaitItem().batteryPercent)
            client.resumeReadings(); runCurrent()
            advanceTimeBy(1_000); runCurrent()
            assertEquals(9, readings.awaitItem().batteryPercent)
            readings.cancelAndIgnoreRemainingEvents()
        }
        client.close()
    }

    @Test fun settingsApplyToNextSessionAndTimeoutCanBeForced() = runTest {
        val client = FakeBleDeviceClient(backgroundScope, config,
            settingsProvider = { AppSettings(intervalSeconds = 5, autoReconnect = false, batteryPercent = 20) })
        client.timeoutNextConnection()
        client.connect("PL-1042")
        advanceTimeBy(2_000); runCurrent()
        assertEquals(ConnectionState.Failed("PL-1042", FailureReason.TIMEOUT), client.connectionState.value)
        client.connect("PL-1042"); advanceTimeBy(701); runCurrent()
        assertEquals(20, (client.connectionState.value as ConnectionState.Connected).device.batteryPercent)
        client.close()
    }

    @Test fun replacingConnectionPreventsOldJobFromPublishing() = runTest {
        val client = FakeBleDeviceClient(backgroundScope, config)
        client.connect("PL-1042")
        advanceTimeBy(250); runCurrent()
        client.connect("PL-2086")
        advanceTimeBy(701); runCurrent()
        assertEquals("PL-2086", (client.connectionState.value as ConnectionState.Connected).device.id)
        advanceTimeBy(5_000); runCurrent()
        assertEquals("PL-2086", (client.connectionState.value as ConnectionState.Connected).device.id)
        client.close()
    }

    @Test fun cancellingReplacementWhileLoadingSettingsKeepsCurrentSession() = runTest {
        var calls = 0
        val client = FakeBleDeviceClient(backgroundScope, config, settingsProvider = {
            calls++
            if (calls == 1) AppSettings() else awaitCancellation()
        })
        client.connect("PL-1042"); advanceTimeBy(701); runCurrent()
        val replacement = launch { client.connect("PL-2086") }
        runCurrent()
        replacement.cancelAndJoin()
        assertEquals("PL-1042", (client.connectionState.value as ConnectionState.Connected).device.id)
        client.close()
    }

    @Test fun generatorAndBackoffAreBounded() {
        val generator = SensorGenerator(Random(123))
        repeat(1_000) { assertTrue(generator.nextHeartRate() in 55..110); assertTrue(generator.nextRssi(-54) in -57..-51) }
        val backoff = ExponentialBackoff(100, 500)
        assertEquals(listOf(100L, 200L, 400L, 500L, 500L), (1..5).map(backoff::delayMillis))
        assertEquals(500L, backoff.delayMillis(Int.MAX_VALUE))
    }
}
