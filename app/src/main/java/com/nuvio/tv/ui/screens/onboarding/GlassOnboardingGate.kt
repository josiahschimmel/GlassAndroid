package com.nuvio.tv.ui.screens.onboarding

import java.util.Locale

/** The two steps of Glass's first-launch onboarding, in order. */
enum class GlassOnboardingStep {
    /** Install an addon (AIOStreams) by QR from a phone or by typing its URL. */
    ADDON,

    /** Connect Trakt with the device-code flow. */
    TRAKT
}

/** What startup should do about onboarding, decided once from what is already stored. */
sealed interface GlassOnboardingDecision {
    /** Onboarding already finished on this install. */
    data object Skip : GlassOnboardingDecision

    /**
     * An install that is already set up (a non-default addon plus Trakt, or a layout chosen before
     * Glass onboarding existed). Mark onboarding done without showing it, so app updates never
     * send a configured user back through setup.
     */
    data object CompleteSilently : GlassOnboardingDecision

    /** Show onboarding starting at [step]. */
    data class Show(val step: GlassOnboardingStep) : GlassOnboardingDecision
}

/**
 * @param completed the stored `glass_onboarding_completed` flag.
 * @param hasNonDefaultAddon an addon other than the defaults (Cinemeta, OpenSubtitles) is installed.
 * @param traktConnected Trakt is signed in.
 * @param existingConfiguredInstall the install was configured before Glass onboarding existed
 *   (it already has a chosen home layout). Glass onboarding only chooses the layout when it finishes,
 *   so this is false for an install that is part-way through it.
 */
fun decideGlassOnboarding(
    completed: Boolean,
    hasNonDefaultAddon: Boolean,
    traktConnected: Boolean,
    existingConfiguredInstall: Boolean
): GlassOnboardingDecision = when {
    completed -> GlassOnboardingDecision.Skip
    hasNonDefaultAddon && (traktConnected || existingConfiguredInstall) -> GlassOnboardingDecision.CompleteSilently
    // Relaunched part-way through: the addon step is already done.
    hasNonDefaultAddon -> GlassOnboardingDecision.Show(GlassOnboardingStep.TRAKT)
    else -> GlassOnboardingDecision.Show(GlassOnboardingStep.ADDON)
}

/**
 * The step to show while onboarding is on screen. Moves from the addon step to Trakt as soon as a
 * non-default addon is installed, and never moves back.
 */
fun currentGlassOnboardingStep(
    current: GlassOnboardingStep,
    hasNonDefaultAddon: Boolean
): GlassOnboardingStep = when {
    current == GlassOnboardingStep.TRAKT -> GlassOnboardingStep.TRAKT
    hasNonDefaultAddon -> GlassOnboardingStep.TRAKT
    else -> GlassOnboardingStep.ADDON
}

/** True when [installedUrls] holds any addon that is not one of [defaultUrls]. */
fun hasNonDefaultAddon(installedUrls: Collection<String>, defaultUrls: Set<String>): Boolean {
    val defaults = defaultUrls.mapTo(HashSet()) { normalizeAddonUrlForGate(it) }
    return installedUrls.any { url ->
        val normalized = normalizeAddonUrlForGate(url)
        normalized.isNotEmpty() && normalized !in defaults
    }
}

/** Compares addon URLs loosely: case, trailing slashes and a trailing `/manifest.json` are ignored. */
internal fun normalizeAddonUrlForGate(url: String): String {
    var value = url.trim()
    val queryStart = value.indexOf('?')
    val query = if (queryStart >= 0) value.substring(queryStart) else ""
    value = if (queryStart >= 0) value.substring(0, queryStart) else value
    value = value.trimEnd('/')
    if (value.endsWith("/manifest.json", ignoreCase = true)) {
        value = value.dropLast("/manifest.json".length).trimEnd('/')
    }
    return value.lowercase(Locale.ROOT) + query
}
