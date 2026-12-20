package com.engemaa.fileflow.app

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.engemaa.fileflow.app.screens.SettingsScreen
import com.engemaa.fileflow.core.bin.BinPolicy
import com.engemaa.fileflow.core.model.Collection
import com.engemaa.fileflow.core.model.CollectionEntry
import com.engemaa.fileflow.core.model.IconOverrides
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.model.ThemeAccents
import com.engemaa.fileflow.feature.browser.dialogs.CollectionsDialog
import com.engemaa.fileflow.feature.browser.list.FileList
import com.engemaa.fileflow.feature.browser.pages.BrowserTool
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The screens his third review is about, as pictures.
 *
 * The collections sheet and the file icons page are here because he sent pictures of what
 * they looked like; the guide is here because tabs are a shape, not a sentence; and the drag
 * is here as three frames of the same gesture, since one still frame cannot show a row
 * changing places with the one it passed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReviewRoundShotsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val shots = File("build/shots").apply { mkdirs() }

    private fun save(name: String): Bitmap {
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
        println("SHOT " + name + " file=" + File(shots, name + ".png").absolutePath)
        return bitmap
    }

    private fun render(name: String, content: @Composable () -> Unit): Bitmap {
        compose.setContent {
            FileFlowTheme(darkTheme = false, accentSeed = ThemeAccents.DEFAULT_SEED) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) { content() }
            }
        }
        return save(name)
    }

    /**
     * Draws the dialog without waiting for the screen to go idle.
     *
     * The collections sheet holds the field that names a new collection, and a text field's
     * cursor blinks forever: anything that waits for the screen to settle waits a minute and
     * then fails with "Compose did not get idle". That was the only thing wrong with the
     * collections shot; the sheet itself draws. The clock is advanced by hand instead.
     */
    private fun saveDialogNoIdle(name: String): Bitmap {
        val view = org.robolectric.shadows.ShadowDialog.getLatestDialog().window!!.decorView
        if (view.width == 0 || view.height == 0) {
            val width = compose.activity.window.decorView.width.coerceAtLeast(822)
            // A ceiling, not a suggestion: the sheet's body scrolls, and a scrolling body told
            // its height is unbounded measures itself to nothing at all.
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
        println("SHOT " + name + " file=" + File(shots, name + ".png").absolutePath)
        return bitmap
    }

    private fun file(name: String) = StorageFile(
        id = name,
        name = name,
        parentId = "root",
        isDirectory = false,
        size = 1_200L,
        modifiedAt = 1_700_000_000_000L,
        mimeType = "text/plain",
        providerId = "device",
    )

    @Test
    fun `the collections sheet, with the description at full width`() {
        val collection = Collection(
            id = "c1",
            name = "Work invoices",
            entries = listOf(
                CollectionEntry(
                    providerId = "device",
                    fileId = "a",
                    name = "a.pdf",
                    isDirectory = false,
                ),
                CollectionEntry(
                    providerId = "device",
                    fileId = "b",
                    name = "b.pdf",
                    isDirectory = false,
                ),
            ),
            destinationFolderId = null,
            destinationFolderName = null,
        )
        compose.mainClock.autoAdvance = false
        compose.activity.setContent {
            FileFlowTheme(darkTheme = false, accentSeed = ThemeAccents.DEFAULT_SEED) {
                CollectionsDialog(
                    collections = listOf(collection),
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
        saveDialogNoIdle("review-collections")
    }

    @Test
    fun `the file icons page, showing the icons already in use`() {
        render("review-icons") {
            SettingsScreen(
                theme = com.engemaa.fileflow.app.ThemeSettings(),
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
                openSection = "ICONS",
                onOpenIndexGroups = {},
                onBack = {},
            )
        }
    }

    @Test
    fun `the guide, as tabs with their pictures`() {
        render("review-guide") {
            SettingsScreen(
                theme = com.engemaa.fileflow.app.ThemeSettings(),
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
                openSection = "GUIDE",
                onOpenIndexGroups = {},
                onBack = {},
            )
        }
    }

    @Test
    fun `two files compared side by side`() {
        val lines = listOf(
            com.engemaa.fileflow.core.model.DiffLine(
                com.engemaa.fileflow.core.model.DiffKind.SAME,
                "shopping list",
            ),
            com.engemaa.fileflow.core.model.DiffLine(
                com.engemaa.fileflow.core.model.DiffKind.REMOVED,
                "milk",
            ),
            com.engemaa.fileflow.core.model.DiffLine(
                com.engemaa.fileflow.core.model.DiffKind.ADDED,
                "milk (two litres)",
            ),
            com.engemaa.fileflow.core.model.DiffLine(
                com.engemaa.fileflow.core.model.DiffKind.SAME,
                "bread",
            ),
            com.engemaa.fileflow.core.model.DiffLine(
                com.engemaa.fileflow.core.model.DiffKind.ADDED,
                "coffee",
            ),
        )
        render("review-compare") {
            com.engemaa.fileflow.feature.browser.pages.CompareScreen(
                firstName = "list-today.txt",
                secondName = "list-tomorrow.txt",
                lines = lines,
                onDismiss = {},
            )
        }
    }

    @Test
    fun `a zip opened as a place, with folders to walk into`() {
        val state = com.engemaa.fileflow.feature.browser.dialogs.PreviewState(
            name = "Photos-2026.zip",
            kind = com.engemaa.fileflow.core.model.PreviewKind.ARCHIVE,
            loading = false,
            entries = listOf(
                com.engemaa.fileflow.feature.browser.dialogs.PreviewEntry(
                    path = "DCIM/",
                    size = 0,
                    isDirectory = true,
                ),
                com.engemaa.fileflow.feature.browser.dialogs.PreviewEntry(
                    path = "DCIM/IMG_0001.jpg",
                    size = 2_400_000,
                    isDirectory = false,
                ),
                com.engemaa.fileflow.feature.browser.dialogs.PreviewEntry(
                    path = "notes.txt",
                    size = 1_200,
                    isDirectory = false,
                ),
                com.engemaa.fileflow.feature.browser.dialogs.PreviewEntry(
                    path = "README.md",
                    size = 3_400,
                    isDirectory = false,
                ),
            ),
        )
        render("review-archive-place") {
            com.engemaa.fileflow.feature.browser.pages.ArchiveFolderScreen(
                state = state,
                onOpenFolder = {},
                onUp = {},
                onClose = {},
                onExtract = {},
            )
        }
    }

    @Test
    fun `the compare toolbar, showing the differences`() {
        val lines = listOf(
            com.engemaa.fileflow.core.model.DiffLine(
                com.engemaa.fileflow.core.model.DiffKind.SAME,
                "shopping list",
            ),
            com.engemaa.fileflow.core.model.DiffLine(
                com.engemaa.fileflow.core.model.DiffKind.REMOVED,
                "milk",
            ),
            com.engemaa.fileflow.core.model.DiffLine(
                com.engemaa.fileflow.core.model.DiffKind.ADDED,
                "milk (two litres)",
            ),
            com.engemaa.fileflow.core.model.DiffLine(
                com.engemaa.fileflow.core.model.DiffKind.SAME,
                "bread",
            ),
        )
        render("review-compare-tools") {
            com.engemaa.fileflow.feature.browser.pages.CompareScreen(
                firstName = "list-today.txt",
                secondName = "list-tomorrow.txt",
                lines = lines,
                onDismiss = {},
                filter = com.engemaa.fileflow.feature.browser.DiffFilter.DIFFERENCES,
            )
        }
    }

    @Test
    fun `the compare picker, with three files ticked`() {
        val make = { id: String, name: String ->
            StorageFile(
                id = id,
                name = name,
                parentId = "root",
                isDirectory = false,
                size = 900L,
                modifiedAt = 1_700_000_000_000L,
                mimeType = "text/plain",
                providerId = "device",
            )
        }
        val files = listOf(
            make("a", "list-today.txt"),
            make("b", "list-tomorrow.txt"),
            make("c", "list-monday.txt"),
            make("d", "notes.md"),
        )
        render("review-compare-picker") {
            com.engemaa.fileflow.feature.browser.pages.ToolFullScreen(
                tool = com.engemaa.fileflow.feature.browser.pages.BrowserTool.COMPARE,
                state = com.engemaa.fileflow.feature.browser.ToolsState(
                    comparePicked = setOf("a", "b", "c"),
                ),
                files = files,
                folderPath = "Documents",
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
    }

    @Test
    @Config(sdk = [34], qualifiers = "w900dp-h1500dp-xhdpi")
    fun `space after a full scan, with the paths and a tick`() {
        render("review-tools-space-full") {
            com.engemaa.fileflow.feature.browser.pages.ToolFullScreen(
                tool = com.engemaa.fileflow.feature.browser.pages.BrowserTool.SPACE,
                state = com.engemaa.fileflow.feature.browser.ToolsState(
                    spaceDeep = true,
                    spaceTotalBytes = 3_758_096_384L,
                    treemap = listOf(
                        "Movies" to 1_400_000_000L,
                        "Download" to 900_000_000L,
                        "WhatsApp" to 700_000_000L,
                    ),
                    space = listOf(
                        com.engemaa.fileflow.feature.browser.FolderSpace(
                            name = "2024",
                            bytes = 1_286_539_264L,
                            files = 214,
                            id = "m1",
                            parentId = "movies",
                            providerId = "device",
                            trail = listOf("Movies"),
                        ),
                        com.engemaa.fileflow.feature.browser.FolderSpace(
                            name = "WhatsApp Video",
                            bytes = 486_539_264L,
                            files = 61,
                            id = "w1",
                            parentId = "wa",
                            providerId = "device",
                            trail = listOf("WhatsApp", "Media"),
                        ),
                        com.engemaa.fileflow.feature.browser.FolderSpace(
                            name = "Download",
                            bytes = 214_748_364L,
                            files = 33,
                            id = "d1",
                            parentId = "root",
                            providerId = "device",
                        ),
                    ),
                    spaceChosen = setOf("w1"),
                ),
                files = emptyList(),
                folderPath = "Internal storage",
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
    }

    @Test
    @Config(sdk = [34], qualifiers = "w900dp-h1500dp-xhdpi")
    fun `space drilled into a folder, with the way back up`() {
        render("review-tools-space-drill") {
            com.engemaa.fileflow.feature.browser.pages.ToolFullScreen(
                tool = com.engemaa.fileflow.feature.browser.pages.BrowserTool.SPACE,
                state = com.engemaa.fileflow.feature.browser.ToolsState(
                    spaceRoot = StorageFile(
                        id = "movies",
                        name = "Movies",
                        parentId = "root",
                        isDirectory = true,
                        size = null,
                        modifiedAt = null,
                        mimeType = null,
                        providerId = "device",
                    ),
                    spaceTotalBytes = 1_400_000_000L,
                    treemap = listOf("2024" to 1_286_539_264L, "2023" to 113_460_736L),
                    space = listOf(
                        com.engemaa.fileflow.feature.browser.FolderSpace(
                            name = "2024",
                            bytes = 1_286_539_264L,
                            files = 214,
                            id = "m1",
                            parentId = "movies",
                            providerId = "device",
                        ),
                        com.engemaa.fileflow.feature.browser.FolderSpace(
                            name = "2023",
                            bytes = 113_460_736L,
                            files = 38,
                            id = "m2",
                            parentId = "movies",
                            providerId = "device",
                        ),
                    ),
                ),
                files = emptyList(),
                folderPath = "Internal storage",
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
    }

    @Test
    @Config(sdk = [34], qualifiers = "w900dp-h1500dp-xhdpi")
    fun `the empty folder tool, with empty files under it`() {
        val make = { id: String, name: String, bytes: Long ->
            StorageFile(
                id = id,
                name = name,
                parentId = "root",
                isDirectory = false,
                size = bytes,
                modifiedAt = 1_700_000_000_000L,
                mimeType = "text/plain",
                providerId = "device",
            )
        }
        render("review-tools-empty-files") {
            com.engemaa.fileflow.feature.browser.pages.ToolFullScreen(
                tool = com.engemaa.fileflow.feature.browser.pages.BrowserTool.EMPTY_FOLDERS,
                state = com.engemaa.fileflow.feature.browser.ToolsState(
                    emptyFolderCount = 1,
                    emptyFolders = listOf(
                        com.engemaa.fileflow.core.operations.EmptyFolder(
                            make("f1", "old notes", 0L).copy(isDirectory = true),
                            trail = listOf("Documents"),
                        ),
                    ),
                    emptyFileCount = 2,
                    emptyFiles = listOf(
                        com.engemaa.fileflow.core.operations.EmptyFile(
                            make("e1", "draft.txt", 0L),
                            trail = listOf("Documents"),
                        ),
                        com.engemaa.fileflow.core.operations.EmptyFile(
                            make("e2", "empty-note.md", 0L),
                            trail = listOf("Documents", "old notes"),
                        ),
                    ),
                    emptyFileChosen = setOf("e1"),
                ),
                files = emptyList(),
                folderPath = "Documents",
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
    }

    @Test
    @Config(sdk = [34], qualifiers = "w900dp-h1500dp-xhdpi")
    fun `the large files tool, after a full scan, with the paths`() {
        render("review-tools-large-full-scan") {
            com.engemaa.fileflow.feature.browser.pages.ToolFullScreen(
                tool = com.engemaa.fileflow.feature.browser.pages.BrowserTool.LARGEST,
                state = com.engemaa.fileflow.feature.browser.ToolsState(
                    minBytes = 10_485_760L,
                    largestDeep = true,
                    largestEntriesSeen = 412,
                    largest = listOf(
                        com.engemaa.fileflow.feature.browser.LargestFileView(
                            id = "big1",
                            name = "holiday.mp4",
                            bytes = 486_539_264L,
                            trail = listOf("Movies", "2024"),
                            parentId = "m1",
                            providerId = "device",
                        ),
                        com.engemaa.fileflow.feature.browser.LargestFileView(
                            id = "big2",
                            name = "backup.zip",
                            bytes = 214_748_364L,
                            trail = listOf("Download"),
                            parentId = "d1",
                            providerId = "device",
                        ),
                        com.engemaa.fileflow.feature.browser.LargestFileView(
                            id = "big3",
                            name = "recording.m4a",
                            bytes = 47_185_920L,
                            trail = listOf("Music", "Voice notes"),
                            parentId = "v1",
                            providerId = "device",
                        ),
                    ),
                    largestChosen = setOf("big2"),
                ),
                files = emptyList(),
                folderPath = "Internal storage",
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
    }

    @Test
    @Config(sdk = [34], qualifiers = "w1280dp-h900dp-land-xhdpi")
    fun `three files side by side, all of them in the frame`() {
        val lines = listOf(
            com.engemaa.fileflow.core.model.DiffLine(
                com.engemaa.fileflow.core.model.DiffKind.SAME,
                "shopping list",
            ),
            com.engemaa.fileflow.core.model.DiffLine(
                com.engemaa.fileflow.core.model.DiffKind.REMOVED,
                "milk",
            ),
            com.engemaa.fileflow.core.model.DiffLine(
                com.engemaa.fileflow.core.model.DiffKind.SAME,
                "bread",
            ),
        )
        render("review-compare-three-wide") {
            com.engemaa.fileflow.feature.browser.pages.CompareScreen(
                firstName = "list-today.txt",
                secondName = "list-tomorrow.txt",
                lines = lines,
                onDismiss = {},
                others = listOf(
                    com.engemaa.fileflow.feature.browser.DiffPanel(
                        name = "list-tomorrow.txt",
                        lines = listOf(
                            com.engemaa.fileflow.core.model.DiffLine(
                                com.engemaa.fileflow.core.model.DiffKind.SAME,
                                "shopping list",
                            ),
                            com.engemaa.fileflow.core.model.DiffLine(
                                com.engemaa.fileflow.core.model.DiffKind.ADDED,
                                "milk (two litres)",
                            ),
                        ),
                        text = "shopping list\nmilk (two litres)",
                        file = null,
                    ),
                    com.engemaa.fileflow.feature.browser.DiffPanel(
                        name = "list-monday.txt",
                        lines = listOf(
                            com.engemaa.fileflow.core.model.DiffLine(
                                com.engemaa.fileflow.core.model.DiffKind.SAME,
                                "shopping list",
                            ),
                            com.engemaa.fileflow.core.model.DiffLine(
                                com.engemaa.fileflow.core.model.DiffKind.ADDED,
                                "coffee",
                            ),
                        ),
                        text = "shopping list\ncoffee",
                        file = null,
                    ),
                ),
            )
        }
    }

    @Test
    fun `three files in one comparison, each with its own panel`() {
        val lines = listOf(
            com.engemaa.fileflow.core.model.DiffLine(
                com.engemaa.fileflow.core.model.DiffKind.SAME,
                "shopping list",
            ),
            com.engemaa.fileflow.core.model.DiffLine(
                com.engemaa.fileflow.core.model.DiffKind.REMOVED,
                "milk",
            ),
            com.engemaa.fileflow.core.model.DiffLine(
                com.engemaa.fileflow.core.model.DiffKind.SAME,
                "bread",
            ),
        )
        render("review-compare-three") {
            com.engemaa.fileflow.feature.browser.pages.CompareScreen(
                firstName = "list-today.txt",
                secondName = "list-tomorrow.txt",
                lines = lines,
                onDismiss = {},
                others = listOf(
                    com.engemaa.fileflow.feature.browser.DiffPanel(
                        name = "list-tomorrow.txt",
                        lines = listOf(
                            com.engemaa.fileflow.core.model.DiffLine(
                                com.engemaa.fileflow.core.model.DiffKind.SAME,
                                "shopping list",
                            ),
                            com.engemaa.fileflow.core.model.DiffLine(
                                com.engemaa.fileflow.core.model.DiffKind.ADDED,
                                "milk (two litres)",
                            ),
                        ),
                        text = "shopping list\nmilk (two litres)",
                        file = null,
                    ),
                    com.engemaa.fileflow.feature.browser.DiffPanel(
                        name = "list-monday.txt",
                        lines = listOf(
                            com.engemaa.fileflow.core.model.DiffLine(
                                com.engemaa.fileflow.core.model.DiffKind.ADDED,
                                "coffee",
                            ),
                        ),
                        text = "coffee",
                        file = null,
                    ),
                ),
            )
        }
    }

    @Test
    fun `the comparison with the matches lined up`() {
        val lines = listOf(
            com.engemaa.fileflow.core.model.DiffLine(
                com.engemaa.fileflow.core.model.DiffKind.SAME,
                "shopping list",
            ),
            com.engemaa.fileflow.core.model.DiffLine(
                com.engemaa.fileflow.core.model.DiffKind.REMOVED,
                "milk",
            ),
            com.engemaa.fileflow.core.model.DiffLine(
                com.engemaa.fileflow.core.model.DiffKind.ADDED,
                "milk (two litres)",
            ),
            com.engemaa.fileflow.core.model.DiffLine(
                com.engemaa.fileflow.core.model.DiffKind.SAME,
                "bread",
            ),
        )
        render("review-compare-lined-up") {
            com.engemaa.fileflow.feature.browser.pages.CompareScreen(
                firstName = "list-today.txt",
                secondName = "list-tomorrow.txt",
                lines = lines,
                onDismiss = {},
                linedUp = true,
            )
        }
    }

    @Test
    @Config(sdk = [34], qualifiers = "w900dp-h1500dp-xhdpi")
    fun `history as coloured tags, each with its name, time and where`() {
        val now = 1_766_000_000_000L
        fun entry(name: String, was: String? = null, from: String? = null, to: String? = null) =
            com.engemaa.fileflow.core.model.LoggedEntry(
                fileId = "f-$name",
                name = name,
                originalName = was,
                fromPath = from,
                toPath = to,
            )
        val history = listOf(
            com.engemaa.fileflow.core.model.LoggedOperation(
                id = "1",
                kind = com.engemaa.fileflow.core.model.LoggedOperationKind.COPY,
                atMillis = now,
                destinationName = "DCIM/Camera",
                entries = listOf(
                    entry(
                        "IMG_2041.jpg",
                        from = "Internal/co/IMG_2041.jpg",
                        to = "Internal/DCIM/Camera/IMG_2041.jpg",
                    ),
                ),
            ),
            com.engemaa.fileflow.core.model.LoggedOperation(
                id = "2",
                kind = com.engemaa.fileflow.core.model.LoggedOperationKind.RENAME,
                atMillis = now - 90_000L,
                saved = true,
                entries = listOf(
                    entry(
                        "renamed_file.png",
                        was = "File.png",
                        from = "Internal/Documents/File.png",
                        to = "Internal/Documents/renamed_file.png",
                    ),
                ),
            ),
            com.engemaa.fileflow.core.model.LoggedOperation(
                id = "3",
                kind = com.engemaa.fileflow.core.model.LoggedOperationKind.MOVE,
                atMillis = now - 180_000L,
                destinationName = "Internal/mv/cf",
                entries = listOf(
                    entry(
                        "invoice.pdf",
                        from = "Internal/co/invoice.pdf",
                        to = "Internal/mv/cf/invoice.pdf",
                    ),
                ),
            ),
            com.engemaa.fileflow.core.model.LoggedOperation(
                id = "4",
                kind = com.engemaa.fileflow.core.model.LoggedOperationKind.ZIP,
                atMillis = now - 240_000L,
                destinationName = "Movies.zip",
                entries = listOf(entry("Movies", to = "Internal/Movies.zip")),
            ),
            com.engemaa.fileflow.core.model.LoggedOperation(
                id = "5",
                kind = com.engemaa.fileflow.core.model.LoggedOperationKind.EXTRACTED,
                atMillis = now - 300_000L,
                destinationName = "Music",
                entries = listOf(entry("Music.zip", to = "Internal/Music")),
            ),
            com.engemaa.fileflow.core.model.LoggedOperation(
                id = "6",
                kind = com.engemaa.fileflow.core.model.LoggedOperationKind.DELETE,
                atMillis = now - 3_600_000L,
                heldUntil = now - 3_300_000L,
                entries = listOf(entry("old-plan.txt", from = "Internal/DCIM/old-plan.txt")),
            ),
            com.engemaa.fileflow.core.model.LoggedOperation(
                id = "7",
                kind = com.engemaa.fileflow.core.model.LoggedOperationKind.REPLACE,
                atMillis = now - 3_900_000L,
                entries = listOf(
                    com.engemaa.fileflow.core.model.LoggedEntry(
                        fileId = "a",
                        name = "list-today.txt",
                        replacedPlaces = 3,
                        toPath = "Internal/Documents/list-today.txt",
                        previousText = "milk",
                    ),
                    com.engemaa.fileflow.core.model.LoggedEntry(
                        fileId = "b",
                        name = "list-tomorrow.txt",
                        replacedPlaces = 2,
                        previousText = "milk",
                    ),
                ),
            ),
        )
        render("review-history-tags") {
            com.engemaa.fileflow.feature.browser.pages.HistoryScreen(
                history = history,
                onUndo = {},
                onClear = {},
                onBack = {},
            )
        }
    }

    @Test
    @Config(sdk = [34], qualifiers = "w900dp-h1500dp-xhdpi")
    fun `the history colours in the theme editor`() {
        // The section is meant to sit in Settings' own scrolling column, so it is given one:
        // a section rendered on its own is not what he sees.
        render("review-theme-history-colours") {
            androidx.compose.foundation.layout.Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                com.engemaa.fileflow.app.screens.HistoryColoursSection(
                    theme = com.engemaa.fileflow.app.ThemeSettings(),
                    onThemeChange = {},
                )
            }
        }
    }

    @Test
    fun `the comparison with a line open for editing, and add to all`() {
        val lines = listOf(
            com.engemaa.fileflow.core.model.DiffLine(
                com.engemaa.fileflow.core.model.DiffKind.SAME,
                "shopping list",
            ),
            com.engemaa.fileflow.core.model.DiffLine(
                com.engemaa.fileflow.core.model.DiffKind.REMOVED,
                "milk",
            ),
            com.engemaa.fileflow.core.model.DiffLine(
                com.engemaa.fileflow.core.model.DiffKind.ADDED,
                "milk (two litres)",
            ),
            com.engemaa.fileflow.core.model.DiffLine(
                com.engemaa.fileflow.core.model.DiffKind.SAME,
                "bread",
            ),
        )
        compose.mainClock.autoAdvance = false
        compose.activity.setContent {
            FileFlowTheme(darkTheme = false, accentSeed = ThemeAccents.DEFAULT_SEED) {
                com.engemaa.fileflow.feature.browser.pages.CompareScreen(
                    firstName = "list-today.txt",
                    secondName = "list-tomorrow.txt",
                    lines = lines,
                    onDismiss = {},
                    onEditLine = { _, _ -> },
                    editOpen = true,
                    editText = "milk (two litres)",
                    editLine = 2,
                    editFileIndex = 1,
                    editAddToAll = true,
                )
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(500)
        compose.mainClock.advanceTimeByFrame()
        saveDialogNoIdle("review-compare-edit-line")
    }

    @Test
    fun `the comparison rows with the edit on each line`() {
        val lines = listOf(
            com.engemaa.fileflow.core.model.DiffLine(
                com.engemaa.fileflow.core.model.DiffKind.SAME,
                "shopping list",
            ),
            com.engemaa.fileflow.core.model.DiffLine(
                com.engemaa.fileflow.core.model.DiffKind.REMOVED,
                "milk",
            ),
            com.engemaa.fileflow.core.model.DiffLine(
                com.engemaa.fileflow.core.model.DiffKind.ADDED,
                "milk (two litres)",
            ),
            com.engemaa.fileflow.core.model.DiffLine(
                com.engemaa.fileflow.core.model.DiffKind.SAME,
                "bread",
            ),
        )
        render("review-compare-edit-rows") {
            com.engemaa.fileflow.feature.browser.pages.CompareScreen(
                firstName = "list-today.txt",
                secondName = "list-tomorrow.txt",
                lines = lines,
                onDismiss = {},
                onEditLine = { _, _ -> },
            )
        }
    }

    @Test
    fun `the smart replace, saying how many places will change`() {
        compose.mainClock.autoAdvance = false
        compose.activity.setContent {
            FileFlowTheme(darkTheme = false, accentSeed = ThemeAccents.DEFAULT_SEED) {
                com.engemaa.fileflow.feature.browser.dialogs.DiffReplaceDialog(
                    firstText = "hella there\nhella again",
                    secondText = "hella once",
                    ignoreCase = false,
                    onReplace = { _, _ -> },
                    onDismiss = {},
                    initialFind = "hella",
                    initialReplace = "hello",
                )
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(500)
        compose.mainClock.advanceTimeByFrame()
        saveDialogNoIdle("review-compare-replace")
    }

    @Test
    fun `the rename screen with a pattern typed into it`() {
        val first = StorageFile(
            id = "a",
            name = "holiday.png",
            parentId = "root",
            isDirectory = false,
            size = 900L,
            modifiedAt = 1_700_000_000_000L,
            mimeType = "image/png",
            providerId = "device",
        )
        val second = first.copy(id = "b", name = "holland.png")
        val third = first.copy(id = "c", name = "hello.png")
        compose.mainClock.autoAdvance = false
        compose.activity.setContent {
            FileFlowTheme(darkTheme = false, accentSeed = ThemeAccents.DEFAULT_SEED) {
                com.engemaa.fileflow.feature.browser.dialogs.BatchRenameDialog(
                    files = listOf(first, second, third),
                    onApply = {},
                    onDismiss = {},
                    textOf = { "shopping list\nmilk and bread" },
                    onShowDocs = {},
                    initialPattern = "File {n} -> {nl} --- {Upper(line[1][1])}",
                )
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(500)
        compose.mainClock.advanceTimeByFrame()
        saveDialogNoIdle("review-rename-pattern")
    }

    @Test
    fun `the page that explains the pattern commands`() {
        compose.mainClock.autoAdvance = false
        compose.activity.setContent {
            FileFlowTheme(darkTheme = false, accentSeed = ThemeAccents.DEFAULT_SEED) {
                com.engemaa.fileflow.feature.browser.dialogs.RenameDocsDialog(onDismiss = {})
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(500)
        compose.mainClock.advanceTimeByFrame()
        saveDialogNoIdle("review-rename-docs")
    }

    @Test
    fun `a comparison that only covered part of a file says so`() {
        val lines = listOf(
            com.engemaa.fileflow.core.model.DiffLine(
                com.engemaa.fileflow.core.model.DiffKind.SAME,
                "line one",
            ),
            com.engemaa.fileflow.core.model.DiffLine(
                com.engemaa.fileflow.core.model.DiffKind.REMOVED,
                "the old middle",
            ),
            com.engemaa.fileflow.core.model.DiffLine(
                com.engemaa.fileflow.core.model.DiffKind.ADDED,
                "the new middle",
            ),
        )
        render("review-compare-partial") {
            com.engemaa.fileflow.feature.browser.pages.CompareScreen(
                firstName = "server.log",
                secondName = "server-rolled.log",
                lines = lines,
                onDismiss = {},
                firstTotal = 12_400,
                secondTotal = 9_800,
                firstCompared = 5_000,
                secondCompared = 5_000,
                cutByBytes = listOf("server.log"),
                byteCap = 512 * 1024,
            )
        }
    }

    @Test
    fun `choosing which folder to hide, from the folder above it`() {
        val folder = { name: String ->
            StorageFile(
                id = name,
                name = name,
                parentId = "root",
                isDirectory = true,
                size = 0L,
                modifiedAt = 1_700_000_000_000L,
                mimeType = null,
                providerId = "device",
            )
        }
        compose.mainClock.autoAdvance = false
        compose.activity.setContent {
            FileFlowTheme(darkTheme = false, accentSeed = ThemeAccents.DEFAULT_SEED) {
                com.engemaa.fileflow.feature.browser.dialogs.HideFolderPickerDialog(
                    folders = listOf(folder("Private"), folder("Tax 2026"), folder("Old projects")),
                    currentName = "Documents",
                    onPick = {},
                    onDismiss = {},
                )
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(500)
        compose.mainClock.advanceTimeByFrame()
        saveDialogNoIdle("review-hide-picker")
    }

    @Test
    fun `the saved themes above the theme editor`() {
        render("review-themes-saved") {
            androidx.compose.foundation.layout.Column(
                modifier = Modifier.padding(16.dp),
            ) {
                com.engemaa.fileflow.app.screens.ThemeEditor(
                    saved = com.engemaa.fileflow.app.ThemeSettings(),
                    onSave = {},
                    onClose = {},
                    onPreview = {},
                    themes = listOf(
                        com.engemaa.fileflow.app.SavedTheme(
                            "Night work",
                            com.engemaa.fileflow.app.ThemeSettings(
                                mode = com.engemaa.fileflow.app.ThemeMode.DARK,
                                accentSeed = 0xFF3E6B8A.toInt(),
                            ),
                        ),
                        com.engemaa.fileflow.app.SavedTheme(
                            "Peach mornings",
                            com.engemaa.fileflow.app.ThemeSettings(
                                accentSeed = 0xFFC98A5B.toInt(),
                            ),
                        ),
                    ),
                )
            }
        }
    }

    @Test
    fun `every tag, including the ones this folder has nothing under`() {
        compose.mainClock.autoAdvance = false
        compose.activity.setContent {
            FileFlowTheme(darkTheme = false, accentSeed = ThemeAccents.DEFAULT_SEED) {
                com.engemaa.fileflow.feature.browser.dialogs.AllTagsDialog(
                    tags = listOf("invoices", "work", "photos", "keep"),
                    here = setOf("work"),
                    active = "work",
                    onSelect = {},
                    onDismiss = {},
                )
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(500)
        compose.mainClock.advanceTimeByFrame()
        saveDialogNoIdle("review-all-tags")
    }

    private fun dragItems() = listOf(
        file("notes.txt"),
        file("report.pdf"),
        file("photo.jpg"),
        file("todo.md"),
    )

    /** Frame one: the row has been picked up and has not passed anything yet. */
    @Test
    fun `a drag, frame one, picked up`() {
        val items = dragItems()
        renderList("drag-1", items, order = items.map { it.id }, held = "notes.txt", offset = 10f)
    }

    /** Frame two: halfway into the second place, so those two have already traded. */
    @Test
    fun `a drag, frame two, one place gained`() {
        val items = dragItems()
        renderList(
            "drag-2",
            items,
            order = listOf("report.pdf", "notes.txt", "photo.jpg", "todo.md"),
            held = "notes.txt",
            offset = -40f,
        )
    }

    /** Frame three: one more place, and the rows it passed are where it left them. */
    @Test
    fun `a drag, frame three, two places gained`() {
        val items = dragItems()
        renderList(
            "drag-3",
            items,
            order = listOf("report.pdf", "photo.jpg", "notes.txt", "todo.md"),
            held = "notes.txt",
            offset = -40f,
        )
    }

    private fun renderList(
        name: String,
        items: List<StorageFile>,
        order: List<String>,
        held: String,
        offset: Float,
    ) {
        render(name) {
            FileList(
                items = items,
                selection = emptySet(),
                onOpen = {},
                onMore = {},
                manualMode = true,
                dragPreview = held to offset,
                previewOrder = order,
            )
        }
    }
}
