package com.engemaa.fileflow.feature.browser

import com.engemaa.fileflow.core.model.StorageFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.engemaa.fileflow.feature.browser.list.itemDetail
import com.engemaa.fileflow.feature.browser.ports.DetailField
import com.engemaa.fileflow.feature.browser.ports.DetailSettings

/**
 * Which small details a row shows.
 *
 * The rules that matter: a choice he makes is what is printed, and the row can
 * never be emptied, because a row with nothing under the name cannot be told apart
 * from the next one.
 */
class DetailSettingsTest {

    private val file = StorageFile(
        id = "1",
        name = "report.pdf",
        parentId = "folder",
        isDirectory = false,
        size = 2048,
        modifiedAt = 1_700_000_000_000L,
        mimeType = "application/pdf",
        providerId = "test",
    )

    @Test
    fun theDefaultIsSizeAndDate() {
        val settings = DetailSettings()

        assertTrue(settings.shows(DetailField.SIZE))
        assertTrue(settings.shows(DetailField.DATE))
        assertFalse(settings.shows(DetailField.TYPE))
        assertTrue(itemDetail(file, settings).contains("2.0 KB"))
        assertFalse(itemDetail(file, settings).contains("PDF"))
    }

    @Test
    fun theTypeIsTheExtensionInCapitals() {
        val settings = DetailSettings(fields = setOf(DetailField.TYPE))

        assertEquals("PDF", itemDetail(file, settings))
        assertEquals(
            "Folder",
            itemDetail(file.copy(name = "Photos", isDirectory = true), settings),
        )
    }

    @Test
    fun theLastDetailCannotBeTurnedOff() {
        val onlyDate = DetailSettings(fields = setOf(DetailField.DATE))

        assertEquals(onlyDate, onlyDate.with(DetailField.DATE, false))
        assertEquals(
            setOf(DetailField.DATE, DetailField.TYPE),
            onlyDate.with(DetailField.TYPE, true).fields,
        )
    }
}
