package com.engemaa.fileflow.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The Settings screen's own colours.
 *
 * They are kept apart from the rest of the theme, so setting one must not change the
 * app's own surface or text colour, and clearing one must leave the theme's.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsColoursTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `the settings colours are kept, apart from the rest of the theme`() {
        val store = ThemeStore(context)
        val surface = 0xFF203040.toInt()
        val text = 0xFFF0E0D0.toInt()
        val before = store.settings()

        store.save(before.copy(settingsSurface = surface, settingsText = text))

        val after = ThemeStore(context).settings()
        assertEquals(surface, after.settingsSurface)
        assertEquals(text, after.settingsText)
        assertEquals("the list's own surface is untouched", before.surfaceTint, after.surfaceTint)
        assertEquals("the app's text colour is untouched", before.textColour, after.textColour)
        assertEquals("the menu colours are untouched", before.menuSurface, after.menuSurface)
    }

    @Test
    fun `a settings colour can be taken away again`() {
        val store = ThemeStore(context)
        store.save(store.settings().copy(settingsSurface = 0xFF203040.toInt()))

        store.save(store.settings().copy(settingsSurface = null))

        assertNull(ThemeStore(context).settings().settingsSurface)
    }
}
