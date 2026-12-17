package com.nuvio.tv.core.util

import java.util.Locale

private const val MANIFEST_SUFFIX = "/manifest.json"

/**
 * Turns what a user typed (on the TV keyboard or the phone config page) into an addon base URL,
 * or null when it can't be one.
 *
 * - Whitespace anywhere is dropped (URLs never contain it; it comes from line-wrapped pastes).
 * - The scheme is matched case-insensitively: TV keyboards often capitalise the first letter,
 *   so `Https://…` and `Stremio://…` are accepted. `stremio://` becomes `https://`.
 * - A bare host (`addon.example/…`) gets `https://`.
 * - A trailing `/manifest.json` (any case, with or without trailing slashes) and trailing
 *   slashes are removed; a query string is kept.
 * - Nothing after the scheme is lower-cased: addon configs in the path are case-sensitive.
 */
fun normalizeAddonInstallUrl(input: String): String? {
    var value = input.filterNot { it.isWhitespace() }
    if (value.isEmpty()) return null

    val schemeEnd = value.indexOf("://")
    if (schemeEnd >= 0) {
        val scheme = value.substring(0, schemeEnd).lowercase(Locale.ROOT)
        val rest = value.substring(schemeEnd + 3)
        value = when (scheme) {
            "http", "https" -> "$scheme://$rest"
            "stremio" -> "https://$rest"
            else -> return null
        }
    } else {
        // No scheme: accept only something that looks like a host (has a dot before any path).
        val host = value.substringBefore('/').substringBefore('?')
        if (!host.contains('.') || host.startsWith('.') || host.contains(':') && host.substringBefore(':').isEmpty()) {
            return null
        }
        value = "https://$value"
    }
    if (value.substringAfter("://").substringBefore('/').substringBefore('?').isEmpty()) return null

    val queryStart = value.indexOf('?')
    var path = if (queryStart >= 0) value.substring(0, queryStart) else value
    val query = if (queryStart >= 0) value.substring(queryStart) else ""
    path = path.trimEnd('/')
    if (path.endsWith(MANIFEST_SUFFIX, ignoreCase = true)) {
        path = path.dropLast(MANIFEST_SUFFIX.length).trimEnd('/')
    }
    return path + query
}
