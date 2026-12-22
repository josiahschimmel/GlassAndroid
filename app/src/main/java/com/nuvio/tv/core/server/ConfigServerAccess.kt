package com.nuvio.tv.core.server

import fi.iki.elonen.NanoHTTPD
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

    /** Runs [route] only for requests carrying [expectedKey], and remembers the key in a cookie. */
    fun serve(
        session: NanoHTTPD.IHTTPSession,
        expectedKey: String,
        forbiddenMessage: () -> String,
        route: () -> NanoHTTPD.Response
    ): NanoHTTPD.Response {
        val queryKey = session.parameters[QUERY_PARAM]?.firstOrNull()
        val cookieKey = runCatching { session.cookies.read(COOKIE_NAME) }.getOrNull()
        val isPublic = isPublicPath(session.uri)
        if (!isPublic && !isAuthorized(expectedKey, queryKey, cookieKey)) {
            return NanoHTTPD.newFixedLengthResponse(
                NanoHTTPD.Response.Status.FORBIDDEN,
                NanoHTTPD.MIME_PLAINTEXT,
                forbiddenMessage()
            )
        }
        val response = route()
        if (!isPublic && isAuthorized(expectedKey, queryKey, null) && cookieKey != expectedKey) {
            response.addHeader("Set-Cookie", cookieHeader(expectedKey))
        }
        response.addHeader("Cache-Control", "no-store")
        return response
    }

    /**
     * Makes the page's own API calls repeat the key from its URL, for browsers that block cookies.
     * Only same-origin paths get it, never other hosts.
     */
    fun withKeyedFetch(html: String): String = html.replaceFirst("<script>", KEYED_FETCH_SCRIPT + "<script>")

    private const val KEYED_FETCH_SCRIPT = "<script>(function(){" +
        "var k=new URLSearchParams(window.location.search).get('k'),f=window.fetch;" +
        "if(k)window.fetch=function(u,o){" +
        "if(typeof u==='string'&&u.charAt(0)==='/'&&u.charAt(1)!=='/')" +
        "u+=(u.indexOf('?')>=0?'&':'?')+'k='+encodeURIComponent(k);" +
        "return f.call(window,u,o);};})();</script>\n"

    private fun constantTimeEquals(expected: String, actual: String?): Boolean {
        if (actual == null || actual.length != expected.length) return false
        var diff = 0
        for (i in expected.indices) diff = diff or (expected[i].code xor actual[i].code)
        return diff == 0
    }
}
