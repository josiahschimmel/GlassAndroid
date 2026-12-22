package com.nuvio.tv.updater

import com.nuvio.tv.data.remote.dto.GitHubAssetDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AbiSelectorTest {
    private val stick = listOf("armeabi-v7a", "armeabi")

    private fun pick(vararg names: String) = AbiSelector.chooseBestApkAsset(
        names.map { GitHubAssetDto(name = it, browserDownloadUrl = "https://example.com/$it") },
        supportedAbis = stick
    )?.name

    @Test
    fun `waits when only another ABI has been uploaded so far`() {
        assertNull(pick("glass-0.7.6-arm64-v8a.apk"))
        assertNull(pick("notes.txt"))
    }

    @Test
    fun `prefers the matching ABI over universal`() {
        assertEquals(
            "glass-0.7.6-armeabi-v7a.apk",
            pick("glass-0.7.6-arm64-v8a.apk", "glass-0.7.6-universal.apk", "glass-0.7.6-armeabi-v7a.apk")
        )
    }

    @Test
    fun `falls back to universal, then to an APK that names no ABI`() {
        assertEquals("glass-0.7.6-universal.apk", pick("glass-0.7.6-arm64-v8a.apk", "glass-0.7.6-universal.apk"))
        assertEquals("glass.apk", pick("glass-0.7.6-arm64-v8a.apk", "glass.apk"))
    }
}
