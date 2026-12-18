package com.nuvio.tv.ui.screens.onboarding

import com.nuvio.tv.data.local.AddonPreferences
import com.nuvio.tv.ui.screens.settings.TraktConnectionMode
import com.nuvio.tv.ui.screens.settings.TraktUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassOnboardingGateTest {

    private val defaults = AddonPreferences.DEFAULT_ADDON_URLS
    private val customAddon = "https://addon.example/abc123/manifest.json"

    @Test
    fun `Trakt can be skipped even while loading or polling until connected`() {
        val polling = TraktUiState(
            mode = TraktConnectionMode.AWAITING_APPROVAL,
            deviceUserCode = "ABCD",
            isPolling = true
        )
        assertTrue(polling.canSkipOnboarding)
        assertTrue(TraktUiState(isLoading = true).canSkipOnboarding)
        assertTrue(TraktUiState(credentialsConfigured = false).canSkipOnboarding)
        assertTrue(TraktUiState(errorMessage = "Expired").canSkipOnboarding)
        assertFalse(TraktUiState(mode = TraktConnectionMode.CONNECTED).canSkipOnboarding)
    }

    @Test
    fun `fresh install starts at the addon step`() {
        val hasCustom = hasNonDefaultAddon(defaults.toList(), defaults)
        assertEquals(
            GlassOnboardingDecision.Show(GlassOnboardingStep.ADDON),
            decideGlassOnboarding(
                completed = false,
                hasNonDefaultAddon = hasCustom,
                traktConnected = false,
                existingConfiguredInstall = false
            )
        )
    }

    @Test
    fun `non-default addon without completion resumes at trakt`() {
        val hasCustom = hasNonDefaultAddon(defaults.toList() + customAddon, defaults)
        assertEquals(
            GlassOnboardingDecision.Show(GlassOnboardingStep.TRAKT),
            decideGlassOnboarding(
                completed = false,
                hasNonDefaultAddon = hasCustom,
                traktConnected = false,
                existingConfiguredInstall = false
            )
        )
    }

    @Test
    fun `completed onboarding is skipped whatever else is stored`() {
        listOf(true, false).forEach { addon ->
            listOf(true, false).forEach { trakt ->
                listOf(true, false).forEach { configured ->
                    assertEquals(
                        GlassOnboardingDecision.Skip,
                        decideGlassOnboarding(
                            completed = true,
                            hasNonDefaultAddon = addon,
                            traktConnected = trakt,
                            existingConfiguredInstall = configured
                        )
                    )
                }
            }
        }
    }

    @Test
    fun `configured install with addon and trakt completes silently`() {
        assertEquals(
            GlassOnboardingDecision.CompleteSilently,
            decideGlassOnboarding(
                completed = false,
                hasNonDefaultAddon = true,
                traktConnected = true,
                existingConfiguredInstall = false
            )
        )
    }

    @Test
    fun `existing configured install with addon completes silently without trakt`() {
        assertEquals(
            GlassOnboardingDecision.CompleteSilently,
            decideGlassOnboarding(
                completed = false,
                hasNonDefaultAddon = true,
                traktConnected = false,
                existingConfiguredInstall = true
            )
        )
    }

    @Test
    fun `trakt alone without an addon still starts at the addon step`() {
        assertEquals(
            GlassOnboardingDecision.Show(GlassOnboardingStep.ADDON),
            decideGlassOnboarding(
                completed = false,
                hasNonDefaultAddon = false,
                traktConnected = true,
                existingConfiguredInstall = true
            )
        )
    }

    @Test
    fun `step advances to trakt once an addon is installed and never goes back`() {
        assertEquals(GlassOnboardingStep.ADDON, currentGlassOnboardingStep(GlassOnboardingStep.ADDON, hasNonDefaultAddon = false))
        assertEquals(GlassOnboardingStep.TRAKT, currentGlassOnboardingStep(GlassOnboardingStep.ADDON, hasNonDefaultAddon = true))
        assertEquals(GlassOnboardingStep.TRAKT, currentGlassOnboardingStep(GlassOnboardingStep.TRAKT, hasNonDefaultAddon = false))
    }

    @Test
    fun `default addons are recognised in any url form`() {
        val variants = listOf(
            "https://v3-cinemeta.strem.io/manifest.json",
            "https://V3-Cinemeta.strem.io/",
            " https://opensubtitles-v3.strem.io/manifest.json ",
            "https://opensubtitles-v3.strem.io"
        )
        assertFalse(hasNonDefaultAddon(variants, defaults))
        assertFalse(hasNonDefaultAddon(emptyList(), defaults))
    }

    @Test
    fun `any other addon counts as non-default`() {
        assertTrue(hasNonDefaultAddon(listOf(customAddon), defaults))
        assertTrue(hasNonDefaultAddon(listOf("https://v3-cinemeta.strem.io/catalog-only/manifest.json"), defaults))
    }
}
