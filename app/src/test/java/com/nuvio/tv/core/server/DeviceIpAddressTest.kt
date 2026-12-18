package com.nuvio.tv.core.server

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeviceIpAddressTest {
    private fun c(name: String, address: String) = LanAddressCandidate(name, address)

    @Test
    fun `ethernet LAN address wins over VPN and Wi-Fi Direct`() {
        val picked = pickLanIpv4(
            listOf(c("tun0", "10.8.0.2"), c("p2p0", "192.168.49.1"), c("eth0", "192.168.1.40"))
        )
        assertEquals("192.168.1.40", picked)
    }

    @Test
    fun `link-local, loopback and cellular are never picked`() {
        assertNull(pickLanIpv4(listOf(c("eth0", "169.254.10.2"), c("lo", "127.0.0.1"), c("rmnet0", "10.1.1.1"))))
    }

    @Test
    fun `private address preferred over public and physical over unknown`() {
        assertEquals("10.0.0.5", pickLanIpv4(listOf(c("eth0", "203.0.113.4"), c("eth1", "10.0.0.5"))))
        assertEquals("192.168.0.9", pickLanIpv4(listOf(c("br0", "192.168.0.8"), c("wlan0", "192.168.0.9"))))
        assertEquals("172.20.1.3", pickLanIpv4(listOf(c("eth0", "172.20.1.3"))))
    }

    @Test
    fun `nothing usable gives null`() {
        assertNull(pickLanIpv4(emptyList()))
        assertNull(pickLanIpv4(listOf(c("wg0", "192.168.5.2"))))
    }
}
