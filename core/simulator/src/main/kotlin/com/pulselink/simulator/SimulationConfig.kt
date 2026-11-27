package com.pulselink.simulator

import kotlin.random.Random

/** Delays are injected so tests can advance virtual time. */
data class SimulationConfig(
    val scanIntervalMillis: Long = 700,
    val connectionTimeoutMillis: Long = 5_000,
    val discoveryMillis: Long = 600,
    val readingIntervalMillis: Long = 2_000,
    val batteryDrainEveryReadings: Int = 30,
    val autoReconnect: Boolean = true,
    val maxReconnectAttempts: Int = 3,
) {
    init {
        require(scanIntervalMillis >= 0 && discoveryMillis >= 0)
        require(connectionTimeoutMillis > 0 && readingIntervalMillis > 0 && batteryDrainEveryReadings > 0)
        require(maxReconnectAttempts >= 0)
    }
}

class ExponentialBackoff(private val initialMillis: Long = 1_000, private val maxMillis: Long = 30_000) {
    init { require(initialMillis > 0 && maxMillis >= initialMillis) }
    /** retryNumber is one-based; saturation avoids integer overflow. */
    fun delayMillis(retryNumber: Int): Long {
        require(retryNumber > 0)
        var delay = initialMillis
        repeat((retryNumber - 1).coerceAtMost(63)) {
            delay = if (delay > maxMillis / 2) maxMillis else (delay * 2).coerceAtMost(maxMillis)
        }
        return delay
    }
}

enum class AttemptOutcome { SUCCESS, FAILURE, TIMEOUT }

/** Inject a scripted implementation to reproduce failures without randomness in tests. */
fun interface ConnectionScenario { fun outcome(deviceId: String, attempt: Int): AttemptOutcome }

class SensorGenerator(private val random: Random = Random.Default) {
    private var previous = 72
    fun nextHeartRate(): Int {
        previous = (previous + random.nextInt(-3, 4)).coerceIn(55, 110)
        return previous
    }
    fun nextRssi(baseRssi: Int): Int = (baseRssi + random.nextInt(-3, 4)).coerceIn(-100, -25)
}
