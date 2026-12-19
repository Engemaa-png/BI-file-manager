package com.engemaa.fileflow.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextDiffTest {

    @Test
    fun `identical text has no changes`() {
        val lines = TextDiff.compare("one\ntwo", "one\ntwo").lines

        assertTrue(lines.all { it.kind == DiffKind.SAME })
        assertEquals(2, lines.size)
        assertTrue(TextDiff.isIdentical("same", "same"))
        assertFalse(TextDiff.isIdentical("same", "other"))
    }

    @Test
    fun `an added line is marked added`() {
        val lines = TextDiff.compare("one\ntwo", "one\nand a half\ntwo").lines

        assertEquals(
            listOf(DiffKind.SAME, DiffKind.ADDED, DiffKind.SAME),
            lines.map { it.kind },
        )
        assertEquals("and a half", lines[1].text)
    }

    @Test
    fun `a removed line is marked removed`() {
        val lines = TextDiff.compare("one\ntwo\nthree", "one\nthree").lines

        assertEquals(listOf(DiffKind.SAME, DiffKind.REMOVED, DiffKind.SAME), lines.map { it.kind })
        assertEquals("two", lines[1].text)
    }

    @Test
    fun `a changed line shows as one removed and one added`() {
        val lines = TextDiff.compare("before", "after").lines

        assertEquals(listOf(DiffKind.REMOVED, DiffKind.ADDED), lines.map { it.kind })
        assertEquals("before", lines[0].text)
        assertEquals("after", lines[1].text)
    }

    @Test
    fun `comparing with an empty file marks every line added`() {
        val lines = TextDiff.compare("", "one\ntwo").lines

        assertTrue(lines.all { it.kind == DiffKind.ADDED })
    }

    @Test
    fun `the comparison keeps the order the lines are read in`() {
        val lines = TextDiff.compare("a\nb\nc", "a\nc").lines

        assertEquals(listOf("a", "b", "c"), lines.map { it.text })
    }

    @Test
    fun `a very long file is cut at the line limit`() {
        val long = (1..TextDiff.MAX_LINES + 50).joinToString("\n") { "line $it" }

        val lines = TextDiff.compare(long, long).lines

        assertEquals(TextDiff.MAX_LINES, lines.size)
    }

    @Test
    fun `a comparison says how much of each file it read`() {
        val long = (1..TextDiff.MAX_LINES + 900).joinToString("\n") { "line $it" }
        val short = "line 1\nline 2"

        val report = TextDiff.compare(long, short)

        assertEquals(TextDiff.MAX_LINES + 900, report.firstTotal)
        assertEquals(2, report.secondTotal)
        assertEquals(TextDiff.MAX_LINES, report.firstCompared)
        assertEquals(2, report.secondCompared)
        // The difference past the cut is not looked at, so the report has to admit it.
        assertTrue(report.partial)
    }

    @Test
    fun `two whole files are not called partial`() {
        val report = TextDiff.compare("one\ntwo", "one\ntwo")

        assertFalse(report.partial)
        assertEquals(2, report.firstCompared)
        assertEquals(2, report.firstTotal)
    }

    @Test
    fun `a long file with one change in the middle is still compared`() {
        val before = (1..3000).joinToString("\n") { "line $it" }
        val after = before.replace("line 1500", "line 1500 changed")

        val report = TextDiff.compare(before, after)

        assertFalse(report.partial)
        assertEquals(2, report.changed)
        assertEquals(3000, report.firstTotal)
    }
}
