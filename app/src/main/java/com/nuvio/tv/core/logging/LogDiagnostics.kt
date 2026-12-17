package com.nuvio.tv.core.logging

fun String?.rawForLog(): String =
    this ?: "(null)"

/**
 * Logs only the scheme and host of a URL. Addon URLs (AIOStreams and similar) carry the user's
 * encoded config, which can include debrid API keys, in the path, and other URLs carry tokens
 * in the query, so neither is ever written to logcat.
 */
fun String?.urlForLog(): String {
    val value = this ?: return "(null)"
    if (value.isBlank()) return "(blank)"
    val trimmed = value.trim()
    val schemeEnd = trimmed.indexOf("://")
    if (schemeEnd <= 0) return "(redacted)"
    val scheme = trimmed.substring(0, schemeEnd).lowercase()
    val rest = trimmed.substring(schemeEnd + 3)
    val authorityEnd = rest.indexOfFirst { it == '/' || it == '?' || it == '#' }
        .let { if (it < 0) rest.length else it }
    // Drop any user-info (user:pass@) from the authority.
    val host = rest.substring(0, authorityEnd).substringAfterLast('@')
    if (host.isBlank()) return "$scheme://(redacted)"
    val hasMore = authorityEnd < rest.length && rest.substring(authorityEnd).trim('/').isNotEmpty()
    return if (hasMore) "$scheme://$host/…" else "$scheme://$host"
}

fun String?.bodySnippetForLog(maxLength: Int = Int.MAX_VALUE): String {
    val value = this ?: return "(null)"
    if (value.isBlank()) return value
    return if (value.length <= maxLength) value else "${value.take(maxLength)}..."
}

fun Throwable.diagnosticSummary(): String {
    val parts = mutableListOf<String>()
    var current: Throwable? = this
    while (current != null && parts.size < 6) {
        val name = current.javaClass.simpleName.ifBlank { current.javaClass.name }
        val message = current.message.bodySnippetForLog()
        parts.add("$name: $message")
        current = current.cause
    }
    return parts.joinToString(" <- ")
}
