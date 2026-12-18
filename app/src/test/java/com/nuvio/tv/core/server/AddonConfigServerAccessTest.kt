package com.nuvio.tv.core.server

import fi.iki.elonen.NanoHTTPD
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AddonConfigServerAccessTest {
    private val key = "ABCDEFGHJK"
    private val server = AddonConfigServer(
        context = mockk { every { getString(any()) } returns "Scan again" },
        webConfigMode = AddonWebConfigMode.FULL,
        currentPageStateProvider = { PageState(emptyList(), emptyList()) },
        onChangeProposed = {},
        logoProvider = { byteArrayOf(1) },
        accessKey = key
    )

    private fun get(path: String, queryKey: String, cookieKey: String? = null): NanoHTTPD.Response {
        val session = mockk<NanoHTTPD.IHTTPSession>()
        every { session.method } returns NanoHTTPD.Method.GET
        every { session.uri } returns path
        every { session.parameters } returns mapOf("k" to listOf(queryKey))
        every { session.cookies.read(ConfigServerAccess.COOKIE_NAME) } returns cookieKey
        return server.serve(session)
    }

    @Test
    fun `public logo never sets a cookie even with a valid key`() {
        for (query in listOf("wrong", key)) {
            val response = get("/logo.png", query)
            assertEquals(NanoHTTPD.Response.Status.OK, response.status)
            assertNull(response.getHeader("Set-Cookie"))
        }
    }

    @Test
    fun `valid query on protected path sets cookie only when needed`() {
        val response = get("/api/addons", key)
        assertEquals(NanoHTTPD.Response.Status.OK, response.status)
        assertEquals(ConfigServerAccess.cookieHeader(key), response.getHeader("Set-Cookie"))
        assertNull(get("/api/addons", key, key).getHeader("Set-Cookie"))
    }

    @Test
    fun `wrong key on protected path is forbidden without a cookie`() {
        val response = get("/api/addons", "wrong")
        assertEquals(NanoHTTPD.Response.Status.FORBIDDEN, response.status)
        assertNull(response.getHeader("Set-Cookie"))
    }
}
