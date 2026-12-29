package com.engemaa.fileflow.core.archive

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SplitVolumesTest {

    @Test
    fun `a file smaller than the part size is one part`() {
        assertEquals(listOf(500L), SplitVolumes.sizes(500, 1000))
        assertEquals(listOf(500L), SplitVolumes.sizes(500, null))
    }

    @Test
    fun `the last part carries what is left`() {
        assertEquals(listOf(1000L, 1000L, 250L), SplitVolumes.sizes(2250, 1000))
    }

    @Test
    fun `an exact multiple does not add an empty part`() {
        assertEquals(listOf(1000L, 1000L), SplitVolumes.sizes(2000, 1000))
    }

    @Test
    fun `a split zip numbers its volumes and the last one is the zip`() {
        assertEquals(
            listOf("photos.z01", "photos.z02", "photos.zip"),
            SplitVolumes.namesFor("photos", ArchiveType.ZIP, 3),
        )
    }

    @Test
    fun `a split zip past nine volumes keeps counting`() {
        val names = SplitVolumes.namesFor("photos", ArchiveType.ZIP, 11)

        assertEquals("photos.z09", names[8])
        assertEquals("photos.z10", names[9])
        assertEquals("photos.zip", names[10])
    }

    @Test
    fun `a split 7z is numbered byte ranges ending in 001`() {
        assertEquals(
            listOf("photos.7z.001", "photos.7z.002", "photos.7z.003"),
            SplitVolumes.namesFor("photos", ArchiveType.SEVEN_Z, 3),
        )
    }

    @Test
    fun `a name that already has an ending is not doubled`() {
        assertEquals("photos.z01", SplitVolumes.nameFor("photos.zip", ArchiveType.ZIP, 0, 2))
        assertEquals("photos.zip", SplitVolumes.nameFor("photos.zip", ArchiveType.ZIP, 1, 2))
    }

    @Test
    fun `a missing part is named`() {
        val expected = SplitVolumes.namesFor("photos", ArchiveType.ZIP, 3)

        assertEquals(
            listOf("photos.z02"),
            SplitVolumes.missing(expected, setOf("photos.z01", "photos.zip")),
        )
    }

    @Test
    fun `part names are compared without caring about case`() {
        val expected = SplitVolumes.namesFor("photos", ArchiveType.SEVEN_Z, 2)

        assertEquals(
            emptyList<String>(),
            SplitVolumes.missing(expected, setOf("PHOTOS.7Z.001", "photos.7z.002")),
        )
    }
}

/** The writing side of a split archive: where a volume may end, and what is left. */
class SplitWritingTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private fun sourceOf(path: String, content: String) = object : ZipSource {
        override val path: String = path
        override fun open(): InputStream = ByteArrayInputStream(content.toByteArray())
    }

    @Test
    fun `a split ZIP ends its volumes between entries and reads back whole`() {
        val dir = temporaryFolder.newFolder("parts")
        // Bytes that do not compress, so a part size means what it says: a folder of text
        // would fit several entries into one part and the cut would never be reached.
        val noise = java.util.Random(7)
        val sources = (1..6).map { index ->
            val bytes = ByteArray(400).also { noise.nextBytes(it) }
            object : ZipSource {
                override val path: String = "file$index.bin"
                override val size: Long = bytes.size.toLong()
                override fun open(): InputStream = ByteArrayInputStream(bytes)
            }
        }

        val volumes = ZipCreator().createSplit(
            directory = dir,
            baseName = "photos",
            sources = sources,
            partBytes = 400,
        )

        assertTrue("expected more than one volume", volumes.size > 1)
        // A split ZIP is the same bytes as the whole archive, so joining the volumes in
        // order has to give something the reader can list: that is what proves the entries
        // were not cut in two and the offsets still add up.
        val joined = ByteArrayOutputStream()
        volumes.forEach { volume -> volume.inputStream().use { it.copyTo(joined) } }
        val listed = ZipArchiveReader().list(ByteArrayInputStream(joined.toByteArray()))
        assertEquals(sources.map { it.path }, listed.map { it.path })
    }

    @Test
    fun `a cut 7z is a plain byte range and adds up to the whole archive`() {
        val dir = temporaryFolder.newFolder("cut")
        val whole = File(dir, "whole.bin")
        val bytes = ByteArray(1000) { (it % 251).toByte() }
        whole.writeBytes(bytes)

        val volumes = VolumeCutter.cut(whole, dir, "backup", 300)

        assertEquals(4, volumes.size)
        assertEquals(300L, volumes.first().length())
        assertEquals(100L, volumes.last().length())
        val joined = ByteArrayOutputStream()
        volumes.forEach { volume -> volume.inputStream().use { it.copyTo(joined) } }
        assertTrue(joined.toByteArray().contentEquals(bytes))
    }
}
