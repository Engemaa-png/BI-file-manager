package com.engemaa.fileflow.app

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.down
import androidx.compose.ui.test.up
import com.engemaa.fileflow.core.model.ThemeAccents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import com.engemaa.fileflow.app.screens.ThemeEditor

/**
 * Show old and Show new.
 *
 * He asked for two buttons that put the real page in front of him while he holds one, so
 * the change is compared against what he has rather than described in words. A hold shows
 * that version and letting go puts back the one he pinned; a tap pins it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ThemeEditorHoldTest {

    @get:Rule
    val compose = createComposeRule()

    private val previews = mutableListOf<ThemeSettings?>()

    private fun openTheModeSection() {
        compose.setContent {
            FileFlowTheme(darkTheme = false, accentSeed = ThemeAccents.DEFAULT_SEED) {
                ThemeEditor(
                    saved = ThemeSettings(),
                    onSave = {},
                    onClose = {},
                    onPreview = { previews += it },
                )
            }
        }
        compose.onAllNodesWithText("Open")[0].performClick()
        compose.waitForIdle()
    }

    @Test
    fun `holding Show old puts the saved theme back, and letting go returns to the draft`() {
        openTheModeSection()
        // A change, so old and new are different things.
        compose.onNodeWithText("Dark").performClick()
        compose.waitForIdle()
        assertEquals(ThemeMode.DARK, previews.last()?.mode)

        compose.onNodeWithText("Show old").performTouchInput { down(center) }
        compose.waitForIdle()
        assertEquals("while held, the app wears what he has now", ThemeMode.SYSTEM, previews.last()?.mode)

        // A real hold, long enough to be a comparison rather than a tap.
        Thread.sleep(500)
        compose.onNodeWithText("Show old").performTouchInput { up() }
        compose.waitForIdle()
        assertEquals("letting go puts his change back", ThemeMode.DARK, previews.last()?.mode)
    }

    @Test
    fun `a quick tap on Show old opens the thing it colours, wearing what he has now`() {
        openTheModeSection()
        compose.onNodeWithText("Dark").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Show old").performClick()
        compose.waitForIdle()

        // The tap takes him to a screen of the thing itself rather than pinning a version
        // he can only judge as settings rows.
        assertEquals("the app wears what he has now", ThemeMode.SYSTEM, previews.last()?.mode)
        assertTrue(
            "the preview screen is on",
            compose.onAllNodesWithText("Preview").fetchSemanticsNodes().isNotEmpty(),
        )
        assertTrue(
            "and it says what he is looking at",
            compose.onAllNodesWithText(
                "This is the app in the colours you are looking at. Back returns to the editor.",
            ).fetchSemanticsNodes().isNotEmpty(),
        )
    }
}
