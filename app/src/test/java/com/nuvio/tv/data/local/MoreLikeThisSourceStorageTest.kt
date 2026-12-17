package com.nuvio.tv.data.local

import org.junit.Assert.assertEquals
import org.junit.Test

class MoreLikeThisSourceStorageTest {
    @Test
    fun `unset value uses the Trakt default`() {
        assertEquals(
            MoreLikeThisSourcePreference.TRAKT,
            TraktSettingsDataStore.moreLikeThisSourceFromStorage(null)
        )
    }

    @Test
    fun `visible sources are kept`() {
        assertEquals(
            MoreLikeThisSourcePreference.TRAKT,
            TraktSettingsDataStore.moreLikeThisSourceFromStorage("TRAKT")
        )
        assertEquals(
            MoreLikeThisSourcePreference.TMDB,
            TraktSettingsDataStore.moreLikeThisSourceFromStorage("TMDB")
        )
    }

    @Test
    fun `stored Simkl or unknown values fall back to Trakt`() {
        assertEquals(
            MoreLikeThisSourcePreference.TRAKT,
            TraktSettingsDataStore.moreLikeThisSourceFromStorage("SIMKL")
        )
        assertEquals(
            MoreLikeThisSourcePreference.TRAKT,
            TraktSettingsDataStore.moreLikeThisSourceFromStorage("bogus")
        )
    }
}
