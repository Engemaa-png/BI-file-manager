package com.engemaa.fileflow.feature.browser.search

import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.operations.SearchHit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What comes first.
 *
 * The name he typed matters most, then how recently the file changed, then how often he has
 * opened it. Each of those is checked on its own, and then together, because a ranking that
 * only works one way at a time is not a ranking.
 */
class SearchRankTest {

    private val now = 1_700_000_000_000L
    private val day = 24L * 60 * 60 * 1000

    private fun file(
        name: String,
        modifiedAgo: Long = 400 * day,
        directory: Boolean = false,
    ) = StorageFile(
        id = name,
        name = name,
        parentId = "root",
        isDirectory = directory,
        size = if (directory) null else 1000L,
        modifiedAt = now - modifiedAgo,
        mimeType = null,
        providerId = "test",
    )

    private fun hit(
        name: String,
        path: String = "Internal",
        modifiedAgo: Long = 400 * day,
        directory: Boolean = false,
    ) = SearchHit(file = file(name, modifiedAgo, directory), folderPath = path)

    @Test
    fun `a name that starts with the words beats one that only holds them`() {
        val starts = SearchRank.score(file("notes.txt"), "Internal", "notes", now = now)
        val holds = SearchRank.score(file("my-notes.txt"), "Internal", "notes", now = now)
        assertTrue("$starts should beat $holds", starts > holds)
    }

    @Test
    fun `a recent file beats an old one with the same name`() {
        val recent = SearchRank.score(file("notes.txt", modifiedAgo = day), "Internal", "notes", now = now)
        val old = SearchRank.score(file("notes.txt"), "Internal", "notes", now = now)
        assertTrue("$recent should beat $old", recent > old)
    }

    @Test
    fun `a file he opens often beats one he never opens`() {
        val often = SearchRank.score(file("notes.txt"), "Internal", "notes", opens = 9, now = now)
        val never = SearchRank.score(file("notes.txt"), "Internal", "notes", opens = 0, now = now)
        assertTrue("$often should beat $never", often > never)
    }

    @Test
    fun `opening a file a hundred times is not worth more than ten`() {
        val ten = SearchRank.score(file("notes.txt"), "Internal", "notes", opens = 10, now = now)
        val hundred = SearchRank.score(file("notes.txt"), "Internal", "notes", opens = 100, now = now)
        assertEquals(ten, hundred)
    }

    @Test
    fun `the order puts the best first, and a folder above a file on the same score`() {
        val hits = listOf(
            hit("my-notes.txt"),
            hit("notes", directory = true),
            hit("notes.txt"),
        )
        val ordered = SearchRank.order(hits, "notes", now = now)
        // The folder and the file match equally well, so the folder comes first: it is the
        // place he can go, and the name that only holds the word stays last.
        assertEquals(listOf("notes", "notes.txt", "my-notes.txt"), ordered.map { it.file.name })
    }

    @Test
    fun `a file he opens wins even against a newer one`() {
        val opened = hit("notes-old.txt", modifiedAgo = 400 * day)
        val newer = hit("notes-new.txt", modifiedAgo = day)
        val ordered = SearchRank.order(
            hits = listOf(newer, opened),
            text = "notes",
            opens = { file -> if (file.name == "notes-old.txt") 10 else 0 },
            now = now,
        )
        assertEquals("notes-old.txt", ordered.first().file.name)
    }
}
