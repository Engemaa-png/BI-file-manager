package com.engemaa.fileflow.core.model

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The colours a fresh install starts with, held to the same contrast rule as
 * every colour a person can pick.
 */
class CatPaletteTest {

    private val light = ThemeAccents.LIGHT_BACKGROUND
    private val dark = ThemeAccents.DARK_BACKGROUND

    @Test
    fun `the default accent is readable in both modes`() {
        listOf(false, true).forEach { isDark ->
            val accent = ThemeAccents.colors(ThemeAccents.DEFAULT_SEED, isDark)
            val background = if (isDark) dark else light
            assertTrue(
                "accent on " + background,
                ThemeAccents.contrastRatio(accent.primary, background) >= ThemeAccents.MIN_CONTRAST,
            )
            assertTrue(
                "text on the accent",
                ThemeAccents.contrastRatio(accent.primary, accent.onPrimary) >=
                    ThemeAccents.MIN_CONTRAST,
            )
        }
    }

    @Test
    fun `the ink reads on the cream and the cream on the dark brown`() {
        assertTrue(
            ThemeAccents.contrastRatio(CatPalette.INK, CatPalette.CREAM) >=
                ThemeAccents.MIN_CONTRAST,
        )
        assertTrue(
            ThemeAccents.contrastRatio(CatPalette.CREAM, CatPalette.DEEP_BROWN) >=
                ThemeAccents.MIN_CONTRAST,
        )
    }

    @Test
    fun `the peach surface keeps the ink readable`() {
        val painted = SurfaceTint.painted(CatPalette.PEACH, CatPalette.CREAM)
        assertTrue(
            ThemeAccents.contrastRatio(painted, CatPalette.INK) >= ThemeAccents.MIN_CONTRAST,
        )
    }

    @Test
    fun `the panels carry readable text in both modes`() {
        assertTrue(
            ThemeAccents.contrastRatio(CatPalette.SAND, CatPalette.INK) >=
                ThemeAccents.MIN_CONTRAST,
        )
        assertTrue(
            ThemeAccents.contrastRatio(CatPalette.DARK_SAND, CatPalette.CREAM) >=
                ThemeAccents.MIN_CONTRAST,
        )
    }

    @Test
    fun `every panel step carries readable text`() {
        val lightSteps = listOf(
            CatPalette.CREAM_LOW,
            CatPalette.SAND_LIGHT,
            CatPalette.SAND,
            CatPalette.SAND_DEEP,
        )
        lightSteps.forEach { step ->
            assertTrue(
                "ink on " + Integer.toHexString(step),
                ThemeAccents.contrastRatio(CatPalette.INK, step) >= ThemeAccents.MIN_CONTRAST,
            )
        }
        val darkSteps = listOf(
            CatPalette.DEEP_BROWN,
            CatPalette.DEEP_BROWN_HIGH,
            CatPalette.DARK_SAND,
        )
        darkSteps.forEach { step ->
            assertTrue(
                "cream on " + Integer.toHexString(step),
                ThemeAccents.contrastRatio(CatPalette.CREAM, step) >= ThemeAccents.MIN_CONTRAST,
            )
        }
    }

    @Test
    fun `the default seed is the cat brown`() {
        assertTrue(ThemeAccents.DEFAULT_SEED == CatPalette.BROWN)
        assertTrue(ThemeAccents.presets.first().name == "Catfe")
    }
}
