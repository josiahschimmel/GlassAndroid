package com.nuvio.tv.ui.screens.home

internal const val HOME_STABLE_GATE_TIMEOUT_MS = 2_500L

internal fun canRevealHomeRows(
    layoutReady: Boolean,
    hasCatalogContent: Boolean,
    hasContinueWatching: Boolean,
    presentationReady: Boolean,
): Boolean = layoutReady && presentationReady && (hasCatalogContent || hasContinueWatching)
