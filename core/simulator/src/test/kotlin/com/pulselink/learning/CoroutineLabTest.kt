package com.pulselink.learning

import app.cash.turbine.test
import app.cash.turbine.testIn
import app.cash.turbine.turbineScope
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CoroutineLabTest {
    @Test fun concurrentAndSupervisedCallsHaveDifferentFailureBehavior() = runTest {
        val started = currentTime
        val together = async { loadTogether({ delay(1_000); 3 }, { delay(1_000); 4 }) }
        advanceTimeBy(1_000); runCurrent()
        assertEquals(3 to 4, together.await())
        assertEquals(1_000, currentTime - started)
        val result = loadIndependently({ throw IOException("failed") }, { 7 })
        assertTrue(result.first.isFailure); assertEquals(7, result.second.getOrThrow())
    }
    @Test fun parentCancellationCancelsBothSupervisedChildren() = runTest {
        var cleaned = 0
        val parent = launch {
            loadIndependently(
                { try { awaitCancellation() } finally { cleaned++ } },
                { try { awaitCancellation() } finally { cleaned++ } },
            )
        }
        runCurrent()
        parent.cancelAndJoin()
        assertEquals(2, cleaned)
        assertTrue(parent.isCancelled)
    }
    @Test fun retriesTransientErrorsAndStopsAtLimit() = runTest {
        var calls = 0
        val source = flow { calls++; if (calls < 3) throw IOException("temporary"); emit(42) }
        source.retryTransient(2, 100).test {
            advanceTimeBy(200); runCurrent()
            assertEquals(42, awaitItem()); awaitComplete()
        }
        assertEquals(3, calls)
        flow<Int> { throw IOException("permanent") }.retryTransient(1, 0).test { assertEquals("permanent", awaitError().message) }
    }
    @Test fun debounceCoalescesAndDistinctSuppressesRepeatedTerms() = runTest {
        val terms = MutableSharedFlow<String>(extraBufferCapacity = 8)
        filteredSearchTerms(terms, 100).test {
            terms.emit(" p "); terms.emit(" pulse ")
            advanceTimeBy(101); runCurrent(); assertEquals("pulse", awaitItem())
            terms.emit("pulse"); advanceTimeBy(101); runCurrent(); expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }
    @Test fun sharedFlowStartsOneProducerForTwoCollectors() = runTest {
        var starts = 0
        var stops = 0
        val upstream = flow<Int> { starts++; emit(42); awaitCancellation() }.onCompletion { stops++ }
        val shared = shareLive(upstream, backgroundScope)
        turbineScope {
            val first = shared.testIn(backgroundScope)
            val second = shared.testIn(backgroundScope)
            runCurrent()
            assertEquals(42, first.awaitItem()); assertEquals(42, second.awaitItem())
            assertEquals(1, starts)
            first.cancelAndIgnoreRemainingEvents(); second.cancelAndIgnoreRemainingEvents()
            runCurrent(); assertEquals(1, stops)
        }
    }
    @Test fun supervisorReportsLaunchFailureWithoutCancellingSibling() = runTest {
        val errors = mutableListOf<Throwable>()
        val owner = SupervisedLearningScope(StandardTestDispatcher(testScheduler), errors::add)
        try {
            var completed = false
            owner.scope.launch { error("boom") }
            val sibling = owner.scope.launch { delay(100); completed = true }
            runCurrent(); advanceTimeBy(100); runCurrent()
            assertEquals("boom", errors.single().message)
            assertTrue(completed)
            sibling.cancelAndJoin()
        } finally { owner.close() }
    }
}
