package com.engemaa.fileflow.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Whether two files that want the same name are the same file.
 *
 * He is about to decide what happens to one of them, so the app has to be exact about what it
 * knows: a missing fingerprint is not a match, and a matching size is not a matching file.
 */
class ConflictRulesTest {

    private fun side(
        size: Long? = 1_000L,
        sha: String? = null,
        name: String = "note.txt",
    ) = ClashSide(name = name, size = size, modifiedAt = 1_700_000_000_000L, sha256 = sha)

    @Test
    fun `the same fingerprint is the same file`() {
        val result = ConflictRules.compare(side(sha = "abc"), side(sha = "ABC"))
        assertEquals(ClashVerdict.IDENTICAL, result.verdict)
        assertTrue(result.sentence.contains("same file"))
    }

    @Test
    fun `fingerprints that differ mean different files, whatever the sizes say`() {
        val result = ConflictRules.compare(side(size = 10, sha = "aaa"), side(size = 10, sha = "bbb"))
        assertEquals(ClashVerdict.DIFFERENT, result.verdict)
        assertTrue(result.advice.contains("Replacing"))
    }

    @Test
    fun `sizes that differ settle it without reading either file`() {
        val result = ConflictRules.compare(side(size = 10), side(size = 20))
        assertEquals(ClashVerdict.DIFFERENT_SIZE, result.verdict)
        assertTrue(result.sentence.contains("coming in"))
    }

    @Test
    fun `the same size alone is not the same file`() {
        val result = ConflictRules.compare(side(size = 10), side(size = 10))
        assertEquals(ClashVerdict.SAME_SIZE_UNCHECKED, result.verdict)
        assertTrue(result.sentence.contains("not compared"))
    }

    @Test
    fun `nothing known is said as nothing known`() {
        val result = ConflictRules.compare(side(size = null), side(size = null))
        assertEquals(ClashVerdict.UNKNOWN, result.verdict)
    }

    @Test
    fun `a missing fingerprint is never read as a match`() {
        val result = ConflictRules.compare(side(sha = null), side(sha = "abc"))
        assertEquals(ClashVerdict.SAME_SIZE_UNCHECKED, result.verdict)
    }
}
