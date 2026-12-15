package dev.scripis

import org.junit.Assert.*
import org.junit.Test

class SwipeTest {
    @Test fun shortDragCancels() {
        for (x in listOf(-89f, 0f, 89f)) assertNull(swipeAction(x, 90f, 1))
    }

    @Test fun rightAppliesRegardlessOfStatus() {
        assertEquals(SwipeAction.Apply, swipeAction(90f, 90f, 0))
        assertEquals(SwipeAction.Apply, swipeAction(120f, 90f, 3))
    }

    @Test fun leftRequiresActiveScripts() {
        assertNull(swipeAction(-120f, 90f, 0))
        assertEquals(SwipeAction.Detach, swipeAction(-90f, 90f, 1))
        assertEquals(SwipeAction.Detach, swipeAction(-120f, 90f, 2))
    }
}
