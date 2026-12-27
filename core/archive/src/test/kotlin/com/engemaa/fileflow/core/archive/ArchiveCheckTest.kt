package com.engemaa.fileflow.core.archive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArchiveCheckTest {

    private fun entry(path: String) = ZipEntryInfo(
        path = path,
        isDirectory = false,
        size = 1,
        compressedSize = 1,
        lastModified = 0,
    )

    @Test
    fun `an archive that reads back the same way passed`() {
        val entries = listOf(entry("a.txt"), entry("b.txt"))

        assertEquals(ArchiveCheckResult.Passed, ArchiveCheck.compare(entries, entries))
    }

    @Test
    fun `an archive that reads back holding something else failed`() {
        val wentIn = listOf(entry("a.txt"), entry("b.txt"))
        val cameOut = listOf(entry("a.txt"))

        assertEquals(
            ArchiveCheckResult.Failed(ArchiveProblem.CHECK_FOUND_DIFFERENT),
            ArchiveCheck.compare(wentIn, cameOut),
        )
    }

    @Test
    fun `a check that could not run is never a pass and never a failure`() {
        val result = ArchiveCheck.fromError(ArchiveException(ArchiveProblem.NO_ROOM_TO_OPEN))

        assertEquals(ArchiveCheckResult.CouldNotCheck(ArchiveProblem.NO_ROOM_TO_OPEN), result)
        assertFalse(ArchiveCheck.originalsMayBeDeleted(result))
    }

    @Test
    fun `nothing to check against is not a pass`() {
        val result = ArchiveCheck.compare(emptyList(), emptyList())

        assertEquals(ArchiveCheckResult.CouldNotCheck(ArchiveProblem.NOTHING_TO_CHECK), result)
        assertFalse(ArchiveCheck.originalsMayBeDeleted(result))
    }

    @Test
    fun `the originals may only be deleted after a pass`() {
        assertTrue(ArchiveCheck.originalsMayBeDeleted(ArchiveCheckResult.Passed))
        assertFalse(
            ArchiveCheck.originalsMayBeDeleted(
                ArchiveCheckResult.Failed(ArchiveProblem.CHECK_FOUND_DIFFERENT),
            ),
        )
        assertFalse(
            ArchiveCheck.originalsMayBeDeleted(
                ArchiveCheckResult.CouldNotCheck(ArchiveProblem.NO_ROOM_TO_OPEN),
            ),
        )
    }

    @Test
    fun `a refusal after some entries landed says which ones landed`() {
        val zip = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(zip).use { out ->
            out.putNextEntry(java.util.zip.ZipEntry("ok.txt"))
            out.write("fine".toByteArray())
            out.closeEntry()
            out.putNextEntry(java.util.zip.ZipEntry("flat.bin"))
            out.write(ByteArray(2 * 1024 * 1024))
            out.closeEntry()
        }
        val root = kotlin.io.path.createTempDirectory("out").toFile()

        val error = org.junit.Assert.assertThrows(ArchiveException::class.java) {
            ZipExtractor(ArchiveLimits(ratioFloorBytes = 512L * 1024))
                .extract(java.io.ByteArrayInputStream(zip.toByteArray()), FileZipSink(root))
        }

        assertEquals(ArchiveProblem.BOMB, error.problem)
        assertEquals(listOf("ok.txt"), error.partial?.extracted)
        assertEquals(emptyMap<String, String>(), error.partial?.failed)
    }
}
