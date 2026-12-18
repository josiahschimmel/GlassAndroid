package com.nuvio.tv.core.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AddonInstallUrlTest {
    private val base = "https://addon.example/CaseSensitiveConfig_123"

    @Test
    fun `common forms all normalise to the base url`() {
        listOf(
            "$base/manifest.json",
            "$base/manifest.json/",
            "$base/",
            "  $base/manifest.json  ",
            "Https://addon.example/CaseSensitiveConfig_123/manifest.json",
            "HTTPS://addon.example/CaseSensitiveConfig_123",
            "stremio://addon.example/CaseSensitiveConfig_123/manifest.json",
            "Stremio://addon.example/CaseSensitiveConfig_123/Manifest.json",
            "addon.example/CaseSensitiveConfig_123/manifest.json",
            "https://addon.example/CaseSensitive\nConfig_123/manifest.json"
        ).forEach { input ->
            assertEquals(input, base, normalizeAddonInstallUrl(input))
        }
    }

    @Test
    fun `path case and query are kept`() {
        assertEquals(
            "https://addon.example/AbC/xYz?token=Q1",
            normalizeAddonInstallUrl("https://addon.example/AbC/xYz/manifest.json?token=Q1")
        )
        assertEquals("http://192.168.1.5:7000", normalizeAddonInstallUrl("http://192.168.1.5:7000/manifest.json"))
    }

    @Test
    fun `is idempotent`() {
        val once = normalizeAddonInstallUrl("Stremio://addon.example/Cfg/manifest.json")!!
        assertEquals(once, normalizeAddonInstallUrl(once))
        assertEquals("https://v3-cinemeta.strem.io", normalizeAddonInstallUrl("https://v3-cinemeta.strem.io"))
    }

    @Test
    fun `rejects things that are not addon urls`() {
        assertNull(normalizeAddonInstallUrl(""))
        assertNull(normalizeAddonInstallUrl("   "))
        assertNull(normalizeAddonInstallUrl("ftp://addon.example/x"))
        assertNull(normalizeAddonInstallUrl("javascript://alert(1)"))
        assertNull(normalizeAddonInstallUrl("not a url"))
        assertNull(normalizeAddonInstallUrl("https://"))
        assertNull(normalizeAddonInstallUrl("https:///manifest.json"))
    }
}
