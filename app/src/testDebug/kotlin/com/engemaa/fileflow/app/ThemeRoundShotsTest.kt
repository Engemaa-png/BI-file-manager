package com.engemaa.fileflow.app

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.engemaa.fileflow.app.screens.SettingsScreen
import com.engemaa.fileflow.app.screens.TextDocument
import com.engemaa.fileflow.app.screens.TextEditor
import com.engemaa.fileflow.core.bin.BinPolicy
import com.engemaa.fileflow.core.model.AppTextWeight
import com.engemaa.fileflow.core.model.AppTypeface
import com.engemaa.fileflow.core.model.IconOverrides
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.model.ThemeAccents
import com.engemaa.fileflow.feature.browser.BrowserScreen
import com.engemaa.fileflow.feature.browser.BrowserUiState
import com.engemaa.fileflow.feature.browser.Crumb
import com.engemaa.fileflow.feature.browser.pages.BrowserTool
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The five areas he asked the theme to reach, and the text editor, as pictures.
 *
 * Each shot is a real screen drawn with a theme that has the new colours set, in two themes
 * rather than one, because a colour that works on a light background can disappear on a
 * dark one and only a picture shows it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ThemeRoundShotsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val shots = File("build/shots").apply { mkdirs() }

    private fun save(name: String, idle: Boolean = true): Bitmap {
        if (idle) compose.waitForIdle()
        val view = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(
            view.width.coerceAtLeast(1),
            view.height.coerceAtLeast(1),
            Bitmap.Config.ARGB_8888,
        )
        view.draw(Canvas(bitmap))
        File(shots, name + ".png").outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        println("SHOT " + name + " file=" + File(shots, name + ".png").absolutePath)
        return bitmap
    }

    private fun render(name: String, content: @Composable () -> Unit): Bitmap {
        compose.setContent { content() }
        return save(name)
    }

    private fun folder(name: String) = StorageFile(
        id = name,
        name = name,
        parentId = "root",
        isDirectory = true,
        size = null,
        modifiedAt = 1_700_000_000_000L,
        mimeType = "inode/directory",
        providerId = "device",
    )

    private fun file(name: String, mime: String) = StorageFile(
        id = name,
        name = name,
        parentId = "root",
        isDirectory = false,
        size = 2_400_000L,
        modifiedAt = 1_700_000_000_000L,
        mimeType = mime,
        providerId = "device",
    )

    private fun browserState() = BrowserUiState(
        folderId = "root",
        crumbs = listOf(Crumb("root", "Internal storage")),
        items = listOf(
            folder("Photos"),
            folder("Notes"),
            file("README.md", "text/markdown"),
            file("note.txt", "text/plain"),
            file("photo.jpg", "image/jpeg"),
        ),
        folderCounts = mapOf(
            "Photos" to com.engemaa.fileflow.feature.browser.FolderTally(folders = 12, files = 40),
            "Notes" to com.engemaa.fileflow.feature.browser.FolderTally(folders = 3, files = 7),
        ),
    )

    /** The warm light theme: a painted background, a green frame and amber folders. */
    private val lightTheme = ThemeSettings(
        mode = ThemeMode.LIGHT,
        backgroundColour = 0xFFEADFCF.toInt(),
        surfaceTint = 0xFFFBF4EA.toInt(),
        frameSurface = 0xFF2F6B4F.toInt(),
        folderColour = 0xFF8A5300.toInt(),
        separatorColour = 0xFF8A5300.toInt(),
        settingsSurface = 0xFFFBF4EA.toInt(),
        settingsText = 0xFF2A2118.toInt(),
        textWeight = AppTextWeight.MEDIUM,
        typeface = AppTypeface.SANS,
    )

    /** The dark theme: a near-black background, a violet frame and pale folders. */
    private val darkTheme = ThemeSettings(
        mode = ThemeMode.DARK,
        backgroundColour = 0xFF141018.toInt(),
        surfaceTint = 0xFF231B2E.toInt(),
        frameSurface = 0xFF6A4BB5.toInt(),
        folderColour = 0xFFE0C9FF.toInt(),
        separatorColour = 0xFF6A4BB5.toInt(),
        settingsSurface = 0xFF231B2E.toInt(),
        settingsText = 0xFFF3E9FF.toInt(),
        textWeight = AppTextWeight.BOLD,
    )

    @Composable
    private fun WithTheme(theme: ThemeSettings, content: @Composable () -> Unit) {
        FileFlowTheme(
            darkTheme = theme.mode == ThemeMode.DARK,
            accentSeed = theme.accentSeed,
            textColour = theme.textColour,
            typeface = theme.typeface,
            backgroundColour = theme.backgroundColour,
            textWeight = theme.textWeight,
        ) {
            content()
        }
    }

    @Composable
    private fun Browser(theme: ThemeSettings, footer: (@Composable () -> Unit)? = null) {
        BrowserScreen(
            state = browserState(),
            actions = quietActions(),
            listTint = theme.surfaceTint?.let { Color(it) },
            frameColour = theme.frameSurface?.let { Color(it) },
            folderColour = theme.folderColour?.let { Color(it) },
            footer = footer,
        )
    }

    @Test
    fun `the main screen in a light theme he painted`() {
        render("theme-main-light") { WithTheme(lightTheme) { Browser(lightTheme) } }
    }

    @Test
    fun `the main screen in a dark theme with its own frame`() {
        render("theme-main-dark") { WithTheme(darkTheme) { Browser(darkTheme) } }
    }

    @Test
    fun `the frame above and below the list, with a bar at the bottom`() {
        // The bottom band is where a place that is not the phone puts its way out, so this
        // is the picture that shows the frame closing at both ends.
        render("theme-frame") {
            WithTheme(lightTheme) {
                Browser(lightTheme) {
                    Text(
                        text = "Internal storage",
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }

    @Test
    fun `the settings screen with its own surface, text and separators`() {
        val bitmap = render("theme-settings") {
            WithTheme(lightTheme) {
                SettingsScreen(
                    theme = lightTheme,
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
        save("theme-settings")
    }

    @Test
    fun `the editor with nothing in it yet`() {
        val document = TextDocument(
            name = "new-note.txt",
            text = "",
            write = {},
        )
        render("text-editor-empty") {
            WithTheme(lightTheme) { TextEditor(document = document, onClose = {}) }
        }
    }

    @Test
    fun `the editor holding arabic, in the app's arabic`() {
        val document = TextDocument(
            name = "ملاحظات.md",
            text = "# ملاحظات\n\nالملف ده فيه كتابة عربي، والسطور لازم تتقري من اليمين للشمال.\n" +
                "A line in English stays left to right.\n" +
                "- نقطة أولى\n- نقطة تانية\n",
            write = {},
        )
        render("text-editor-arabic") {
            WithTheme(lightTheme) {
                // The whole app in Arabic, so the page is laid out right to left: the way
                // back on the right, the name beside it, and the field's own direction.
                InLanguage(AppLanguage.ARABIC) {
                    TextEditor(document = document, onClose = {})
                }
            }
        }
    }

    @Test
    fun `the editor with the field ready to type in`() {
        val document = TextDocument(
            name = "note.txt",
            text = "اول سطر\n",
            write = {},
        )
        compose.setContent {
            WithTheme(lightTheme) { TextEditor(document = document, onClose = {}) }
        }
        // The field takes the focus as the page opens, which is what brings the keyboard up.
        // A blinking cursor means the screen never reports itself idle, so the picture is
        // taken without waiting for that.
        save("text-editor-typing", idle = false)
    }
}
