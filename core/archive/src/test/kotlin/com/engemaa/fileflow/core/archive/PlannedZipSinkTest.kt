package com.engemaa.fileflow.core.archive

import java.io.ByteArrayOutputStream
import java.io.OutputStream
import org.junit.Assert.assertEquals
import org.junit.Test

class PlannedZipSinkTest {

    private class Recorder : ZipSink {
        val opened = mutableListOf<String>()
        val committed = mutableListOf<String>()
        val directories = mutableListOf<String>()

        override fun createDirectory(path: String) {
            directories += path
        }

        override fun openEntry(path: String): OutputStream {
            opened += path
            return ByteArrayOutputStream()
        }

        override fun commitEntry(path: String) {
            committed += path
        }
    }

    private fun file(path: String) = ZipEntryInfo(
        path = path,
        isDirectory = false,
        size = 1,
        compressedSize = 1,
        lastModified = 0,
    )

    @Test
    fun `an entry is written under the name the plan chose`() {
        val inner = Recorder()
        val plan = ExtractionRules.plan(
            entries = listOf(file("notes.txt")),
            taken = setOf("notes.txt"),
            choice = ExistingNameChoice.RENAME_ALL,
        )

        val sink = PlannedZipSink(inner, plan)
        sink.openEntry("notes.txt").use { }
        sink.commitEntry("notes.txt")

        assertEquals(listOf("notes (1).txt"), inner.opened)
        assertEquals(listOf("notes (1).txt"), inner.committed)
    }

    @Test
    fun `a skipped entry writes nothing at all`() {
        val inner = Recorder()
        val plan = ExtractionRules.plan(
            entries = listOf(file("notes.txt")),
            taken = setOf("notes.txt"),
            choice = ExistingNameChoice.SKIP_ALL,
        )

        val sink = PlannedZipSink(inner, plan)
        sink.openEntry("notes.txt").use { it.write(byteArrayOf(1, 2, 3)) }
        sink.commitEntry("notes.txt")

        assertEquals(emptyList<String>(), inner.opened)
        assertEquals(emptyList<String>(), inner.committed)
        assertEquals(listOf("notes.txt"), sink.skipped)
    }
}
