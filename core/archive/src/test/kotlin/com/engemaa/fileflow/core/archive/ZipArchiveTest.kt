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
import com.engemaa.fileflow.app.back
import com.engemaa.fileflow.app.read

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
    fun `listing returns safe entries and drops traversal entries`() {
        val zip = zipOf(
            mapOf(
                "docs/report.pdf" to "pdf",
                "notes.txt" to "text",
                "../evil.txt" to "bad",
            ),
        )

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
    fun `extraction never writes outside the destination`() {
        val root = temporaryFolder.newFolder("out")
        val zip = zipOf(mapOf("../evil.txt" to "bad", "ok.txt" to "fine"))

        val report = ZipExtractor().extract(ByteArrayInputStream(zip), FileZipSink(root))

        assertEquals(listOf("../evil.txt"), report.skipped)
        assertFalse(File(root.parentFile, "evil.txt").exists())
        assertEquals("fine", File(root, "ok.txt").readText())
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
