package com.engemaa.fileflow.app

import com.engemaa.fileflow.core.operations.SearchOutcome
import com.engemaa.fileflow.core.operations.SearchHit
import com.engemaa.fileflow.core.index.SearchMode
import com.engemaa.fileflow.core.model.FileProperties
import com.engemaa.fileflow.core.model.IndexAge
import com.engemaa.fileflow.core.model.SearchNote
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.WindowInsetsCompat
import com.engemaa.fileflow.core.automation.AutomationRule
import com.engemaa.fileflow.core.automation.Condition
import com.engemaa.fileflow.core.automation.ConditionBlock
import com.engemaa.fileflow.core.automation.Actions
import com.engemaa.fileflow.core.automation.TextComparison
import com.engemaa.fileflow.core.bin.BinPolicy
import com.engemaa.fileflow.core.model.IconOverrides
import com.engemaa.fileflow.core.model.JournalEntry
import com.engemaa.fileflow.core.model.JournalState
import com.engemaa.fileflow.core.model.RecoveryRules
import com.engemaa.fileflow.core.model.RepeatKind
import com.engemaa.fileflow.core.model.RepeatRequest
import com.engemaa.fileflow.core.operations.EmptyFolder
import com.engemaa.fileflow.core.model.LoggedEntry
import com.engemaa.fileflow.core.model.LoggedOperation
import com.engemaa.fileflow.core.model.LoggedOperationKind
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.model.ThemeAccents
import com.engemaa.fileflow.feature.browser.dialogs.ClashDialog
import com.engemaa.fileflow.feature.browser.dialogs.DeleteDialog
import com.engemaa.fileflow.feature.browser.pages.HistoryScreen
import com.engemaa.fileflow.feature.browser.EmptyFolderScope
import com.engemaa.fileflow.feature.browser.pages.ToolFullScreen
import com.engemaa.fileflow.feature.browser.ports.OperationPlan
import com.engemaa.fileflow.feature.browser.PasteConfirm
import com.engemaa.fileflow.feature.browser.dialogs.PasteDialog
import com.engemaa.fileflow.feature.browser.BrowserScreen
import com.engemaa.fileflow.feature.browser.BrowserTab
import com.engemaa.fileflow.feature.browser.pages.BrowserTool
import com.engemaa.fileflow.feature.browser.ToolsState
import com.engemaa.fileflow.feature.browser.ViewMode
import com.engemaa.fileflow.feature.browser.BrowserUiState
import com.engemaa.fileflow.feature.browser.Crumb
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import com.engemaa.fileflow.app.automation.AutomationsSection
import com.engemaa.fileflow.app.automation.PreviewResult
import com.engemaa.fileflow.app.automation.PreviewDialog
import com.engemaa.fileflow.app.screens.CrashScreen
import com.engemaa.fileflow.app.screens.IndexGroupDialog
import com.engemaa.fileflow.app.screens.RecoveryDialog
import com.engemaa.fileflow.app.screens.SettingsColoursSection
import com.engemaa.fileflow.app.screens.SettingsScreen
import com.engemaa.fileflow.app.screens.ThemeBackgroundEditor
import com.engemaa.fileflow.app.screens.ThemeEditor
import com.engemaa.fileflow.app.screens.ThemeModeAccentEditor
import com.engemaa.fileflow.app.screens.ThemeTextLettersEditor
import com.engemaa.fileflow.app.sftp.KeyValueStore
import com.engemaa.fileflow.app.sftp.SecretBox
import com.engemaa.fileflow.app.sftp.SftpAuth
import com.engemaa.fileflow.app.sftp.SftpConnection
import com.engemaa.fileflow.app.sftp.SftpConnectionStore
import com.engemaa.fileflow.app.sftp.SftpExitBar
import com.engemaa.fileflow.app.sftp.SftpSection
import com.engemaa.fileflow.feature.browser.dialogs.CollectionsDialog
import com.engemaa.fileflow.feature.browser.dialogs.FolderChooserDialog
import com.engemaa.fileflow.feature.browser.dialogs.IconPickerDialog
import com.engemaa.fileflow.feature.browser.dialogs.PreviewState
import com.engemaa.fileflow.feature.browser.dialogs.PreviewDialog
import com.engemaa.fileflow.feature.browser.pages.BinScreen

/**
 * What the screens actually look like, and how readable they are.
 *
 * Every screen here is drawn into a PNG under app/build/shots, and each one is measured:
 * the colour the screen really paints most of itself with, the colour it writes in, and the
 * WCAG contrast ratio between them. A change to how something looks is then a picture and a
 * number rather than an opinion, which is the only way a complaint like "it is too white and
 * I cannot see" can be answered.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenShotsTest {

    private companion object {
        /** The sizes Android reports for a phone's bars: 24dp of status, 48dp of navigation. */
        const val STATUS_BAR_DP = 24f
        const val NAV_BAR_DP = 48f
    }

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val shots = File("build/shots").apply { mkdirs() }

    /** Draws what the window holds now, after a click or two has changed it. */
    private fun capture(name: String): Bitmap {
        compose.waitForIdle()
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
        return bitmap
    }

    /**
     * Draws the window without waiting for the screen to settle.
     *
     * The same reason the dialog one exists: a focused text field's cursor blinks forever, so
     * a screen holding one never reports itself idle. The clock is moved by hand instead.
     */
    private fun captureNoIdle(name: String): Bitmap {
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
        return bitmap
    }

    private fun render(name: String, content: @Composable () -> Unit): Bitmap {
        compose.setContent {
            FileFlowTheme(darkTheme = false, accentSeed = ThemeAccents.DEFAULT_SEED) {
                content()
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
        File(shots, name + ".png").outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        return bitmap
    }

    /**
     * A dialog is its own window, so it is not part of the activity's view tree: it has to be
     * found and drawn on its own, which is what this does.
     */

    /**
     * Draws the dialog without waiting for the screen to go idle.
     *
     * A text field's cursor blinks forever, so a screen holding one never reports itself
     * idle and anything that waits for that waits for a minute and then fails. The clock is
     * advanced by hand instead, which is enough to lay the dialog out and draw it.
     */
    private fun saveDialogNoIdle(name: String): Bitmap {
        val dialog = org.robolectric.shadows.ShadowDialog.getLatestDialog()
        val view = dialog.window!!.decorView
        // Nothing waited for the dialog to be laid out, so it may still be the size of
        // nothing at all. It is measured and placed by hand at the width of the screen.
        if (view.width == 0 || view.height == 0) {
            val width = compose.activity.window.decorView.width.coerceAtLeast(822)
            // The height is the screen's, as a ceiling rather than as a suggestion: a body
            // that scrolls inside the dialog measures itself to nothing at all when it is
            // told its height is unbounded, which drew an empty box where the form should be.
            val height = compose.activity.window.decorView.height.coerceAtLeast(1578)
            view.measure(
                android.view.View.MeasureSpec.makeMeasureSpec(width, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(height, android.view.View.MeasureSpec.AT_MOST),
            )
            view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        }
        val bitmap = Bitmap.createBitmap(
            view.width.coerceAtLeast(1),
            view.height.coerceAtLeast(1),
            Bitmap.Config.ARGB_8888,
        )
        view.draw(Canvas(bitmap))
        File(shots, name + ".png").outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        return bitmap
    }

    private fun saveDialog(name: String): Bitmap {
        compose.waitForIdle()
        val dialog = org.robolectric.shadows.ShadowDialog.getLatestDialog()
        val view = dialog.window!!.decorView
        val bitmap = Bitmap.createBitmap(
            view.width.coerceAtLeast(1),
            view.height.coerceAtLeast(1),
            Bitmap.Config.ARGB_8888,
        )
        view.draw(Canvas(bitmap))
        File(shots, name + ".png").outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        return bitmap
    }

    /** The colour that covers most of the picture: what the screen is painted with. */
    private fun background(bitmap: Bitmap): Int {
        val counts = HashMap<Int, Int>()
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                val colour = bitmap.getPixel(x, y)
                counts[colour] = (counts[colour] ?: 0) + 1
                x += 7
            }
            y += 7
        }
        return counts.maxByOrNull { it.value }?.key ?: 0
    }

    /** The most common colour that is clearly not the background: what it writes in. */
    private fun ink(bitmap: Bitmap, background: Int): Int {
        val counts = HashMap<Int, Int>()
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                val colour = bitmap.getPixel(x, y)
                if (colour != background && contrast(colour, background) > 1.6) {
                    counts[colour] = (counts[colour] ?: 0) + 1
                }
                x += 3
            }
            y += 3
        }
        return counts.maxByOrNull { it.value }?.key ?: background
    }

    private fun channel(value: Int): Double {
        val s = value / 255.0
        return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
    }

    private fun luminance(colour: Int): Double =
        0.2126 * channel((colour shr 16) and 0xFF) +
            0.7152 * channel((colour shr 8) and 0xFF) +
            0.0722 * channel(colour and 0xFF)

    /** The WCAG contrast ratio, from 1 (invisible) to 21 (black on white). */
    private fun contrast(a: Int, b: Int): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    private fun hex(colour: Int): String = String.format("#%06X", colour and 0xFFFFFF)

    private fun report(name: String, bitmap: Bitmap) {
        val background = background(bitmap)
        val ink = ink(bitmap, background)
        println(
            "SHOT " + name +
                " size=" + bitmap.width + "x" + bitmap.height +
                " background=" + hex(background) +
                " ink=" + hex(ink) +
                " ratio=" + String.format("%.2f", contrast(ink, background)) + ":1" +
                " file=" + File(shots, name + ".png").absolutePath,
        )
    }

    private fun file(name: String, mime: String) = StorageFile(
        id = name,
        name = name,
        parentId = "collection-1",
        isDirectory = false,
        size = 2_400_000L,
        modifiedAt = 1_700_000_000_000L,
        mimeType = mime,
        providerId = "device",
    )

    private fun rule() = AutomationRule(
        id = "rule-1",
        name = "Old APKs",
        folders = listOf("/storage/emulated/0/Download"),
        blocks = listOf(ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "apk")))),
        actions = listOf(Actions.moveToBin(), Actions.notify()),
    )

    @Test
    fun `the theme editor inside settings`() {
        val bitmap = render("theme") {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
            ) {
                ThemeEditor(
                    saved = ThemeSettings(),
                    onSave = {},
                    onClose = {},
                    onPreview = {},
                )
            }
        }
        report("theme", bitmap)
    }

    @Test
    fun `the automations section`() {
        val bitmap = render("automations") {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
            ) {
                AutomationsSection(
                    rules = listOf(rule()),
                    onRulesChange = {},
                    startFolder = "/storage/emulated/0/Download",
                )
            }
        }
        report("automations", bitmap)
    }

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `the automations section in Arabic`() {
        // The rules list is where the words of a rule meet the words of the page: the line
        // under a rule's name is built from counts, which Arabic shapes differently.
        val bitmap = render("automations-ar") {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
            ) {
                AutomationsSection(
                    rules = listOf(rule()),
                    onRulesChange = {},
                    startFolder = "/storage/emulated/0/Download",
                )
            }
        }
        report("automations-ar", bitmap)
    }

    @Test
    fun `a collection, with the way out at the bottom`() {
        val collection = BrowserUiState(
            folderId = "collection-1",
            crumbs = listOf(Crumb("collection-1", "Holiday photos")),
            collectionPlaceId = "collection-1",
            items = listOf(
                file("IMG_0421.jpg", "image/jpeg"),
                file("IMG_0422.jpg", "image/jpeg"),
                file("IMG_0423.jpg", "image/jpeg"),
            ),
        )
        val bitmap = render("collection") {
            BrowserScreen(state = collection, actions = quietActions())
        }
        report("collection", bitmap)
    }

    @Test
    fun `two folders open, with the strip above the list`() {
        val state = BrowserUiState(
            folderId = "root/One",
            crumbs = listOf(Crumb("root", "Internal storage"), Crumb("root/One", "One")),
            items = listOf(file("note.txt", "text/plain")),
            tabs = listOf(
                BrowserTab(
                    id = "a",
                    folderId = "root/One",
                    title = "One",
                    crumbs = listOf(Crumb("root", "Internal storage"), Crumb("root/One", "One")),
                ),
                BrowserTab(
                    id = "b",
                    folderId = "root/Two",
                    title = "Two",
                    crumbs = listOf(Crumb("root", "Internal storage"), Crumb("root/Two", "Two")),
                ),
            ),
            activeTabId = "a",
        )
        val bitmap = render("tabs") { BrowserScreen(state = state, actions = quietActions()) }
        report("tabs", bitmap)
    }

    @Test
    fun `two tabs whose folders share a name`() {
        // Two folders called Photos, one in DCIM and one in Pictures. The tab is the only
        // thing saying where a switch goes, so it has to say which one it is.
        val dcim = listOf(
            Crumb("root", "Internal storage"),
            Crumb("root/DCIM", "DCIM"),
            Crumb("root/DCIM/Photos", "Photos"),
        )
        val pictures = listOf(
            Crumb("root", "Internal storage"),
            Crumb("root/Pictures", "Pictures"),
            Crumb("root/Pictures/Photos", "Photos"),
        )
        val state = BrowserUiState(
            folderId = "root/DCIM/Photos",
            crumbs = dcim,
            items = listOf(file("photo.jpg", "image/jpeg")),
            tabs = listOf(
                BrowserTab(id = "a", folderId = "root/DCIM/Photos", title = "Photos", crumbs = dcim),
                BrowserTab(id = "b", folderId = "root/Pictures/Photos", title = "Photos", crumbs = pictures),
            ),
            activeTabId = "a",
        )
        val bitmap = render("tab-names") { BrowserScreen(state = state, actions = quietActions()) }
        report("tab-names", bitmap)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w1280dp-h800dp-xhdpi")
    fun `two folders side by side on a wide screen`() {
        // The wide screen as FileFlowApp draws it: one browser on the left, another on the
        // right, each with its own folder, its own trail and its own strip.
        val one = listOf(Crumb("root", "Internal storage"), Crumb("root/One", "One"))
        val two = listOf(Crumb("root", "Internal storage"), Crumb("root/Two", "Two"))
        val left = BrowserUiState(
            folderId = "root/One",
            crumbs = one,
            items = listOf(file("note.txt", "text/plain")),
            tabs = listOf(BrowserTab(id = "a", folderId = "root/One", title = "One", crumbs = one)),
            activeTabId = "a",
        )
        val right = BrowserUiState(
            folderId = "root/Two",
            crumbs = two,
            items = listOf(file("photo.jpg", "image/jpeg")),
            tabs = listOf(
                BrowserTab(id = "b", folderId = "root/Two", title = "Two", crumbs = two),
                BrowserTab(id = "c", folderId = "root/Two", title = "Two", crumbs = two),
            ),
            activeTabId = "b",
        )
        val bitmap = render("dual-pane") {
            Row(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.weight(1f)) {
                    BrowserScreen(state = left, actions = quietActions())
                }
                Box(modifier = Modifier.weight(1f)) {
                    BrowserScreen(state = right, actions = quietActions())
                }
            }
        }
        report("dual-pane", bitmap)
    }

    @Test
    fun `the paste question, file by file`() {
        // The dry run he sees before a paste: one name that is free, one that is taken and
        // gets a number, and a folder, so the three kinds of line are in one picture.
        val files = listOf(
            file("photo.jpg", "image/jpeg"),
            file("note.txt", "text/plain"),
            file("Photos", "inode/directory"),
        )
        val request = PasteConfirm(
            files = files,
            moving = false,
            steps = OperationPlan.paste(
                files = files,
                taken = setOf("note.txt"),
                moving = false,
            ),
        )
        compose.setContent {
            FileFlowTheme(darkTheme = false, accentSeed = ThemeAccents.DEFAULT_SEED) {
                PasteDialog(request = request, onConfirm = {}, onDismiss = {})
            }
        }
        report("paste", saveDialog("paste"))
    }

    @Test
    fun `the delete question, naming each file`() {
        val files = listOf(
            file("old.apk", "application/vnd.android.package-archive"),
            // A folder really is a folder here: the line it gets says the contents go with
            // it, and a picture that showed the file wording for a folder would be a
            // picture of something the app does not do.
            file("Screenshots", "inode/directory").copy(isDirectory = true, size = null),
        )
        compose.setContent {
            FileFlowTheme(darkTheme = false, accentSeed = ThemeAccents.DEFAULT_SEED) {
                DeleteDialog(files = files, onConfirm = {}, onDismiss = {})
            }
        }
        report("delete", saveDialog("delete"))
    }

    @Test
    fun `the tools page, stacked, with two tools switched off in settings`() {
        val state = BrowserUiState(
            folderId = "root",
            crumbs = listOf(Crumb("root", "Internal storage")),
            items = listOf(file("note.txt", "text/plain")),
            tools = ToolsState(),
        )
        val shown = BrowserTool.shown(setOf(BrowserTool.CHECKSUMS.id, BrowserTool.DUPLICATES.id))
        render("tools-behind") {
            BrowserScreen(state = state, actions = quietActions(), toolsShown = shown)
        }
        report("tools", saveDialog("tools"))
    }

    @Test
    fun `the rule builder, with a file to pick for the hash and a folder to pick`() {
        // The two fields that used to be typing: a hash and a folder path, each with the
        // button that fills it in from what he picks.
        val rule = rule().copy(
            blocks = listOf(
                ConditionBlock(
                    listOf(
                        Condition.Hash(""),
                        Condition.FolderPath(TextComparison.IS, "/storage/emulated/0/Download"),
                    ),
                ),
            ),
        )
        render("builder-behind") {
            AutomationsSection(
                rules = listOf(rule),
                onRulesChange = {},
                startFolder = "/storage/emulated/0/Download",
            )
        }
        compose.onNodeWithText("Open").performClick()
        // The builder's middle is its own scroll area, so the conditions have to be brought
        // into view the way a thumb would bring them.
        compose.onNodeWithText("Pick a file").performScrollTo()
        val bitmap = capture("builder")
        report("builder", bitmap)
    }

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `the rule builder in Arabic`() {
        // The builder is the densest screen in the app: chips that have to wrap, a picker in
        // every row, and a field label beside a button. Arabic is where a row that fits in
        // English runs out of room.
        val rule = rule().copy(
            blocks = listOf(
                ConditionBlock(
                    listOf(
                        Condition.Hash(""),
                        Condition.FolderPath(TextComparison.IS, "/storage/emulated/0/Download"),
                    ),
                ),
            ),
        )
        render("builder-ar-behind") {
            AutomationsSection(
                rules = listOf(rule),
                onRulesChange = {},
                startFolder = "/storage/emulated/0/Download",
            )
        }
        // The button is matched by the word the app is speaking, not by the English one.
        compose.onNodeWithText(compose.activity.getString(R.string.automation_open)).performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.automation_pick_file))
            .performScrollTo()
        val bitmap = capture("builder-ar")
        report("builder-ar", bitmap)
    }

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `the preview dialog in Arabic`() {
        // The dialog that says what a rule would do before it does it: the count, the reason
        // for each file, and the actions listed underneath.
        val rule = rule().copy(
            blocks = listOf(
                ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "apk"))),
            ),
        )
        val file = com.engemaa.fileflow.core.automation.AutomationFile(
            id = "/storage/emulated/0/Download/old.apk",
            name = "old.apk",
            folderPath = "/storage/emulated/0/Download",
            size = 2048,
        )
        compose.setContent {
            FileFlowTheme(darkTheme = false, accentSeed = ThemeAccents.DEFAULT_SEED) {
                PreviewDialog(
                    result = PreviewResult(
                        matched = listOf(file),
                        reasons = listOf(
                            com.engemaa.fileflow.core.automation.AutomationExplainer.reason(rule, file),
                        ),
                        looked = 3,
                        bytes = 2048,
                    ),
                    rule = rule,
                    onDismiss = {},
                )
            }
        }
        report("preview-ar", saveDialogNoIdle("preview-ar"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `the search results in Arabic`() {
        // The count line, the line that says where the results came from, and the chips
        // above them: the three places a search says something in words.
        val state = BrowserUiState(
            folderId = "root",
            crumbs = listOf(Crumb("root", "Internal storage")),
            items = emptyList(),
            searchQuery = "notes",
            searchMode = SearchMode.SMART,
            searchGroupsAsked = 2,
            searchOutcome = SearchOutcome(
                query = "notes",
                hits = listOf(SearchHit(file("notes.txt", "text/plain"), "root")),
                scanned = 42,
                stoppedEarly = false,
            ),
            searchNote = SearchNote.FromNewest(
                groups = 2,
                age = IndexAge(
                    exists = true,
                    entries = 120,
                    builtAt = System.currentTimeMillis() - 2 * 60L * 60L * 1000L,
                ),
            ),
        )
        val bitmap = render("search-ar") {
            BrowserScreen(state = state, actions = quietActions())
        }
        report("search-ar", bitmap)
    }

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `an empty folder in Arabic`() {
        // The New button, the message saying the folder is empty, and the two ways to fill
        // it: the last English left on the browser screen.
        val state = BrowserUiState(
            folderId = "root/Empty",
            crumbs = listOf(Crumb("root", "Internal storage"), Crumb("root/Empty", "Empty")),
            items = emptyList(),
            // The provider calls the root "Internal storage" in English; the screen says its
            // own word for it, which is what this render is here to show.
            deviceStorageRootId = "root",
        )
        val bitmap = render("empty-ar") { BrowserScreen(state = state, actions = quietActions()) }
        report("empty-ar", bitmap)
    }

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `the strip of open folders in Arabic`() {
        // The strip is where a folder's name meets the app's own word for the phone's
        // storage, and where the two things a tab says out loud are written.
        val crumbs = listOf(Crumb("root", "Internal storage"), Crumb("root/One", "One"))
        val state = BrowserUiState(
            folderId = "root/One",
            crumbs = crumbs,
            items = listOf(file("note.txt", "text/plain")),
            tabs = listOf(
                BrowserTab(id = "a", folderId = "root/One", title = "One", crumbs = crumbs),
                BrowserTab(id = "b", folderId = "root", title = "Internal storage", crumbs = crumbs),
            ),
            activeTabId = "a",
            deviceStorageRootId = "root",
        )
        val bitmap = render("tabs-ar") { BrowserScreen(state = state, actions = quietActions()) }
        report("tabs-ar", bitmap)
    }

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `the details sheet in Arabic`() {
        // Everything on this sheet is a word the app chooses: the labels, what kind of file
        // it is, the size, what a folder holds, and the day.
        val state = BrowserUiState(
            folderId = "root/DCIM",
            crumbs = listOf(Crumb("root", "Internal storage"), Crumb("root/DCIM", "DCIM")),
            items = listOf(file("photo.png", "image/png")),
            deviceStorageRootId = "root",
            properties = FileProperties(
                name = "photo.png",
                isDirectory = false,
                extension = "png",
                sizeLabel = com.engemaa.fileflow.core.model.Numbers.withUnit("2.4 MB"),
                modifiedAt = 1_700_000_000_000L,
                location = listOf("Internal storage", "DCIM"),
                locationStartsWithDeviceRoot = true,
                mimeType = "image/png",
                readable = true,
                writable = true,
                contents = null,
            ),
        )
        compose.setContent {
            FileFlowTheme(darkTheme = false, accentSeed = ThemeAccents.DEFAULT_SEED) {
                BrowserScreen(state = state, actions = quietActions())
            }
        }
        report("properties-ar", saveDialog("properties-ar"))
    }

    @Test
    fun `the screen that shows a crash`() {
        // The one screen that has to work when everything else did not: it is drawn in the
        // phone's language, with the trace readable and copyable.
        val trace = """
            2026-12-16 20:14:03  main
            java.lang.IllegalStateException: something the app could not do
                at com.engemaa.fileflow.app.MainActivity.onCreate(MainActivity.kt:61)
                at android.app.Activity.performCreate(Activity.java:8591)
        """.trimIndent()
        val bitmap = render("crash") {
            CrashScreen(trace = trace, onDismiss = {})
        }
        report("crash", bitmap)
    }

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `the way out of a server in Arabic`() {
        // Two different acts at the bottom of a server's files, in the place he looks for a
        // way out, and wrapping rather than squeezing to a letter a line.
        val bitmap = render("sftp-exit-ar") {
            SftpExitBar(onInternalStorage = {}, onDisconnect = {})
        }
        report("sftp-exit-ar", bitmap)
    }

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `the largest-files tool in Arabic`() {
        // The size he types has a unit beside it now: a number and KB, MB or GB, and the line
        // under it saying what size that means.
        val state = BrowserUiState(
            folderId = "root",
            crumbs = listOf(Crumb("root", "Internal storage")),
            items = listOf(file("note.txt", "text/plain")),
            deviceStorageRootId = "root",
            tools = com.engemaa.fileflow.feature.browser.ToolsState(
                fullTool = com.engemaa.fileflow.feature.browser.pages.BrowserTool.LARGEST,
                minBytes = 10L * 1024L * 1024L,
            ),
        )
        val bitmap = render("largest-ar") { BrowserScreen(state = state, actions = quietActions()) }
        report("largest-ar", bitmap)
    }

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `the duplicates tool in Arabic, with one copy and three`() {
        // A count of one has to read as one. The scan used to build the sentence itself and
        // said "1 files"; the screen words it now, so this render is the check.
        val state = BrowserUiState(
            folderId = "root",
            crumbs = listOf(Crumb("root", "Internal storage")),
            items = listOf(file("report.pdf", "application/pdf")),
            deviceStorageRootId = "root",
            tools = com.engemaa.fileflow.feature.browser.ToolsState(
                fullTool = com.engemaa.fileflow.feature.browser.pages.BrowserTool.DUPLICATES,
                duplicates = listOf(
                    com.engemaa.fileflow.feature.browser.DuplicateGroupView(
                        name = "report.pdf",
                        copies = 3,
                        bytes = 2_400_000L,
                    ),
                    com.engemaa.fileflow.feature.browser.DuplicateGroupView(
                        name = "scan.jpg",
                        copies = 1,
                        bytes = 840_000L,
                    ),
                ),
                duplicateWastedBytes = 3_240_000L,
            ),
        )
        val bitmap = render("duplicates-ar") { BrowserScreen(state = state, actions = quietActions()) }
        report("duplicates-ar", bitmap)
    }

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `the space tool in Arabic, with one file in a folder`() {
        // The folder line under the picture counts files, so it has the same problem the
        // duplicate line had: one file in a folder must not read as a plural.
        val state = BrowserUiState(
            folderId = "root",
            crumbs = listOf(Crumb("root", "Internal storage")),
            items = listOf(file("note.txt", "text/plain")),
            deviceStorageRootId = "root",
            tools = com.engemaa.fileflow.feature.browser.ToolsState(
                fullTool = com.engemaa.fileflow.feature.browser.pages.BrowserTool.SPACE,
                space = listOf(
                    com.engemaa.fileflow.feature.browser.FolderSpace(
                        name = "DCIM",
                        bytes = 1_240_000_000L,
                        files = 1,
                    ),
                    com.engemaa.fileflow.feature.browser.FolderSpace(
                        name = "Download",
                        bytes = 240_000_000L,
                        files = 42,
                    ),
                ),
                spaceTotalBytes = 1_480_000_000L,
                spaceStoppedEarly = true,
                treemap = listOf("DCIM" to 1_240_000_000L, "Download" to 240_000_000L),
            ),
        )
        val bitmap = render("space-ar") { BrowserScreen(state = state, actions = quietActions()) }
        report("space-ar", bitmap)
    }

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `the largest-files tool in Arabic after a scan of one file`() {
        // One entry seen has to read as one entry, and one file found as one file: the
        // scan used to say "1 entries seen" in every language.
        val state = BrowserUiState(
            folderId = "root",
            crumbs = listOf(Crumb("root", "Internal storage")),
            items = listOf(file("note.txt", "text/plain")),
            deviceStorageRootId = "root",
            tools = com.engemaa.fileflow.feature.browser.ToolsState(
                fullTool = com.engemaa.fileflow.feature.browser.pages.BrowserTool.LARGEST,
                minBytes = 10L * 1024L * 1024L,
                largest = listOf(
                    com.engemaa.fileflow.feature.browser.LargestFileView(
                        id = "video",
                        name = "video.mp4",
                        bytes = 184_000_000L,
                    ),
                ),
                largestEntriesSeen = 1,
                largestStoppedEarly = true,
            ),
        )
        val bitmap = render("largest-one-ar") { BrowserScreen(state = state, actions = quietActions()) }
        report("largest-one-ar", bitmap)
    }

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `the empty-folder tool in Arabic after finding one folder`() {
        // One folder found is one folder, not "1 empty folders".
        val found = com.engemaa.fileflow.core.operations.EmptyFolder(
            file = com.engemaa.fileflow.core.model.StorageFile(
                id = "Screenshots",
                name = "Screenshots",
                parentId = "collection-1",
                isDirectory = true,
                size = null,
                modifiedAt = 1_700_000_000_000L,
                mimeType = "vnd.android.document/directory",
                providerId = "device",
            ),
            trail = listOf("Pictures", "Screenshots"),
        )
        val state = BrowserUiState(
            folderId = "root",
            crumbs = listOf(Crumb("root", "Internal storage")),
            items = listOf(file("note.txt", "text/plain")),
            deviceStorageRootId = "root",
            tools = com.engemaa.fileflow.feature.browser.ToolsState(
                fullTool = com.engemaa.fileflow.feature.browser.pages.BrowserTool.EMPTY_FOLDERS,
                emptyFolders = listOf(found),
                emptyFolderRoot = listOf(Crumb("root", "Internal storage")),
                emptyFolderCount = 1,
                emptyFoldersStoppedEarly = true,
            ),
        )
        val bitmap = render("empty-one-ar") { BrowserScreen(state = state, actions = quietActions()) }
        report("empty-one-ar", bitmap)
    }

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `a typed path in Arabic, with three folders offered`() {
        // The field takes a path and answers with folders. The harness cannot type, so the
        // state a typed path leaves behind is set here and drawn: this is the picture that
        // says whether the rows read right in a right-to-left list.
        val state = BrowserUiState(
            folderId = "root",
            crumbs = listOf(Crumb("root", "Internal storage")),
            items = listOf(file("note.txt", "text/plain")),
            deviceStorageRootId = "root",
            searchQuery = "/D",
            pathSuggestions = listOf(
                com.engemaa.fileflow.feature.browser.PathSuggestion(
                    id = "/DCIM",
                    name = "DCIM",
                    trail = listOf(Crumb("root", "Internal storage")),
                ),
                com.engemaa.fileflow.feature.browser.PathSuggestion(
                    id = "/Download",
                    name = "Download",
                    trail = listOf(Crumb("root", "Internal storage")),
                ),
                com.engemaa.fileflow.feature.browser.PathSuggestion(
                    id = "/Documents",
                    name = "Documents",
                    trail = listOf(Crumb("root", "Internal storage")),
                ),
            ),
        )
        val bitmap = render("path-suggest-ar") { BrowserScreen(state = state, actions = quietActions()) }
        report("path-suggest-ar", bitmap)
    }

    @Test
    @Config(sdk = [34], qualifiers = "de-rDE-w411dp-h891dp-xhdpi")
    fun `a typed path in German, with a long trail under one folder`() {
        // The trail is where wrapping shows: a deep folder has to stay readable under its name
        // rather than pushing the row apart.
        val state = BrowserUiState(
            folderId = "root",
            crumbs = listOf(Crumb("root", "Internal storage")),
            items = listOf(file("note.txt", "text/plain")),
            deviceStorageRootId = "root",
            searchQuery = "~/DCIM/Ca",
            pathSuggestions = listOf(
                com.engemaa.fileflow.feature.browser.PathSuggestion(
                    id = "/DCIM/Camera",
                    name = "Camera",
                    trail = listOf(Crumb("root", "Internal storage"), Crumb("/DCIM", "DCIM")),
                ),
                com.engemaa.fileflow.feature.browser.PathSuggestion(
                    id = "/DCIM/Camera/2025",
                    name = "Camera 2025 - der ganze Sommerurlaub am Meer und in den Bergen",
                    trail = listOf(
                        Crumb("root", "Internal storage"),
                        Crumb("/DCIM", "DCIM"),
                        Crumb("/DCIM/Camera", "Camera"),
                        Crumb("/DCIM/Camera/Familie", "Familie"),
                        Crumb("/DCIM/Camera/Familie/Sommerurlaub", "Sommerurlaub"),
                        Crumb("/DCIM/Camera/Familie/Sommerurlaub/2025", "2025"),
                    ),
                ),
            ),
        )
        val bitmap = render("path-suggest-de") { BrowserScreen(state = state, actions = quietActions()) }
        report("path-suggest-de", bitmap)
    }

    /** Two items in the bin: one packed, one a note whose file is still there. */
    private fun binItems(): List<com.engemaa.fileflow.core.bin.BinItem> = listOf(
        com.engemaa.fileflow.core.bin.BinItem(
            id = "bin-1",
            name = "holiday.mp4",
            originalFolderId = "root/DCIM",
            originalPath = "Internal storage / DCIM / holiday.mp4",
            kind = com.engemaa.fileflow.core.bin.BinKind.FILE,
            deletedAt = 1_766_000_000_000L,
            originalBytes = 41_000_000L,
            storedBytes = 12_400_000L,
            storage = com.engemaa.fileflow.core.bin.BinStorage.COMPRESSED,
            trigger = com.engemaa.fileflow.core.bin.BinTrigger.DELETE,
        ),
        com.engemaa.fileflow.core.bin.BinItem(
            id = "bin-2",
            name = "old-notes.txt",
            originalFolderId = "root/Download",
            originalPath = "Internal storage / Download / old-notes.txt",
            kind = com.engemaa.fileflow.core.bin.BinKind.FILE,
            deletedAt = 1_765_900_000_000L,
            originalBytes = 4_200L,
            storedBytes = 0L,
            storage = com.engemaa.fileflow.core.bin.BinStorage.REFERENCE,
            trigger = com.engemaa.fileflow.core.bin.BinTrigger.CUT,
            referencePath = "Internal storage / Documents / old-notes.txt",
        ),
    )

    private fun binSummary() = com.engemaa.fileflow.core.bin.BinSummary(
        count = 2,
        heldBytes = 12_404_200L,
        retentionDays = 3,
    )

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `the bin in Arabic`() {
        // Every line on this screen was English before: the title, the count, what each row
        // says about how the item is held, and the two buttons on a row.
        val bitmap = render("bin-ar") {
            com.engemaa.fileflow.feature.browser.pages.BinScreen(
                items = binItems(),
                summary = binSummary(),
                gone = emptySet(),
                onBack = {},
                onRestore = {},
                onDrop = {},
                onEmpty = {},
            )
        }
        report("bin-ar", bitmap)
    }

    @Test
    @Config(sdk = [34], qualifiers = "de-rDE-w411dp-h891dp-xhdpi")
    fun `the bin in German`() {
        val bitmap = render("bin-de") {
            com.engemaa.fileflow.feature.browser.pages.BinScreen(
                items = binItems(),
                summary = binSummary(),
                gone = emptySet(),
                onBack = {},
                onRestore = {},
                onDrop = {},
                onEmpty = {},
            )
        }
        report("bin-de", bitmap)
    }

    private fun compareLines() = listOf(
        com.engemaa.fileflow.core.model.DiffLine(com.engemaa.fileflow.core.model.DiffKind.SAME, "shared line one"),
        com.engemaa.fileflow.core.model.DiffLine(com.engemaa.fileflow.core.model.DiffKind.SAME, "shared line two"),
        com.engemaa.fileflow.core.model.DiffLine(com.engemaa.fileflow.core.model.DiffKind.REMOVED, "only in the first file"),
        com.engemaa.fileflow.core.model.DiffLine(com.engemaa.fileflow.core.model.DiffKind.ADDED, "only in the second file"),
        com.engemaa.fileflow.core.model.DiffLine(com.engemaa.fileflow.core.model.DiffKind.ADDED, "and one more of its own"),
    )

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `the theme preview of a list, in Arabic`() {
        render("theme-preview-list-ar") {
            com.engemaa.fileflow.app.screens.ThemePreviewScreen(
                section = com.engemaa.fileflow.app.screens.ThemeEditorSection.MODE,
                shown = com.engemaa.fileflow.app.ThemeSettings(),
                showingOld = false,
                onShowOld = {},
                onShowNew = {},
                onClose = {},
            )
        }
        report("theme-preview-list-ar", capture("theme-preview-list-ar"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "de-rDE-w411dp-h891dp-xhdpi")
    fun `the theme preview of the file menu, in German`() {
        render("theme-preview-menu-de") {
            com.engemaa.fileflow.app.screens.ThemePreviewScreen(
                section = com.engemaa.fileflow.app.screens.ThemeEditorSection.MENU,
                shown = com.engemaa.fileflow.app.ThemeSettings(),
                showingOld = true,
                onShowOld = {},
                onShowNew = {},
                onClose = {},
            )
        }
        report("theme-preview-menu-de", capture("theme-preview-menu-de"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `search results with the reason each one matched, in Arabic`() {
        fun hit(name: String, path: String) = com.engemaa.fileflow.core.operations.SearchHit(
            file = com.engemaa.fileflow.core.model.StorageFile(
                id = name,
                name = name,
                parentId = "root",
                isDirectory = false,
                size = 240_000L,
                modifiedAt = 1_700_000_000_000L,
                mimeType = null,
                providerId = "test",
            ),
            folderPath = path,
        )
        render("search-why-ar") {
            com.engemaa.fileflow.feature.browser.search.SearchResults(
                hits = listOf(
                    hit("notes.txt", "Internal / Documents"),
                    hit("work-notes.pdf", "Internal / Work"),
                    hit("a.txt", "Internal / notes"),
                ),
                summary = null,
                searching = false,
                onOpen = {},
                queryText = "notes",
                tagsFor = { emptySet() },
            )
        }
        report("search-why-ar", capture("search-why-ar"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `saved searches above the results, in Arabic`() {
        render("search-saved-ar") {
            com.engemaa.fileflow.feature.browser.search.SearchResults(
                hits = listOf("notes.txt" to "Internal / Documents", "work-notes.pdf" to "Internal / Work")
                    .map { (name, path) ->
                        com.engemaa.fileflow.core.operations.SearchHit(
                            file = com.engemaa.fileflow.core.model.StorageFile(
                                id = name,
                                name = name,
                                parentId = "root",
                                isDirectory = false,
                                size = 1_200L,
                                modifiedAt = 1_700_000_000_000L,
                                mimeType = null,
                                providerId = "test",
                            ),
                            folderPath = path,
                        )
                    },
                summary = null,
                searching = false,
                onOpen = {},
                queryText = "notes",
                tagsFor = { emptySet() },
                saved = listOf(
                    com.engemaa.fileflow.feature.browser.search.SavedSearch(
                        id = "a",
                        name = "فواتير العمل",
                        query = "type:pdf in:Work",
                    ),
                    com.engemaa.fileflow.feature.browser.search.SavedSearch(
                        id = "b",
                        name = "صور الشهر",
                        query = "type:image newer:30d",
                    ),
                ),
            )
        }
        report("search-saved-ar", capture("search-saved-ar"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `the dialog that names a saved search, in Arabic`() {
        // The name field's cursor blinks forever, so nothing here waits for the screen to
        // settle: the dialog is set on the activity and the clock advanced by hand.
        compose.mainClock.autoAdvance = false
        compose.activity.setContent {
            FileFlowTheme(darkTheme = false, accentSeed = ThemeAccents.DEFAULT_SEED) {
                com.engemaa.fileflow.feature.browser.search.SavedSearchNameDialog(
                    initial = "type:pdf in:Work",
                    onDismiss = {},
                    onKeep = {},
                )
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(500)
        compose.mainClock.advanceTimeByFrame()
        report("search-saved-dialog-ar", saveDialogNoIdle("search-saved-dialog-ar"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `the guide, in Arabic`() {
        render("guide-ar") {
            androidx.compose.foundation.layout.Column(
                modifier = androidx.compose.ui.Modifier
                    .fillMaxSize()
                    .verticalScroll(androidx.compose.foundation.rememberScrollState())
                    .padding(16.dp),
            ) {
                com.engemaa.fileflow.app.screens.GuideSection()
            }
        }
        report("guide-ar", capture("guide-ar"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "de-rDE-w411dp-h891dp-xhdpi")
    fun `the guide, in German`() {
        render("guide-de") {
            androidx.compose.foundation.layout.Column(
                modifier = androidx.compose.ui.Modifier
                    .fillMaxSize()
                    .verticalScroll(androidx.compose.foundation.rememberScrollState())
                    .padding(16.dp),
            ) {
                com.engemaa.fileflow.app.screens.GuideSection()
            }
        }
        report("guide-de", capture("guide-de"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `a lifted row in the manual arrangement, in Arabic`() {
        val rows = listOf("movies", "music", "settings", "notes").mapIndexed { index, name ->
            com.engemaa.fileflow.core.model.StorageFile(
                id = name,
                name = name,
                parentId = "root",
                isDirectory = index == 0,
                size = if (index == 0) null else 240_000L,
                modifiedAt = 1_700_000_000_000L,
                mimeType = null,
                providerId = "test",
            )
        }
        render("manual-drag-ar") {
            com.engemaa.fileflow.feature.browser.list.FileList(
                items = rows,
                selection = emptySet(),
                onOpen = {},
                onMore = {},
                manualMode = true,
                dragPreview = "music" to 62f,
            )
        }
        report("manual-drag-ar", capture("manual-drag-ar"))
    }

    private fun secretEntries() = listOf(
        com.engemaa.fileflow.feature.browser.SecretEntry("photos", "photos", true, 2_400_000L),
        com.engemaa.fileflow.feature.browser.SecretEntry("tax.pdf", "tax.pdf", false, 240_000L),
        com.engemaa.fileflow.feature.browser.SecretEntry("notes.txt", "notes.txt", false, 1_200L),
    )

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `a hidden folder browsed where it lives, in Arabic`() {
        render("secret-browse-ar") {
            com.engemaa.fileflow.feature.browser.pages.SecretScreen(
                name = "المجلد المخفي",
                path = "",
                entries = secretEntries(),
                onOpenFolder = {},
                onUp = {},
                onClose = {},
                onPutBack = {},
            )
        }
        report("secret-browse-ar", capture("secret-browse-ar"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "de-rDE-w411dp-h891dp-xhdpi")
    fun `a hidden folder browsed where it lives, in German`() {
        render("secret-browse-de") {
            com.engemaa.fileflow.feature.browser.pages.SecretScreen(
                name = "Versteckter Ordner",
                path = "photos",
                entries = secretEntries().filter { it.path == "tax.pdf" },
                lastPutBack = 2,
                onOpenFolder = {},
                onUp = {},
                onClose = {},
                onPutBack = {},
            )
        }
        report("secret-browse-de", capture("secret-browse-de"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `the comparison in three parts, in Arabic`() {
        render("compare-ar") {
            com.engemaa.fileflow.feature.browser.dialogs.DiffDialog(
                firstName = "notes.txt",
                secondName = "notes-old.txt",
                lines = compareLines(),
                onDismiss = {},
            )
        }
        report("compare-ar", saveDialog("compare-ar"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "de-rDE-w411dp-h891dp-xhdpi")
    fun `the comparison in three parts, in German`() {
        render("compare-de") {
            com.engemaa.fileflow.feature.browser.dialogs.DiffDialog(
                firstName = "notizen.txt",
                secondName = "notizen-alt.txt",
                lines = compareLines(),
                onDismiss = {},
            )
        }
        report("compare-de", saveDialog("compare-de"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `a preview with nothing to show, in Arabic`() {
        render("preview-nothing-ar") {
            com.engemaa.fileflow.feature.browser.dialogs.PreviewDialog(
                state = com.engemaa.fileflow.feature.browser.dialogs.PreviewState(
                    name = "archive.7z",
                    kind = com.engemaa.fileflow.core.model.PreviewKind.NONE,
                    loading = false,
                ),
                onDismiss = {},
            )
        }
        // A dialog draws in its own window, so the activity's content is an empty page.
        report("preview-nothing-ar", saveDialog("preview-nothing-ar"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "de-rDE-w411dp-h891dp-xhdpi")
    fun `a preview with nothing to show, in German`() {
        render("preview-nothing-de") {
            com.engemaa.fileflow.feature.browser.dialogs.PreviewDialog(
                state = com.engemaa.fileflow.feature.browser.dialogs.PreviewState(
                    name = "archive.7z",
                    kind = com.engemaa.fileflow.core.model.PreviewKind.NONE,
                    loading = false,
                ),
                onDismiss = {},
            )
        }
        report("preview-nothing-de", saveDialog("preview-nothing-de"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `the folder chooser in Arabic, over a real folder`() {
        val home = File(System.getProperty("java.io.tmpdir") ?: "/tmp", "catfe-chooser-ar")
        File(home, "DCIM").mkdirs()
        File(home, "Download").mkdirs()
        render("chooser-ar") {
            com.engemaa.fileflow.feature.browser.dialogs.FolderChooserDialog(
                startFolder = home.absolutePath,
                title = stringResource(R.string.sheet_save_to_phone_folder),
                onPick = { _, _ -> },
                onDismiss = {},
            )
        }
        report("chooser-ar", saveDialog("chooser-ar"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "de-rDE-w411dp-h891dp-xhdpi")
    fun `the folder chooser in German, over a real folder`() {
        val home = File(System.getProperty("java.io.tmpdir") ?: "/tmp", "catfe-chooser-de")
        File(home, "DCIM").mkdirs()
        File(home, "Download").mkdirs()
        render("chooser-de") {
            com.engemaa.fileflow.feature.browser.dialogs.FolderChooserDialog(
                startFolder = home.absolutePath,
                title = stringResource(R.string.sheet_save_to_phone_folder),
                onPick = { _, _ -> },
                onDismiss = {},
            )
        }
        report("chooser-de", saveDialog("chooser-de"))
    }

    @Test
    fun `a theme section, with Show old and Show new`() {
        render("theme-section-behind") {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
            ) {
                ThemeEditor(
                    saved = ThemeSettings(),
                    onSave = {},
                    onClose = {},
                    onPreview = {},
                )
            }
        }
        compose.onAllNodesWithText("Open")[0].performClick()
        val bitmap = capture("theme-section")
        report("theme-section", bitmap)
    }

    @Test
    fun `the selection bar, with the way to a collection`() {
        val files = listOf(
            file("IMG_0421.jpg", "image/jpeg"),
            file("notes.txt", "text/plain"),
        )
        val bitmap = render("selection-bar") {
            BrowserScreen(
                state = BrowserUiState(
                    folderId = "root",
                    crumbs = listOf(Crumb("root", "Internal storage")),
                    items = files,
                    selectionMode = true,
                    selection = files.map { it.id }.toSet(),
                ),
                actions = quietActions(),
            )
        }
        report("selection-bar", bitmap)
    }

    @Test
    fun `the grid, with the size and the date under each tile`() {
        val state = BrowserUiState(
            folderId = "root",
            crumbs = listOf(Crumb("root", "Internal storage")),
            viewMode = ViewMode.GRID,
            items = listOf(
                file("IMG_0421.jpg", "image/jpeg"),
                file("holiday-clip.mp4", "video/mp4"),
                file("notes.txt", "text/plain"),
                file("Taxes", "inode/directory").copy(isDirectory = true, size = null),
            ),
        )
        val bitmap = render("grid-details") {
            BrowserScreen(state = state, actions = quietActions())
        }
        report("grid-details", bitmap)
    }

    @Test
    fun `a long folder while it is still being read`() {
        // What he sees now when a long folder opens: a spinner that says what it is doing,
        // instead of an empty screen. Once the first piece arrives the list takes over and
        // the bar above it says how many are shown so far.
        val bitmap = render("reading") {
            BrowserScreen(
                state = BrowserUiState(
                    folderId = "root",
                    crumbs = listOf(Crumb("root", "Internal storage")),
                    isLoading = true,
                ),
                actions = quietActions(),
            )
        }
        report("reading", bitmap)
    }

    @Test
    fun `the spinner on a folder being read is moving, not a dot`() {
        // Two frames of the same screen, a fifth of a second apart. If the indicator is
        // really animating the two pictures differ; a static dot would draw the same twice.
        compose.mainClock.autoAdvance = false
        compose.setContent {
            FileFlowTheme(darkTheme = false, accentSeed = ThemeAccents.DEFAULT_SEED) {
                BrowserScreen(
                    state = BrowserUiState(
                        folderId = "root",
                        crumbs = listOf(Crumb("root", "Internal storage")),
                        isLoading = true,
                    ),
                    actions = quietActions(),
                )
            }
        }
        compose.mainClock.advanceTimeBy(16)
        val first = capture("spinner-a")
        compose.mainClock.advanceTimeBy(320)
        val second = capture("spinner-b")
        compose.mainClock.autoAdvance = true

        var different = 0
        for (x in 0 until min(first.width, second.width)) {
            for (y in 0 until min(first.height, second.height)) {
                if (first.getPixel(x, y) != second.getPixel(x, y)) different++
            }
        }
        println("SPINNER frames differ in " + different + " pixels")
        assertTrue("the indicator moved between the two frames: " + different, different > 0)
    }

    @Test
    fun `the settings screen in its own colours`() {
        // The page he says is too white: the same Settings list wearing a surface and a
        // text colour of its own, chosen in Themes.
        val theme = ThemeSettings(
            settingsSurface = 0xFF2B3A42.toInt(),
            settingsText = 0xFFF3E7DA.toInt(),
        )
        val bitmap = render("settings-colours") {
            SettingsScreen(
                theme = theme,
                onThemeChange = {},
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
        report("settings-colours", bitmap)
    }

    /**
     * The system bars at the sizes a phone really has, handed to the window the way Android
     * hands them: a status bar 24dp tall and a navigation bar 48dp. A screenshot of a screen
     * with no bars drawn on it proves nothing about whether the content is clear of them, so
     * every inset check here dispatches real insets first and then draws.
     */
    private fun renderWithBars(name: String, content: @Composable () -> Unit): Bitmap {
        compose.setContent {
            FileFlowTheme(darkTheme = false, accentSeed = ThemeAccents.DEFAULT_SEED) {
                content()
            }
        }
        compose.waitForIdle()
        // Edge to edge, the way the activity sets it up: without this the window insets the
        // whole composition and the app's own rule is never asked to do anything, which would
        // make the picture look right for the wrong reason.
        WindowCompat.setDecorFitsSystemWindows(compose.activity.window, false)
        compose.waitForIdle()
        val density = compose.activity.resources.displayMetrics.density
        val bars = WindowInsetsCompat.Builder()
            .setInsets(
                WindowInsetsCompat.Type.systemBars(),
                Insets.of(0, (STATUS_BAR_DP * density).toInt(), 0, (NAV_BAR_DP * density).toInt()),
            )
            .build()
        ViewCompat.dispatchApplyWindowInsets(compose.activity.window.decorView, bars)
        compose.waitForIdle()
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
        return bitmap
    }

    @Test
    fun `settings keeps the header clear of the status bar`() {
        // The bug he photographed: the clock and the battery sat on top of the back arrow.
        val bitmap = renderWithBars("settings-bars") {
            SettingsScreen(
                theme = ThemeSettings(),
                onThemeChange = {},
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
        val density = compose.activity.resources.displayMetrics.density
        val title = compose.onNodeWithText("Settings").fetchSemanticsNode().boundsInRoot
        val statusBar = STATUS_BAR_DP * density
        assertTrue(
            "the title starts at " + title.top + "px, which is under a " + statusBar +
                "px status bar",
            title.top >= statusBar,
        )
        val back = compose.onNodeWithContentDescription("Back to the files")
            .fetchSemanticsNode().boundsInRoot
        assertTrue("the back arrow is below the status bar", back.top >= statusBar)
        report("settings-bars", bitmap)
    }

    @Test
    fun `a dark settings surface takes light bar icons`() {
        // The surface he picks in Themes is what the status bar sits on while Settings is
        // open, so the icons have to follow that colour rather than the phone's mode.
        val dark = ThemeSettings(
            settingsSurface = 0xFF1B100A.toInt(),
            settingsText = 0xFFF3E7DA.toInt(),
        )
        val bitmap = render("settings-dark-surface") {
            SettingsScreen(
                theme = dark,
                onThemeChange = {},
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
        val window = compose.activity.window
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        assertFalse(
            "a dark surface needs light icons, but the window still has dark ones",
            controller.isAppearanceLightStatusBars,
        )
        report("settings-dark-surface", bitmap)
    }

    @Test
    fun `history as a page, with what each operation touched`() {
        // Two operations: one a copy that can still be undone, one a delete that cannot,
        // with the two choices the record keeps above them.
        val history = listOf(
            LoggedOperation(
                id = "a",
                kind = LoggedOperationKind.COPY,
                destinationName = "DCIM",
                atMillis = 1_766_000_000_000,
                destinationParentId = "root/DCIM",
                entries = listOf(
                    LoggedEntry(name = "photo-1.jpg"),
                    LoggedEntry(name = "photo-2.jpg"),
                    LoggedEntry(name = "photo-3.jpg"),
                ),
            ),
            LoggedOperation(
                id = "b",
                kind = LoggedOperationKind.DELETE,

                atMillis = 1_765_900_000_000,
                entries = listOf(LoggedEntry(name = "old-notes.txt")),
            ),
        )
        val bitmap = render("history") {
            HistoryScreen(
                history = history,
                keep = 100,
                recording = true,
                onUndo = {},
                onClear = {},
                onBack = {},
            )
        }
        report("history", bitmap)
    }

    @Test
    fun `the sha256 tool full screen, with a fingerprint ready to copy`() {
        val state = ToolsState(
            checksumFile = file("backup.zip", "application/zip"),
            checksum = "9f2c1d0e7a4b6c8d5e3f1a0b9c7d6e5f4a3b2c1d0e9f8a7b6c5d4e3f2a1b0c9d",
        )
        val bitmap = render("tool-checksum") {
            ToolFullScreen(
                tool = BrowserTool.CHECKSUMS,
                state = state,
                files = listOf(
                    file("backup.zip", "application/zip"),
                    file("note.txt", "text/plain"),
                    file("photo.jpg", "image/jpeg"),
                ),
                folderPath = "Internal storage / Downloads",
                onPickFile = {},
                onCopyChecksum = {},
                onScope = {},
                onMinBytes = {},
                onRunLargest = {},
                onRunEmptyFolders = {},
                onToggleFolder = {},
                onChooseAll = {},
                onDeleteChosen = {},
                onOpenFolder = {},
                onBack = {},
            )
        }
        report("tool-checksum", bitmap)
    }

    @Test
    fun `the empty folders tool, with two of them ticked`() {
        // Each row is a name and, under it, where the folder is: the two are never the same
        // line, which is what he asked for and what the first render got wrong.
        val empty = listOf(
            EmptyFolder(file("Old downloads", "inode/directory"), listOf("Download")),
            EmptyFolder(file("Screenshots", "inode/directory"), listOf("DCIM", "Camera")),
        )
        val state = ToolsState(
            emptyFolders = empty,
            emptyFolderRoot = listOf(Crumb("root", "Internal storage")),
            emptyFolderCount = empty.size,
            scope = EmptyFolderScope.THIS_FOLDER,
            emptyChosen = setOf(empty[0].file.id),
        )
        val bitmap = render("tool-empty-folders") {
            ToolFullScreen(
                tool = BrowserTool.EMPTY_FOLDERS,
                state = state,
                files = emptyList(),
                folderPath = "Internal storage" + " / DCIM",
                storageRootWord = "Internal storage",
                deviceStorageRootId = "root",
                onPickFile = {},
                onCopyChecksum = {},
                onScope = {},
                onMinBytes = {},
                onRunLargest = {},
                onRunEmptyFolders = {},
                onToggleFolder = {},
                onChooseAll = {},
                onDeleteChosen = {},
                onOpenFolder = {},
                onBack = {},
            )
        }
        report("tool-empty-folders", bitmap)
    }

    @Test
    fun `the settings colours section in themes`() {
        val theme = ThemeSettings(
            settingsSurface = 0xFF2B3A42.toInt(),
            settingsText = 0xFFF3E7DA.toInt(),
        )
        val bitmap = render("settings-colours-editor") {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
            ) {
                SettingsColoursSection(theme = theme, onThemeChange = {})
            }
        }
        report("settings-colours-editor", bitmap)
    }

    @Test
    fun `the settings section that decides which tools show`() {
        // The other half of the Tools change: the switches he goes looking for, with two of
        // them already off, so a switch that is off and a switch that is on are both visible.
        val bitmap = render("settings-tools") {
            SettingsScreen(
                toolsShown = BrowserTool.shown(
                    setOf(BrowserTool.CHECKSUMS.id, BrowserTool.DUPLICATES.id),
                ),
                onToolShown = { _, _ -> },
                theme = ThemeSettings(),
                onThemeChange = {},
                overrides = IconOverrides(),
                onExtensionIcon = { _, _ -> },
                bin = BinPolicy(),
                onBinChange = {},
                archiveTypes = emptyList(),
                onArchiveTypeChange = { _, _ -> },
                onArchiveOptionsChange = {},
                openSection = "TOOLS",
                onOpenIndexGroups = {},
                onBack = {},
            )
        }
        report("settings-tools", bitmap)
    }

    @Test
    fun `the theme's own colour pair, measured`() {
        // The pair the theme promises, so a screen that paints something else is visible as
        // a difference between this number and the one the screenshots print.
        val background = 0xFFF8E9DE.toInt()
        val ink = 0xFF24160E.toInt()
        println(
            "PAIR theme background=" + hex(background) + " ink=" + hex(ink) +
                " ratio=" + String.format("%.2f", contrast(ink, background)) + ":1",
        )
        assert(contrast(ink, background) > 4.5)
    }
    /** A copy that stopped halfway, with enough kept to finish it. */
    private fun interruptedCopy(repeatable: Boolean): JournalEntry {
        val files = listOf(
            StorageFile(
                id = "file-1",
                name = "holiday.mp4",
                parentId = "camera",
                isDirectory = false,
                size = 41_000_000L,
                modifiedAt = 1_700_000_000_000L,
                mimeType = "video/mp4",
                providerId = "local",
            ),
            StorageFile(
                id = "file-2",
                name = "notes.txt",
                parentId = "camera",
                isDirectory = false,
                size = 1_200L,
                modifiedAt = 1_700_000_000_000L,
                mimeType = "text/plain",
                providerId = "local",
            ),
        )
        return JournalEntry(
            id = "op-1",
            operation = "Copy",
            source = files.joinToString(", ") { it.name },
            destination = "DCIM",
            startedAt = 1_700_000_000_000L,
            updatedAt = 1_700_000_000_000L,
            total = 4,
            completed = 1,
            failed = 0,
            state = JournalState.RUNNING,
            repeat = if (repeatable) {
                RepeatRequest(
                    kind = RepeatKind.COPY,
                    destinationFolderId = "dcim",
                    destinationName = "DCIM",
                    files = files,
                )
            } else {
                null
            },
        )
    }

    @Test
    fun `the recovery notice offers to finish a copy that stopped`() {
        val notice = RecoveryRules.noticeFor(
            interruptedCopy(repeatable = true),
            1_700_000_000_000L + 5 * 60_000L,
        )!!
        compose.setContent {
            FileFlowTheme(darkTheme = false, accentSeed = ThemeAccents.DEFAULT_SEED) {
                RecoveryDialog(notice = notice, onChoice = {})
            }
        }
        // The offer is on the screen, not only in the notice's data.
        compose.onNodeWithText("Finish it").assertExists()
        compose.onNodeWithText("Keep what finished").assertExists()
        report("recovery-finish", saveDialog("recovery-finish"))
    }

    @Test
    fun `the recovery notice offers no finish when the app kept nothing to run`() {
        val notice = RecoveryRules.noticeFor(
            interruptedCopy(repeatable = false),
            1_700_000_000_000L + 5 * 60_000L,
        )!!
        compose.setContent {
            FileFlowTheme(darkTheme = false, accentSeed = ThemeAccents.DEFAULT_SEED) {
                RecoveryDialog(notice = notice, onChoice = {})
            }
        }
        assertTrue(compose.onAllNodesWithText("Finish it").fetchSemanticsNodes().isEmpty())
        report("recovery-keep", saveDialog("recovery-keep"))
    }

    @Test
    fun `two files that want the same name, compared`() {
        val comparison = com.engemaa.fileflow.core.model.ConflictRules.compare(
            incoming = com.engemaa.fileflow.core.model.ClashSide(
                name = "holiday.mp4",
                size = 41_000_000L,
                modifiedAt = 1_700_000_000_000L,
                sha256 = "9f2c8a1b3d4e5f60718293a4b5c6d7e8f90a1b2c3d4e5f60718293a4b5c6d7e8",
            ),
            existing = com.engemaa.fileflow.core.model.ClashSide(
                name = "holiday.mp4",
                size = 39_800_000L,
                modifiedAt = 1_690_000_000_000L,
                sha256 = "1a2b3c4d5e6f708192a3b4c5d6e7f8091a2b3c4d5e6f708192a3b4c5d6e7f809",
            ),
        )
        compose.setContent {
            FileFlowTheme(darkTheme = false, accentSeed = ThemeAccents.DEFAULT_SEED) {
                ClashDialog(
                    comparison = comparison,
                    onSkip = {},
                    onReplace = {},
                    onKeepBoth = {},
                )
            }
        }
        compose.onNodeWithText("Replace the one here").assertExists()
        compose.onNodeWithText("Keep both").assertExists()
        report("clash", saveDialog("clash"))
    }

    /** Two operations, enough for the History page to have something to say. */
    private fun sampleHistory(): List<LoggedOperation> = listOf(
        LoggedOperation(
            id = "a",
            kind = LoggedOperationKind.COPY,
            destinationName = "DCIM",
            atMillis = 1_766_000_000_000,
            destinationParentId = "root/DCIM",
            entries = listOf(
                LoggedEntry(name = "photo-1.jpg"),
                LoggedEntry(name = "photo-2.jpg"),
                LoggedEntry(name = "photo-3.jpg"),
            ),
        ),
        LoggedOperation(
            id = "b",
            kind = LoggedOperationKind.DELETE,

            atMillis = 1_765_900_000_000,
            entries = listOf(LoggedEntry(name = "old-notes.txt")),
        ),
    )

    @Composable
    private fun HistoryPage() {
        HistoryScreen(
            history = sampleHistory(),
            keep = 100,
            recording = true,
            onUndo = {},
            onClear = {},
            onBack = {},
        )
    }

    @Test
    fun `the history page in Arabic, reading right to left`() {
        val bitmap = render("history-ar") {
            InLanguage(AppLanguage.ARABIC) { HistoryPage() }
        }
        report("history-ar", bitmap)
    }

    @Test
    fun `the history page in German`() {
        val bitmap = render("history-de") {
            InLanguage(AppLanguage.GERMAN) { HistoryPage() }
        }
        report("history-de", bitmap)
    }

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `the two-file comparison in Arabic`() {
        // The device itself is in Arabic for this one. A dialog is a window of its own,
        // composed with the activity's context rather than with anything a screen wraps
        // around itself, so the language has to be the device's to reach it.
        val comparison = com.engemaa.fileflow.core.model.ConflictRules.compare(
            incoming = com.engemaa.fileflow.core.model.ClashSide(
                name = "holiday.mp4",
                size = 41_000_000L,
                modifiedAt = 1_700_000_000_000L,
                sha256 = "9f2c8a1b3d4e5f60718293a4b5c6d7e8f90a1b2c3d4e5f60718293a4b5c6d7e8",
            ),
            existing = com.engemaa.fileflow.core.model.ClashSide(
                name = "holiday.mp4",
                size = 39_800_000L,
                modifiedAt = 1_690_000_000_000L,
                sha256 = "1a2b3c4d5e6f708192a3b4c5d6e7f8091a2b3c4d5e6f708192a3b4c5d6e7f809",
            ),
        )
        compose.setContent {
            FileFlowTheme(darkTheme = false, accentSeed = ThemeAccents.DEFAULT_SEED) {
                ClashDialog(
                    comparison = comparison,
                    onSkip = {},
                    onReplace = {},
                    onKeepBoth = {},
                )
            }
        }
        report("clash-ar", saveDialog("clash-ar"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `the empty folders tool in Arabic`() {
        // The device is in Arabic, which is what reaches a screen's own resources as well as
        // the layout direction: right to left, with the buttons where the hand expects them.
        val empty = listOf(
            EmptyFolder(file("Old downloads", "inode/directory"), listOf("Download")),
            EmptyFolder(file("Screenshots", "inode/directory"), listOf("DCIM", "Camera")),
        )
        val state = ToolsState(
            emptyFolders = empty,
            emptyFolderRoot = listOf(Crumb("root", "Internal storage")),
            emptyFolderCount = empty.size,
            scope = EmptyFolderScope.THIS_FOLDER,
            emptyChosen = setOf(empty[0].file.id),
        )
        val bitmap = render("tool-empty-folders-ar") {
            ToolFullScreen(
                tool = BrowserTool.EMPTY_FOLDERS,
                state = state,
                files = emptyList(),
                folderPath = "التخزين الداخلي" + " / DCIM",
                storageRootWord = "التخزين الداخلي",
                deviceStorageRootId = "root",
                onPickFile = {},
                onCopyChecksum = {},
                onScope = {},
                onMinBytes = {},
                onRunLargest = {},
                onRunEmptyFolders = {},
                onToggleFolder = {},
                onChooseAll = {},
                onDeleteChosen = {},
                onOpenFolder = {},
                onBack = {},
            )
        }
        report("tool-empty-folders-ar", bitmap)
    }


    @Test
    @Config(sdk = [34], qualifiers = "de-rDE-w411dp-h891dp-xhdpi")
    fun `the appearance editor in German`() {
        // Every word of the editor, in a language that makes a long word: the accent chips,
        // the letters, the picture, the slider under it and the sentence that says how solid
        // the panels are.
        val theme = ThemeSettings(panelAlpha = 0.9f)
        val bitmap = render("theme-de") {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ThemeModeAccentEditor(theme = theme, onThemeChange = {})
                ThemeTextLettersEditor(theme = theme, onThemeChange = {})
                ThemeBackgroundEditor(theme = theme, onThemeChange = {})
            }
        }
        report("theme-de", bitmap)
    }

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `the appearance editor in Arabic, with the solid figure in its place`() {
        val theme = ThemeSettings(panelAlpha = 0.9f)
        val bitmap = render("theme-ar") {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // The picture and the transparency first, because the sentence under the
                // slider is the one that has a figure in it, and a figure is where Arabic
                // and English part company.
                ThemeBackgroundEditor(theme = theme, onThemeChange = {})
                ThemeModeAccentEditor(theme = theme, onThemeChange = {})
            }
        }
        report("theme-ar", bitmap)

        // The figure keeps its sign on its right in Arabic because it goes through Numbers;
        // a plain concatenation would put the sign on the wrong side of the number.
        val said = compose.activity.getString(
            R.string.theme_panels_solid,
            com.engemaa.fileflow.core.model.Numbers.withUnit("90%"),
        )
        assertTrue(
            "the solid figure is drawn through Numbers",
            compose.onAllNodesWithText(said).fetchSemanticsNodes().isNotEmpty(),
        )
    }


    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `the backup section in Arabic`() {
        // What a part holds, the two buttons, and the line a restore writes - the last of
        // the Settings page's English, in the language that turns it around.
        val bitmap = render("settings-backup-ar") {
            SettingsScreen(
                toolsShown = BrowserTool.entries,
                onToolShown = { _, _ -> },
                theme = ThemeSettings(),
                onThemeChange = {},
                overrides = IconOverrides(),
                onExtensionIcon = { _, _ -> },
                bin = BinPolicy(),
                onBinChange = {},
                archiveTypes = emptyList(),
                onArchiveTypeChange = { _, _ -> },
                onArchiveOptionsChange = {},
                openSection = "BACKUP",
                onOpenIndexGroups = {},
                onBack = {},
            )
        }
        report("settings-backup-ar", bitmap)
    }


    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `the form for a new index in Arabic`() {
        // The form is where the words are densest on this page: the name field, the three
        // things an index can cover, and the two questions about rebuilding it.
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val provider = com.engemaa.fileflow.core.storage.filesystem.FileSystemStorageProvider(
            context = context,
            shareAuthority = context.packageName + ".files",
        )
        // The name field's cursor blinks forever, so nothing here waits for the screen to
        // settle: the content is set on the activity and the clock advanced by hand.
        compose.mainClock.autoAdvance = false
        compose.activity.setContent {
            FileFlowTheme(darkTheme = false, accentSeed = ThemeAccents.DEFAULT_SEED) {
                IndexGroupDialog(
                    group = null,
                    existing = emptyList(),
                    provider = provider,
                    rootFolderId = "/storage/emulated/0",
                    rootFolderName = "Internal storage",
                    currentFolderId = "/storage/emulated/0/Download",
                    currentFolderPath = "/storage/emulated/0/Download",
                    onDismiss = {},
                    onSave = {},
                )
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(500)
        compose.mainClock.advanceTimeByFrame()
        report("index-form-ar", saveDialogNoIdle("index-form-ar"))
    }


    /** A key-value store that lives in memory, for a store the render only reads. */
    private class InMemoryStore : KeyValueStore {
        private val values = mutableMapOf<String, String>()
        override fun getString(key: String): String? = values[key]
        override fun putString(key: String, value: String) {
            values[key] = value
        }
        override fun remove(key: String) {
            values.remove(key)
        }
        override fun clear() {
            values.clear()
        }
        override fun keys(): Set<String> = values.keys.toSet()
    }

    /** Not encryption, and it does not need to be: nothing here leaves the test. */
    private class PlainBox : SecretBox {
        override fun seal(plain: String, aad: String): String = "sealed:" + plain.reversed()
        override fun open(sealed: String, aad: String): String? =
            sealed.removePrefix("sealed:").takeIf { sealed.startsWith("sealed:") }?.reversed()
        override fun destroy() = Unit
    }

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `the sftp servers section in Arabic`() {
        val store = SftpConnectionStore(InMemoryStore(), InMemoryStore(), PlainBox())
        store.save(
            SftpConnection(id = "c1", name = "الخادم البيتي", host = "example.test", port = 2222, user = "ahmed"),
            password = "kept",
        )
        store.save(
            SftpConnection(
                id = "c2",
                name = "عمل",
                host = "work.example",
                port = 22,
                user = "ab",
                auth = SftpAuth.KEY,
            ),
        )
        store.markUsed("c1")
        val bitmap = render("sftp-ar") {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
            ) {
                SftpSection(store = store)
            }
        }
        report("sftp-ar", bitmap)
    }

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `the collections dialog in Arabic`() {
        val made = listOf(
            com.engemaa.fileflow.core.model.Collection(
                id = "c1",
                name = "فواتير قديمة",
                entries = listOf(
                    com.engemaa.fileflow.core.model.CollectionEntry("local", "f1", "invoice-2024.pdf", false),
                    com.engemaa.fileflow.core.model.CollectionEntry("local", "f2", "invoice-2025.pdf", false),
                    com.engemaa.fileflow.core.model.CollectionEntry("local", "f3", "receipts", true),
                ),
                destinationFolderId = "/storage/emulated/0/Documents",
                destinationFolderName = "Documents",
            ),
            com.engemaa.fileflow.core.model.Collection(id = "c2", name = "صور العائلة"),
        )
        // The new-collection name field's cursor blinks forever, so nothing here waits
        // for the screen to settle: the content is set on the activity and the clock
        // advanced by hand, the way the index form's render does it.
        compose.mainClock.autoAdvance = false
        compose.activity.setContent {
            FileFlowTheme(darkTheme = false, accentSeed = ThemeAccents.DEFAULT_SEED) {
            com.engemaa.fileflow.feature.browser.dialogs.CollectionsDialog(
                collections = made,
                onOpen = {},
                onCreate = { _, _, _ -> },
                onSetFolder = { _, _, _ -> },
                onDelete = {},
                onDismiss = {},
            )
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(500)
        compose.mainClock.advanceTimeByFrame()
        report("collections-ar", saveDialogNoIdle("collections-ar"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "de-rDE-w411dp-h891dp-xhdpi")
    fun `the collections dialog in German`() {
        val made = listOf(
            com.engemaa.fileflow.core.model.Collection(
                id = "c1",
                name = "Alte Rechnungen",
                entries = listOf(
                    com.engemaa.fileflow.core.model.CollectionEntry("local", "f1", "rechnung-2024.pdf", false),
                ),
                destinationFolderId = "/storage/emulated/0/Documents",
                destinationFolderName = "Dokumente",
            ),
            com.engemaa.fileflow.core.model.Collection(id = "c2", name = "Familienfotos"),
        )
        // The new-collection name field's cursor blinks forever, so nothing here waits
        // for the screen to settle: the content is set on the activity and the clock
        // advanced by hand, the way the index form's render does it.
        compose.mainClock.autoAdvance = false
        compose.activity.setContent {
            FileFlowTheme(darkTheme = false, accentSeed = ThemeAccents.DEFAULT_SEED) {
            com.engemaa.fileflow.feature.browser.dialogs.CollectionsDialog(
                collections = made,
                onOpen = {},
                onCreate = { _, _, _ -> },
                onSetFolder = { _, _, _ -> },
                onDelete = {},
                onDismiss = {},
            )
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(500)
        compose.mainClock.advanceTimeByFrame()
        report("collections-de", saveDialogNoIdle("collections-de"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `the icon picker in Arabic, for one text file`() {
        render("icon-picker-ar") {
            com.engemaa.fileflow.feature.browser.dialogs.IconPickerDialog(
                file = com.engemaa.fileflow.core.model.StorageFile(
                    id = "f9",
                    name = "report.txt",
                    parentId = "/storage/emulated/0/Documents",
                    isDirectory = false,
                    size = 2048L,
                    modifiedAt = 1_700_000_000_000L,
                    mimeType = "text/plain",
                    providerId = "local",
                ),
                overrides = com.engemaa.fileflow.core.model.IconOverrides(),
                onItemIcon = {},
                onExtensionIcon = {},
                onDismiss = {},
            )
        }
        report("icon-picker-ar", saveDialog("icon-picker-ar"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "de-rDE-w411dp-h891dp-xhdpi")
    fun `the icon picker in German, for one text file`() {
        render("icon-picker-de") {
            com.engemaa.fileflow.feature.browser.dialogs.IconPickerDialog(
                file = com.engemaa.fileflow.core.model.StorageFile(
                    id = "f9",
                    name = "report.txt",
                    parentId = "/storage/emulated/0/Documents",
                    isDirectory = false,
                    size = 2048L,
                    modifiedAt = 1_700_000_000_000L,
                    mimeType = "text/plain",
                    providerId = "local",
                ),
                overrides = com.engemaa.fileflow.core.model.IconOverrides(),
                onItemIcon = {},
                onExtensionIcon = {},
                onDismiss = {},
            )
        }
        report("icon-picker-de", saveDialog("icon-picker-de"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `the empty search field in Arabic, with its hint`() {
        // The hint is the whole of this picture: it is the only place the field says it takes
        // a path as well as a word, and it is the last line of English the sweep was for.
        val state = BrowserUiState(
            folderId = "root",
            crumbs = listOf(Crumb("root", "Internal storage")),
            items = listOf(file("note.txt", "text/plain")),
            deviceStorageRootId = "root",
        )
        val searchWord = compose.activity.getString(
            com.engemaa.fileflow.feature.browser.R.string.chrome_search,
        )
        compose.mainClock.autoAdvance = false
        compose.activity.setContent {
            FileFlowTheme(darkTheme = false, accentSeed = ThemeAccents.DEFAULT_SEED) {
                BrowserScreen(state = state, actions = quietActions())
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithContentDescription(searchWord).performClick()
        compose.mainClock.advanceTimeBy(500)
        compose.mainClock.advanceTimeByFrame()
        report("search-hint-ar", captureNoIdle("search-hint-ar"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "de-rDE-w411dp-h891dp-xhdpi")
    fun `the empty search field in German, with its hint`() {
        val state = BrowserUiState(
            folderId = "root",
            crumbs = listOf(Crumb("root", "Internal storage")),
            items = listOf(file("note.txt", "text/plain")),
            deviceStorageRootId = "root",
        )
        val searchWord = compose.activity.getString(
            com.engemaa.fileflow.feature.browser.R.string.chrome_search,
        )
        compose.mainClock.autoAdvance = false
        compose.activity.setContent {
            FileFlowTheme(darkTheme = false, accentSeed = ThemeAccents.DEFAULT_SEED) {
                BrowserScreen(state = state, actions = quietActions())
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithContentDescription(searchWord).performClick()
        compose.mainClock.advanceTimeBy(500)
        compose.mainClock.advanceTimeByFrame()
        report("search-hint-de", captureNoIdle("search-hint-de"))
    }

}
