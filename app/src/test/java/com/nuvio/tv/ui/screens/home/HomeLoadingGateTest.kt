package com.nuvio.tv.ui.screens.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLoadingGateTest {
    @Test fun eitherRowCanOpenHomeIndependently() {
        assertTrue(canRevealHomeRows(true, hasCatalogContent = true, hasContinueWatching = false, true))
        assertTrue(canRevealHomeRows(true, hasCatalogContent = false, hasContinueWatching = true, true))
    }

    @Test fun emptyOrUnpresentableRowsCannotReleaseEarly() {
        assertFalse(canRevealHomeRows(true, false, false, true))
        assertFalse(canRevealHomeRows(true, true, false, presentationReady = false))
        assertFalse(canRevealHomeRows(true, false, true, presentationReady = false))
        assertFalse(canRevealHomeRows(layoutReady = false, true, true, true))
        assertEquals(2_500L, HOME_STABLE_GATE_TIMEOUT_MS)
    }
}
