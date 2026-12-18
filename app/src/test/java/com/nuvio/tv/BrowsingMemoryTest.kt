package com.nuvio.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowsingMemoryTest {
    @Test fun trimStartsAtRunningLowAndIncludesBackgroundLevels() {
        assertFalse(shouldTrimBrowsingMemory(5)) // RUNNING_MODERATE
        for (level in listOf(10, 15, 20, 40, 60, 80, 100)) {
            assertTrue("trim level $level", shouldTrimBrowsingMemory(level))
        }
    }

    @Test fun playbackRespectsPhysicalLimitEvenWithVendorFlag() {
        val limit = 2L * 1024 * 1024 * 1024
        assertTrue(HomePerformancePolicy(limit, false, false).trimForPlayback)
        assertTrue(HomePerformancePolicy(0, true, true).trimForPlayback)
        assertFalse(HomePerformancePolicy(0, false, false).trimForPlayback)
        assertFalse(HomePerformancePolicy(limit + 1, true, false).trimForPlayback)
    }

    @Test fun closedRegistrationStopsReceivingTrims() {
        val memory = BrowsingMemory()
        val calls = mutableListOf<Boolean>()
        val registration = memory.register { calls.add(it) }
        memory.trim(playback = false)
        memory.trim(playback = true)
        registration.close()
        memory.trim(playback = true)
        assertEquals(listOf(false, true), calls)
    }
}
