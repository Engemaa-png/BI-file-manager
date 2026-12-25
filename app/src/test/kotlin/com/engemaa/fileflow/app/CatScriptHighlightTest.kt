package com.engemaa.fileflow.app

import com.engemaa.fileflow.app.automation.CatScriptHighlight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The colouring in the script editor.
 *
 * It colours words by what they are, not by what the reader accepted, so a misspelled action
 * stays plain rather than pretending to be a keyword: the reader is what says a script is
 * wrong, and it says it in words.
 */
class CatScriptHighlightTest {

    private fun coloured(text: String): List<String> {
        val styled = CatScriptHighlight.colour(text)
        return styled.spanStyles.map { text.substring(it.start, it.end) }
    }

    @Test
    fun `a keyword and an action are coloured and a plain word is not`() {
        val words = coloured("rule \"x\" { where ext == \"apk\" do quarantine }")
        assertTrue(words.contains("rule"))
        assertTrue(words.contains("where"))
        assertTrue(words.contains("do"))
        assertTrue(words.contains("quarantine"))
        assertTrue("a field name is coloured", words.contains("ext"))
        assertTrue("a quoted value is one span", words.contains("\"apk\""))
        assertTrue("a misspelled action stays plain", words.none { it == "moev" })
    }

    @Test
    fun `a misspelled action is not coloured as an action`() {
        val words = coloured("do moev \"/b\"")
        assertTrue(words.none { it == "moev" })
    }

    @Test
    fun `a number with its unit is one span`() {
        assertTrue(coloured("age > 7d").contains("7d"))
        assertTrue(coloured("size > 10mb").contains("10mb"))
    }

    @Test
    fun `a comment is coloured to the end of its line`() {
        val words = coloured("# keep the newest\nrule \"x\" {")
        assertTrue(words.contains("# keep the newest"))
    }

    @Test
    fun `an unclosed quote colours to the end without throwing`() {
        val words = coloured("from \"/a")
        assertEquals(listOf("from", "\"/a"), words)
    }
}
