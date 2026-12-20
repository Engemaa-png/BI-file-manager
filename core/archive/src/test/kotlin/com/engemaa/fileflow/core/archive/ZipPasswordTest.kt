package com.engemaa.fileflow.core.archive

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A protected ZIP, in both of the shapes it comes in.
 *
 * The archives here are real ones, made by `zip` (the old ZipCrypto kind) and by 7-Zip (the
 * AES kind), and kept as test resources: the point is that the app opens what a person
 * actually has, not what a test can make for itself.
 */
class ZipPasswordTest {

    private val password = "open sesame"

    private fun resource(name: String): ByteArray =
        javaClass.getResourceAsStream("/" + name)!!.use { it.readBytes() }

    private class Sink : ZipSink {
        val contents = mutableMapOf<String, String>()

        override fun createDirectory(path: String) = Unit

        override fun openEntry(path: String): OutputStream {
            val bytes = ByteArrayOutputStream()
            return object : OutputStream() {
                override fun write(b: Int) {
                    bytes.write(b)
                }

                override fun close() {
                    contents[path] = bytes.toString("UTF-8")
                }
            }
        }
    }

    @Test
    fun `a ZipCrypto entry opens with its password`() {
        val archive = resource("zc.zip")

        assertEquals(
            listOf("note.txt"),
            ZipPasswordArchive(password = password).list(ByteArrayInputStream(archive)).map { it.path },
        )
        val sink = Sink()
        ZipPasswordArchive(password = password).extract(ByteArrayInputStream(archive), sink)
        assertEquals("hello", sink.contents["note.txt"])
    }

    @Test
    fun `an AES entry opens with its password`() {
        val archive = resource("aes.zip")

        assertEquals(
            listOf("note.txt"),
            ZipPasswordArchive(password = password).list(ByteArrayInputStream(archive)).map { it.path },
        )
        val sink = Sink()
        ZipPasswordArchive(password = password).extract(ByteArrayInputStream(archive), sink)
        assertEquals("hello", sink.contents["note.txt"])
    }

    @Test
    fun `a wrong password is said plainly`() {
        listOf("zc.zip", "aes.zip").forEach { name ->
            val error = runCatching {
                ZipPasswordArchive(password = "guess").extract(ByteArrayInputStream(resource(name)), Sink())
            }.exceptionOrNull()

            assertTrue(name + " failed: " + error, error is ArchiveException)
            assertEquals(name, ArchiveProblem.WRONG_PASSWORD, (error as ArchiveException).problem)
        }
    }

    @Test
    fun `a protected archive with no password asks for one`() {
        listOf("zc.zip", "aes.zip").forEach { name ->
            val error = runCatching {
                ZipPasswordArchive().extract(ByteArrayInputStream(resource(name)), Sink())
            }.exceptionOrNull()

            assertTrue(name + " failed: " + error, error is ArchiveException)
            assertEquals(name, ArchiveProblem.NEEDS_PASSWORD, (error as ArchiveException).problem)
        }
    }
}
