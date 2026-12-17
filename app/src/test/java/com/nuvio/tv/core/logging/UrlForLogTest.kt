package com.nuvio.tv.core.logging

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class UrlForLogTest {
    @Test
    fun `addon config in the path is never logged`() {
        val url = "https://addon.example/c0nf1g-b64-with-debrid-key/manifest.json"
        val logged = url.urlForLog()
        assertEquals("https://addon.example/…", logged)
        assertFalse(logged.contains("c0nf1g"))
    }

    @Test
    fun `query tokens and user info are never logged`() {
        assertEquals("https://cdn.example/…", "https://cdn.example/v.mkv?token=secret".urlForLog())
        assertEquals("https://cdn.example/…", "https://cdn.example?token=secret".urlForLog())
        assertEquals("https://host.example/…", "https://user:pass@host.example/x".urlForLog())
        assertEquals("http://127.0.0.1:8090/…", "http://127.0.0.1:8090/stream/0".urlForLog())
    }

    @Test
    fun `bare hosts and odd values`() {
        assertEquals("https://host.example", "https://host.example/".urlForLog())
        assertEquals("(null)", (null as String?).urlForLog())
        assertEquals("(blank)", " ".urlForLog())
        assertEquals("(redacted)", "not a url with secret".urlForLog())
    }
}
