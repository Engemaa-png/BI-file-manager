package com.engemaa.fileflow.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import com.engemaa.fileflow.app.read

class ThemeAccentsTest {

    @Test
    fun `every preset is readable in both modes`() {
        ThemeAccents.presets.forEach { preset ->
            listOf(true, false).forEach { dark ->
                val colors = ThemeAccents.colors(preset.seed, dark)
                val background = if (dark) {
                    ThemeAccents.DARK_BACKGROUND
                } else {
                    ThemeAccents.LIGHT_BACKGROUND
                }
                assertTrue(
                    preset.name + " accent is unreadable in dark=" + dark,
                    ThemeAccents.contrastRatio(colors.primary, background) >=
                        ThemeAccents.MIN_CONTRAST,
                )
                assertTrue(
                    preset.name + " text on accent is unreadable",
                    ThemeAccents.contrastRatio(colors.onPrimary, colors.primary) >=
                        ThemeAccents.MIN_CONTRAST,
                )
                assertTrue(
                    preset.name + " text on container is unreadable",
                    ThemeAccents.contrastRatio(colors.onPrimaryContainer, colors.primaryContainer) >=
                        ThemeAccents.MIN_CONTRAST,
                )
            }
        }
    }

    @Test
    fun `an unreadable custom colour is pushed until it can be read`() {
        val pale = 0xFFFFFF00.toInt()
        val dark = ThemeAccents.colors(pale, dark = false)
        assertTrue(
            ThemeAccents.contrastRatio(dark.primary, ThemeAccents.LIGHT_BACKGROUND) >=
                ThemeAccents.MIN_CONTRAST,
        )
    }

    @Test
    fun `a colour that already reads well is left alone`() {
        val seed = 0xFF1B4B8A.toInt()
        val colors = ThemeAccents.colors(seed, dark = false)
        assertEquals(seed, colors.primary)
    }

    @Test
    fun `readableOn picks the side with more contrast`() {
        assertEquals(0xFF000000.toInt(), ThemeAccents.readableOn(0xFFFFFFFF.toInt()))
        assertEquals(0xFFFFFFFF.toInt(), ThemeAccents.readableOn(0xFF101010.toInt()))
    }

    @Test
    fun `contrast ratio runs from one to twenty one`() {
        assertEquals(1.0, ThemeAccents.contrastRatio(0xFF777777.toInt(), 0xFF777777.toInt()), 0.001)
        assertEquals(
            21.0,
            ThemeAccents.contrastRatio(0xFF000000.toInt(), 0xFFFFFFFF.toInt()),
            0.01,
        )
    }

    @Test
    fun `mixing ends land on the two colours`() {
        val a = 0xFF102030.toInt()
        val b = 0xFFAABBCC.toInt()
        assertEquals(a, ThemeAccents.mix(a, b, 0.0))
        assertEquals(b, ThemeAccents.mix(a, b, 1.0))
    }
}
