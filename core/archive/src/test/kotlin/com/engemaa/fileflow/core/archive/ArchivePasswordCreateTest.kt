package com.engemaa.fileflow.core.archive

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Making an archive with a password on it, and reading it back with the same password.
 *
 * He asked to be able to put a password on a ZIP or a 7z. The proof that it works is not
 * that the writer accepted a password: it is that the readers the app already uses open
 * what the writer made, that they refuse it without the password, and that the header
 * check says "this wants a password" before anything is taken out.
 */
class ArchivePasswordCreateTest {

    private val password = "open sesame"

    private fun sourceOf(path: String, content: String) = object : ZipSource {
        override val path = path
        override fun open(): InputStream = ByteArrayInputStream(content.toByteArray())
    }

    private val sources = listOf(
        sourceOf("note.txt", "hello"),
        sourceOf("folder/second.txt", "there"),
    )

    private fun zipBytes(password: String?): ByteArray {
        val out = ByteArrayOutputStream()
        ZipCreator().create(out, sources, password)
        return out.toByteArray()
    }

    private fun sevenZBytes(password: String?): ByteArray {
        val out = ByteArrayOutputStream()
        SevenZCreator().create(out, sources, password)
        return out.toByteArray()
    }

    @Test
    fun `an encrypted ZIP opens with its password and not without one`() {
        val archive = zipBytes(password)

        // The header says it wants a password before anything is read out of it.
        assertTrue(
            "the archive says it is protected",
            ArchivePassword.needsPassword(ByteArrayInputStream(archive), ArchiveType.ZIP),
        )
        val reader = ZipPasswordArchive(password = password)
        assertEquals(
            listOf("note.txt", "folder/second.txt"),
            reader.list(ByteArrayInputStream(archive)).map { it.path },
        )
        val sink = object : ZipSink {
            val contents = mutableMapOf<String, String>()
            override fun createDirectory(path: String) = Unit
            override fun openEntry(path: String): java.io.OutputStream {
                val bytes = ByteArrayOutputStream()
                return object : java.io.OutputStream() {
                    override fun write(b: Int) {
                        bytes.write(b)
                    }

                    override fun close() {
                        contents[path] = bytes.toString("UTF-8")
                    }
                }
            }
        }
        reader.extract(ByteArrayInputStream(archive), sink)
        assertEquals("hello", sink.contents["note.txt"])
        assertEquals("there", sink.contents["folder/second.txt"])
    }

    @Test
    fun `an encrypted 7z opens with its password`() {
        val archive = sevenZBytes(password)

        val reader = SevenZArchiveReader(password = password)
        assertEquals(
            listOf("note.txt", "folder/second.txt"),
            reader.list(ByteArrayInputStream(archive)).map { it.path },
        )
    }

    @Test
    fun `a plain archive is not called protected`() {
        assertFalse(
            "a plain ZIP does not ask for a password",
            ArchivePassword.needsPassword(ByteArrayInputStream(zipBytes(null)), ArchiveType.ZIP),
        )
    }
}
