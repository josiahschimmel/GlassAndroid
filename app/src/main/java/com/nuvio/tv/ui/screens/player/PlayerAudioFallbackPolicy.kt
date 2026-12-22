package com.nuvio.tv.ui.screens.player

/**
 * Recovery ladder for audio failures that persist on the same stream: safe audio, then forced PCM
 * on top of it, then another track in the same language, then playback without sound (which the
 * viewer is told about). Returns null once no step is left, so the error moves on to the rest of the
 * recovery chain instead of rebuilding the player again.
 */
internal object PlayerAudioFallbackPolicy {

    enum class Step {
        SAFE_AUDIO,

        // The player rebuild clears forced PCM unless the rebuild is armed for it, so this step and
        // the last one must arm it, or the next failure lands on this step again.
        FORCE_PCM,
        ALTERNATE_TRACK,
        DISABLE_AUDIO
    }

    data class Candidate(
        val language: String?,
        val mimeType: String?,
        val channelCount: Int,
        val isSupported: Boolean,
        val isSelected: Boolean,
        val isCommentary: Boolean
    )

    /**
     * @param audioFailureConfirmed the error came from audio. Without that evidence the ladder stops
     *   before the steps that change what the viewer hears.
     */
    fun nextStep(
        safeAudioActive: Boolean,
        pcmForced: Boolean,
        alternateTrackTried: Boolean,
        audioDisabled: Boolean,
        audioFailureConfirmed: Boolean
    ): Step? = when {
        !safeAudioActive -> Step.SAFE_AUDIO
        !pcmForced -> Step.FORCE_PCM
        !audioFailureConfirmed -> null
        !alternateTrackTried && !audioDisabled -> Step.ALTERNATE_TRACK
        !audioDisabled -> Step.DISABLE_AUDIO
        else -> null
    }

    /** Index of the best playable track in the failing track's language but another format, if any. */
    fun alternateTrackIndex(tracks: List<Candidate>): Int? {
        val failing = tracks.firstOrNull { it.isSelected } ?: return null
        return tracks.withIndex()
            .filter { (_, track) ->
                !track.isSelected && track.isSupported && !track.isCommentary &&
                    track.language == failing.language &&
                    track.mimeType != null && track.mimeType != failing.mimeType
            }
            .maxByOrNull { it.value.channelCount }
            ?.index
    }
}
