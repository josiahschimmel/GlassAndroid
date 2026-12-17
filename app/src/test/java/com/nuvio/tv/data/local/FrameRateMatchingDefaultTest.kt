package com.nuvio.tv.data.local

import org.junit.Assert.assertEquals
import org.junit.Test

class FrameRateMatchingDefaultTest {
    @Test
    fun `fresh install defaults to start and stop`() {
        assertEquals(FrameRateMatchingMode.START_STOP, DEFAULT_FRAME_RATE_MATCHING_MODE)
        assertEquals(FrameRateMatchingMode.START_STOP, PlayerSettings().frameRateMatchingMode)
        assertEquals(
            FrameRateMatchingMode.START_STOP,
            resolveFrameRateMatchingMode(stored = null, legacyEnabled = null)
        )
    }

    @Test
    fun `saved mode is kept`() {
        FrameRateMatchingMode.entries.forEach { mode ->
            assertEquals(mode, resolveFrameRateMatchingMode(stored = mode.name, legacyEnabled = null))
            assertEquals(mode, resolveFrameRateMatchingMode(stored = mode.name, legacyEnabled = true))
            assertEquals(mode, resolveFrameRateMatchingMode(stored = mode.name, legacyEnabled = false))
        }
    }

    @Test
    fun `legacy on-off flag is kept when no mode is saved`() {
        assertEquals(
            FrameRateMatchingMode.OFF,
            resolveFrameRateMatchingMode(stored = null, legacyEnabled = false)
        )
        assertEquals(
            FrameRateMatchingMode.START_STOP,
            resolveFrameRateMatchingMode(stored = null, legacyEnabled = true)
        )
    }
}
