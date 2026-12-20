package com.engemaa.fileflow.core.archive

import java.io.ByteArrayInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Opening an archive that is protected.
 *
 * The archives here are real ones, made by 7-Zip and kept in test resources, because the
 * archive library the app depends on can read an encrypted 7z but cannot write one: a test
 * that built its own would be testing a path the app never takes.
 *
 * Three cases have to stay apart: an archive that needs a password (ask for one), a password
 * that does not open it (say so and let him try again), and an archive that is simply broken
 * (say that). Reporting any of them as another sends him looking for the wrong problem.
 */
class ArchivePasswordTest {

    private val password = "open sesame"

    private fun resource(name: String): ByteArray =
        javaClass.getResourceAsStream("/" + name)!!.use { it.readBytes() }

    @Test
    fun `an archive with an encrypted index says it needs a password`() {
        val archive = resource("protected-headers.7z")

        val error = runCatching {
            SevenZArchiveReader().list(ByteArrayInputStream(archive))
        }.exceptionOrNull()

        assertTrue("it failed: " + error, error is ArchiveException)
        assertEquals(ArchiveProblem.NEEDS_PASSWORD, (error as ArchiveException).problem)
    }

    @Test
    fun `the right password lists and extracts it`() {
        val archive = resource("protected-headers.7z")

        val entries = SevenZArchiveReader(password = password)
            .list(ByteArrayInputStream(archive))
        assertEquals(listOf("note.txt"), entries.map { it.path })

        val sink = RecordingSink()
        SevenZExtractor(password = password)
            .extract(ByteArrayInputStream(archive), sink)

        assertEquals(listOf("note.txt"), sink.paths)
        assertEquals("hello", sink.contents["note.txt"])
    }

    @Test
    fun `a wrong password says it is wrong, not that the file is broken`() {
        val archive = resource("protected-headers.7z")

        val error = runCatching {
            SevenZArchiveReader(password = "guess").list(ByteArrayInputStream(archive))
        }.exceptionOrNull()

        assertTrue("it failed: " + error, error is ArchiveException)
        assertEquals(ArchiveProblem.WRONG_PASSWORD, (error as ArchiveException).problem)
    }

    @Test
    fun `an archive whose contents are encrypted opens only with the password`() {
        // The names are readable without a password and the contents are not, which is the
        // other shape a protected 7z comes in.
        val archive = resource("protected-content.7z")

        assertEquals(
            listOf("note.txt"),
            SevenZArchiveReader().list(ByteArrayInputStream(archive)).map { it.path },
        )

        // Without the password the entry does not come out: whatever the library does with
        // it, the report must not claim it was extracted.
        val plain = runCatching {
            SevenZExtractor().extract(ByteArrayInputStream(archive), RecordingSink())
        }
        val nothingCameOut = plain.exceptionOrNull() != null ||
            plain.getOrNull()?.extracted?.isEmpty() == true
        assertTrue(
            "extracting without the password did not produce the file: " +
                plain.exceptionOrNull() + " report=" + plain.getOrNull(),
            nothingCameOut,
        )

        val sink = RecordingSink()
        SevenZExtractor(password = password).extract(ByteArrayInputStream(archive), sink)
        assertEquals("hello", sink.contents["note.txt"])
    }

    /** Keeps what was written, so the test can read it back. */
    private class RecordingSink : ZipSink {
        val paths = mutableListOf<String>()
        val contents = mutableMapOf<String, String>()

        override fun createDirectory(path: String) {
            paths += path
        }

        override fun openEntry(path: String): java.io.OutputStream {
            paths += path
            val bytes = java.io.ByteArrayOutputStream()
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
}
