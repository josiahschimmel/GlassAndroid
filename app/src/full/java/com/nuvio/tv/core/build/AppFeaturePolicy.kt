package com.nuvio.tv.core.build

object AppFeaturePolicy {
    // Glass: CloudStream plugins hidden.
    val pluginsEnabled: Boolean = false
    // Glass: updates come only from josiahschimmel/GlassAndroid GitHub Releases (BuildConfig.GITHUB_OWNER/REPO).
    val inAppUpdatesEnabled: Boolean = true
    val inAppTrailerPlaybackEnabled: Boolean = true
    val externalTrailerPlaybackEnabled: Boolean = true
    // Glass: hide the Nuvio Supporters/membership entry.
    val supportNuvioEnabled: Boolean = false
    val trailerPlaybackMode: TrailerPlaybackMode = TrailerPlaybackMode.IN_APP
    val imdbRatingLogoEnabled: Boolean = true
}
