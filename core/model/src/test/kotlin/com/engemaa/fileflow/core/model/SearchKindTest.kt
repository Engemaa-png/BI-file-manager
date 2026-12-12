package com.engemaa.fileflow.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchKindTest {

    private fun file(name: String, directory: Boolean = false) = StorageFile(
        id = "id-" + name,
        name = name,
        parentId = "root",
        isDirectory = directory,
        size = null,
        modifiedAt = null,
        mimeType = null,
        providerId = "filesystem",
    )

    @Test
    fun `everything matches the all filter`() {
        assertTrue(SearchKind.ALL.matches(file("photo.png")))
        assertTrue(SearchKind.ALL.matches(file("Photos", directory = true)))
    }

    @Test
    fun `folders and files are separated`() {
        assertTrue(SearchKind.FOLDERS.matches(file("Photos", directory = true)))
        assertFalse(SearchKind.FOLDERS.matches(file("photo.png")))
        assertTrue(SearchKind.FILES.matches(file("photo.png")))
        assertFalse(SearchKind.FILES.matches(file("Photos", directory = true)))
    }

    @Test
    fun `kinds follow the extension whatever its case`() {
        assertTrue(SearchKind.IMAGES.matches(file("SHOT.JPG")))
        assertTrue(SearchKind.TEXT.matches(file("notes.md")))
        assertTrue(SearchKind.AUDIO.matches(file("track.flac")))
        assertTrue(SearchKind.VIDEO.matches(file("clip.mkv")))
        assertTrue(SearchKind.ARCHIVES.matches(file("backup.zip")))
    }

    @Test
    fun `a folder is never a picture even with a picture-like name`() {
        assertFalse(SearchKind.IMAGES.matches(file("holiday.jpg", directory = true)))
    }

    @Test
    fun `an unknown extension belongs to no kind but still to all`() {
        assertFalse(SearchKind.TEXT.matches(file("data.xyz")))
        assertFalse(SearchKind.IMAGES.matches(file("data.xyz")))
        assertTrue(SearchKind.ALL.matches(file("data.xyz")))
    }

    @Test
    fun `every kind has a word for its chip`() {
        SearchKind.entries.forEach { kind ->
            assertTrue(kind.name + " has no label", kind.label.isNotEmpty())
        }
        assertEquals("Pictures", SearchKind.IMAGES.label)
    }
}
