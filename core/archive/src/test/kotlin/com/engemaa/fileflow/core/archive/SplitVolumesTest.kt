package com.engemaa.fileflow.core.archive

import org.junit.Assert.assertEquals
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
