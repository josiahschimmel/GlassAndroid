package com.nuvio.tv.ui.screens.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchKeyboardTest {
    private val layout = SearchKeyboardLayout(voice = true, discover = true)

    @Test
    fun `letters digits and spaces append without trimming`() {
        val query = "".editSearchQuery(SearchKey.Character('a'))
            .editSearchQuery(SearchKey.Space)
            .editSearchQuery(SearchKey.Character('2'))
        assertEquals("a 2", query)
        assertEquals("a 2 ", query.editSearchQuery(SearchKey.Space))
    }

    @Test
    fun `delete removes one code point and is safe at the start`() {
        assertEquals("ab", "abc".editSearchQuery(SearchKey.Delete))
        assertEquals("ab", "ab🎬".editSearchQuery(SearchKey.Delete))
        assertEquals("", "".editSearchQuery(SearchKey.Delete))
    }

    @Test
    fun `clear removes the entire query`() {
        assertEquals("", "the 100".editSearchQuery(SearchKey.Clear))
        assertEquals("", "".editSearchQuery(SearchKey.Clear))
    }

    @Test
    fun `entry starts at a and return restores the last keyboard key`() {
        val a = SearchKey.Character('a')
        assertEquals(a, layout.returnKey(null))
        assertEquals(SearchKey.Delete, layout.returnKey(SearchKey.Delete))
        assertEquals(SearchKey.Character('f'), layout.returnKey(SearchKey.Character('f')))
        val limited = SearchKeyboardLayout(voice = false, discover = false)
        assertEquals(a, limited.returnKey(SearchKey.Voice))
        assertEquals(a, limited.returnKey(SearchKey.Discover))
    }

    @Test
    fun `only the right edge of each row enters results`() {
        for (voice in listOf(true, false)) {
            for (discover in listOf(true, false)) {
                val keyboard = SearchKeyboardLayout(voice, discover)
                keyboard.rows.forEachIndexed { row, keys ->
                    assertTrue(keyboard.entersResults(row, keys.lastIndex))
                    assertFalse(keyboard.entersResults(row, keys.lastIndex - 1))
                }
                val characters = keyboard.rows.flatten().filterIsInstance<SearchKey.Character>()
                assertEquals("abcdefghijklmnopqrstuvwxyz0123456789", characters.joinToString("") { it.value.toString() })
            }
        }
    }

    @Test
    fun `up from the top exits to menu and vertical moves track the key center`() {
        for (column in 0..5) assertNull(layout.verticalTarget(0, column, -1))
        assertEquals(SearchKey.Character('l'), layout.verticalTarget(0, 5, 1))
        assertEquals(SearchKey.Character('a'), layout.verticalTarget(1, 0, -1))
        assertEquals(SearchKey.Character('y'), layout.verticalTarget(3, 0, 1))
        assertEquals(SearchKey.Character('z'), layout.verticalTarget(3, 1, 1))
        assertEquals(SearchKey.Space, layout.verticalTarget(5, 0, 1))
        assertEquals(SearchKey.Delete, layout.verticalTarget(5, 5, 1))
        assertEquals(SearchKey.Clear, layout.verticalTarget(5, 9, 1))
        assertNull(layout.verticalTarget(6, 0, 1))
    }
}
