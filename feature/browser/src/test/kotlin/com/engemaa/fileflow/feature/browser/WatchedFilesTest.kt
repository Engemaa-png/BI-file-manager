package com.engemaa.fileflow.feature.browser

import com.engemaa.fileflow.core.model.StorageFile
import org.junit.Assert.assertEquals
import org.junit.Test
import com.engemaa.fileflow.feature.browser.ports.WatchState
import com.engemaa.fileflow.feature.browser.ports.WatchedFile
import com.engemaa.fileflow.feature.browser.ports.WatchedFiles

/**
 * What the app says about a file he follows, the next time it opens.
 *
 * It is a check at open, not a watch in the background: the app compares the file with the
 * way it was when he picked it, and says if it changed, moved or went away.
 */
class WatchedFilesTest {

    private val watched = WatchedFile(
        providerId = "device",
        fileId = "doc-1",
        name = "notes.txt",
        size = 1_200L,
        modifiedAt = 1_766_000_000_000L,
        parentId = "folder-a",
    )

    private fun file(size: Long? = 1_200L, modifiedAt: Long? = 1_766_000_000_000L, parent: String? = "folder-a") =
        StorageFile(
            id = "doc-1",
            name = "notes.txt",
            parentId = parent,
            isDirectory = false,
            size = size,
            modifiedAt = modifiedAt,
            mimeType = "text/plain",
            providerId = "device",
        )

    @Test
    fun `the same file is not news`() {
        assertEquals(WatchState.UNCHANGED, WatchedFiles.stateOf(watched, file()))
    }

    @Test
    fun `a different size is a change`() {
        assertEquals(WatchState.CHANGED, WatchedFiles.stateOf(watched, file(size = 2_400L)))
    }

    @Test
    fun `a different moment is a change`() {
        assertEquals(
            WatchState.CHANGED,
            WatchedFiles.stateOf(watched, file(modifiedAt = 1_766_000_500_000L)),
        )
    }

    @Test
    fun `a file in another folder has moved`() {
        assertEquals(WatchState.MOVED, WatchedFiles.stateOf(watched, file(parent = "folder-b")))
    }

    @Test
    fun `a file that is not there any more is gone`() {
        assertEquals(WatchState.GONE, WatchedFiles.stateOf(watched, null))
    }

    @Test
    fun `a place that will not say which folder a file is in does not read as a move`() {
        assertEquals(WatchState.UNCHANGED, WatchedFiles.stateOf(watched, file(parent = null)))
    }
}
