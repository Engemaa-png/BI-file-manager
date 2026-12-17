package com.engemaa.fileflow.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.engemaa.fileflow.app.read

class TextDiffTest {

    @Test
    fun `identical text has no changes`() {
        val lines = TextDiff.compare("one\ntwo", "one\ntwo")

        assertTrue(lines.all { it.kind == DiffKind.SAME })
        assertEquals(2, lines.size)
        assertTrue(TextDiff.isIdentical("same", "same"))
        assertFalse(TextDiff.isIdentical("same", "other"))
    }

    @Test
    fun `an added line is marked added`() {
        val lines = TextDiff.compare("one\ntwo", "one\nand a half\ntwo")

        assertEquals(
            listOf(DiffKind.SAME, DiffKind.ADDED, DiffKind.SAME),
            lines.map { it.kind },
        )
        assertEquals("and a half", lines[1].text)
    }

    @Test
    fun `a removed line is marked removed`() {
        val lines = TextDiff.compare("one\ntwo\nthree", "one\nthree")

        assertEquals(listOf(DiffKind.SAME, DiffKind.REMOVED, DiffKind.SAME), lines.map { it.kind })
        assertEquals("two", lines[1].text)
    }

    @Test
    fun `a changed line shows as one removed and one added`() {
        val lines = TextDiff.compare("before", "after")

        assertEquals(listOf(DiffKind.REMOVED, DiffKind.ADDED), lines.map { it.kind })
        assertEquals("before", lines[0].text)
        assertEquals("after", lines[1].text)
    }

    @Test
    fun `comparing with an empty file marks every line added`() {
        val lines = TextDiff.compare("", "one\ntwo")

        assertTrue(lines.all { it.kind == DiffKind.ADDED })
    }

    @Test
    fun `the comparison keeps the order the lines are read in`() {
        val lines = TextDiff.compare("a\nb\nc", "a\nc")

        assertEquals(listOf("a", "b", "c"), lines.map { it.text })
    }

    @Test
    fun `a very long file is cut at the line limit`() {
        val long = (1..TextDiff.MAX_LINES + 50).joinToString("\n") { "line $it" }

        val lines = TextDiff.compare(long, long)

        assertEquals(TextDiff.MAX_LINES, lines.size)
    }
}
