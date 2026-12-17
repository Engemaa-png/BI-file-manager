package com.engemaa.fileflow.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import com.engemaa.fileflow.app.back
import com.engemaa.fileflow.app.read

/**
 * The line the journal keeps so an interrupted copy can be finished later.
 *
 * It has to survive a restart exactly, because a file it gets wrong is a file the retry
 * copies from the wrong place. Nothing about it may be guessed back.
 */
class RepeatRequestTest {

    private fun file(
        id: String = "file-1",
        name: String = "notes.txt",
        parentId: String? = "folder-0",
        isDirectory: Boolean = false,
        size: Long? = 12L,
        modifiedAt: Long? = 1_700_000_000_000L,
        mimeType: String? = "text/plain",
        providerId: String = "local",
    ) = StorageFile(
        id = id,
        name = name,
        parentId = parentId,
        isDirectory = isDirectory,
        size = size,
        modifiedAt = modifiedAt,
        mimeType = mimeType,
        providerId = providerId,
    )

    private fun request(
        kind: RepeatKind = RepeatKind.COPY,
        files: List<StorageFile> = listOf(file()),
    ) = RepeatRequest(
        kind = kind,
        destinationFolderId = "folder-9",
        destinationName = "Downloads",
        files = files,
    )

    @Test
    fun `a request comes back exactly as it went in`() {
        val original = request(
            kind = RepeatKind.MOVE,
            files = listOf(
                file(),
                file(id = "folder-2", name = "Photos", isDirectory = true, size = null, mimeType = null),
                file(id = "file-3", name = "a b.txt", parentId = null, modifiedAt = null),
            ),
        )

        val back = RepeatRequest.decode(original.encode())!!

        assertEquals(RepeatKind.MOVE, back.kind)
        assertEquals("folder-9", back.destinationFolderId)
        assertEquals("Downloads", back.destinationName)
        assertEquals(original.files, back.files)
    }

    @Test
    fun `a value that is not there stays not there instead of becoming empty`() {
        val back = RepeatRequest.decode(
            request(files = listOf(file(parentId = null, mimeType = null, size = null, modifiedAt = null)))
                .encode(),
        )!!

        val only = back.files.single()
        assertNull(only.parentId)
        assertNull(only.mimeType)
        assertNull(only.size)
        assertNull(only.modifiedAt)
        assertEquals("notes.txt", only.name)
    }

    @Test
    fun `a line this version cannot read is nothing rather than a crash`() {
        assertNull(RepeatRequest.decode(null))
        assertNull(RepeatRequest.decode(""))
        assertNull(RepeatRequest.decode("   "))
        assertNull(RepeatRequest.decode("not a request"))
        assertNull(RepeatRequest.decode("SOMETHING_ELSE\u001ffolder\u001fDownloads"))
        // A request whose files all failed to read is not one that can be run.
        assertNull(RepeatRequest.decode("COPY\u001ffolder-9\u001fDownloads"))
    }
}
