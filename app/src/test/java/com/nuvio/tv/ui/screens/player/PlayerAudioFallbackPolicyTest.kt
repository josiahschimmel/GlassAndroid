package com.nuvio.tv.ui.screens.player

import com.nuvio.tv.ui.screens.player.PlayerAudioFallbackPolicy.Candidate
import com.nuvio.tv.ui.screens.player.PlayerAudioFallbackPolicy.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerAudioFallbackPolicyTest {

    // Mirrors the controller: safe audio, the alternate track and audio disabled are kept per stream
    // url, while forced PCM survives a player rebuild only when the step armed the rebuild for it.
    private fun ladder(audioFailureConfirmed: Boolean): List<Step> {
        var safeAudio = false
        var pcmForced = false
        var alternateTried = false
        var audioDisabled = false
        val steps = mutableListOf<Step>()

        while (steps.size < 10) {
            val step = PlayerAudioFallbackPolicy.nextStep(
                safeAudio, pcmForced, alternateTried, audioDisabled, audioFailureConfirmed
            ) ?: break
            var pcmRebuildArmed = false
            when (step) {
                Step.SAFE_AUDIO -> safeAudio = true
                Step.FORCE_PCM -> pcmRebuildArmed = true
                Step.ALTERNATE_TRACK -> alternateTried = true
                Step.DISABLE_AUDIO -> {
                    audioDisabled = true
                    pcmRebuildArmed = true
                }
            }
            steps += step
            // The alternate track reuses the player; every other step rebuilds it.
            if (step != Step.ALTERNATE_TRACK) pcmForced = pcmRebuildArmed
            if (step == Step.FORCE_PCM) assertTrue(pcmForced)
        }
        return steps
    }

    @Test
    fun `a confirmed audio failure tries another track before giving up sound`() {
        assertEquals(
            listOf(Step.SAFE_AUDIO, Step.FORCE_PCM, Step.ALTERNATE_TRACK, Step.DISABLE_AUDIO),
            ladder(audioFailureConfirmed = true)
        )
    }

    @Test
    fun `a failure not known to be audio never changes track or drops sound`() {
        assertEquals(listOf(Step.SAFE_AUDIO, Step.FORCE_PCM), ladder(audioFailureConfirmed = false))
    }

    private fun track(
        mime: String?,
        language: String? = "en",
        channels: Int = 6,
        supported: Boolean = true,
        selected: Boolean = false,
        commentary: Boolean = false
    ) = Candidate(language, mime, channels, supported, selected, commentary)

    @Test
    fun `picks the fullest playable track in the same language and another format`() {
        val tracks = listOf(
            track("audio/vnd.dts.hd", channels = 8, selected = true),
            track("audio/vnd.dts.hd"),
            track("audio/ac3", language = "fr"),
            track("audio/mp4a-latm", channels = 2),
            track("audio/ac3"),
            track("audio/eac3", channels = 8, supported = false),
            track("audio/eac3", channels = 8, commentary = true)
        )
        assertEquals(4, PlayerAudioFallbackPolicy.alternateTrackIndex(tracks))
    }

    @Test
    fun `no alternate when nothing fits or the failing track is unknown`() {
        assertNull(
            PlayerAudioFallbackPolicy.alternateTrackIndex(
                listOf(track("audio/ac3", selected = true), track("audio/eac3", language = "fr"))
            )
        )
        assertNull(PlayerAudioFallbackPolicy.alternateTrackIndex(listOf(track("audio/ac3"), track("audio/eac3"))))
    }
}
