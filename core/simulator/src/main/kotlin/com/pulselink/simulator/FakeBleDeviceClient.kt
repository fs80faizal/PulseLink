package com.pulselink.simulator

import com.pulselink.domain.*

import java.time.Clock
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean

/**
 * One instance owns at most one session. Its parent owns the instance lifetime and must call close.
 * State transitions belong to the session job; commands serialize replacement and cancellation.
 */
class FakeBleDeviceClient(
    parentScope: CoroutineScope,
    private val config: SimulationConfig = SimulationConfig(),
    private val scenario: ConnectionScenario = ConnectionScenario { _, _ -> AttemptOutcome.SUCCESS },
    private val backoff: ExponentialBackoff = ExponentialBackoff(),
    private val generator: SensorGenerator = SensorGenerator(),
    private val clock: Clock = Clock.systemUTC(),
    private val settingsProvider: (suspend () -> AppSettings)? = null,
) : BleDeviceClient, SimulatorControls {
    private enum class Event { LINK_LOSS, SENSOR_ERROR, PAUSE, RESUME, GENERATE, BATTERY }
    private val ownerJob = SupervisorJob(parentScope.coroutineContext[Job])
    private val scope = CoroutineScope(parentScope.coroutineContext + ownerJob)
    private val commands = Mutex()
    private var session: Job? = null
    private var closed = false
    private var nextReadingId = 0L
    private val events = Channel<Event>(16, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private val nextTimeout = AtomicBoolean(false)
    private val requestedBattery = java.util.concurrent.atomic.AtomicInteger(84)
    private val devices = listOf(
        SimulatedDevice("PL-1042", "PulseLink One", -54, 84),
        SimulatedDevice("PL-2086", "PulseLink Band", -71, 62),
    )
    private val batteries = devices.associate { it.id to it.batteryPercent }.toMutableMap()
    private val mutableState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    override val connectionState = mutableState.asStateFlow()
    private val mutableReadings = MutableSharedFlow<SensorReading>(extraBufferCapacity = 32, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    override val readings = mutableReadings.asSharedFlow()

    /** Each collection represents a new scan; cancellation stops its delayed emissions. */
    override fun scanDevices() = flow {
        for (device in devices) {
            delay(config.scanIntervalMillis)
            emit(device)
        }
    }

    override suspend fun connect(deviceId: String) = commands.withLock {
        check(!closed) { "Client is closed" }
        val settings = settingsProvider?.invoke()
        // Once cancellation starts, finish cleanup even if the caller is cancelled.
        withContext(NonCancellable) {
            session?.cancelAndJoin()
            session = null
            mutableState.value = ConnectionState.Disconnected
        }
        while (events.tryReceive().isSuccess) { /* discard a previous session's events */ }
        val device = devices.firstOrNull { it.id == deviceId }
        if (device == null) {
            mutableState.value = ConnectionState.Failed(deviceId, FailureReason.UNKNOWN_DEVICE)
            session = null
        } else {
            settings?.let { batteries[deviceId] = it.batteryPercent }
            val interval = settings?.intervalSeconds?.times(1000L) ?: config.readingIntervalMillis
            val reconnect = settings?.autoReconnect ?: config.autoReconnect
            mutableState.value = ConnectionState.Connecting(deviceId, 1)
            session = scope.launch { runSession(device, interval, reconnect) }
        }
    }

    override suspend fun disconnect() = commands.withLock {
        withContext(NonCancellable) {
            session?.cancelAndJoin()
            session = null
            mutableState.value = ConnectionState.Disconnected
        }
    }

    private suspend fun sendEvent(event: Event) = commands.withLock {
        check(!closed) { "Client is closed" }
        if (mutableState.value is ConnectionState.Connected) events.trySend(event)
        Unit
    }
    override suspend fun forceDisconnect() = sendEvent(Event.LINK_LOSS)
    suspend fun simulateLinkLoss() = forceDisconnect()
    override suspend fun sensorError() = sendEvent(Event.SENSOR_ERROR)
    override suspend fun pauseReadings() = sendEvent(Event.PAUSE)
    override suspend fun resumeReadings() = sendEvent(Event.RESUME)
    override suspend fun generateReading() = sendEvent(Event.GENERATE)
    override suspend fun timeoutNextConnection() { nextTimeout.set(true) }
    override suspend fun setBattery(percent: Int) {
        require(percent in 0..100)
        requestedBattery.set(percent)
        sendEvent(Event.BATTERY)
    }
    override suspend fun reset() = commands.withLock {
        check(!closed) { "Client is closed" }
        withContext(NonCancellable) {
            session?.cancelAndJoin()
            session = null
            nextTimeout.set(false)
            while (events.tryReceive().isSuccess) { }
            devices.forEach { batteries[it.id] = it.batteryPercent }
            mutableState.value = ConnectionState.Disconnected
        }
    }

    /** Terminal operation; callers must release the client when its owning scope ends. */
    suspend fun close() = commands.withLock {
        if (!closed) {
            withContext(NonCancellable) {
                closed = true
                session?.cancelAndJoin()
                session = null
                ownerJob.cancel()
                events.close()
                mutableState.value = ConnectionState.Disconnected
            }
        }
    }

    private suspend fun runSession(device: SimulatedDevice, intervalMillis: Long, autoReconnect: Boolean) {
        var attempt = 1
        var retries = 0
        try {
            while (true) {
                mutableState.value = ConnectionState.Connecting(device.id, attempt)
                val result = withTimeoutOrNull(config.connectionTimeoutMillis) {
                    when (if (nextTimeout.getAndSet(false)) AttemptOutcome.TIMEOUT else scenario.outcome(device.id, attempt)) {
                        AttemptOutcome.SUCCESS -> { delay(500); true }
                        AttemptOutcome.FAILURE -> { delay(500); false }
                        AttemptOutcome.TIMEOUT -> awaitCancellation()
                    }
                }
                val reason = when (result) {
                    null -> FailureReason.TIMEOUT
                    false -> FailureReason.CONNECTION_FAILED
                    true -> {
                        mutableState.value = ConnectionState.DiscoveringServices(device.id)
                        delay(config.discoveryMillis)
                        mutableState.value = ConnectionState.Connected(device.copy(batteryPercent = batteries.getValue(device.id)))
                        retries = 0
                        streamUntilLinkLoss(device, intervalMillis)
                    }
                }
                if (!autoReconnect || retries >= config.maxReconnectAttempts) {
                    mutableState.value = ConnectionState.Failed(device.id, reason)
                    return
                }
                retries++
                attempt++
                val wait = backoff.delayMillis(retries)
                mutableState.value = ConnectionState.Reconnecting(device.id, attempt, wait, reason)
                delay(wait)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            mutableState.value = ConnectionState.Failed(device.id, FailureReason.INTERNAL_ERROR)
        }
    }

    private suspend fun streamUntilLinkLoss(device: SimulatedDevice, intervalMillis: Long): FailureReason {
        var count = 0
        var paused = false
        while (true) {
            val event = if (paused) events.receive() else withTimeoutOrNull(intervalMillis) { events.receive() }
            when (event) {
                Event.LINK_LOSS -> return FailureReason.LINK_LOST
                Event.SENSOR_ERROR -> return FailureReason.SENSOR_ERROR
                Event.PAUSE -> { paused = true; continue }
                Event.RESUME -> { paused = false; continue }
                Event.BATTERY -> {
                    batteries[device.id] = requestedBattery.get()
                    mutableState.value = ConnectionState.Connected(device.copy(batteryPercent = batteries.getValue(device.id)))
                    continue
                }
                Event.GENERATE, null -> Unit
            }
            count++
            var battery = batteries.getValue(device.id)
            if (count % config.batteryDrainEveryReadings == 0) {
                battery = (battery - 1).coerceAtLeast(0)
                batteries[device.id] = battery
            }
            val rssi = generator.nextRssi(device.rssi)
            mutableState.value = ConnectionState.Connected(device.copy(batteryPercent = battery, rssi = rssi))
            mutableReadings.emit(SensorReading(device.id, generator.nextHeartRate(), battery, rssi, Instant.now(clock), id = ++nextReadingId))
        }
    }
}
