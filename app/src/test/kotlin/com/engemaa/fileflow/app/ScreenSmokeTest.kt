package com.engemaa.fileflow.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.engemaa.fileflow.core.automation.AutomationRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The screens a compile and a unit test cannot check: they open, or they take the app
 * down while being laid out.
 *
 * This exists because a scroll inside a scroll, and a sheet asked to expand before it
 * existed, both compiled, passed every test, and closed the app the moment they were
 * opened on a phone.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
class ScreenSmokeTest {

    @get:Rule
    val compose = createComposeRule()

    private fun rule(name: String = "Sort my downloads") = AutomationRule(
        id = "rule-1",
        name = name,
        folders = listOf("/storage/emulated/0/Download"),
    )

    @Test
    fun `the automations section opens inside the scrolling column settings gives it`() {
        compose.setContent {
            MaterialTheme {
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
        }
        compose.onNodeWithText("Sort my downloads").assertIsDisplayed()
    }

    @Test
    fun `the automations sheet opens from the side sheet row`() {
        compose.setContent {
            MaterialTheme {
                AutomationSheet(
                    rules = listOf(rule()),
                    lastRun = { null },
                    onEnabled = { _, _ -> },
                    onOpenRule = {},
                    onOpenSettings = {},
                    onDismiss = {},
                )
            }
        }
        compose.onNodeWithText("Automations").assertIsDisplayed()
    }

    @Test
    fun `the backup section opens with its parts to tick`() {
        compose.setContent {
            MaterialTheme {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                ) {
                    BackupSection(
                        message = null,
                        onBackup = {},
                        onRestore = {},
                    )
                }
            }
        }
        compose.onNodeWithText("Themes").assertIsDisplayed()
        compose.onNodeWithText("Index groups").assertIsDisplayed()
    }

    @Test
    fun `the theme editor opens with its sections inside the scrolling column settings gives it`() {
        compose.setContent {
            MaterialTheme {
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
        }
        compose.onNodeWithText("Nothing is applied until you save.").assertIsDisplayed()
        compose.onNodeWithText("Mode and accent").assertIsDisplayed()
        compose.onNodeWithText("The file menu").assertIsDisplayed()
    }

    @Test
    fun `a section editor opens over the list and switches between the old and the new`() {
        val previews = mutableListOf<ThemeSettings?>()
        compose.setContent {
            MaterialTheme {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                ) {
                    ThemeEditor(
                        saved = ThemeSettings(),
                        onSave = {},
                        onClose = {},
                        onPreview = { previews.add(it) },
                    )
                }
            }
        }
        compose.onAllNodesWithText("Open")[0].performClick()
        // The section screen replaces the list in place, so Settings stays underneath.
        compose.onNodeWithText("Show the old one").assertIsDisplayed()
        compose.onNodeWithText("Show the old one").performClick()
        compose.onNodeWithText("Show the new one").assertIsDisplayed()
        compose.onNodeWithText("You are looking at the theme as it is now.").assertIsDisplayed()
        assert(previews.last() == ThemeSettings())
    }

    @Test
    fun `the way into the theme editor opens with the mode at hand`() {
        compose.setContent {
            MaterialTheme {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                ) {
                    ThemeEditorEntry(
                        theme = ThemeSettings(),
                        onOpen = {},
                        onQuickChange = {},
                    )
                }
            }
        }
        compose.onNodeWithText("Open the theme editor").assertIsDisplayed()
        compose.onNodeWithText("Mode").assertIsDisplayed()
    }

    @Test
    fun `leaving the editor with a change asks to save first`() {
        var closed = false
        compose.setContent {
            MaterialTheme {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                ) {
                    ThemeEditor(
                        saved = ThemeSettings(),
                        onSave = {},
                        onClose = { closed = true },
                        onPreview = {},
                    )
                }
            }
        }
        // Change the mode in its own screen, save that screen, then try to leave.
        compose.onAllNodesWithText("Open")[0].performClick()
        compose.onNodeWithText("Dark").performClick()
        compose.onAllNodesWithText("Save")[0].performClick()
        compose.onNodeWithText("You have changes that are not saved yet.").assertIsDisplayed()
        compose.onAllNodesWithText("Cancel")[0].performClick()
        compose.onNodeWithText("Save your changes first?").assertIsDisplayed()
        compose.onNodeWithText("Leave without saving").performClick()
        assert(closed)
    }
}
