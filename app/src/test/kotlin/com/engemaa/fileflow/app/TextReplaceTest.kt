package com.engemaa.fileflow.app

import com.engemaa.fileflow.app.data.TextReplace
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Changing a word everywhere in a file.
 *
 * The rules he asked for: one word, changed wherever it appears; nothing changed when the
 * word is empty; and the search is the text itself, so a full stop or a bracket is not read
 * as a pattern.
 */
class TextReplaceTest {

    @Test
    fun `every appearance is changed, not just the first`() {
        assertEquals(
            "plan A. plan A. plan A.",
            TextReplace.all("plan B. plan B. plan B.", "B", "A"),
        )
        assertEquals(3, TextReplace.count("plan B. plan B. plan B.", "B"))
    }

    @Test
    fun `an empty search changes nothing`() {
        assertEquals("unchanged", TextReplace.all("unchanged", "", "-"))
        assertEquals(0, TextReplace.count("unchanged", ""))
    }

    @Test
    fun `a full stop is a full stop, not a pattern`() {
        assertEquals("a-b a-b", TextReplace.all("a.b a.b", ".", "-"))
        assertEquals("x", TextReplace.all("x", "(y)", "z"))
    }

    @Test
    fun `case is kept unless he says otherwise`() {
        assertEquals("Plan and PLAN", TextReplace.all("Plan and plan", "plan", "PLAN"))
        assertEquals("PLAN and PLAN", TextReplace.all("Plan and plan", "plan", "PLAN", matchCase = false))
        assertEquals(2, TextReplace.count("Plan and plan", "plan", matchCase = false))
        assertEquals(1, TextReplace.count("Plan and plan", "plan"))
    }

    @Test
    fun `a longer word is not broken up`() {
        // "banana" holds "an" twice and once as "ana"; the second match starts where the
        // first ended, so the result is "bXXa" - each match replaced once, nothing doubled.
        assertEquals("bXXa", TextReplace.all("banana", "an", "X"))
        assertEquals(2, TextReplace.count("banana", "an"))
    }
}
