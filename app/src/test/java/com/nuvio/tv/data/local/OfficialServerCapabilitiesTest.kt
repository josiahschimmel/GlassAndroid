package com.nuvio.tv.data.local

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfficialServerCapabilitiesTest {
    @Test
    fun `blank backend advertises no remote features`() {
        listOf("" to "", "https://backend.example" to "", "" to "anon-key", " " to " ").forEach { (url, key) ->
            val caps = officialServerCapabilities(url, key)
            assertFalse("$url/$key", caps.watchParty)
            assertFalse("$url/$key", caps.tvLogin)
            assertFalse("$url/$key", caps.emailPasswordAuth)
        }
    }

    @Test
    fun `configured backend advertises TV login and Watch Party`() {
        val caps = officialServerCapabilities("https://backend.example", "anon-key")
        assertTrue(caps.watchParty)
        assertTrue(caps.tvLogin)
        assertFalse(caps.emailPasswordAuth)
    }
}
