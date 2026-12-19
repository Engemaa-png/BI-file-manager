package com.engemaa.fileflow.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Lining the matches up.
 *
 * The rows have to keep both files readable and put the pairs that match opposite each other,
 * with the rest below, which is the order he asked for.
 */
class CompareRowsTest {

    private val alignment = listOf(
        DiffLine(DiffKind.SAME, "a"),
        DiffLine(DiffKind.REMOVED, "old b"),
        DiffLine(DiffKind.ADDED, "new b"),
        DiffLine(DiffKind.SAME, "c"),
    )

    @Test
    fun `a matching line faces itself and a change faces an empty side`() {
        val rows = CompareRows.rows(alignment)

        assertEquals(4, rows.size)
        assertTrue(rows[0].matched)
        assertEquals("old b", rows[1].first?.text)
        assertNull(rows[1].second)
        assertNull(rows[2].first)
        assertEquals("new b", rows[2].second?.text)
    }

    @Test
    fun `lining up puts the matches first and keeps the rest in order`() {
        val rows = CompareRows.linedUp(alignment)

        assertEquals(listOf("a", "c", "old b", "new b"), rows.map { it.first?.text ?: it.second?.text })
        assertTrue(rows[0].matched)
        assertTrue(rows[1].matched)
        assertTrue(!rows[2].matched)
        assertTrue(!rows[3].matched)
    }

    @Test
    fun `an empty comparison makes no rows`() {
        assertTrue(CompareRows.linedUp(emptyList()).isEmpty())
    }
}
