package com.engemaa.fileflow.feature.browser

import com.engemaa.fileflow.core.model.LoggedOperation
import com.engemaa.fileflow.core.model.LoggedOperationKind
import org.junit.Assert.assertEquals
import org.junit.Test
import com.engemaa.fileflow.feature.browser.pages.HistoryFilters

/**
 * The filter on the history page.
 *
 * He asked to be able to look at one kind of thing at a time - the deletes, say - instead of
 * reading the whole record. The choice is a pure list operation, so it is tested here rather
 * than through a screen.
 */
class HistoryFiltersTest {

    private fun operation(id: String, kind: LoggedOperationKind) = LoggedOperation(
        id = id,
        kind = kind,
        atMillis = 1_766_000_000_000,
    )

    private val history = listOf(
        operation("a", LoggedOperationKind.COPY),
        operation("b", LoggedOperationKind.DELETE),
        operation("c", LoggedOperationKind.DELETE),
        operation("d", LoggedOperationKind.RENAME),
    )

    @Test
    fun `all shows everything`() {
        assertEquals(history, HistoryFilters.matching(history, null))
    }

    @Test
    fun `one kind shows only that kind`() {
        assertEquals(
            listOf("b", "c"),
            HistoryFilters.matching(history, LoggedOperationKind.DELETE).map { it.id },
        )
    }

    @Test
    fun `only the kinds the record holds are offered`() {
        assertEquals(
            listOf(LoggedOperationKind.RENAME, LoggedOperationKind.COPY, LoggedOperationKind.DELETE),
            HistoryFilters.kinds(history),
        )
    }

    @Test
    fun `an empty record offers no kinds at all`() {
        assertEquals(emptyList<LoggedOperationKind>(), HistoryFilters.kinds(emptyList()))
    }

    @Test
    fun `every kind has a word of its own`() {
        val labels = LoggedOperationKind.entries.map { HistoryFilters.label(it) }
        assertEquals(LoggedOperationKind.entries.size, labels.toSet().size)
    }
}
