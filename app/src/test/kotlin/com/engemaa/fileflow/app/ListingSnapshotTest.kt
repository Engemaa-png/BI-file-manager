package com.engemaa.fileflow.app

import com.engemaa.fileflow.core.model.StorageFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.engemaa.fileflow.app.data.ListingSnapshot

class ListingSnapshotTest {

    private fun file(name: String, directory: Boolean = false) = StorageFile(
        id = "id-" + name,
        name = name,
        parentId = "/docs",
        isDirectory = directory,
        size = if (directory) null else 1234L,
        modifiedAt = 1_700_000_000_000L,
        mimeType = if (directory) null else "text/plain",
        providerId = "sftp",
    )

    @Test
    fun `a folder comes back as it went in`() {
        val files = listOf(file("notes.txt"), file("photos", directory = true))
        val decoded = ListingSnapshot.decode(ListingSnapshot.encode(files, 1_800_000_000_000L))
        assertTrue(decoded != null)
        val (back, readAt) = decoded!!
        assertEquals(1_800_000_000_000L, readAt)
        assertEquals(files, back)
    }

    @Test
    fun `a folder is still a folder after a restart`() {
        val (back, _) = ListingSnapshot.decode(
            ListingSnapshot.encode(listOf(file("photos", directory = true)), 1L),
        )!!
        assertTrue(back.first().isDirectory)
        assertNull(back.first().size)
    }

    @Test
    fun `text that is not a snapshot is refused rather than half-read`() {
        assertNull(ListingSnapshot.decode("not json"))
        assertNull(ListingSnapshot.decode("""{"files":[]}"""))
        assertNull(ListingSnapshot.decode("""{"readAt":5}"""))
    }

    @Test
    fun `an entry with no name is dropped, not kept as a blank row`() {
        val text = """{"readAt":5,"files":[{"id":"a"},{"id":"b","name":"b.txt"}]}"""
        val (back, _) = ListingSnapshot.decode(text)!!
        assertEquals(1, back.size)
        assertEquals("b.txt", back.first().name)
    }
}
