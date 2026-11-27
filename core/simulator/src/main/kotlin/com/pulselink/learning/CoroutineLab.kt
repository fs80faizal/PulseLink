package com.pulselink.learning

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext

/** Independent calls run concurrently; one failure cancels its sibling. */
suspend fun <A, B> loadTogether(first: suspend () -> A, second: suspend () -> B): Pair<A, B> = coroutineScope {
    val a = async { first() }
    val b = async { second() }
    a.await() to b.await()
}

/** Both results matter independently; cancellation is never converted into an ordinary failure. */
suspend fun <A, B> loadIndependently(first: suspend () -> A, second: suspend () -> B): Pair<Result<A>, Result<B>> = supervisorScope {
    val a = async { first() }
    val b = async { second() }
    suspend fun <T> Deferred<T>.result(): Result<T> = try { Result.success(await()) }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (error: Exception) { Result.failure(error) }
    a.result() to b.result()
}

/** Useful only for a genuinely blocking decoder, and the dispatcher is injected for tests. */
suspend fun <T> decodeOffCaller(dispatcher: CoroutineDispatcher, decode: () -> T): T = withContext(dispatcher) { decode() }

@OptIn(FlowPreview::class)
fun filteredSearchTerms(input: Flow<String>, quietMillis: Long = 300): Flow<String> {
    require(quietMillis > 0)
    return input.map(String::trim).debounce(quietMillis).filter(String::isNotEmpty).distinctUntilChanged()
}

/** Retry only transient IO failures; after the limit the original exception flows downstream. */
fun <T> Flow<T>.retryTransient(maxRetries: Int, delayMillis: Long): Flow<T> {
    require(maxRetries >= 0 && delayMillis >= 0)
    return retryWhen { cause, attempt ->
        if (cause is IOException && attempt < maxRetries) { delay(delayMillis); true } else false
    }
}

/** Every owner must cancel its scope; the bounded upstream buffer may discard old events. */
fun <T> shareLive(upstream: Flow<T>, owner: CoroutineScope): SharedFlow<T> = upstream
    .buffer(capacity = 16, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    .shareIn(owner, SharingStarted.WhileSubscribed(stopTimeoutMillis = 0), replay = 0)

/** Explicitly owned teaching scope: a handler reports uncaught launch failures, not async results. */
class SupervisedLearningScope(dispatcher: CoroutineDispatcher, report: (Throwable) -> Unit) : AutoCloseable {
    private val job = SupervisorJob()
    private val handler = CoroutineExceptionHandler { _, error -> report(error) }
    val scope: CoroutineScope = CoroutineScope(job + dispatcher + handler)
    override fun close() { job.cancel() }
}
