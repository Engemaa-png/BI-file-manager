package com.engemaa.fileflow.app

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.engemaa.fileflow.app.screens.CrashLog

/**
 * What happens when the app is opened after a language was chosen.
 *
 * The failure this guards against is not a wrong word on a screen: it is an app that will not
 * open at all once a language has been picked, on every launch, until it is reinstalled. So
 * these tests are about the two things that made that possible - the language being applied
 * while the activity is attached, and a saved choice being trusted without proof - and about
 * a new process reading a choice and building a context it can read in.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LanguageStartupTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun savedLanguage(): String? =
        context.getSharedPreferences("catfe_language", Context.MODE_PRIVATE)
            .getString("language", null)

    @Test
    fun `the app does not apply a language while the activity is being attached`() {
        // This is the regression: attachBaseContext runs before anything is on screen, so a
        // mistake there is an app that never opens, on every launch, because the choice is
        // still saved. The activity must not override it at all.
        val overridden = runCatching {
            MainActivity::class.java.getDeclaredMethod("attachBaseContext", Context::class.java)
        }.getOrNull()

        assertNull("the activity applies no language while it is attached", overridden)
    }

    @Test
    fun `a new process reads a saved language and builds a context it can read in`() {
        LanguageStore(context).save(AppLanguage.GERMAN)
        // A screen came up in it, so the choice is proven, and then the process ended.
        LanguageStore(context).started()
        LanguageStore.forgetTheProcess()

        assertEquals(AppLanguage.GERMAN, LanguageStore(context).chosen())
        val inGerman = context.inChosenLanguage()
        assertEquals("de", inGerman.resources.configuration.locales[0].language)
    }

    @Test
    fun `the screens read in the chosen language`() {
        LanguageStore(context).save(AppLanguage.ARABIC)

        val inArabic = context.inChosenLanguage()

        assertEquals("ar", inArabic.resources.configuration.locales[0].language)
        assertEquals(
            Configuration.SCREENLAYOUT_LAYOUTDIR_RTL,
            inArabic.resources.configuration.screenLayout and Configuration.SCREENLAYOUT_LAYOUTDIR_MASK,
        )
    }

    @Test
    fun `a language that cannot be applied leaves the app in the phone's language`() {
        // A choice nothing can resolve - the shape of a saved language whose resources are
        // not there. It must read as "follow the phone", not take the app down.
        context.getSharedPreferences("catfe_language", Context.MODE_PRIVATE)
            .edit().putString("language", "zz").commit()

        assertEquals(AppLanguage.SYSTEM, LanguageStore(context).chosen())
        assertEquals(context, context.inChosenLanguage())
    }

    @Test
    fun `a choice the last launch did not survive is dropped instead of killing this one`() {
        // Saved as if a change was being applied, and then the process died before a screen
        // came up: only the file is left, and no process in memory claims it.
        LanguageStore(context).save(AppLanguage.ARABIC)
        LanguageStore.forgetTheProcess()

        assertEquals(AppLanguage.SYSTEM, LanguageStore(context).chosen())
        // Dropped for good, so the app opens in the phone's language from now on.
        assertNull(savedLanguage())
        assertEquals(AppLanguage.SYSTEM, LanguageStore(context).chosen())
        assertEquals(context, context.inChosenLanguage())
    }

    @Test
    @Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xhdpi")
    fun `a saved English choice on an Arabic phone builds a context it can read in`() {
        // His first case: the phone is Arabic and the app was set to English.
        LanguageStore(context).save(AppLanguage.ENGLISH)
        LanguageStore(context).started()
        LanguageStore.forgetTheProcess()

        assertEquals(AppLanguage.ENGLISH, LanguageStore(context).chosen())
        val inEnglish = context.inChosenLanguage()
        assertEquals("en", inEnglish.resources.configuration.locales[0].language)
    }

    @Test
    @Config(sdk = [34], qualifiers = "en-rUS-w411dp-h891dp-xhdpi")
    fun `a saved Arabic choice on an English phone builds a context it can read in`() {
        // His second case: the phone is English and the app was set to Arabic.
        LanguageStore(context).save(AppLanguage.ARABIC)
        LanguageStore(context).started()
        LanguageStore.forgetTheProcess()

        assertEquals(AppLanguage.ARABIC, LanguageStore(context).chosen())
        val inArabic = context.inChosenLanguage()
        assertEquals("ar", inArabic.resources.configuration.locales[0].language)
        assertEquals(
            Configuration.SCREENLAYOUT_LAYOUTDIR_RTL,
            inArabic.resources.configuration.screenLayout and Configuration.SCREENLAYOUT_LAYOUTDIR_MASK,
        )
    }

    @Test
    fun `the choice is written down before the phone is told`() {
        // The order matters on Android 13 and up: the phone may recreate or finish the
        // activity while it applies a language, so everything the app needs is written first.
        val store = LanguageStore(context)
        store.remember(AppLanguage.GERMAN)

        assertEquals(AppLanguage.GERMAN, store.chosen())
        // remember() on its own leaves the phone out of it; telling it is a separate step.
        assertNull(CrashLog.read(context))
    }

    @Test
    fun `following the phone needs no context of its own`() {
        LanguageStore(context).save(AppLanguage.SYSTEM)
        assertEquals(context, context.inChosenLanguage())
    }
}
