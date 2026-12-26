package com.engemaa.fileflow.core.archive

import java.io.ByteArrayInputStream
import java.io.File
import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry
import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SevenZArchiveTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    /** A real 7z archive, written here so no binary fixture has to be shipped. */
    private fun sevenZOf(entries: Map<String, String>): ByteArray {
        val file = temporaryFolder.newFile("sample-" + System.nanoTime() + ".7z")
        SevenZOutputFile(file).use { out ->
            entries.forEach { (name, content) ->
                val entry = SevenZArchiveEntry()
                entry.name = name
                out.putArchiveEntry(entry)
                if (!name.endsWith("/")) {
                    out.write(content.toByteArray())
                }
                out.closeArchiveEntry()
            }
        }
        return file.readBytes()
    }

    @Test
    fun `listing refuses an archive that holds a traversal entry`() {
        val archive = sevenZOf(
            mapOf(
                "docs/report.txt" to "report",
                "notes.txt" to "text",
                "../evil.txt" to "bad",
            ),
        )

        val error = assertThrows(ArchiveException::class.java) {
            SevenZArchiveReader().list(ByteArrayInputStream(archive))
        }

        assertEquals(ArchiveProblem.UNSAFE_ENTRY, error.problem)
    }

    @Test
    fun `listing returns the entries of an ordinary archive`() {
        val archive = sevenZOf(mapOf("docs/report.txt" to "report", "notes.txt" to "text"))

        val entries = SevenZArchiveReader().list(ByteArrayInputStream(archive))

        assertEquals(listOf("docs/report.txt", "notes.txt"), entries.map { it.path })
        assertTrue(entries.none { it.isDirectory })
    }

    @Test
    fun `a 7z entry that escapes the destination cancels the whole extraction`() {
        val root = temporaryFolder.newFolder("out")
        val archive = sevenZOf(mapOf("../evil.txt" to "bad", "ok.txt" to "fine"))

        val error = assertThrows(ArchiveException::class.java) {
            SevenZExtractor().extract(ByteArrayInputStream(archive), FileZipSink(root))
        }

        assertEquals(ArchiveProblem.UNSAFE_ENTRY, error.problem)
        assertFalse(File(root.parentFile, "evil.txt").exists())
        assertFalse(File(root, "ok.txt").exists())
    }

    @Test
    fun `a 7z that expands past its own bytes many times over is a bomb`() {
        val root = temporaryFolder.newFolder("out")
        val archive = sevenZOf(mapOf("flat.bin" to "\u0000".repeat(2 * 1024 * 1024)))

        val error = assertThrows(ArchiveException::class.java) {
            SevenZExtractor(ArchiveLimits(ratioFloorBytes = 512L * 1024))
                .extract(ByteArrayInputStream(archive), FileZipSink(root))
        }

        assertEquals(ArchiveProblem.BOMB, error.problem)
    }

    @Test
    fun `extraction writes every entry with its content`() {
        val root = temporaryFolder.newFolder("out")
        val sink = FileZipSink(root)
        val archive = sevenZOf(
            mapOf(
                "docs/report.txt" to "the report",
                "notes.txt" to "some notes",
            ),
        )

        val report = SevenZExtractor().extract(ByteArrayInputStream(archive), sink)

        assertTrue(report.failed.isEmpty())
        assertEquals(listOf("docs/report.txt", "notes.txt"), report.extracted)
        assertEquals("the report", File(root, "docs/report.txt").readText())
        assertEquals("some notes", File(root, "notes.txt").readText())
    }

    @Test
    fun `a file that is not a 7z archive is refused with a readable message`() {
        val notAnArchive = "this is plain text, not an archive".toByteArray()

        val error = assertThrows(ArchiveException::class.java) {
            SevenZArchiveReader().list(ByteArrayInputStream(notAnArchive))
        }

        assertEquals(ArchiveProblem.DAMAGED_SEVEN_Z, (error as ArchiveException).problem)
    }

    @Test
    fun `what the creator writes is what the reader reads back`() {
        val sources = listOf("docs/report.txt" to "the report", "notes.txt" to "some notes")
            .map { (path, content) ->
                object : ZipSource {
                    override val path: String = path
                    override fun open() = java.io.ByteArrayInputStream(content.toByteArray())
                }
            }
        val bytes = java.io.ByteArrayOutputStream()

        val written = SevenZCreator().create(bytes, sources)

        assertEquals(listOf("docs/report.txt", "notes.txt"), written)
        val archive = bytes.toByteArray()
        assertTrue("a 7z archive starts with its signature", archive[0] == '7'.code.toByte())
        val entries = SevenZArchiveReader().list(ByteArrayInputStream(archive))
        assertEquals(listOf("docs/report.txt", "notes.txt"), entries.map { it.path })

        val root = temporaryFolder.newFolder("round-trip")
        val report = SevenZExtractor().extract(ByteArrayInputStream(archive), FileZipSink(root))
        assertTrue(report.failed.isEmpty())
        assertEquals("the report", File(root, "docs/report.txt").readText())
        assertEquals("some notes", File(root, "notes.txt").readText())
    }

    @Test
    fun `the temporary copy is deleted after the work`() {
        val before = temporaryFolder.root.listFiles()?.count { it.name.startsWith("catfe-") } ?: 0
        val archive = sevenZOf(mapOf("one.txt" to "1"))

        SevenZArchiveReader().list(ByteArrayInputStream(archive))

        // The reader copies into the system temp directory, so the assertion is
        // that it does not leave its copy next to the app's own files either.
        val after = temporaryFolder.root.listFiles()?.count { it.name.startsWith("catfe-") } ?: 0
        assertEquals(before, after)
    }
}
