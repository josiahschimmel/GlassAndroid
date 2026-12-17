package com.nuvio.tv.core.server

import java.security.SecureRandom

/**
 * Per-session access key for the LAN config page. The QR code (and the URL shown under it)
 * carries `?k=<key>`; opening it sets an HttpOnly, SameSite=Strict cookie, and every API call
 * must present that cookie. Without it, anything else on the network could read the installed
 * addon URLs (AIOStreams configs embed debrid keys) while the QR overlay is open.
 */
internal object ConfigServerAccess {
    const val QUERY_PARAM = "k"
    const val COOKIE_NAME = "glass_cfg"

    // No 0/O/1/I/L so the key is easy to read off the TV if typed by hand.
    private const val ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
    private const val KEY_LENGTH = 10 // ~49 bits; the server only lives while the QR is open.
    private val random = SecureRandom()

    fun newKey(): String = buildString(KEY_LENGTH) {
        repeat(KEY_LENGTH) { append(ALPHABET[random.nextInt(ALPHABET.length)]) }
    }

    /** Paths anyone may load: the logo (shown before the page script runs). */
    fun isPublicPath(uri: String): Boolean = uri == "/logo.png"

    fun isAuthorized(expectedKey: String, queryKey: String?, cookieKey: String?): Boolean =
        constantTimeEquals(expectedKey, queryKey) || constantTimeEquals(expectedKey, cookieKey)

    fun cookieHeader(key: String): String = "$COOKIE_NAME=$key; Path=/; HttpOnly; SameSite=Strict"

    private fun constantTimeEquals(expected: String, actual: String?): Boolean {
        if (actual == null || actual.length != expected.length) return false
        var diff = 0
        for (i in expected.indices) diff = diff or (expected[i].code xor actual[i].code)
        return diff == 0
    }
}
