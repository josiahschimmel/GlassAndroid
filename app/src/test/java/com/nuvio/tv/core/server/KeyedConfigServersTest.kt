package com.nuvio.tv.core.server

import com.nuvio.tv.core.streams.StreamBadgeSettings
import fi.iki.elonen.NanoHTTPD
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyedConfigServersTest {
    private var pattern = "https://posters.example/secret-key/{id}"
    private val key = "ABCDEFGHJK"
    private val posters = CustomPosterConfigServer(
        currentPatternProvider = { pattern },
        onPatternChanged = { pattern = it },
        accessKey = key
    )

    private fun request(
        server: NanoHTTPD,
        path: String,
        queryKey: String?,
        cookieKey: String? = null,
        method: NanoHTTPD.Method = NanoHTTPD.Method.GET
    ): NanoHTTPD.Response {
        val session = mockk<NanoHTTPD.IHTTPSession>()
        every { session.method } returns method
        every { session.uri } returns path
        every { session.parameters } returns
            if (queryKey == null) emptyMap() else mapOf(ConfigServerAccess.QUERY_PARAM to listOf(queryKey))
        every { session.cookies.read(ConfigServerAccess.COOKIE_NAME) } returns cookieKey
        return server.serve(session)
    }

    @Test
    fun `poster pattern cannot be read or cleared without the key`() {
        for (wrong in listOf(null, "wrong")) {
            assertEquals(NanoHTTPD.Response.Status.FORBIDDEN, request(posters, "/api/pattern", wrong).status)
            assertEquals(
                NanoHTTPD.Response.Status.FORBIDDEN,
                request(posters, "/api/clear", wrong, method = NanoHTTPD.Method.POST).status
            )
        }
        assertTrue(pattern.isNotEmpty())
    }

    @Test
    fun `key works from the query or the cookie`() {
        assertEquals(NanoHTTPD.Response.Status.OK, request(posters, "/api/pattern", key).status)
        assertEquals(NanoHTTPD.Response.Status.OK, request(posters, "/api/pattern", null, cookieKey = key).status)
    }

    @Test
    fun `badge settings need the key`() {
        val badges = StreamBadgeConfigServer(
            currentSettingsProvider = { StreamBadgeSettings() },
            onSettingsChanged = {},
            accessKey = key
        )
        assertEquals(NanoHTTPD.Response.Status.FORBIDDEN, request(badges, "/api/settings", null).status)
        assertEquals(NanoHTTPD.Response.Status.OK, request(badges, "/api/settings", key).status)
    }

    @Test
    fun `keyed fetch is installed before the page script`() {
        val html = ConfigServerAccess.withKeyedFetch("<body><script>load()</script></body>")
        assertTrue(html.indexOf("window.fetch=") in 0 until html.indexOf("load()"))
        assertTrue(html.endsWith("<script>load()</script></body>"))
    }
}
