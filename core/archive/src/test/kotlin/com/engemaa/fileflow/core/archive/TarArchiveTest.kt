package com.engemaa.fileflow.core.archive

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TarArchiveTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private fun sourceOf(path: String, content: String, known: Boolean = true) =
        object : ZipSource {
            override val path: String = path
            override val size: Long? =
                if (known) content.toByteArray().size.toLong() else null

            override fun open(): InputStream = ByteArrayInputStream(content.toByteArray())
        }

    private fun tarOf(entries: Map<String, String>): ByteArray {
        val bytes = ByteArrayOutputStream()
        TarArchiveOutputStream(bytes).use { tar ->
            entries.forEach { (name, content) ->
                val body = content.toByteArray()
                val entry = TarArchiveEntry(name).apply { size = body.size.toLong() }
                tar.putArchiveEntry(entry)
                tar.write(body)
                tar.closeArchiveEntry()
            }
        }
        return bytes.toByteArray()
    }

    @Test
    fun `a tar is written and read back with the same names and content`() {
        val archive = ByteArrayOutputStream()
        val written = TarCreator().create(
            archive,
            listOf(sourceOf("docs/a.txt", "alpha"), sourceOf("b.txt", "beta")),
        )

        assertEquals(listOf("docs/a.txt", "b.txt"), written)

        val listed = TarArchiveReader().list(ByteArrayInputStream(archive.toByteArray()))
        assertEquals(listOf("docs/a.txt", "b.txt"), listed.map { it.path })
        assertEquals(5L, listed.first().size)

        val root = temporaryFolder.newFolder("out")
        val report = TarExtractor().extract(
            ByteArrayInputStream(archive.toByteArray()),
            FileZipSink(root),
        )

        assertTrue(report.isFullSuccess)
        assertEquals("alpha", File(root, "docs/a.txt").readText())
        assertEquals("beta", File(root, "b.txt").readText())
    }

    @Test
    fun `a source that cannot say its size is measured before it is written`() {
        val archive = ByteArrayOutputStream()
        TarCreator().create(archive, listOf(sourceOf("unknown.txt", "measured", known = false)))

        val listed = TarArchiveReader().list(ByteArrayInputStream(archive.toByteArray()))
        assertEquals(1, listed.size)
        // A tar header carries the length, so a measured entry reads back as its real size.
        assertEquals("measured".length.toLong(), listed.first().size)
    }

    @Test
    fun `a tar holding a link is refused rather than followed`() {
        val bytes = ByteArrayOutputStream()
        TarArchiveOutputStream(bytes).use { tar ->
            val link = TarArchiveEntry("link-to-passwd", TarArchiveEntry.LF_SYMLINK)
            link.linkName = "/etc/passwd"
            tar.putArchiveEntry(link)
            tar.closeArchiveEntry()
        }

        val error = assertThrows(ArchiveException::class.java) {
            TarArchiveReader().list(ByteArrayInputStream(bytes.toByteArray()))
        }
        assertEquals(ArchiveProblem.UNSAFE_ENTRY_TYPE, error.problem)
    }

    @Test
    fun `a tar whose entry leaves the folder is refused whole`() {
        val bytes = tarOf(mapOf("../escape.txt" to "bad", "fine.txt" to "ok"))

        val error = assertThrows(ArchiveException::class.java) {
            TarArchiveReader().list(ByteArrayInputStream(bytes))
        }
        assertEquals(ArchiveProblem.UNSAFE_ENTRY, error.problem)
    }

    @Test
    fun `creating a tar skips a name that would leave the archive`() {
        val archive = ByteArrayOutputStream()
        val written = TarCreator().create(
            archive,
            listOf(sourceOf("../escape.txt", "bad"), sourceOf("good.txt", "fine")),
        )

        assertEquals(listOf("good.txt"), written)
    }
}
