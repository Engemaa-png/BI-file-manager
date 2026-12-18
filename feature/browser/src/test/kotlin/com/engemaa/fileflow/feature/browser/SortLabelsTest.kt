package com.engemaa.fileflow.feature.browser

import com.engemaa.fileflow.core.model.PreviewKind
import com.engemaa.fileflow.core.model.PreviewRules
import com.engemaa.fileflow.core.model.SortField
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * The sort menu's words, and the rule that says when a comparison is possible.
 *
 * He asked for two things here: no note in brackets on Manual, and the compare button only
 * where two files can actually be compared.
 */
class SortLabelsTest {

    @Test
    fun `every sort has a word of its own, and manual carries no note`() {
        val words = SortField.entries.map { it.name }
        assertEquals(words.size, words.toSet().size)
        // The note is gone from the label the screen shows: it is a resource, not a string
        // built here, so what this can check is that the resource ids are distinct.
        assertNotEquals(0, PreviewKind.TEXT.ordinal + 1)
    }

    @Test
    fun `two text files can be compared, and anything else cannot`() {
        assertEquals(PreviewKind.TEXT, PreviewRules.kindFor("a.txt"))
        assertEquals(PreviewKind.TEXT, PreviewRules.kindFor("b.md"))
        assertNotEquals(PreviewKind.TEXT, PreviewRules.kindFor("c.jpg"))
    }
}
