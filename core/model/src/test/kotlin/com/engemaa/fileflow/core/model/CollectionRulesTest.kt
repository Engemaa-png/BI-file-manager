package com.engemaa.fileflow.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CollectionRulesTest {

    private val entry = CollectionEntry(
        providerId = "filesystem",
        fileId = "/storage/report.pdf",
        name = "report.pdf",
        isDirectory = false,
    )

    private val collection = Collection(id = "c1", name = "Work")

    @Test
    fun `a name is trimmed and its inner spaces squeezed`() {
        assertEquals("Work notes", CollectionRules.normalize("  Work   notes "))
    }

    @Test
    fun `an empty or overlong name is refused`() {
        assertFalse(CollectionRules.isValid("   "))
        assertFalse(CollectionRules.isValid("x".repeat(CollectionRules.MAX_NAME_LENGTH + 1)))
        assertTrue(CollectionRules.isValid("Work"))
    }

    @Test
    fun `an entry can sit in more than one collection`() {
        val other = Collection(id = "c2", name = "Reading")

        val first = CollectionRules.withEntry(collection, entry)
        val second = CollectionRules.withEntry(other, entry)

        assertEquals(1, first.entries.size)
        assertEquals(1, second.entries.size)
        assertEquals("report.pdf", first.entries.single().name)
    }

    @Test
    fun `adding the same entry twice keeps one copy`() {
        val once = CollectionRules.withEntry(collection, entry)
        val twice = CollectionRules.withEntry(once, entry)

        assertEquals(1, twice.entries.size)
        assertTrue(CollectionRules.contains(twice, "filesystem", "/storage/report.pdf"))
    }

    @Test
    fun `an entry can be taken out again`() {
        val withOne = CollectionRules.withEntry(collection, entry)
        val removed = CollectionRules.withoutEntry(withOne, "filesystem", "/storage/report.pdf")

        assertTrue(removed.entries.isEmpty())
        assertFalse(CollectionRules.contains(removed, "filesystem", "/storage/report.pdf"))
    }

    @Test
    fun `the same id under another provider is a different entry`() {
        val other = entry.copy(providerId = "saf")

        val withBoth = CollectionRules.withEntry(CollectionRules.withEntry(collection, entry), other)

        assertEquals(2, withBoth.entries.size)
    }
}
