package com.engemaa.fileflow.feature.browser

import com.engemaa.fileflow.core.model.StorageFile
import org.junit.Assert.assertEquals
import org.junit.Test
import com.engemaa.fileflow.feature.browser.ports.AutoFavourites
import com.engemaa.fileflow.feature.browser.ports.Favourite

/**
 * The folders the device already has, offered as favourites.
 *
 * The rules that matter: one he removed stays gone, and one he pinned himself is
 * not listed twice under two headings.
 */
class AutoFavouritesTest {

    private fun folder(name: String, id: String = "/storage/emulated/0/" + name) = StorageFile(
        id = id,
        name = name,
        parentId = "/storage/emulated/0",
        isDirectory = true,
        size = null,
        modifiedAt = null,
        mimeType = null,
        providerId = "filesystem",
    )

    private val device = listOf(folder("Download"), folder("DCIM"), folder("Pictures"))

    @Test
    fun everyDeviceFolderIsOfferedAtFirst() {
        val visible = AutoFavourites.visible(device, emptyList(), emptySet())

        assertEquals(listOf("Download", "DCIM", "Pictures"), visible.map { it.name })
    }

    @Test
    fun oneHeRemovedStaysGone() {
        val removed = setOf(AutoFavourites.key(device[1]))

        val visible = AutoFavourites.visible(device, emptyList(), removed)

        assertEquals(listOf("Download", "Pictures"), visible.map { it.name })
    }

    @Test
    fun oneHePinnedHimselfIsNotListedTwice() {
        val pinned = listOf(
            Favourite(id = device[0].id, name = "Download", providerId = device[0].providerId),
        )

        val visible = AutoFavourites.visible(device, pinned, emptySet())

        assertEquals(listOf("DCIM", "Pictures"), visible.map { it.name })
    }

    @Test
    fun theKeyKeepsTwoStoragesApart() {
        val a = folder("Download", id = "/storage/emulated/0/Download")
        val b = a.copy(providerId = "saf")

        assertEquals(AutoFavourites.key(a), AutoFavourites.key(a.copy()))
        org.junit.Assert.assertNotEquals(AutoFavourites.key(a), AutoFavourites.key(b))
    }
}
