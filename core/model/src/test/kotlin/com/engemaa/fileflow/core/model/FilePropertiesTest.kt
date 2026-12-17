package com.engemaa.fileflow.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.engemaa.fileflow.app.back
import com.engemaa.fileflow.app.describe
import com.engemaa.fileflow.app.read

/**
 * What the details sheet is handed.
 *
 * The sheet words these facts in the language the app is speaking, so the facts themselves
 * carry no words: a size already written the app's way, a moment in time, a flag.
 */
class FilePropertiesTest {

    private fun file(
        name: String,
        directory: Boolean = false,
        size: Long? = 2048,
        modified: Long? = 1_700_000_000_000L,
        mime: String? = "image/png",
    ) = StorageFile(
        id = "id-" + name,
        name = name,
        parentId = "parent",
        isDirectory = directory,
        size = size,
        modifiedAt = modified,
        mimeType = mime,
        providerId = "test",
    )

    private val readable = ProviderCapabilities()

    @Test
    fun `a file reports its name, ending, size and moment`() {
        val properties = FilePropertyBuilder.describe(
            file = file("photo.png"),
            location = listOf("Internal storage", "DCIM"),
            capabilities = readable,
        )

        assertEquals("photo.png", properties.name)
        assertFalse(properties.isDirectory)
        assertEquals("png", properties.extension)
        assertEquals(Numbers.withUnit("2.0 KB"), properties.sizeLabel)
        assertEquals(1_700_000_000_000L, properties.modifiedAt)
        assertEquals(listOf("Internal storage", "DCIM"), properties.location)
        assertEquals("image/png", properties.mimeType)
        assertTrue(properties.readable)
        assertTrue(properties.writable)
    }

    @Test
    fun `a folder has no size of its own and hides the mime type`() {
        val properties = FilePropertyBuilder.describe(
            file = file("Download", directory = true, size = null, mime = null),
            location = listOf("Internal storage"),
            capabilities = readable,
        )

        assertTrue(properties.isDirectory)
        assertEquals("", properties.sizeLabel)
        assertNull(properties.mimeType)
    }

    @Test
    fun `an unknown size is left empty for the screen to word`() {
        val properties = FilePropertyBuilder.describe(
            file = file("mystery", size = null, mime = null),
            location = listOf("Internal storage"),
            capabilities = readable,
        )

        assertEquals("", properties.sizeLabel)
    }

    @Test
    fun `a file without an ending still reports itself`() {
        val properties = FilePropertyBuilder.describe(
            file = file("README", mime = null),
            location = listOf("Internal storage"),
            capabilities = readable,
        )

        assertEquals("", properties.extension)
        assertFalse(properties.isDirectory)
    }

    @Test
    fun `a read only provider is reported as read only`() {
        val properties = FilePropertyBuilder.describe(
            file = file("photo.png"),
            location = listOf("Internal storage"),
            capabilities = ProviderCapabilities.ReadOnly,
        )

        assertTrue(properties.readable)
        assertFalse(properties.writable)
    }

    @Test
    fun `the generic octet-stream type is not shown`() {
        val properties = FilePropertyBuilder.describe(
            file = file("data.bin", mime = "application/octet-stream"),
            location = listOf("Internal storage"),
            capabilities = readable,
        )

        assertNull(properties.mimeType)
    }

    @Test
    fun `a folder's contents are handed back as counts`() {
        val contents = FilePropertyBuilder.contents(
            bytes = 1536L * 1024L,
            files = 3,
            folders = 1,
            truncated = false,
        )

        assertEquals(1536L * 1024L, contents.bytes)
        assertEquals(3, contents.files)
        assertEquals(1, contents.folders)
        assertFalse(contents.truncated)
    }
}
