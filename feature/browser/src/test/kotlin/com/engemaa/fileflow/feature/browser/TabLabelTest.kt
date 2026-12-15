package com.engemaa.fileflow.feature.browser

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * What the strip calls each tab, when two folders share a name.
 *
 * The tab is the only thing on the screen saying which folder a switch goes to, so two tabs
 * reading the same word are two folders he cannot tell apart.
 */
class TabLabelTest {

    private fun tab(id: String, folderId: String, title: String, above: String) = BrowserTab(
        id = id,
        folderId = folderId,
        title = title,
        crumbs = listOf(Crumb("root", "Internal storage"), Crumb(folderId, above), Crumb(folderId + "/" + title, title)),
    )

    @Test
    fun `a name of its own is left alone`() {
        val tabs = listOf(
            tab("a", "root/DCIM", "Photos", "DCIM"),
            tab("b", "root/Documents", "Notes", "Documents"),
        )
        assertEquals("Photos", tabLabel(tabs[0], tabs))
        assertEquals("Notes", tabLabel(tabs[1], tabs))
    }

    @Test
    fun `two folders of the same name say which one they are`() {
        val tabs = listOf(
            tab("a", "root/DCIM", "Photos", "DCIM"),
            tab("b", "root/Pictures", "Photos", "Pictures"),
        )
        assertEquals("Photos (DCIM)", tabLabel(tabs[0], tabs))
        assertEquals("Photos (Pictures)", tabLabel(tabs[1], tabs))
    }

    @Test
    fun `the same folder open twice is not made to look different`() {
        val tabs = listOf(
            tab("a", "root/DCIM", "Photos", "DCIM"),
            tab("b", "root/DCIM", "Photos", "DCIM"),
        )
        assertEquals("Photos", tabLabel(tabs[0], tabs))
        assertEquals("Photos", tabLabel(tabs[1], tabs))
    }

    @Test
    fun `a tab with no name yet still reads as a folder`() {
        val tabs = listOf(
            BrowserTab(id = "a", folderId = "root", title = "", crumbs = emptyList()),
        )
        assertEquals("Folder", tabLabel(tabs[0], tabs))
    }
}
