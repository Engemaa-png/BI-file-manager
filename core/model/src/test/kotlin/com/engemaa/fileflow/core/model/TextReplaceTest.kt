package com.engemaa.fileflow.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

/** The smart replace: what it counts, and what it writes. */
class TextReplaceTest {

    @Test
    fun `every place is counted, not every line`() {
        val text = "hella hella\nnothing\nhella"
        assertEquals(3, TextReplace.count(text, "hella"))
    }

    @Test
    fun `case is ignored only when it is asked for`() {
        val text = "Hella and hella"
        assertEquals(1, TextReplace.count(text, "hella"))
        assertEquals(2, TextReplace.count(text, "hella", ignoreCase = true))
    }

    @Test
    fun `replacing keeps everything around it`() {
        assertEquals("hello there hello", TextReplace.replace("hella there hella", "hella", "hello"))
    }

    @Test
    fun `replacing without case keeps the rest of the words as they were`() {
        assertEquals(
            "hello and hello",
            TextReplace.replace("Hella and hella", "hella", "hello", ignoreCase = true),
        )
    }

    @Test
    fun `an empty search changes nothing`() {
        assertEquals(0, TextReplace.count("anything", ""))
        assertEquals("anything", TextReplace.replace("anything", "", "x"))
    }

    @Test
    fun `a piece that is not there counts nothing`() {
        assertEquals(0, TextReplace.count("one two", "three"))
        assertEquals("one two", TextReplace.replace("one two", "three", "four"))
    }
}
