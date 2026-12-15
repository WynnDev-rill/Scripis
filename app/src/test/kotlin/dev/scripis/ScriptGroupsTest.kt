package dev.scripis

import org.junit.Assert.*
import org.junit.Test

class ScriptGroupsTest {
    private fun card(name: String, time: Long, active: Boolean) =
        PackageActivity.PackageCard(name, name, 100L, time, active)

    @Test fun newestPendingFirstEvenWhenActiveIsNewer() {
        val cards = listOf(card("A", 1, false), card("B", 3, true), card("C", 2, false))
        assertEquals(listOf("C", "A", "B"), scriptGroups(cards).values.flatten().map { it.id() })
    }

    @Test fun sameInitialHasSeparateGroupsAndNoEmptySection() {
        val cards = listOf(card("Art", 1, true), card("Audio", 2, false))
        assertEquals(listOf(false to "A", true to "A"), scriptGroups(cards, 0, true).keys.toList())
        assertEquals(setOf(true to ""), scriptGroups(cards.take(1)).keys)
        assertTrue(scriptGroups(emptyList()).isEmpty())
    }
}
