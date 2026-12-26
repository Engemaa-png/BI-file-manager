package com.engemaa.fileflow.core.archive

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ZipArchiveTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private fun zipOf(entries: Map<String, String>): ByteArray {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                if (!name.endsWith("/")) {
                    zip.write(content.toByteArray())
                }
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
    fun `listing refuses an archive that holds a traversal entry`() {
        val zip = zipOf(
            mapOf(
                "docs/report.pdf" to "pdf",
                "notes.txt" to "text",
                "../evil.txt" to "bad",
            ),
        )

        // Refusing at the listing is what makes "nothing was extracted" true: the screen
        // lists before it extracts, so a refused archive never reaches the writer at all.
        val error = assertThrows(ArchiveException::class.java) {
            ZipArchiveReader().list(ByteArrayInputStream(zip))
        }

        assertEquals(ArchiveProblem.UNSAFE_ENTRY, error.problem)
    }

    @Test
    fun `listing returns the safe entries of an ordinary archive`() {
        val zip = zipOf(mapOf("docs/report.pdf" to "pdf", "notes.txt" to "text"))

        val entries = ZipArchiveReader().list(ByteArrayInputStream(zip))

        assertEquals(listOf("docs/report.pdf", "notes.txt"), entries.map { it.path })
    }

    @Test
    fun `extraction writes every entry with its content`() {
        val root = temporaryFolder.newFolder("out")
        val zip = zipOf(mapOf("docs/report.pdf" to "pdf", "notes.txt" to "text"))

        val report = ZipExtractor().extract(ByteArrayInputStream(zip), FileZipSink(root))

        assertTrue(report.isFullSuccess)
        assertEquals("pdf", File(root, "docs/report.pdf").readText())
        assertEquals("text", File(root, "notes.txt").readText())
    }

    @Test
    fun `an entry that escapes the destination cancels the whole extraction`() {
        val root = temporaryFolder.newFolder("out")
        // The escaping entry comes second, so this also proves that what was written
        // before it does not stand: a refused archive leaves nothing behind at all.
        val zip = zipOf(mapOf("../evil.txt" to "bad", "ok.txt" to "fine"))

        val error = assertThrows(ArchiveException::class.java) {
            ZipExtractor().extract(ByteArrayInputStream(zip), FileZipSink(root))
        }

        assertEquals(ArchiveProblem.UNSAFE_ENTRY, error.problem)
        assertFalse(File(root.parentFile, "evil.txt").exists())
        assertFalse(File(root, "ok.txt").exists())
    }

    @Test
    fun `an absolute path is an escape too`() {
        val root = temporaryFolder.newFolder("out")
        val zip = zipOf(mapOf("/etc/passwd" to "root"))

        val error = assertThrows(ArchiveException::class.java) {
            ZipExtractor().extract(ByteArrayInputStream(zip), FileZipSink(root))
        }

        assertEquals(ArchiveProblem.UNSAFE_ENTRY, error.problem)
    }

    @Test
    fun `an archive that expands past its own bytes many times over is a bomb`() {
        val root = temporaryFolder.newFolder("out")
        // Two megabytes of nothing deflates to about two kilobytes, which is the shape of
        // a bomb: a thousand times its own size, while nowhere near the plain size limit.
        // The floor is lowered here so the rule can be seen at a size a test can hold; the
        // shipped floor is 64 MB, so ordinary files never reach it.
        val zip = zipOf(mapOf("flat.bin" to "\u0000".repeat(2 * 1024 * 1024)))

        val error = assertThrows(ArchiveException::class.java) {
            ZipExtractor(ArchiveLimits(ratioFloorBytes = 512L * 1024))
                .extract(ByteArrayInputStream(zip), FileZipSink(root))
        }

        assertEquals(ArchiveProblem.BOMB, error.problem)
    }

    @Test
    fun `an archive that merely compresses well is not a bomb`() {
        val root = temporaryFolder.newFolder("out")
        // Real text, about ten to one: the ratio rule must leave ordinary work alone.
        val prose = "the cat sat on the mat and looked at the file manager\n"
        val zip = zipOf(mapOf("notes.txt" to prose.repeat(20_000)))

        val report = ZipExtractor().extract(ByteArrayInputStream(zip), FileZipSink(root))

        assertTrue(report.isFullSuccess)
        assertEquals(prose.repeat(20_000), File(root, "notes.txt").readText())
    }

    @Test
    fun `an entry is written under a temporary name and published only when whole`() {
        val root = temporaryFolder.newFolder("out")
        val zip = zipOf(mapOf("docs/a.txt" to "alpha", "b.txt" to "beta"))
        val sink = FileZipSink(root)

        val report = ZipExtractor().extract(ByteArrayInputStream(zip), sink)

        assertTrue(report.isFullSuccess)
        assertEquals("alpha", File(root, "docs/a.txt").readText())
        assertEquals("beta", File(root, "b.txt").readText())
        assertEquals(emptyList<String>(), sink.leftovers())
    }

    @Test
    fun `a refused entry leaves neither a half file nor a temporary one`() {
        val root = temporaryFolder.newFolder("out")
        val zip = zipOf(mapOf("flat.bin" to "\u0000".repeat(2 * 1024 * 1024)))
        val sink = FileZipSink(root)

        assertThrows(ArchiveException::class.java) {
            ZipExtractor(ArchiveLimits(ratioFloorBytes = 512L * 1024))
                .extract(ByteArrayInputStream(zip), sink)
        }

        assertFalse(File(root, "flat.bin").exists())
        assertEquals(emptyList<String>(), sink.leftovers())
    }

    @Test
    fun `extraction can be limited to selected entries`() {
        val root = temporaryFolder.newFolder("out")
        val zip = zipOf(
            mapOf(
                "keep/a.txt" to "a",
                "keep/b.txt" to "b",
                "drop/c.txt" to "c",
            ),
        )

        val report = ZipExtractor().extract(
            ByteArrayInputStream(zip),
            FileZipSink(root),
            selection = setOf("keep/a.txt", "keep/b.txt"),
        )

        assertEquals(listOf("keep/a.txt", "keep/b.txt"), report.extracted)
        assertFalse(File(root, "drop/c.txt").exists())
    }

    @Test
    fun `too many entries stops the extraction`() {
        val zip = zipOf((1..5).associate { "file$it.txt" to "x" })
        val root = temporaryFolder.newFolder("out")

        assertThrows(ArchiveException::class.java) {
            ZipExtractor(ArchiveLimits(maxEntries = 3))
                .extract(ByteArrayInputStream(zip), FileZipSink(root))
        }
    }

    @Test
    fun `a single entry larger than the limit stops the extraction`() {
        val zip = zipOf(mapOf("big.bin" to "x".repeat(4096)))
        val root = temporaryFolder.newFolder("out")

        assertThrows(ArchiveException::class.java) {
            ZipExtractor(ArchiveLimits(maxEntryBytes = 1024))
                .extract(ByteArrayInputStream(zip), FileZipSink(root))
        }
    }

    @Test
    fun `created archives read back with the same content`() {
        val archive = ByteArrayOutputStream()
        val written = ZipCreator().create(
            archive,
            listOf(sourceOf("docs/a.txt", "alpha"), sourceOf("b.txt", "beta")),
        )

        assertEquals(listOf("docs/a.txt", "b.txt"), written)

        val root = temporaryFolder.newFolder("out")
        val report = ZipExtractor().extract(
            ByteArrayInputStream(archive.toByteArray()),
            FileZipSink(root),
        )

        assertTrue(report.isFullSuccess)
        assertEquals("alpha", File(root, "docs/a.txt").readText())
        assertEquals("beta", File(root, "b.txt").readText())
    }

    @Test
    fun `creating an archive skips an unsafe entry path`() {
        val archive = ByteArrayOutputStream()
        val written = ZipCreator().create(
            archive,
            listOf(sourceOf("../escape.txt", "bad"), sourceOf("good.txt", "fine")),
        )

        assertEquals(listOf("good.txt"), written)
    }
}
