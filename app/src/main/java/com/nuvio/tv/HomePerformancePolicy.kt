package com.nuvio.tv

internal class HomePerformancePolicy(
    val totalRamBytes: Long,
    isLowRamDevice: Boolean,
    is64Bit: Boolean,
) {
    val lowRam = isLowRamDevice || totalRamBytes in 1L..(2L * 1024 * 1024 * 1024)
    // Respect a known physical size even when the vendor sets the low-RAM flag.
    val trimForPlayback = lowRam && totalRamBytes <= 2L * 1024 * 1024 * 1024
    val allowSidebarBlur = !lowRam && is64Bit
    val decodeParallelism = if (lowRam) 2 else 4
    val imageRequests = if (lowRam) 12 else 32
    val imageRequestsPerHost = if (lowRam) 6 else 16
}
