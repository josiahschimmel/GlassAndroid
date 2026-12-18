package com.nuvio.tv.core.server

import android.content.Context
import android.net.wifi.WifiManager
import java.net.Inet4Address
import java.net.NetworkInterface

object DeviceIpAddress {

    /** The TV's LAN IPv4 address that a phone on the same network can reach, or null. */
    fun get(context: Context): String? {
        // Wi-Fi first. Ethernet-only boxes may have no Wi-Fi service at all (null, not a crash).
        val wifiIp = runCatching {
            val wifiManager = context.applicationContext
                .getSystemService(Context.WIFI_SERVICE) as? WifiManager
            @Suppress("DEPRECATION")
            wifiManager?.connectionInfo?.ipAddress ?: 0
        }.getOrDefault(0)
        if (wifiIp != 0) {
            return formatIp(wifiIp)
        }

        // Fallback for Ethernet and other links.
        val candidates = runCatching {
            NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
                .filter { iface -> runCatching { iface.isUp && !iface.isLoopback }.getOrDefault(false) }
                .flatMap { iface ->
                    iface.inetAddresses.toList()
                        .filterIsInstance<Inet4Address>()
                        .mapNotNull { address -> address.hostAddress?.let { LanAddressCandidate(iface.name, it) } }
                }
        }.getOrDefault(emptyList())
        return pickLanIpv4(candidates)
    }

    private fun formatIp(ip: Int): String {
        return "${ip and 0xFF}.${ip shr 8 and 0xFF}.${ip shr 16 and 0xFF}.${ip shr 24 and 0xFF}"
    }
}

internal data class LanAddressCandidate(val interfaceName: String, val address: String)

// VPN tunnels, Wi-Fi Direct (Miracast), cellular, bridges and other virtual links a phone on
// the home network can't reach the TV through.
private val nonLanInterfacePrefixes = listOf(
    "tun", "tap", "ppp", "p2p", "rmnet", "ccmni", "dummy", "docker", "veth", "virbr", "ipsec", "wg"
)

/**
 * Picks the address a phone on the same LAN is most likely to reach: never loopback, link-local
 * (169.254.x) or a VPN / Wi-Fi Direct / cellular interface; private (RFC 1918) addresses on
 * eth / wlan first.
 */
internal fun pickLanIpv4(candidates: List<LanAddressCandidate>): String? {
    val usable = candidates.filter { candidate ->
        val name = candidate.interfaceName.lowercase()
        val octets = candidate.address.split('.').mapNotNull { it.toIntOrNull() }
        octets.size == 4 &&
            octets[0] != 127 &&
            !(octets[0] == 169 && octets[1] == 254) &&
            !(octets[0] == 0) &&
            nonLanInterfacePrefixes.none { name.startsWith(it) }
    }
    fun isPrivate(address: String): Boolean {
        val o = address.split('.').map { it.toInt() }
        return o[0] == 10 || (o[0] == 172 && o[1] in 16..31) || (o[0] == 192 && o[1] == 168)
    }
    fun isPhysical(name: String): Boolean = name.lowercase().let { it.startsWith("eth") || it.startsWith("wlan") }
    return usable.sortedWith(
        compareByDescending<LanAddressCandidate> { isPrivate(it.address) }
            .thenByDescending { isPhysical(it.interfaceName) }
    ).firstOrNull()?.address
}
