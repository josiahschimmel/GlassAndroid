package com.nuvio.tv.ui.screens.home

/** Keep a missing key pending while Home is still publishing partial presentations. */
internal inline fun <T> List<T>.homeFocusIndex(
    savedKey: String?,
    savedIndex: Int,
    allowFallback: Boolean,
    key: (T) -> String
): Int? {
    if (isEmpty()) return null
    if (!savedKey.isNullOrBlank()) {
        val match = indexOfFirst { key(it) == savedKey }
        if (match >= 0) return match
        if (!allowFallback) return null
    }
    return savedIndex.coerceIn(indices)
}

/** The removed Continue Watching row leads the presentation until its update arrives. */
internal inline fun <T> List<T>.firstRowAfterRemoval(
    removedKey: String,
    key: (T) -> String,
    hasItems: (T) -> Boolean
): Int? {
    if (any { key(it) == removedKey }) return null
    return indexOfFirst(hasItems).takeIf { it >= 0 }
}
