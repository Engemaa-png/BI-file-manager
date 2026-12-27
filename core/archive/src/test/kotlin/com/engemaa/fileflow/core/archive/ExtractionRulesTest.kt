package com.engemaa.fileflow.core.archive

import org.junit.Assert.assertEquals
import org.junit.Test

class ExtractionRulesTest {

    private fun file(path: String, size: Long = 10) = ZipEntryInfo(
        path = path,
        isDirectory = false,
        size = size,
        compressedSize = size,
        lastModified = 0,
    )

    private fun folder(path: String) = ZipEntryInfo(
        path = path,
        isDirectory = true,
        size = 0,
        compressedSize = 0,
        lastModified = 0,
    )

    @Test
    fun `an entry with a free name is written under its own name`() {
        val plan = ExtractionRules.plan(
            entries = listOf(file("notes.txt")),
            taken = setOf("other.txt"),
            choice = ExistingNameChoice.ASK,
        )

        assertEquals(mapOf("notes.txt" to "notes.txt"), plan.writes)
        assertEquals(emptyList<String>(), plan.skipped)
        assertEquals(emptyList<String>(), plan.asking)
    }

    @Test
    fun `replace writes over what is there`() {
        val plan = ExtractionRules.plan(
            entries = listOf(file("notes.txt")),
            taken = setOf("notes.txt"),
            choice = ExistingNameChoice.REPLACE_ALL,
        )

        assertEquals(mapOf("notes.txt" to "notes.txt"), plan.writes)
    }

    @Test
    fun `skip leaves what is there and drops the entry`() {
        val plan = ExtractionRules.plan(
            entries = listOf(file("notes.txt")),
            taken = setOf("notes.txt"),
            choice = ExistingNameChoice.SKIP_ALL,
        )

        assertEquals(emptyMap<String, String>(), plan.writes)
        assertEquals(listOf("notes.txt"), plan.skipped)
    }

    @Test
    fun `ask holds the entry back until he answers`() {
        val plan = ExtractionRules.plan(
            entries = listOf(file("notes.txt")),
            taken = setOf("notes.txt"),
            choice = ExistingNameChoice.ASK,
        )

        assertEquals(emptyMap<String, String>(), plan.writes)
        assertEquals(listOf("notes.txt"), plan.asking)
    }

    @Test
    fun `rename keeps both, using the pattern he chose when there is one`() {
        val plan = ExtractionRules.plan(
            entries = listOf(file("notes.txt")),
            taken = setOf("notes.txt"),
            choice = ExistingNameChoice.RENAME_ALL,
            renameWith = { "report.txt" },
        )

        assertEquals(mapOf("notes.txt" to "report.txt"), plan.writes)
    }

    @Test
    fun `rename without a pattern adds a number and never takes a name already used`() {
        val plan = ExtractionRules.plan(
            entries = listOf(file("notes.txt")),
            taken = setOf("notes.txt", "notes (1).txt"),
            choice = ExistingNameChoice.RENAME_ALL,
        )

        assertEquals(mapOf("notes.txt" to "notes (2).txt"), plan.writes)
    }

    @Test
    fun `two entries in different folders do not clash over one name`() {
        val plan = ExtractionRules.plan(
            entries = listOf(file("a/notes.txt"), file("b/notes.txt")),
            taken = emptySet(),
            choice = ExistingNameChoice.RENAME_ALL,
        )

        assertEquals(mapOf("a/notes.txt" to "a/notes.txt", "b/notes.txt" to "b/notes.txt"), plan.writes)
    }

    @Test
    fun `the space an extraction needs is the sum of its entries`() {
        val needed = ExtractionRules.requiredBytes(
            listOf(folder("docs/"), file("docs/a.bin", 1_000), file("b.bin", 2_500)),
        )

        assertEquals(3_500L, needed)
    }
}
