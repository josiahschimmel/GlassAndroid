package com.nuvio.tv.core.tmdb

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedRequestTest {
    @Test
    fun `completed owner hands its value to waiters`() = runTest {
        val owner = CompletableDeferred<Int?>()
        owner.complete(42)
        assertEquals(SharedAwait.Value(42), owner.awaitShared())
    }

    @Test
    fun `cancelled owner leaves an active waiter free to retry`() = runTest {
        val owner = CompletableDeferred<Int?>()
        val waiter = async { owner.awaitShared() }
        yield()
        owner.cancel(CancellationException("prefetch scrolled away"))
        assertEquals(SharedAwait.Abandoned, waiter.await())
    }

    @Test
    fun `waiter's own cancellation still propagates`() = runTest {
        val owner = CompletableDeferred<Int?>()
        var finishedNormally = false
        val job = launch {
            owner.awaitShared()
            finishedNormally = true
        }
        yield()
        job.cancel()
        job.join()
        assertTrue(job.isCancelled)
        assertEquals(false, finishedNormally)
    }
}
