package com.engemaa.fileflow.core.archive

import java.io.ByteArrayInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArchiveInspectionTest {

    private fun entry(path: String, size: Long, directory: Boolean = false) =
        ZipEntryInfo(path, directory, size, 0L, 0L)

    @Test
    fun `files and folders are counted apart and only files add to the size`() {
        val inspection = ArchiveInspector.inspect(
            entries = listOf(
                entry("photos/", 0, directory = true),
                entry("photos/a.jpg", 300),
                entry("photos/b.jpg", 200),
            ),
            packedBytes = 100,
        )

        assertEquals(2, inspection.files)
        assertEquals(1, inspection.folders)
        assertEquals(500L, inspection.unpackedBytes)
        assertEquals(5.0, inspection.ratio, 0.001)
    }

    @Test
    fun `an archive with nothing packed has no ratio to show`() {
        val inspection = ArchiveInspector.inspect(listOf(entry("a.txt", 10)), packedBytes = 0)
        assertEquals(0.0, inspection.ratio, 0.0)
    }

    @Test
    fun `an APK inside is a warning and not a refusal`() {
        val inspection = ArchiveInspector.inspect(
            listOf(entry("build/app-debug.apk", 1000)),
            packedBytes = 500,
        )
        assertEquals(listOf(ArchiveWarning.APK_INSIDE), inspection.warnings)
    }

    @Test
    fun `the checksums are of the bytes that were read`() {
        val bytes = "hello archive".toByteArray()
        val crc = ArchiveInspector.crc32Of(ByteArrayInputStream(bytes))
        val sha = ArchiveInspector.sha256Of(ByteArrayInputStream(bytes))

        val expectedCrc = java.util.zip.CRC32().apply { update(bytes) }.value
        assertEquals(expectedCrc, crc)
        assertEquals(
            java.security.MessageDigest.getInstance("SHA-256")
                .digest(bytes)
                .joinToString("") { "%02x".format(it.toInt() and 0xFF) },
            sha,
        )
        assertTrue(sha.length == 64)
    }
}
