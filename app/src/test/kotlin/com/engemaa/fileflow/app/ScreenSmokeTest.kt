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
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.engemaa.fileflow.core.automation.AutomationRule
import com.engemaa.fileflow.core.automation.AutomationRun
import com.engemaa.fileflow.core.automation.RunItem
import com.engemaa.fileflow.core.automation.RunState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.engemaa.fileflow.app.automation.AutomationRunStore
import com.engemaa.fileflow.app.automation.AutomationRunsSection
import com.engemaa.fileflow.app.automation.AutomationSheet
import com.engemaa.fileflow.app.automation.AutomationsSection
import com.engemaa.fileflow.app.automation.AutomationRunDetail
import com.engemaa.fileflow.app.screens.BackupSection
import com.engemaa.fileflow.app.screens.ThemeEditor
import com.engemaa.fileflow.app.screens.ThemeEditorEntry
import com.engemaa.fileflow.core.automation.RefusalReason
import com.engemaa.fileflow.core.automation.RunOutcome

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
        // The section is opened by its name: the saved themes card above it carries an
        // Open button of its own, so counting Open buttons is not a stable way in.
        compose.onNodeWithText("Mode and accent").performClick()
        // The section screen replaces the list in place, so Settings stays underneath.
        compose.onNodeWithText("Old").assertIsDisplayed()
        compose.onNodeWithText("New").assertIsDisplayed()
        // A quick tap pins the version; the button beside it opens the screen of the thing
        // the section colours, wearing what he has now.
        compose.onNodeWithText("Old").performClick()
        compose.onNodeWithText("Open on its own screen").performClick()
        compose.onNodeWithText("Preview").assertIsDisplayed()
        compose.onNodeWithText(
            "This is the app in the colours you are looking at. Back returns to the editor.",
        ).assertIsDisplayed()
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
        // Change the mode in its own screen, save that screen - which is the only Save
        // there is, and it takes him back to the list - then try to leave the editor.
        compose.onNodeWithText("Mode and accent").performClick()
        compose.onNodeWithText("Dark").performClick()
        compose.onAllNodesWithText("Save")[0].performClick()
        compose.onNodeWithText("You have changes that are not saved yet.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back to settings").performClick()
        compose.onNodeWithText("Save your changes first?").assertIsDisplayed()
        compose.onNodeWithText("Leave without saving").performClick()
        assert(closed)
    }

    private fun finishedRun() = AutomationRun(
        id = "run-1",
        ruleId = "rule-1",
        ruleName = "Tidy the downloads",
        ruleSchemaVersion = 1,
        startedAt = 1_800_000_000_000L,
        finishedAt = 1_800_000_001_000L,
        state = RunState.PARTIALLY_SUCCEEDED,
        looked = 7,
        items = listOf(
            RunItem("/storage/emulated/0/Download/a.apk", "moveToBin", RunOutcome.InBin, true),
            RunItem(
                "/storage/emulated/0/Download/b.apk",
                "rename",
                RunOutcome.Refused(RefusalReason.NameTaken),
                false,
            ),
        ),
    )

    @Test
    fun `the runs list opens inside the scrolling column settings gives it`() {
        compose.setContent {
            MaterialTheme {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                ) {
                    AutomationRunsSection(
                        runs = listOf(finishedRun()),
                        onOpen = {},
                        onBack = {},
                    )
                }
            }
        }
        compose.onNodeWithText("Tidy the downloads").assertIsDisplayed()
        compose.onNodeWithText("What the rules did", substring = true).assertIsDisplayed()
    }

    @Test
    fun `a run's page shows the file it refused and why`() {
        compose.setContent {
            MaterialTheme {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                ) {
                    AutomationRunDetail(run = finishedRun(), onBack = {})
                }
            }
        }
        compose.onNodeWithText("b.apk").assertIsDisplayed()
        compose.onNodeWithText("refused: a file with that name is already there").assertIsDisplayed()
        compose.onNodeWithText("done: in the bin").assertIsDisplayed()
    }

    @Test
    fun `the templates are offered inside the scrolling column settings gives it`() {
        compose.setContent {
            MaterialTheme {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                ) {
                    AutomationsSection(
                        rules = emptyList(),
                        onRulesChange = {},
                        startFolder = "/storage/emulated/0/Download",
                    )
                }
            }
        }
        // The templates have their own tab now, so the test opens it first.
        compose.onAllNodesWithText("Templates")[0].performClick()
        compose.onNodeWithText("Start from a template").assertIsDisplayed()
        compose.onNodeWithText("Old APKs").assertIsDisplayed()
        compose.onNodeWithText("Organize by date").assertIsDisplayed()
    }

    @Test
    fun `the automations section opens with the stop switch and the template row`() {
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
        compose.onNodeWithText("Stop every automation").assertIsDisplayed()
        compose.onNodeWithText("Sort my downloads").assertIsDisplayed()
    }

    @Test
    fun `a notification about a run opens that run's page`() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = AutomationRunStore(context)
        store.finished(
            AutomationRun(
                id = "run-from-notification",
                ruleId = "rule-1",
                ruleName = "Old APKs",
                ruleSchemaVersion = 1,
                startedAt = 1_800_000_000_000L,
                finishedAt = 1_800_000_001_000L,
                state = RunState.PARTIALLY_SUCCEEDED,
                looked = 20,
                items = listOf(
                    RunItem("/storage/emulated/0/Download/old.apk", "moveToBin", RunOutcome.InBin, true),
                    RunItem(
                        "/storage/emulated/0/Download/busy.apk",
                        "moveToBin",
                        RunOutcome.Refused(RefusalReason.DeleteFailed),
                        false,
                    ),
                ),
            ),
        )
        var opened = false
        compose.setContent {
            MaterialTheme {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                ) {
                    AutomationsSection(
                        rules = emptyList(),
                        onRulesChange = {},
                        startFolder = "/storage/emulated/0/Download",
                        openRunId = "run-from-notification",
                        onRunOpened = { opened = true },
                    )
                }
            }
        }
        compose.onNodeWithText("busy.apk").assertIsDisplayed()
        compose.onNodeWithText("refused: the file could not be deleted").assertIsDisplayed()
        assert(opened)
    }

    @Test
    fun `the builder opens with the sandbox button reachable`() {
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
        compose.onAllNodesWithText("Open")[0].performClick()
        // The builder is longer than one screen, so these are checked for being in the
        // composition rather than for being on screen at once.
        compose.onAllNodesWithText("Try it on a folder").fetchSemanticsNodes().isNotEmpty()
            .let { assert(it) { "the sandbox button is not in the builder" } }
        compose.onAllNodesWithText("Run this rule now").fetchSemanticsNodes().isNotEmpty()
            .let { assert(it) { "the run button is not in the builder" } }
        compose.onAllNodesWithText("Show what it would match").fetchSemanticsNodes().isNotEmpty()
            .let { assert(it) { "the preview button is not in the builder" } }
    }

    @Test
    fun `the section offers exporting and bringing rules in`() {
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
        compose.onAllNodesWithText("Export the rules").fetchSemanticsNodes().isNotEmpty()
            .let { assert(it) { "the export button is not in the section" } }
        compose.onAllNodesWithText("Bring rules in").fetchSemanticsNodes().isNotEmpty()
            .let { assert(it) { "the import button is not in the section" } }
    }
}
