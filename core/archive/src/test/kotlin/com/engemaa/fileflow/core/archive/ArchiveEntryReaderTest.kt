package com.engemaa.fileflow.core.archive

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ArchiveEntryReaderTest {

    private fun zipOf(entries: Map<String, String>): ByteArray {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray())
                zip.closeEntry()
            }
        }
        return bytes.toByteArray()
    }

    private fun sourceOf(path: String, content: String) = object : ZipSource {
        override val path: String = path
        override fun open(): InputStream = ByteArrayInputStream(content.toByteArray())
    }

    @Test
    fun `one file comes out of a ZIP without the rest of it`() {
        val zip = zipOf(mapOf("a.txt" to "alpha", "b.txt" to "beta"))

        val read = ArchiveEntryReader.read(ByteArrayInputStream(zip), "b.txt", ArchiveType.ZIP, 1024)

        assertEquals("b.txt", read.path)
        assertEquals("beta", String(read.bytes))
        assertTrue(!read.partial)
    }

    @Test
    fun `one file comes out of a tar`() {
        val archive = ByteArrayOutputStream()
        TarCreator().create(archive, listOf(sourceOf("docs/a.txt", "alpha"), sourceOf("b.txt", "beta")))

        val read = ArchiveEntryReader.read(
            ByteArrayInputStream(archive.toByteArray()),
            "docs/a.txt",
            ArchiveType.TAR,
            1024,
        )

        assertEquals("alpha", String(read.bytes))
    }

    @Test
    fun `a file bigger than the cap comes back with its beginning and says so`() {
        val zip = zipOf(mapOf("big.txt" to "x".repeat(5000)))

        val read = ArchiveEntryReader.read(ByteArrayInputStream(zip), "big.txt", ArchiveType.ZIP, 100)

        assertEquals(100, read.bytes.size)
        assertTrue(read.partial)
    }

    @Test
    fun `an entry that is not in the archive is refused`() {
        val zip = zipOf(mapOf("a.txt" to "alpha"))

        assertThrows(ArchiveException::class.java) {
            ArchiveEntryReader.read(ByteArrayInputStream(zip), "missing.txt", ArchiveType.ZIP, 1024)
        }
    }

    @Test
    fun `a path that would leave the folder is refused before anything is read`() {
        val zip = zipOf(mapOf("a.txt" to "alpha"))

        val error = assertThrows(ArchiveException::class.java) {
            ArchiveEntryReader.read(ByteArrayInputStream(zip), "../escape.txt", ArchiveType.ZIP, 1024)
        }
        assertEquals(ArchiveProblem.UNSAFE_ENTRY, error.problem)
    }
}
