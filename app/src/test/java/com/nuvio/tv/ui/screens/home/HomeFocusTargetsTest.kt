package com.nuvio.tv.ui.screens.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeFocusTargetsTest {
    @Test
    fun savedRowSurvivesContinueWatchingInsertionAndReordering() {
        val rows = listOf("movies", "shows")
        val withContinueWatching = listOf("continue_watching") + rows
        assertEquals(2, withContinueWatching.homeFocusIndex("shows", 1, false) { it })
        assertEquals(0, rows.reversed().homeFocusIndex("shows", 2, false) { it })
    }

    @Test
    fun partialRowsAndPlaceholdersDoNotConsumeSavedKeys() {
        assertNull(listOf("movies").homeFocusIndex("shows", 0, false) { it })
        assertNull(listOf("placeholder").homeFocusIndex("episode", 0, false) { it })
        assertEquals(1, listOf("new", "episode").homeFocusIndex("episode", 0, false) { it })
    }

    @Test
    fun removedItemFallsBackToNearestSurvivorOnlyAfterDeadline() {
        val cards = listOf("a", "b", "c")
        assertNull(cards.homeFocusIndex("removed", 8, false) { it })
        assertEquals(2, cards.homeFocusIndex("removed", 8, true) { it })
        assertEquals(1, cards.homeFocusIndex("removed", 1, true) { it })
        assertEquals(0, cards.homeFocusIndex("a", 2, true) { it })
    }

    @Test
    fun emptyAndLegacySnapshotsUseOnlyValidIndices() {
        assertNull(emptyList<String>().homeFocusIndex("removed", 0, true) { it })
        assertEquals(0, listOf("a").homeFocusIndex(null, -1, false) { it })
        assertEquals(1, listOf("a", "b").homeFocusIndex("", 1, false) { it })
    }

    @Test
    fun removalWaitsForTheNewPresentationAndSkipsEmptyRows() {
        fun target(vararg rows: String) = rows.toList().firstRowAfterRemoval(
            "continue_watching", { it }, { it != "empty" }
        )
        assertNull(target("continue_watching", "movies"))
        assertNull(target())
        assertEquals(0, target("upcoming", "movies"))
        assertEquals(1, target("empty", "movies"))
    }
}
