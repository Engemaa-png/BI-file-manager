package com.engemaa.fileflow.app

import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A screen that starts a system picker has to keep working under a chosen language.
 *
 * The launcher asks the composition for the activity's result registry, and it finds it by
 * walking the context. A context made with createConfigurationContext is not a wrapper around
 * the activity, so replacing the context broke that walk and the app died with
 * "No ActivityResultRegistryOwner was provided via LocalActivityResultRegistryOwner" - on a
 * phone, after a language change, before anything was on screen.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class InLanguageLauncherTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Composable
    private fun ScreenThatStartsAPicker() {
        // The same shape as the browser's folder picker: a launcher created inside the tree
        // the language wrapper provides.
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { }
    }

    @Test
    fun `a picker can be started in English`() {
        compose.setContent { InLanguage(AppLanguage.ENGLISH) { ScreenThatStartsAPicker() } }
        compose.waitForIdle()
    }

    @Test
    fun `a picker can be started in Arabic`() {
        compose.setContent { InLanguage(AppLanguage.ARABIC) { ScreenThatStartsAPicker() } }
        compose.waitForIdle()
    }

    @Test
    fun `a picker can be started in German`() {
        compose.setContent { InLanguage(AppLanguage.GERMAN) { ScreenThatStartsAPicker() } }
        compose.waitForIdle()
    }
}
