package com.engemaa.fileflow.app

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Whether the status bar icons have to be light, decided from the colour under them.
 *
 * The icons belong to the system, so the app's only say is light or dark. Getting it wrong
 * means the clock and the battery disappear into his surface, which is what he photographed.
 */
class SystemBarsTest {

    @Test
    fun `a light surface takes dark icons`() {
        assertFalse("cream is light", isDarkBehind(Color(0xFFFDF0E4)))
    }

    @Test
    fun `a dark surface takes light icons`() {
        assertTrue("deep brown is dark", isDarkBehind(Color(0xFF1B100A)))
        assertTrue("a mid brown is dark too", isDarkBehind(Color(0xFF5C4433)))
    }

    @Test
    fun `the mode is not what decides`() {
        // A dark Settings surface on a light app: the surface is what the bar sits on.
        assertTrue(isDarkBehind(Color(0xFF2B3A42)))
    }

    @Test
    fun `a heavy scrim leaves the background colour in charge`() {
        val covered = scrimmedPicture(
            picture = Color(0xFFFFFFFF),
            background = Color(0xFF1B100A),
            dim = 1f,
        )
        assertTrue("the picture is fully covered", isDarkBehind(covered))
    }

    @Test
    fun `a light scrim lets a bright picture decide`() {
        val showing = scrimmedPicture(
            picture = Color(0xFFFFFFFF),
            background = Color(0xFF1B100A),
            dim = 0f,
        )
        assertFalse("a white photo takes dark icons", isDarkBehind(showing))
    }

    @Test
    fun `half a scrim of a dark colour over a white picture stays light`() {
        val half = scrimmedPicture(
            picture = Color(0xFFFFFFFF),
            background = Color(0xFF000000),
            dim = 0.25f,
        )
        // Three quarters of the picture shows through, so it is still a light surface.
        assertFalse(isDarkBehind(half))
        assertEquals(0.75f, half.red, 0.01f)
    }
}
