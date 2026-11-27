package com.pulselink.simulator

import com.pulselink.domain.SensorReading
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow

/** Educational callback boundary; each collector registers independently. */
interface CallbackReadingSource {
    interface Listener {
        fun onReading(reading: SensorReading)
        fun onError(error: Throwable)
    }
    fun register(listener: Listener)
    fun unregister(listener: Listener)
}

/** Live best-effort adapter: cancellation unregisters, and slow collectors can lose old values. */
fun CallbackReadingSource.readingFlow(): Flow<SensorReading> = callbackFlow {
    val listener = object : CallbackReadingSource.Listener {
        override fun onReading(reading: SensorReading) { trySend(reading) }
        override fun onError(error: Throwable) { close(error) }
    }
    register(listener)
    awaitClose { unregister(listener) }
}.buffer(capacity = 16, onBufferOverflow = BufferOverflow.DROP_OLDEST)
