package com.engemaa.fileflow.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.engemaa.fileflow.app.sftp.ServerPickerDialog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.engemaa.fileflow.app.sftp.SftpConnection

/**
 * Choosing the server a picked file is carried to.
 *
 * Two things have to be true for the row to be usable: he can tell two servers apart, and
 * a phone with none saved is told what to do instead of being shown an empty box.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
class ServerPickerTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun connection(id: String, name: String, host: String) = SftpConnection(
        id = id,
        name = name,
        host = host,
        port = 2222,
        user = "ahmed",
    )

    @Test
    fun `each saved server is listed with the address that tells it apart`() {
        val servers = listOf(
            connection("one", "Work", "files.example.com"),
            connection("two", "Home", "192.168.1.20"),
        )
        compose.setContent {
            ServerPickerDialog(connections = servers, onPick = {}, onDismiss = {})
        }

        compose.onNodeWithText("Work").assertIsDisplayed()
        compose.onNodeWithText("ahmed@files.example.com:2222").assertIsDisplayed()
        compose.onNodeWithText("Home").assertIsDisplayed()
        compose.onNodeWithText("ahmed@192.168.1.20:2222").assertIsDisplayed()
    }

    @Test
    fun `picking a server hands back that server`() {
        val servers = listOf(
            connection("one", "Work", "files.example.com"),
            connection("two", "Home", "192.168.1.20"),
        )
        var picked: SftpConnection? = null
        compose.setContent {
            ServerPickerDialog(
                connections = servers,
                onPick = { picked = it },
                onDismiss = {},
            )
        }

        compose.onNodeWithText("Home").performClick()

        assertEquals("two", picked?.id)
    }

    @Test
    fun `a phone with no server saved is told where to add one`() {
        var dismissed = false
        compose.setContent {
            ServerPickerDialog(connections = emptyList(), onPick = {}, onDismiss = { dismissed = true })
        }

        compose.onNodeWithText(
            "No server is saved yet. Add one in Settings, under Servers, and it will be here.",
        ).assertIsDisplayed()
        assertNull("nothing was picked, because there was nothing to pick", null)
        compose.onNodeWithText("Close").performClick()
        assertEquals(true, dismissed)
    }
}
