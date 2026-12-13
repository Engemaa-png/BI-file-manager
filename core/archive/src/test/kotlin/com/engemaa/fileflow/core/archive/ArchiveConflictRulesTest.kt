package com.engemaa.fileflow.core.archive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The three ways out of two files with one name inside an archive.
 *
 * The first one keeps the name and the later ones move, which is the order the
 * files appear in the list he selected, so the answer reads the way the list did.
 */
class ArchiveConflictRulesTest {

    // Two files from different folders, packed as they are: both would be called
    // notes.txt inside the archive.
    private val paths = listOf("notes.txt", "notes.txt", "photo.jpg")

    @Test
    fun duplicatesAreReportedOnceAndInOrder() {
        assertEquals(listOf("notes.txt"), ArchiveConflictRules.duplicates(paths))
        assertEquals(emptyList<String>(), ArchiveConflictRules.duplicates(listOf("a.txt", "b.txt")))
        assertEquals(
            listOf("x.txt", "y.txt"),
            ArchiveConflictRules.duplicates(listOf("x.txt", "y.txt", "x.txt", "y.txt")),
        )
        assertEquals(
            emptyList<String>(),
            ArchiveConflictRules.duplicates(listOf("a/notes.txt", "b/notes.txt")),
        )
    }

    @Test
    fun addingANumberLeavesTheFirstOneAlone() {
        val plan = ArchiveConflictRules.plan(paths, "notes.txt", ArchiveConflictChoice.SUFFIX)

        assertEquals(mapOf(1 to "notes (1).txt"), plan.renames)
        assertTrue(plan.dropped.isEmpty())
    }

    @Test
    fun overwritingKeepsTheLaterOne() {
        val plan = ArchiveConflictRules.plan(paths, "notes.txt", ArchiveConflictChoice.OVERWRITE)

        assertEquals(setOf(0), plan.dropped)
        assertTrue(plan.renames.isEmpty())
    }

    @Test
    fun renamingUsesTheNameHeTypedAndMovesAroundAClash() {
        val renamed = ArchiveConflictRules.plan(
            paths,
            "notes.txt",
            ArchiveConflictChoice.RENAME,
            "old notes.txt",
        )
        assertEquals(mapOf(1 to "old notes.txt"), renamed.renames)

        val clashing = ArchiveConflictRules.plan(
            listOf("notes.txt", "notes.txt", "notes.txt"),
            "notes.txt",
            ArchiveConflictChoice.RENAME,
            "copy.txt",
        )
        assertEquals(mapOf(1 to "copy.txt", 2 to "copy (1).txt"), clashing.renames)
    }

    @Test
    fun anEmptyOrUnchangedNameChangesNothing() {
        assertTrue(
            ArchiveConflictRules.plan(paths, "notes.txt", ArchiveConflictChoice.RENAME, "  ").isEmpty,
        )
        assertTrue(
            ArchiveConflictRules.plan(paths, "notes.txt", ArchiveConflictChoice.RENAME, "notes.txt")
                .isEmpty,
        )
    }

    @Test
    fun aNumberGoesBeforeTheExtensionAndAfterTheFolder() {
        val taken = setOf("Photos/report.pdf", "Photos/report (1).pdf")

        assertEquals(
            "Photos/report (2).pdf",
            ArchiveConflictRules.unique("Photos/report.pdf", taken),
        )
        assertEquals("plain", ArchiveConflictRules.unique("plain", emptySet()))
    }
}
