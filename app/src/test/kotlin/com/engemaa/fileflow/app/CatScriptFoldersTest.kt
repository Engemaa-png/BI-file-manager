package com.engemaa.fileflow.app

import com.engemaa.fileflow.app.automation.CatScriptFolders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The folder suggestions in the script editor.
 *
 * They have to be paths that exist: a suggestion is read from the folder it sits in, so an
 * unreadable folder gives an empty row rather than an invented path.
 */
class CatScriptFoldersTest {

    private val tree = mapOf(
        "/storage/emulated/0" to listOf("Download", "Documents", "DCIM"),
        "/storage/emulated/0/Download" to listOf("Old"),
    )

    private fun list(path: String): List<String> = tree[path].orEmpty()

    @Test
    fun `what is typed is the text inside the last from line`() {
        assertEquals("/a", CatScriptFolders.typedPath("rule \"x\" {\n  from \"/a\" recursive"))
        assertEquals("/b", CatScriptFolders.typedPath("from \"/a\"\nfrom \"/b"))
        assertNull(CatScriptFolders.typedPath("rule \"x\" {\n  do quarantine"))
    }

    @Test
    fun `a partly typed name offers the folders that continue it`() {
        val suggestions = CatScriptFolders.suggest("/storage/emulated/0/Dow", "/", ::list)
        assertEquals(listOf("/storage/emulated/0/Download"), suggestions)
    }

    @Test
    fun `a blank path offers the folders where he already was`() {
        val suggestions = CatScriptFolders.suggest("", "/storage/emulated/0", ::list)
        assertEquals(
            listOf(
                "/storage/emulated/0/DCIM",
                "/storage/emulated/0/Documents",
                "/storage/emulated/0/Download",
            ),
            suggestions,
        )
    }

    @Test
    fun `a folder that cannot be read offers nothing`() {
        assertEquals(emptyList<String>(), CatScriptFolders.suggest("/nowhere/x", "/nowhere", ::list))
    }

    @Test
    fun `a trailing slash offers what is inside`() {
        val suggestions = CatScriptFolders.suggest("/storage/emulated/0/Download/", "/", ::list)
        assertEquals(listOf("/storage/emulated/0/Download/Old"), suggestions)
    }
}
