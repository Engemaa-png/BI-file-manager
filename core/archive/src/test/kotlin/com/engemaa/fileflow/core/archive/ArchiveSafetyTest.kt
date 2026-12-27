package com.engemaa.fileflow.core.archive

import com.engemaa.fileflow.core.archive.ArchiveSafety.EntryKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArchiveSafetyTest {

    private fun entry(path: String) = ZipEntryInfo(
        path = path,
        isDirectory = false,
        size = 1,
        compressedSize = 1,
        lastModified = 0,
    )

    @Test
    fun `only a file and a folder may be written`() {
        assertTrue(ArchiveSafety.mayBeWritten(EntryKind.FILE))
        assertTrue(ArchiveSafety.mayBeWritten(EntryKind.DIRECTORY))
        listOf(EntryKind.LINK, EntryKind.SPECIAL, EntryKind.DEVICE, EntryKind.UNKNOWN).forEach {
            assertEquals(false, ArchiveSafety.mayBeWritten(it))
        }
    }

    @Test
    fun `a link is refused rather than followed`() {
        assertEquals(ArchiveProblem.UNSAFE_ENTRY_TYPE, ArchiveSafety.refusalFor(EntryKind.LINK))
        assertEquals(ArchiveProblem.UNSAFE_ENTRY_TYPE, ArchiveSafety.refusalFor(EntryKind.DEVICE))
        assertNull(ArchiveSafety.refusalFor(EntryKind.FILE))
    }

    @Test
    fun `an apk inside is a warning and does not refuse the archive`() {
        val entries = listOf(entry("build/app.apk"), entry("notes.txt"))

        assertEquals(listOf(ArchiveWarning.APK_INSIDE), ArchiveSafety.warningsFor(entries))
        // The warning must not become a refusal: his own builds go into his own archives.
        assertTrue(entries.all { ArchivePaths.isSafe(it.path) })
    }

    @Test
    fun `an ordinary archive says nothing`() {
        val entries = listOf(entry("photos/a.jpg"), entry("notes.txt"))

        assertEquals(emptyList<ArchiveWarning>(), ArchiveSafety.warningsFor(entries))
    }
}
