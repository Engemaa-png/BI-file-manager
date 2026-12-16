package com.engemaa.fileflow.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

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
    fun `a file reports its kind, size and mime type`() {
        val properties = FilePropertyBuilder.describe(
            file = file("photo.png"),
            location = "Internal storage / DCIM",
            capabilities = readable,
            modifiedFormatter = { "12 Dec 2026" },
        )

        assertEquals("photo.png", properties.name)
        assertEquals("PNG file", properties.kind)
        assertEquals(Numbers.withUnit("2.0 KB"), properties.sizeLabel)
        assertEquals("12 Dec 2026", properties.modifiedLabel)
        assertEquals("Internal storage / DCIM", properties.location)
        assertEquals("image/png", properties.mimeLabel)
        assertTrue(properties.readable)
        assertTrue(properties.writable)
    }

    @Test
    fun `a folder reports itself as a folder and hides the mime type`() {
        val properties = FilePropertyBuilder.describe(
            file = file("Download", directory = true, size = null, mime = null),
            location = "Internal storage",
            capabilities = readable,
            modifiedFormatter = { "1 Jan 2026" },
        )

        assertEquals("Folder", properties.kind)
        assertEquals("Folder", properties.sizeLabel)
        assertNull(properties.mimeLabel)
    }

    @Test
    fun `a file without an extension is just a file`() {
        assertEquals("File", FilePropertyBuilder.kindOf(file("README", mime = null)))
    }

    @Test
    fun `an unknown size says so instead of showing zero`() {
        val properties = FilePropertyBuilder.describe(
            file = file("mystery", size = null, mime = null),
            location = "Internal storage",
            capabilities = readable,
            modifiedFormatter = { "" },
        )

        assertEquals("Unknown", properties.sizeLabel)
    }

    @Test
    fun `a read only provider is reported as read only`() {
        val properties = FilePropertyBuilder.describe(
            file = file("photo.png"),
            location = "Internal storage",
            capabilities = ProviderCapabilities.ReadOnly,
            modifiedFormatter = { "" },
        )

        assertTrue(properties.readable)
        assertTrue(!properties.writable)
    }

    @Test
    fun `the generic octet-stream type is not shown`() {
        val properties = FilePropertyBuilder.describe(
            file = file("data.bin", mime = "application/octet-stream"),
            location = "Internal storage",
            capabilities = readable,
            modifiedFormatter = { "" },
        )

        assertNull(properties.mimeLabel)
    }

    @Test
    fun `a folder's contents are worded with nouns and a size`() {
        assertEquals(
            "3 files in 1 folder, " + Numbers.withUnit("1.5 MB"),
            FilePropertyBuilder.contentsLabel(
                bytes = 1536L * 1024L,
                files = 3,
                folders = 1,
                truncated = false,
            ),
        )
    }

    @Test
    fun `a partial walk says at least`() {
        val label = FilePropertyBuilder.contentsLabel(
            bytes = 0,
            files = 1,
            folders = 0,
            truncated = true,
        )

        assertTrue(label.startsWith("At least 1 file in 0 folders"))
    }
}
