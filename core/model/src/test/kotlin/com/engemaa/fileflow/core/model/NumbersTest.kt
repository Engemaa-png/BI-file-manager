package com.engemaa.fileflow.core.model

import java.text.Bidi
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * How a number and its unit are drawn in a right-to-left line.
 *
 * The bug this guards against was in a picture: an Arabic screen showing "MB 39.1" instead of
 * "39.1 MB", because the bidirectional algorithm moved the Latin unit in front of the number.
 * So the test asks the same algorithm the screen asks, and checks the order it produces.
 */
class NumbersTest {

    /** The order the characters are actually drawn in, for a line that reads right to left. */
    private fun drawnOrder(text: String, rightToLeft: Boolean): String {
        val bidi = Bidi(
            text,
            if (rightToLeft) Bidi.DIRECTION_RIGHT_TO_LEFT else Bidi.DIRECTION_LEFT_TO_RIGHT,
        )
        val characters = text.map { it.toString() }.toTypedArray()
        val levels = ByteArray(text.length) { bidi.getLevelAt(it).toByte() }
        Bidi.reorderVisually(levels, 0, characters, 0, characters.size)
        // The isolate marks are invisible markup, and reordering swaps their ends; what
        // matters is the order of the letters, digits and units he actually sees.
        return characters.joinToString("").replace("\u2066", "").replace("\u2069", "")
    }

    @Test
    fun `a bare size is drawn the wrong way round in an Arabic line`() {
        // Not what the app does; this is the bug, kept here so the fix is not undone by accident.
        assertEquals("MB 39.1", drawnOrder("39.1 MB", rightToLeft = true))
    }

    @Test
    fun `a size wrapped as one piece keeps its order in an Arabic line`() {
        assertEquals("39.1 MB", drawnOrder(Numbers.withUnit("39.1 MB"), rightToLeft = true))
        assertEquals("1.2 GB", drawnOrder(Numbers.withUnit("1.2 GB"), rightToLeft = true))
        assertEquals("45%", drawnOrder(Numbers.withUnit("45%"), rightToLeft = true))
    }

    @Test
    fun `and it is unchanged in a line that reads left to right`() {
        assertEquals("39.1 MB", drawnOrder(Numbers.withUnit("39.1 MB"), rightToLeft = false))
        assertEquals("45%", drawnOrder(Numbers.withUnit("45%"), rightToLeft = false))
    }

    @Test
    fun `every size the app shows goes through the wrapper`() {
        assertEquals(Numbers.withUnit("1.5 MB"), formatSize(1536L * 1024L))
        assertEquals(Numbers.withUnit("1.5 MB"), SizeFormat.of(1536L * 1024L))
    }
}
