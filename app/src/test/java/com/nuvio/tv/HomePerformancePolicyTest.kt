package com.nuvio.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomePerformancePolicyTest {
    private val twoGiB = 2L * 1024 * 1024 * 1024

    @Test fun physicalRamLimitIsInclusive() {
        for (ram in listOf(twoGiB / 2, twoGiB)) {
            val policy = HomePerformancePolicy(ram, isLowRamDevice = false, is64Bit = true)
            assertTrue(policy.lowRam)
            assertFalse(policy.allowSidebarBlur)
            assertEquals(2, policy.decodeParallelism)
            assertEquals(12, policy.imageRequests)
            assertEquals(6, policy.imageRequestsPerHost)
        }
    }

    @Test fun larger64BitDeviceKeepsDefaults() {
        val policy = HomePerformancePolicy(twoGiB + 1, isLowRamDevice = false, is64Bit = true)
        assertFalse(policy.lowRam)
        assertTrue(policy.allowSidebarBlur)
        assertEquals(4, policy.decodeParallelism)
        assertEquals(32, policy.imageRequests)
        assertEquals(16, policy.imageRequestsPerHost)
    }

    @Test fun lowRamFlagWorksEvenWhenTotalIsUnknown() {
        assertTrue(HomePerformancePolicy(0, isLowRamDevice = true, is64Bit = true).lowRam)
        assertFalse(HomePerformancePolicy(0, isLowRamDevice = false, is64Bit = true).lowRam)
    }

    @Test fun bitnessAloneOnlyDisablesSidebarBlur() {
        val policy = HomePerformancePolicy(twoGiB * 2, isLowRamDevice = false, is64Bit = false)
        assertFalse(policy.allowSidebarBlur)
        assertFalse(policy.lowRam)
    }
}
