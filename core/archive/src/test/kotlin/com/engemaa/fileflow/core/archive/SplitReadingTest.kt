package com.engemaa.fileflow.core.archive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Finding the parts of a split archive, which is what makes one openable after it was written.
 *
 * The two shapes the writer produces are tested apart, because they are different on purpose:
 * a split ZIP ends with the `.zip` and a split 7z or tar is numbered from .001.
 */
class SplitReadingTest {

    @Test
    fun `a tapped zip with volumes beside it is the last part of a set`() {
        val folder = setOf("photos.z01", "photos.z02", "photos.zip", "other.txt")
        val split = SplitReading.partsOf("photos.zip", folder)
        assertEquals(listOf("photos.z01", "photos.z02", "photos.zip"), split?.parts)
        assertTrue(split!!.complete)
        assertEquals(ArchiveType.ZIP, split.type)
    }

    @Test
    fun `a tapped volume finds the same set`() {
        val folder = setOf("photos.z01", "photos.z02", "photos.zip")
        assertEquals(
            listOf("photos.z01", "photos.z02", "photos.zip"),
            SplitReading.partsOf("photos.z01", folder)?.parts,
        )
    }

    @Test
    fun `a plain zip with nothing beside it is not a set`() {
        assertNull(SplitReading.partsOf("photos.zip", setOf("photos.zip")))
    }

    @Test
    fun `a hole in the volume numbering is named`() {
        val folder = setOf("photos.z01", "photos.z03", "photos.zip")
        val split = SplitReading.partsOf("photos.zip", folder)
        assertEquals(listOf("photos.z02"), split?.missing)
        assertFalse(split!!.complete)
    }

    @Test
    fun `a set that ends early cannot be told apart from a shorter one by name`() {
        // The volume count lives inside the last volume, not in the names, so a deleted last
        // volume reads as a shorter set here. The reader then fails on the joined stream and
        // the screen says a part is missing rather than that the archive is damaged.
        val split = SplitReading.partsOf("photos.zip", setOf("photos.z01", "photos.zip"))
        assertEquals(listOf("photos.z01", "photos.zip"), split?.parts)
        assertTrue(split!!.complete)
    }

    @Test
    fun `seven z and tar parts are numbered from one and in order`() {
        val seven = setOf("backup.7z.001", "backup.7z.002", "backup.7z.003")
        assertEquals(
            listOf("backup.7z.001", "backup.7z.002", "backup.7z.003"),
            SplitReading.partsOf("backup.7z.002", seven)?.parts,
        )
        val tar = setOf("data.tar.001", "data.tar.002")
        assertEquals(
            ArchiveType.TAR,
            SplitReading.partsOf("data.tar.001", tar)?.type,
        )
    }

    @Test
    fun `a hole in a byte range set is named`() {
        val folder = setOf("backup.7z.001", "backup.7z.003")
        assertEquals(listOf("backup.7z.002"), SplitReading.partsOf("backup.7z.001", folder)?.missing)
    }

    @Test
    fun `an ordinary archive is not a set`() {
        assertNull(SplitReading.partsOf("backup.7z", setOf("backup.7z")))
        assertNull(SplitReading.partsOf("notes.txt", setOf("notes.txt")))
    }
}
