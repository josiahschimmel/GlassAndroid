package com.nuvio.tv.ui.screens.search

internal sealed interface SearchKey {
    data class Character(val value: Char) : SearchKey
    data object Space : SearchKey
    data object Delete : SearchKey
    data object Clear : SearchKey
    data object Voice : SearchKey
    data object Discover : SearchKey
}

internal fun String.editSearchQuery(key: SearchKey): String = when (key) {
    is SearchKey.Character -> this + key.value
    SearchKey.Space -> this + ' '
    SearchKey.Delete -> if (isEmpty()) this else substring(0, offsetByCodePoints(length, -1))
    SearchKey.Clear -> ""
    SearchKey.Voice, SearchKey.Discover -> this
}

internal class SearchKeyboardLayout(voice: Boolean, discover: Boolean) {
    val rows: List<List<SearchKey>> = buildList {
        addAll(('a'..'x').map { SearchKey.Character(it) }.chunked(6))
        add(buildList {
            add(SearchKey.Character('y'))
            add(SearchKey.Character('z'))
            if (voice) add(SearchKey.Voice)
            if (discover) add(SearchKey.Discover)
        })
        add(('0'..'9').map { SearchKey.Character(it) })
        add(listOf(SearchKey.Space, SearchKey.Delete, SearchKey.Clear))
    }

    val initial = rows.first().first()

    fun returnKey(lastKey: SearchKey?): SearchKey =
        lastKey?.takeIf { key -> rows.any { key in it } } ?: initial

    fun entersResults(row: Int, column: Int) = column == rows[row].lastIndex

    // Keep y and z aligned with the first two columns even without voice or Discover.
    fun columns(row: Int): Int {
        val first = rows[row].first()
        return if (first is SearchKey.Character && first.value.isLetter()) 6 else rows[row].size
    }

    // Match each key's center to the row above/below, including the wider action keys.
    fun verticalTarget(row: Int, column: Int, delta: Int): SearchKey? {
        val next = rows.getOrNull(row + delta) ?: return null
        val target = (2 * column + 1) * columns(row + delta) / (2 * columns(row))
        return next[target.coerceAtMost(next.lastIndex)]
    }
}
