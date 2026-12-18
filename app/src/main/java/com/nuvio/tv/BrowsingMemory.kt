package com.nuvio.tv

import android.content.ComponentCallbacks2
import java.util.concurrent.CopyOnWriteArraySet
import javax.inject.Inject
import javax.inject.Singleton

// Register only already-created services. A trim callback must not initialize network clients.
@Singleton
class BrowsingMemory @Inject constructor() {
    private val listeners = CopyOnWriteArraySet<(Boolean) -> Unit>()

    internal fun register(onTrim: (playback: Boolean) -> Unit): AutoCloseable {
        listeners.add(onTrim)
        return AutoCloseable { listeners.remove(onTrim) }
    }

    internal fun trim(playback: Boolean) {
        listeners.forEach { it(playback) }
    }
}

@Suppress("DEPRECATION")
internal fun shouldTrimBrowsingMemory(level: Int) =
    level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW
