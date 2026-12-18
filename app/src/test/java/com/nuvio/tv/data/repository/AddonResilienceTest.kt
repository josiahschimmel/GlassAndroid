package com.nuvio.tv.data.repository

import com.nuvio.tv.data.mapper.toDomain
import com.nuvio.tv.data.remote.dto.StreamResponseDto
import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class AddonResilienceTest {
    @Test
    fun syncFoldsOnlySchemeAndHost() {
        val base = addonSyncIdentity("HTTPS://EXAMPLE.INVALID/One?q=A")
        assertEquals("https://example.invalid/One?q=A", base)
        assertNotEquals(base, addonSyncIdentity("https://example.invalid/one?q=A"))
        assertNotEquals(base, addonSyncIdentity("https://example.invalid/One?q=a"))
    }

    @Test
    fun malformedSubtitlesDoNotDiscardStreamsOrValidSiblings() {
        val response = Moshi.Builder().build().adapter(StreamResponseDto::class.java).fromJson(
            """
            {"streams":[
              {"url":"first","subtitles":[null,42,{},{"url":null,"lang":"en"},
                {"url":"missing-language"},{"url":"empty","lang":""},{"url":"  "},{"url":[],"lang":"en"},
                {"url":"valid","lang":"en","headers":{"Accept":"text/plain"}}]},
              {"url":"second"}
            ]}
            """.trimIndent()
        )
        val streams = response?.streams.orEmpty().map { it.toDomain("fixture", null) }
        assertEquals(listOf("first", "second"), streams.map { it.url })
        val subtitles = streams.first().subtitles
        assertEquals(listOf("missing-language", "empty", "valid"), subtitles.map { it.url })
        assertEquals(listOf("Unknown", "Unknown", "en"), subtitles.map { it.lang })
        val subtitle = subtitles.last()
        assertEquals("valid", subtitle.url)
        assertEquals("text/plain", subtitle.headers?.get("Accept"))
    }
}
