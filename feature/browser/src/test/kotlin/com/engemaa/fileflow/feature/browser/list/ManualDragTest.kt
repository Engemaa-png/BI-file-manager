package com.engemaa.fileflow.feature.browser.list

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * A drag that follows the row he grabbed, not the place it was in.
 *
 * The rows under a finger can be rebuilt: a folder's counts arrive, a tag filter changes, a
 * refresh lands. The first test below is a faithful copy of what the screen used to do - it
 * kept the position the drag started at - and it shows the row that moves being the wrong
 * one once the list has changed. The rest are the same cases against the code that ships.
 */
class ManualDragTest {

    /**
     * What the screen used to do: remember the position, and move whatever is there now.
     *
     * Kept here as the evidence for the fix rather than as a thing that ships.
     */
    private class ByPosition {
        var index: Int? = null
        fun start(index: Int) {
            this.index = index
        }

        fun movedRow(ids: List<String>): String? = index?.let { ids.getOrNull(it) }
    }

    @Test
    fun `remembering the position moves the wrong row once the list changes`() {
        val before = listOf("movies", "music", "settings", "notes")
        val drag = ByPosition()
        drag.start(before.indexOf("music"))
        // The list is rebuilt with a row gone, which is what a refresh does.
        val after = listOf("music", "movies", "settings", "notes")
        assertEquals("the row he grabbed was music", "music", before[drag.index!!])
        assertEquals(
            "the row that moves after the rebuild is not the one he grabbed",
            "movies",
            drag.movedRow(after),
        )
    }

    @Test
    fun `the row he grabbed is still the one moving after the list changes`() {
        val before = listOf("movies", "music", "settings", "notes")
        val drag = ManualDrag()
        drag.start("music")
        assertEquals(1, drag.from(before))

        val after = listOf("music", "movies", "settings", "notes")
        assertEquals(0, drag.from(after))
        assertEquals("music", after[drag.from(after)!!])
    }

    @Test
    fun `a row that leaves the list mid-drag has nowhere to go`() {
        val drag = ManualDrag()
        drag.start("music")
        assertNull(drag.from(listOf("movies", "settings")))
        // Nothing is dropped on a row that is not there, and a finished drag drops nothing.
        drag.stop()
        assertNull(drag.target(from = 0, rowHeight = 100f, count = 2))
    }

    @Test
    fun `the drop lands one row down for every row of height dragged`() {
        val drag = ManualDrag()
        drag.start("music")
        drag.drag(by = 205f)
        assertEquals(3, drag.target(from = 1, rowHeight = 100f, count = 8))
        drag.drag(by = -1000f)
        assertEquals(0, drag.target(from = 1, rowHeight = 100f, count = 8))
        drag.drag(by = 5000f)
        assertEquals(7, drag.target(from = 1, rowHeight = 100f, count = 8))
    }

    @Test
    fun `nothing lands while no drag is running`() {
        val drag = ManualDrag()
        assertNull(drag.target(from = 1, rowHeight = 100f, count = 8))
        drag.start("music")
        drag.stop()
        assertNull(drag.target(from = 1, rowHeight = 100f, count = 8))
        assertEquals(0f, drag.offset)
    }
}
