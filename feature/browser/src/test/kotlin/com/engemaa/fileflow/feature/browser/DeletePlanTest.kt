package com.engemaa.fileflow.feature.browser

import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.feature.browser.ports.BinBridge.BinKeep
import com.engemaa.fileflow.feature.browser.ports.planDelete
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * What a delete removes from the device.
 *
 * He reported that deleting a file put it in the bin and left it in the folder
 * as well, so the delete looked like it had not happened. The rule the plan
 * holds: a file the bin has a copy of is removed from where it was, a file the
 * settings do not keep goes for good, and a file the bin could not copy stays.
 */
class DeletePlanTest {

    private fun file(id: String) = StorageFile(
        id = id,
        name = id + ".txt",
        parentId = "folder",
        isDirectory = false,
        size = 10L,
        modifiedAt = 0L,
        mimeType = "text/plain",
        providerId = "local",
    )

    private val one = file("one")
    private val two = file("two")
    private val three = file("three")

    @Test
    fun `a file the bin keeps is removed from where it was`() {
        val plan = planDelete(listOf(one), mapOf("one" to BinKeep.KEPT))
        assertEquals(listOf(one), plan.held)
        assertEquals(listOf(one), plan.toDelete)
        assertEquals(emptyList<StorageFile>(), plan.leftAlone)
    }

    @Test
    fun `a file the bin refuses is deleted for good`() {
        val plan = planDelete(listOf(one), mapOf("one" to BinKeep.REFUSED))
        assertEquals(listOf(one), plan.gone)
        assertEquals(listOf(one), plan.toDelete)
    }

    @Test
    fun `a file the bin could not copy is left alone`() {
        val plan = planDelete(listOf(one), mapOf("one" to BinKeep.FAILED))
        assertEquals(emptyList<StorageFile>(), plan.toDelete)
        assertEquals(listOf(one), plan.leftAlone)
    }

    @Test
    fun `with the bin off every file goes for good`() {
        val plan = planDelete(listOf(one, two), emptyMap())
        assertEquals(listOf(one, two), plan.gone)
        assertEquals(listOf(one, two), plan.toDelete)
    }

    @Test
    fun `a mixed delete removes what it can and keeps what it could not copy`() {
        val plan = planDelete(
            listOf(one, two, three),
            mapOf("one" to BinKeep.KEPT, "two" to BinKeep.FAILED, "three" to BinKeep.REFUSED),
        )
        assertEquals(listOf(one), plan.held)
        assertEquals(listOf(three), plan.gone)
        assertEquals(listOf(two), plan.leftAlone)
        assertEquals(listOf(one, three), plan.toDelete)
    }
}
