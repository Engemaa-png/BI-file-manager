package com.engemaa.fileflow.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.feature.browser.BrowserScreen
import com.engemaa.fileflow.feature.browser.pages.BrowserTool
import com.engemaa.fileflow.feature.browser.BrowserUiState
import com.engemaa.fileflow.feature.browser.Crumb
import com.engemaa.fileflow.feature.browser.ToolsState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.engemaa.fileflow.app.data.ToolVisibilityStore

/**
 * Which tools the Tools page offers.
 *
 * The choice is his, it is kept, and it is the only thing that decides what the page shows:
 * a tool switched off in Settings is not a row in the dialog at all, rather than a row that
 * refuses to run.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
class ToolVisibilityTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    /**
     * Each test gets its own preferences name.
     *
     * Sharing one would let a write still in flight from the test before land in this one, so
     * the failure would be in the test, not in the store.
     */
    private fun store(name: String) = ToolVisibilityStore(context, "browser-tools-$name")

    private fun file(name: String) = StorageFile(
        id = name,
        name = name,
        parentId = "root",
        isDirectory = false,
        size = 10L,
        modifiedAt = 0L,
        mimeType = "text/plain",
        providerId = "device",
    )

    @Test
    fun `every tool is offered until one is switched off`() {
        val store = store("off")
        assertEquals(BrowserTool.entries, store.shown())

        assertTrue(store.setShown(BrowserTool.SPACE, false))

        assertEquals(BrowserTool.entries - BrowserTool.SPACE, store.shown())
        assertFalse(store.isShown(BrowserTool.SPACE))

        assertTrue(store.setShown(BrowserTool.SPACE, true))
        assertEquals(BrowserTool.entries, store.shown())
    }

    @Test
    fun `the last tool that is left cannot be switched off`() {
        val store = store("last")
        BrowserTool.entries.dropLast(1).forEach { store.setShown(it, false) }

        assertFalse(store.setShown(BrowserTool.entries.last(), false))
        assertEquals(listOf(BrowserTool.entries.last()), store.shown())
    }

    @Test
    fun `the tools page shows the chosen tools and nothing else`() {
        val shown = BrowserTool.shown(setOf(BrowserTool.CHECKSUMS.id))
        compose.setContent {
            FileFlowTheme(darkTheme = false) {
                BrowserScreen(
                    state = BrowserUiState(
                        folderId = "root",
                        crumbs = listOf(Crumb("root", "Internal storage")),
                        items = listOf(file("note.txt")),
                        tools = ToolsState(),
                    ),
                    actions = quietActions(),
                    toolsShown = shown,
                )
            }
        }

        compose.onNodeWithText("SHA-256").assertIsDisplayed()
        assertEquals(0, compose.onAllNodesWithText("Duplicates").fetchSemanticsNodes().size)
        assertEquals(0, compose.onAllNodesWithText("Space").fetchSemanticsNodes().size)
    }
}
