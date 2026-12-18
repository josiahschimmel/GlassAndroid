package com.nuvio.tv.ui.screens.player

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioPreferenceTest {
    private val defaultDts = Format.Builder()
        .setSampleMimeType(MimeTypes.AUDIO_DTS_HD)
        .setLanguage("en")
        .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
        .build()
    private val dolby = Format.Builder()
        .setSampleMimeType(MimeTypes.AUDIO_E_AC3)
        .setLanguage("en")
        .build()

    @Test
    fun preferAtmosThenEac3ThenAc3OverDefaultDtsAndTrueHd() {
        listOf(MimeTypes.AUDIO_DTS, MimeTypes.AUDIO_DTS_HD, MimeTypes.AUDIO_DTS_X,
            MimeTypes.AUDIO_DTS_EXPRESS, MimeTypes.AUDIO_TRUEHD).forEach {
            assertTrue(isDtsOrTrueHd(it))
        }
        assertFalse(isDtsOrTrueHd(MimeTypes.AUDIO_AAC))
        assertFalse(isDtsOrTrueHd(MimeTypes.AUDIO_E_AC3))
        val ordered = listOf(MimeTypes.AUDIO_E_AC3_JOC, MimeTypes.AUDIO_E_AC3, MimeTypes.AUDIO_AC3)
        val ranks = ordered.map { dolbyAudioRank(defaultDts, dolby.buildUpon().setSampleMimeType(it).build()) }
        assertTrue(ranks[0] < ranks[1] && ranks[1] < ranks[2])
        assertTrue(ranks[2] < dolbyAudioRank(defaultDts, defaultDts))
    }

    @Test
    fun doNotChangeLanguageRoleOrForcedSelection() {
        listOf(
            dolby.buildUpon().setLanguage("fr"),
            dolby.buildUpon().setRoleFlags(C.ROLE_FLAG_COMMENTARY),
            dolby.buildUpon().setLabel("Director commentary"),
            dolby.buildUpon().setSelectionFlags(C.SELECTION_FLAG_FORCED)
        ).forEach { assertEquals(Int.MAX_VALUE, dolbyAudioRank(defaultDts, it.build())) }
    }

    @Test
    fun dolbyPreferenceOnlyAppliesOnAmazon() {
        assertTrue(shouldPreferDolbyAudio("Amazon"))
        assertTrue(shouldPreferDolbyAudio("aMaZoN"))
        assertFalse(shouldPreferDolbyAudio("Google"))
        assertFalse(shouldPreferDolbyAudio("NVIDIA"))
        assertFalse(shouldPreferDolbyAudio(null))
    }

    @Test
    fun onlyAmazonDefaultRouteDropsAllDtsEncodings() {
        val kept = listOf(C.ENCODING_PCM_16BIT, C.ENCODING_AC3, C.ENCODING_E_AC3,
            C.ENCODING_E_AC3_JOC, C.ENCODING_AC4, C.ENCODING_DOLBY_TRUEHD)
        val all = kept + listOf(C.ENCODING_DTS, C.ENCODING_DTS_HD, C.ENCODING_DTS_UHD_P2)
        assertArrayEquals(kept.toIntArray(), filterAudioEncodings(all, "aMaZoN", false))
        assertArrayEquals(all.toIntArray(), filterAudioEncodings(all, "Amazon", true))
        assertArrayEquals(all.toIntArray(), filterAudioEncodings(all, "Google", false))
    }
}
