package com.engemaa.fileflow.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SurfaceTintTest {

    private val light = ThemeAccents.LIGHT_BACKGROUND
    private val dark = ThemeAccents.DARK_BACKGROUND

    @Test
    fun `a tint keeps the text readable in both modes`() {
        SurfaceTint.presets.forEach { preset ->
            listOf(light, dark).forEach { background ->
                val painted = SurfaceTint.painted(preset.colour, background)
                val text = ThemeAccents.readableOn(painted)
                val ratio = ThemeAccents.contrastRatio(painted, text)
                assertTrue(
                    preset.name + " on " + background + " gave contrast " + ratio,
                    ratio >= ThemeAccents.MIN_CONTRAST,
                )
            }
        }
    }

    @Test
    fun `an extreme choice cannot flood the list`() {
        // Pure white and pure black are the worst picks; both have to land near
        // the background they are mixed into, not on top of it.
        listOf(0xFFFFFFFF.toInt(), 0xFF000000.toInt()).forEach { extreme ->
            listOf(light, dark).forEach { background ->
                val painted = SurfaceTint.painted(extreme, background)
                val drift = channelDistance(painted, background)
                assertTrue("drifted by " + drift, drift < 80)
            }
        }
    }

    @Test
    fun `a tint is visible`() {
        val painted = SurfaceTint.painted(SurfaceTint.presets.first().colour, light)
        assertTrue(painted != light)
    }

    @Test
    fun `the painted colour is opaque`() {
        SurfaceTint.presets.forEach { preset ->
            assertEquals(0xFF, (SurfaceTint.painted(preset.colour, light) ushr 24) and 0xFF)
        }
    }

    private fun channelDistance(a: Int, b: Int): Int {
        fun channel(value: Int, shift: Int) = (value shr shift) and 0xFF
        return listOf(16, 8, 0).maxOf { kotlin.math.abs(channel(a, it) - channel(b, it)) }
    }
}
