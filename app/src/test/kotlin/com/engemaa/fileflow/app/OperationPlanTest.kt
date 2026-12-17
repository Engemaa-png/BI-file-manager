package com.engemaa.fileflow.app

import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.feature.browser.ports.OperationPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What a copy, a move or a delete would do to each file, worked out before it happens.
 *
 * The point is the per-file answer: a count cannot be checked, a name can. The rename rule
 * here has to match what the operation really does, or the dry run is a second opinion that
 * lies.
 */
class OperationPlanTest {

    private fun file(name: String, directory: Boolean = false) = StorageFile(
        id = "/here/" + name,
        name = name,
        parentId = "/here",
        isDirectory = directory,
        size = if (directory) null else 10L,
        modifiedAt = 0L,
        mimeType = if (directory) null else "text/plain",
        providerId = "device",
    )

    @Test
    fun `a name that is free is copied as it is`() {
        val steps = OperationPlan.paste(listOf(file("note.txt")), taken = emptySet(), moving = false)

        assertEquals("note.txt", steps.single().name)
        assertTrue(steps.single().outcome, steps.single().outcome.startsWith("Copied"))
    }

    @Test
    fun `a taken name is numbered, and the line says why`() {
        val steps = OperationPlan.paste(
            files = listOf(file("note.txt")),
            taken = setOf("note.txt"),
            moving = true,
        )

        val outcome = steps.single().outcome
        assertTrue(outcome, outcome.contains("\"note (1).txt\""))
        assertTrue(outcome, outcome.contains("already there"))
        assertTrue(outcome, outcome.startsWith("Moved"))
    }

    @Test
    fun `two files that want the same name get different numbers`() {
        val steps = OperationPlan.paste(
            files = listOf(file("a.txt"), file("a.txt")),
            taken = setOf("a.txt"),
            moving = false,
        )

        assertTrue(steps[0].outcome, steps[0].outcome.contains("a (1).txt"))
        assertTrue(steps[1].outcome, steps[1].outcome.contains("a (2).txt"))
    }

    @Test
    fun `a folder keeps its whole name and only gains a number`() {
        assertEquals("Photos (1)", OperationPlan.freeName("Photos", setOf("Photos")))
        assertEquals("Photos (2)", OperationPlan.freeName("Photos", setOf("Photos", "Photos (1)")))
        assertEquals("note (1).txt", OperationPlan.freeName("note.txt", setOf("note.txt")))
    }

    @Test
    fun `a delete says what happens to each file, and that a folder goes with its contents`() {
        val steps = OperationPlan.delete(listOf(file("note.txt"), file("Photos", directory = true)))

        assertEquals(listOf("note.txt", "Photos"), steps.map { it.name })
        assertEquals("Deleted for good", steps[0].outcome)
        assertEquals("Deleted with everything inside it", steps[1].outcome)
    }
}
