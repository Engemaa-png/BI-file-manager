package com.engemaa.fileflow.app

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.engemaa.fileflow.app.screens.SettingsScreen
import com.engemaa.fileflow.core.bin.BinPolicy
import com.engemaa.fileflow.core.model.IconOverrides
import com.engemaa.fileflow.core.model.ThemeAccents
import com.engemaa.fileflow.feature.browser.pages.BrowserTool
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Settings page wearing a theme he has not saved yet.
 *
 * He reported that switching to Show new changed the controls and left the page alone, and
 * that only Save changed it. The page took its colours from the saved theme, so the preview
 * had nothing to show it with. This is the same screen with the draft as what it wears and
 * the saved one kept only for the editor to compare against.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ThemePreviewShotsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val shots = File("build/shots").apply { mkdirs() }

    @Test
    fun `the settings page wearing the new theme, not the saved one`() {
        val saved = ThemeSettings()
        val draft = saved.copy(
            settingsSurface = 0xFF2B1B2E.toInt(),
            settingsText = 0xFFF3E9FF.toInt(),
            separatorColour = 0xFF8A5300.toInt(),
        )
        compose.setContent {
            FileFlowTheme(darkTheme = false, accentSeed = ThemeAccents.DEFAULT_SEED) {
                SettingsScreen(
                    theme = draft,
                    savedTheme = saved,
                    onThemeChange = {},
                    toolsShown = BrowserTool.entries,
                    onToolShown = { _, _ -> },
                    overrides = IconOverrides(),
                    onExtensionIcon = { _, _ -> },
                    bin = BinPolicy(),
                    onBinChange = {},
                    archiveTypes = emptyList(),
                    onArchiveTypeChange = { _, _ -> },
                    onArchiveOptionsChange = {},
                    onOpenIndexGroups = {},
                    onBack = {},
                )
            }
        }
        compose.waitForIdle()
        val view = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(
            view.width.coerceAtLeast(1),
            view.height.coerceAtLeast(1),
            Bitmap.Config.ARGB_8888,
        )
        view.draw(Canvas(bitmap))
        File(shots, "review-theme-preview.png").outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        println("SHOT review-theme-preview file=" + File(shots, "review-theme-preview.png").absolutePath)
    }
}
