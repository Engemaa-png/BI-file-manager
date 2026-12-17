package com.engemaa.fileflow.app

import com.engemaa.fileflow.feature.browser.ports.Favourite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.engemaa.fileflow.app.data.FavouriteEntry

/**
 * The one line a favourite is kept as.
 *
 * A favourite is something he chose, so the format has to read what older builds wrote and
 * give back exactly what it was given: a bookmark that came back as a folder, or without the
 * folder it lives in, would be a choice quietly changed by an update.
 */
class FavouriteEntryTest {

    @Test
    fun `a folder comes back as the folder it was`() {
        val folder = Favourite(id = "/storage/emulated/0/DCIM", name = "DCIM", providerId = "local")
        val back = FavouriteEntry.decode(FavouriteEntry.encode(folder))!!
        assertEquals(folder, back)
        assertFalse(back.isFile)
        assertNull(back.parentId)
    }

    @Test
    fun `a bookmarked file keeps the folder that holds it`() {
        val file = Favourite(
            id = "file-1",
            name = "holiday.mp4",
            providerId = "local",
            isFile = true,
            parentId = "dcim",
            parentName = "DCIM",
        )
        val back = FavouriteEntry.decode(FavouriteEntry.encode(file))!!
        assertEquals(file, back)
        assertTrue(back.isFile)
        assertEquals("dcim", back.parentId)
        assertEquals("DCIM", back.parentName)
    }

    @Test
    fun `an entry written before files could be bookmarked is still a folder`() {
        val back = FavouriteEntry.decode("/storage/emulated/0/DCIM|DCIM|local")!!
        assertEquals("/storage/emulated/0/DCIM", back.id)
        assertEquals("DCIM", back.name)
        assertFalse(back.isFile)
    }

    @Test
    fun `a line this app did not write is nothing rather than a broken favourite`() {
        assertNull(FavouriteEntry.decode(""))
        assertNull(FavouriteEntry.decode("just-a-name"))
        assertNull(FavouriteEntry.decode("id|name"))
    }
}
