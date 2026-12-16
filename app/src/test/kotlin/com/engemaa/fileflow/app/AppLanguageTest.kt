package com.engemaa.fileflow.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The languages the app offers, and which way they read.
 *
 * Arabic turning the interface around is the one thing here that changes every screen, so it
 * is a property of the language and not a flag a screen sets for itself.
 */
class AppLanguageTest {

    @Test
    fun `the phone's own language is the default`() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.of(null))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.of("KLINGON"))
        assertNull(AppLanguage.SYSTEM.tag)
    }

    @Test
    fun `each language is found by the name it is stored as`() {
        assertEquals(AppLanguage.ARABIC, AppLanguage.of("ARABIC"))
        assertEquals(AppLanguage.GERMAN, AppLanguage.of("GERMAN"))
        assertEquals("ar", AppLanguage.ARABIC.tag)
        assertEquals("de", AppLanguage.GERMAN.tag)
    }

    @Test
    fun `only arabic reads right to left`() {
        assertTrue(AppLanguage.ARABIC.isRightToLeft)
        assertFalse(AppLanguage.ENGLISH.isRightToLeft)
        assertFalse(AppLanguage.GERMAN.isRightToLeft)
        assertFalse(AppLanguage.SYSTEM.isRightToLeft)
    }

    @Test
    fun `each language is named in itself, so it can be found whatever is on screen`() {
        assertEquals("English", AppLanguage.ENGLISH.ownName)
        assertEquals("العربية", AppLanguage.ARABIC.ownName)
        assertEquals("Deutsch", AppLanguage.GERMAN.ownName)
    }
}
