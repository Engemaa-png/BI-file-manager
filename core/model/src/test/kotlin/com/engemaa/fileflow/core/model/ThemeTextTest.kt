package com.engemaa.fileflow.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTextTest {

    private val light = ThemeAccents.LIGHT_BACKGROUND
    private val dark = ThemeAccents.DARK_BACKGROUND

    @Test
    fun `a readable choice is left alone`() {
        val ink = 0xFF1A1A1A.toInt()
        assertEquals(ink, ThemeText.readable(ink, light))
    }

    @Test
    fun `every preset is readable on both backgrounds`() {
        ThemeText.presets.forEach { preset ->
            listOf(light, dark).forEach { background ->
                val painted = ThemeText.readable(preset.colour, background)
                val ratio = ThemeAccents.contrastRatio(painted, background)
                assertTrue(preset.name + " on " + background + " gave " + ratio, ratio >= ThemeAccents.MIN_CONTRAST)
            }
        }
    }

    @Test
    fun `an unreadable pick is moved until it reads`() {
        // White text on a light background cannot be read; it has to move.
        val moved = ThemeText.readable(0xFFFFFFFF.toInt(), light)
        assertTrue(ThemeAccents.contrastRatio(moved, light) >= ThemeAccents.MIN_CONTRAST)
        // And a black pick on a dark background the same.
        val darkMoved = ThemeText.readable(0xFF000000.toInt(), dark)
        assertTrue(ThemeAccents.contrastRatio(darkMoved, dark) >= ThemeAccents.MIN_CONTRAST)
    }

    @Test
    fun `a typeface survives a round trip through text`() {
        AppTypeface.entries.forEach { face ->
            assertEquals(face, AppTypeface.fromName(face.name))
        }
        assertEquals(AppTypeface.DEFAULT, AppTypeface.fromName("nonsense"))
        assertEquals(AppTypeface.DEFAULT, AppTypeface.fromName(null))
    }
}
