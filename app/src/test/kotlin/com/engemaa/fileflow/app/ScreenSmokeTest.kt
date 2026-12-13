package com.engemaa.fileflow.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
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
}
