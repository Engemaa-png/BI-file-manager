package com.engemaa.fileflow.app

import com.engemaa.fileflow.app.automation.LiveCount
import com.engemaa.fileflow.app.automation.PreviewProblem
import com.engemaa.fileflow.app.automation.PreviewResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The number the builder shows while he edits.
 *
 * Two things matter: it counts what the run would act on, and it says nothing at all when it
 * could not look, because a confident zero from a folder nobody could read is the kind of
 * wrong number a person acts on.
 */
class LiveCountTest {

    @Test
    fun `counts the files a run would act on`() {
        val count = LiveCount.of(PreviewResult(matched = List(3) { file(it) }, looked = 40))
        assertEquals(3, count?.files)
        assertEquals(false, count?.truncated)
        assertEquals(0, count?.unreadable)
    }

    @Test
    fun `says when the folders hold more than the rule reads`() {
        val count = LiveCount.of(PreviewResult(matched = listOf(file(1)), truncated = true))
        assertEquals(true, count?.truncated)
    }

    @Test
    fun `says how many folders it could not read`() {
        val count = LiveCount.of(
            PreviewResult(matched = listOf(file(1)), unreadable = listOf("/a", "/b")),
        )
        assertEquals(2, count?.unreadable)
    }

    @Test
    fun `a preview that could not look has no number`() {
        assertNull(LiveCount.of(PreviewResult(problem = PreviewProblem("denied"))))
    }

    @Test
    fun `nothing matching is a real answer, not a missing one`() {
        val count = LiveCount.of(PreviewResult(matched = emptyList(), looked = 12))
        assertEquals(0, count?.files)
    }

    private fun file(index: Int) = com.engemaa.fileflow.core.automation.AutomationFile(
        id = "/tmp/file-$index.txt",
        name = "file-$index.txt",
        folderPath = "/tmp",
        size = 10,
    )
}
