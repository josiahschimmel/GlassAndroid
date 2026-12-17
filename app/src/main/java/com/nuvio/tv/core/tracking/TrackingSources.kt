package com.nuvio.tv.core.tracking

import com.nuvio.tv.data.local.WatchProgressSource
import com.nuvio.tv.domain.model.LibrarySourceMode

val WatchProgressSource.providerId: TrackingProviderId?
    get() = when (this) {
        WatchProgressSource.TRAKT -> TrackingProviderId.TRAKT
        WatchProgressSource.SIMKL -> TrackingProviderId.SIMKL
        WatchProgressSource.MDBLIST -> TrackingProviderId.MDBLIST
        WatchProgressSource.NUVIO_SYNC -> null
    }

val LibrarySourceMode.providerId: TrackingProviderId?
    get() = when (this) {
        LibrarySourceMode.LOCAL -> null
        LibrarySourceMode.TRAKT -> TrackingProviderId.TRAKT
        LibrarySourceMode.SIMKL -> TrackingProviderId.SIMKL
        LibrarySourceMode.MDBLIST -> TrackingProviderId.MDBLIST
    }

fun effectiveWatchProgressSource(
    requestedSource: WatchProgressSource,
    isProviderAuthenticated: (TrackingProviderId) -> Boolean
): WatchProgressSource {
    val providerId = requestedSource.providerId ?: return WatchProgressSource.NUVIO_SYNC
    return requestedSource.takeIf { isProviderAuthenticated(providerId) } ?: WatchProgressSource.NUVIO_SYNC
}

fun effectiveLibrarySourceMode(
    requestedSource: LibrarySourceMode,
    isProviderAuthenticated: (TrackingProviderId) -> Boolean
): LibrarySourceMode {
    val providerId = requestedSource.providerId ?: return LibrarySourceMode.LOCAL
    return requestedSource.takeIf { isProviderAuthenticated(providerId) } ?: LibrarySourceMode.LOCAL
}

data class TrackingSourceSelection(
    val watchProgressSource: WatchProgressSource,
    val librarySourceMode: LibrarySourceMode
)

fun effectiveTrackingSourceSelection(
    requested: TrackingSourceSelection,
    connectedProviderIds: Set<TrackingProviderId>
): TrackingSourceSelection {
    return TrackingSourceSelection(
        watchProgressSource = effectiveWatchProgressSource(requested.watchProgressSource) {
            it in connectedProviderIds
        },
        librarySourceMode = effectiveLibrarySourceMode(requested.librarySourceMode) {
            it in connectedProviderIds
        }
    )
}

/**
 * Providers Glass hides from its UI. They are never offered as a Watch progress or Library
 * source, even if a session for one is somehow still stored.
 */
val GLASS_HIDDEN_TRACKING_PROVIDERS: Set<TrackingProviderId> =
    setOf(TrackingProviderId.SIMKL, TrackingProviderId.MDBLIST)

fun availableWatchProgressSources(
    connectedProviderIds: Set<TrackingProviderId>
): List<WatchProgressSource> = buildList {
    val offered = connectedProviderIds - GLASS_HIDDEN_TRACKING_PROVIDERS
    add(WatchProgressSource.NUVIO_SYNC)
    if (TrackingProviderId.TRAKT in offered) add(WatchProgressSource.TRAKT)
}

fun availableLibrarySourceModes(
    connectedProviderIds: Set<TrackingProviderId>
): List<LibrarySourceMode> = buildList {
    val offered = connectedProviderIds - GLASS_HIDDEN_TRACKING_PROVIDERS
    add(LibrarySourceMode.LOCAL)
    if (TrackingProviderId.TRAKT in offered) add(LibrarySourceMode.TRAKT)
}
