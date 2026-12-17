package com.engemaa.fileflow.feature.browser

import com.engemaa.fileflow.core.model.SortDirection
import com.engemaa.fileflow.core.model.SortField
import com.engemaa.fileflow.core.model.SortSpec
import com.engemaa.fileflow.core.model.StorageFile
import org.junit.Assert.assertEquals
import org.junit.Test
import com.engemaa.fileflow.app.back

/**
 * The rule the manual order has to keep: changing the active sort must never
 * change or discard the arrangement, and coming back to manual must return it
 * exactly as it was left.
 */
class ManualOrderStateTest {

    private fun file(name: String, directory: Boolean = false) = StorageFile(
        id = "id-" + name,
        name = name,
        parentId = "folder",
        isDirectory = directory,
        size = 1,
        modifiedAt = 0,
        mimeType = null,
        providerId = "test",
    )

    private val items = listOf(
        file("alpha.txt"),
        file("Bravo", directory = true),
        file("charlie.txt"),
        file("delta.txt"),
    )

    private val arranged = listOf("id-delta.txt", "id-alpha.txt", "id-charlie.txt", "id-Bravo")

    @Test
    fun `manual mode keeps folders grouped on top and the arrangement inside each group`() {
        val state = BrowserUiState(
            items = items,
            sort = SortSpec(SortField.MANUAL),
            manualOrder = arranged,
        )

        assertEquals(
            listOf("Bravo", "delta.txt", "alpha.txt", "charlie.txt"),
            state.visibleItems.map { it.name },
        )
    }

    @Test
    fun `switching to name and back keeps the arrangement untouched`() {
        val manual = BrowserUiState(
            items = items,
            sort = SortSpec(SortField.MANUAL),
            manualOrder = arranged,
        )

        val byName = manual.copy(sort = SortSpec(SortField.NAME, SortDirection.ASCENDING))
        assertEquals(
            listOf("Bravo", "alpha.txt", "charlie.txt", "delta.txt"),
            byName.visibleItems.map { it.name },
        )
        assertEquals(arranged, byName.manualOrder)

        val backToManual = byName.copy(sort = SortSpec(SortField.MANUAL))
        assertEquals(
            listOf("Bravo", "delta.txt", "alpha.txt", "charlie.txt"),
            backToManual.visibleItems.map { it.name },
        )
        assertEquals(arranged, backToManual.manualOrder)
    }

    @Test
    fun `items the arrangement does not mention come after it, in name order`() {
        val state = BrowserUiState(
            items = items + file("echo.txt") + file("foxtrot.txt"),
            sort = SortSpec(SortField.MANUAL),
            manualOrder = arranged,
        )

        assertEquals(
            listOf("Bravo", "delta.txt", "alpha.txt", "charlie.txt", "echo.txt", "foxtrot.txt"),
            state.visibleItems.map { it.name },
        )
    }

    @Test
    fun `an arrangement for files that are gone is ignored rather than shown`() {
        val state = BrowserUiState(
            items = listOf(file("alpha.txt")),
            sort = SortSpec(SortField.MANUAL),
            manualOrder = listOf("id-gone.txt", "id-alpha.txt"),
        )

        assertEquals(listOf("alpha.txt"), state.visibleItems.map { it.name })
    }

    @Test
    fun `manual mode with nothing arranged falls back to name order`() {
        val state = BrowserUiState(items = items, sort = SortSpec(SortField.MANUAL))

        assertEquals(
            listOf("Bravo", "alpha.txt", "charlie.txt", "delta.txt"),
            state.visibleItems.map { it.name },
        )
    }
}
