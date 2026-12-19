package com.engemaa.fileflow.feature.browser

import com.engemaa.fileflow.feature.browser.list.ManualDrag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rule a hand-arranged list follows while a row is being dragged.
 *
 * Past the middle of its neighbour the two trade places at once, and the lifted row's own
 * offset is shortened by a row so it stays under the finger. That is what makes the list
 * smooth instead of jumping: the row he holds never leaves his finger, and nothing is
 * written until he lets go.
 */
class ManualDragSettleTest {

    private val order = listOf("a", "b", "c", "d")

    @Test
    fun `less than half a row changes nothing`() {
        val drag = ManualDrag().apply { start("b") }
        drag.drag(20f)
        assertEquals(order, drag.settle(order, rowHeight = 100f))
    }

    @Test
    fun `past half a row it trades places with the row below`() {
        val drag = ManualDrag().apply { start("b") }
        drag.drag(60f)
        val settled = drag.settle(order, rowHeight = 100f)
        assertEquals(listOf("a", "c", "b", "d"), settled)
        // The offset is shortened by a row, so the row is still just past the middle of the
        // place it moved into rather than a whole row below the finger.
        assertEquals(-40f, drag.offset, 0.01f)
    }

    @Test
    fun `past half a row upwards it trades places with the row above`() {
        val drag = ManualDrag().apply { start("c") }
        drag.drag(-70f)
        val settled = drag.settle(order, rowHeight = 100f)
        assertEquals(listOf("a", "c", "b", "d"), settled)
        assertEquals(30f, drag.offset, 0.01f)
    }

    @Test
    fun `dragging to the end keeps moving it one place at a time`() {
        val drag = ManualDrag().apply { start("a") }
        var current = order
        // A finger that travels two and a half rows, settled after every movement. Each place
        // it gains costs a whole row of travel, because the offset is shortened by a row on
        // the way, so two and a half rows is two places.
        repeat(25) {
            drag.drag(10f)
            current = drag.settle(current, rowHeight = 100f)
        }
        assertEquals(listOf("b", "c", "a", "d"), current)
        assertTrue("the held row stays under the finger", kotlin.math.abs(drag.offset) <= 50f)
    }

    @Test
    fun `the ends stop it instead of wrapping`() {
        val drag = ManualDrag().apply { start("d") }
        drag.drag(400f)
        assertEquals(order, drag.settle(order, rowHeight = 100f))
        val up = ManualDrag().apply { start("a") }
        up.drag(-400f)
        assertEquals(order, up.settle(order, rowHeight = 100f))
    }
}
