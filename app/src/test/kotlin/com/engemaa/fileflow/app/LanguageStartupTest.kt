package com.engemaa.fileflow.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Opening the app after a language was chosen.
 *
 * The screens are drawn in the chosen language, and the choice is saved, so the one moment
 * that matters is the next cold start: the activity has to come up in that language from the
 * first frame. These tests start the real activity from a saved choice rather than changing
 * the language inside a running app, because that is what a person does after they close it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LanguageStartupTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun startApp(): MainActivity {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertNotNull("the activity came up", activity)
        controller.pause().stop().destroy()
        return activity
    }

    @Test
    fun `the app opens in the chosen language after a cold start`() {
        LanguageStore(context).save(AppLanguage.ARABIC)

        val activity = startApp()

        // The activity's own base context is what every window it opens is built with, so
        // this is the language the whole app is speaking, dialogs included.
        assertEquals("ar", activity.resources.configuration.locales[0].language)
        // Reaching a screen proves the choice, so the next start does not treat it as a
        // language that killed the last one.
        assertEquals(AppLanguage.ARABIC, LanguageStore(context).chosen())
    }

    @Test
    fun `each language the app offers opens`() {
        listOf(AppLanguage.ENGLISH, AppLanguage.GERMAN, AppLanguage.ARABIC).forEach { language ->
            LanguageStore(context).save(language)
            val activity = startApp()
            assertEquals(language.name, language.tag, activity.resources.configuration.locales[0].language)
        }
    }

    @Test
    fun `a choice the last launch did not survive is dropped instead of killing this one`() {
        // Saved as if a change was being applied, and then the process died before a screen
        // came up: only the file is left, and no process in memory claims it.
        LanguageStore(context).save(AppLanguage.ARABIC)
        LanguageStore.forgetTheProcess()

        assertEquals(AppLanguage.SYSTEM, LanguageStore(context).chosen())
        // Dropped for good, so the app opens in the phone's language from now on.
        assertEquals(AppLanguage.SYSTEM, LanguageStore(context).chosen())

        val activity = startApp()
        assertEquals(
            java.util.Locale.getDefault().language,
            activity.resources.configuration.locales[0].language,
        )
    }

    @Test
    fun `following the phone needs no context of its own`() {
        LanguageStore(context).save(AppLanguage.SYSTEM)
        val same = context.inChosenLanguage()
        assertEquals(context, same)
    }
}
