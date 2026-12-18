package com.nuvio.tv.core.tmdb

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Outcome of waiting on another caller's in-flight request. */
internal sealed interface SharedAwait<out T> {
    data class Value<T>(val value: T) : SharedAwait<T>
    /** The caller that owned the request was cancelled; this waiter should retry on its own. */
    data object Abandoned : SharedAwait<Nothing>
}

/**
 * Awaits a request de-duplicated through an in-flight map. If its owner was cancelled (a Home
 * row prefetch scrolled away, say), [await] rethrows the owner's cancellation and would end this
 * still-active waiter silently. Report [SharedAwait.Abandoned] instead so the waiter can retry;
 * the waiter's own cancellation still propagates.
 */
internal suspend fun <T> Deferred<T>.awaitShared(): SharedAwait<T> = try {
    SharedAwait.Value(await())
} catch (e: CancellationException) {
    currentCoroutineContext().ensureActive()
    SharedAwait.Abandoned
}
