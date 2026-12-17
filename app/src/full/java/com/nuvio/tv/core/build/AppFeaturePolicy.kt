package com.nuvio.tv.core.build

object AppFeaturePolicy {
    // Glass: CloudStream plugins hidden.
    val pluginsEnabled: Boolean = false
    // Glass: the upstream updater pulled NuvioMedia/NuvioTV releases. Off until Glass ships its own.
    val inAppUpdatesEnabled: Boolean = false
    val inAppTrailerPlaybackEnabled: Boolean = true
    val externalTrailerPlaybackEnabled: Boolean = true
    // Glass: hide the Nuvio Supporters/membership entry.
    val supportNuvioEnabled: Boolean = false
    val trailerPlaybackMode: TrailerPlaybackMode = TrailerPlaybackMode.IN_APP
    val imdbRatingLogoEnabled: Boolean = true
}
