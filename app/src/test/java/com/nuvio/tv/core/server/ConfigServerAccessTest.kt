package com.nuvio.tv.core.server

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigServerAccessTest {
    @Test
    fun `keys are random, readable and long enough`() {
        val keys = (1..200).map { ConfigServerAccess.newKey() }.toSet()
        assertEquals(200, keys.size)
        keys.forEach { key ->
            assertEquals(10, key.length)
            assertTrue(key, key.none { it in "01OIL" })
        }
    }

    @Test
    fun `query key or cookie key authorises, anything else does not`() {
        val key = "ABCDEFGHJK"
        assertTrue(ConfigServerAccess.isAuthorized(key, queryKey = key, cookieKey = null))
        assertTrue(ConfigServerAccess.isAuthorized(key, queryKey = null, cookieKey = key))
        assertFalse(ConfigServerAccess.isAuthorized(key, queryKey = null, cookieKey = null))
        assertFalse(ConfigServerAccess.isAuthorized(key, queryKey = "ABCDEFGHJX", cookieKey = "WRONG"))
        assertFalse(ConfigServerAccess.isAuthorized(key, queryKey = "", cookieKey = ""))
        assertFalse(ConfigServerAccess.isAuthorized(key, queryKey = "ABCDEFGHJ", cookieKey = null))
    }

    @Test
    fun `only the logo is public`() {
        assertTrue(ConfigServerAccess.isPublicPath("/logo.png"))
        listOf("/", "/api/state", "/api/addons", "/api/status/x").forEach {
            assertFalse(it, ConfigServerAccess.isPublicPath(it))
        }
    }

    @Test
    fun `cookie is HttpOnly and SameSite strict`() {
        val header = ConfigServerAccess.cookieHeader("ABCDEFGHJK")
        assertTrue(header.startsWith("glass_cfg=ABCDEFGHJK;"))
        assertTrue(header.contains("HttpOnly"))
        assertTrue(header.contains("SameSite=Strict"))
        assertNotEquals(ConfigServerAccess.newKey(), ConfigServerAccess.newKey())
    }
}
