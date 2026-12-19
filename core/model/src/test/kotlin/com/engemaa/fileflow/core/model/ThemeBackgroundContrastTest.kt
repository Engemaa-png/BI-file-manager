package com.engemaa.fileflow.core.model

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A background he painted cannot make the app unreadable.
 *
 * The accent and the text colour are both checked against the background they will actually
 * be seen on, so a colour chosen in the theme editor is not allowed to swallow either.
 */
class ThemeBackgroundContrastTest {

    private val backgrounds = listOf(
        0xFF101010.toInt(),
        0xFFF7F3EC.toInt(),
        0xFF2F6B4F.toInt(),
        0xFF8A5300.toInt(),
        0xFF6A4BB5.toInt(),
        0xFF9C4146.toInt(),
    )

    @Test
    fun `the accent stays readable on any background he picks`() {
        backgrounds.forEach { background ->
            listOf(true, false).forEach { dark ->
                val accent = ThemeAccents.colors(ThemeAccents.DEFAULT_SEED, dark, on = background)
                val ratio = ThemeAccents.contrastRatio(accent.primary, background)
                assertTrue(
                    "accent " + Integer.toHexString(accent.primary) +
                        " on " + Integer.toHexString(background) + " was " + ratio,
                    ratio >= ThemeAccents.MIN_CONTRAST,
                )
            }
        }
    }

    @Test
    fun `the text stays readable on any background he picks`() {
        backgrounds.forEach { background ->
            val ink = ThemeText.readable(CatPalette.INK, background)
            val ratio = ThemeAccents.contrastRatio(ink, background)
            assertTrue(
                "ink on " + Integer.toHexString(background) + " was " + ratio,
                ratio >= ThemeAccents.MIN_CONTRAST,
            )
        }
    }

    @Test
    fun `the theme's own background is unchanged when none was chosen`() {
        val plain = ThemeAccents.colors(ThemeAccents.DEFAULT_SEED, dark = false)
        val explicit = ThemeAccents.colors(
            ThemeAccents.DEFAULT_SEED,
            dark = false,
            on = ThemeAccents.LIGHT_BACKGROUND,
        )
        assertTrue(plain == explicit)
    }
}
