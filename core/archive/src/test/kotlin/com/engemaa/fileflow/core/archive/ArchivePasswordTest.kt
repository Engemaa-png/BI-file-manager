package com.engemaa.fileflow.core.archive

import java.io.ByteArrayInputStream
import java.io.File
import org.apache.commons.compress.archivers.sevenz.AES256Options
import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry
import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Opening an archive that is protected.
 *
 * Three cases have to stay apart: an archive that needs a password (ask for one), a password
 * that does not open it (say so and let him try again), and an archive that is simply broken
 * (say that). Reporting any of them as another sends him looking for the wrong problem.
 */
class ArchivePasswordTest {

    private fun protectedSevenZ(password: String, name: String = "note.txt"): ByteArray {
        val file = File.createTempFile("catfe-protected-", ".7z")
        try {
            SevenZOutputFile(file).use { out ->
                out.setContentMethods(listOf(AES256Options(password.toCharArray())))
                val entry = SevenZArchiveEntry().apply {
                    this.name = name
                    size = 5
                }
                out.putArchiveEntry(entry)
                out.write("hello".toByteArray())
                out.closeArchiveEntry()
            }
            return file.readBytes()
        } finally {
            file.delete()
        }
    }

    @Test
    fun `an archive with a password says it needs one`() {
        val archive = protectedSevenZ("open sesame")

        val error = runCatching {
            SevenZArchiveReader().list(ByteArrayInputStream(archive))
        }.exceptionOrNull()

        assertTrue("it failed: " + error, error is ArchiveException)
        assertEquals(ArchivePassword.NEEDS, (error as ArchiveException).message)
    }

    @Test
    fun `the right password opens it`() {
        val archive = protectedSevenZ("open sesame")

        val entries = SevenZArchiveReader(password = "open sesame")
            .list(ByteArrayInputStream(archive))

        assertEquals(listOf("note.txt"), entries.map { it.path })
    }

    @Test
    fun `a wrong password says it is wrong, not that the file is broken`() {
        val archive = protectedSevenZ("open sesame")

        val error = runCatching {
            SevenZArchiveReader(password = "guess").list(ByteArrayInputStream(archive))
        }.exceptionOrNull()

        assertTrue("it failed: " + error, error is ArchiveException)
        assertEquals(ArchivePassword.WRONG, (error as ArchiveException).message)
    }

    @Test
    fun `an archive with no password is unaffected`() {
        val file = File.createTempFile("catfe-plain-", ".7z")
        val archive = try {
            SevenZOutputFile(file).use { out ->
                val entry = SevenZArchiveEntry().apply {
                    name = "plain.txt"
                    size = 5
                }
                out.putArchiveEntry(entry)
                out.write("hello".toByteArray())
                out.closeArchiveEntry()
            }
            file.readBytes()
        } finally {
            file.delete()
        }

        val entries = SevenZArchiveReader().list(ByteArrayInputStream(archive))

        assertEquals(listOf("plain.txt"), entries.map { it.path })
    }
}
