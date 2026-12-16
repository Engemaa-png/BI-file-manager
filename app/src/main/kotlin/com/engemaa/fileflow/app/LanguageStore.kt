package com.engemaa.fileflow.app

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import java.util.Locale

/**
 * The languages the app speaks.
 *
 * Arabic is written right to left, which is a property of the language rather than of a
 * screen: everything that lays itself out has to know, so it is decided here once.
 */
enum class AppLanguage(
    /** The tag Android and the resources use, or null to follow the phone. */
    val tag: String?,
    /** The language's own name, so he can find it in a list written in another language. */
    val ownName: String,
) {
    SYSTEM(null, "Same as the phone"),
    ENGLISH("en", "English"),
    ARABIC("ar", "العربية"),
    GERMAN("de", "Deutsch"),
    ;

    val isRightToLeft: Boolean get() = this == ARABIC

    companion object {
        fun of(name: String?): AppLanguage = entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

/**
 * Remembers which language he chose, and never lets a choice make the app unopenable.
 *
 * Following the phone is the default. A change is written down twice: once as the choice,
 * and once as a choice that is still being proven - a screen in it has to come up before the
 * mark is cleared. A mark left over by a launch that did not survive the change is dropped on
 * the next start, and the phone's own language is used instead. A file manager must not be
 * unopenable because of a display setting.
 */
class LanguageStore(context: Context) {

    private val preferences =
        context.applicationContext.getSharedPreferences("catfe_language", Context.MODE_PRIVATE)

    fun chosen(): AppLanguage {
        val pending = preferences.getString(PENDING, null)
        if (pending != null && pending != applying) {
            // The last launch saved this choice and did not live to show a screen with it.
            // It is dropped here, before anything reads it, so the app opens.
            preferences.edit().remove(PENDING).remove(KEY).commit()
            return AppLanguage.SYSTEM
        }
        return AppLanguage.of(preferences.getString(KEY, null))
    }

    fun save(language: AppLanguage) {
        applying = language.name
        preferences.edit()
            .putString(KEY, language.name)
            .putString(PENDING, language.name)
            .commit()
    }

    /** A screen in the chosen language is up, so the choice is proven and the mark goes. */
    fun started() {
        applying = null
        if (preferences.contains(PENDING)) {
            preferences.edit().remove(PENDING).commit()
        }
    }

    companion object {
        private const val KEY = "language"

        /** A choice saved but not yet shown on a screen. */
        private const val PENDING = "language_pending"

        /**
         * The choice this process is still proving, or null.
         *
         * It is the memory that tells "saved a moment ago in this process" apart from "saved
         * by a launch that died": the first is still in memory, the second is only on disk
         * because the process that wrote it is gone.
         */
        @Volatile
        private var applying: String? = null

        /** Pretends a new process started, so a leftover mark can be tested. */
        internal fun forgetTheProcess() {
            applying = null
        }
    }
}

/**
 * The context an activity should run in for the chosen language.
 *
 * A dialog is a window of its own, composed with the activity's context rather than with
 * whatever a screen wrapped around itself, so a language chosen only inside the composition
 * would leave every dialog in the phone's language. Wrapping the activity's own base context
 * is what makes the whole app - screens, dialogs, notifications and the layout direction that
 * comes with them - speak the chosen language.
 */
fun Context.inChosenLanguage(): Context {
    val chosen = LanguageStore(this).chosen()
    if (chosen == AppLanguage.SYSTEM) return this
    // A context that cannot be built is not worth an unopenable app: the phone's language is
    // a working answer, so anything that goes wrong here falls back to it and says so in the
    // choice, rather than throwing out of attachBaseContext where nothing can catch it.
    return runCatching {
        val locale = chosen.locale()
        val configuration = Configuration(resources.configuration).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
        createConfigurationContext(configuration)
    }.getOrElse {
        LanguageStore(this).save(AppLanguage.SYSTEM)
        this
    }
}

/** The locale a choice means, or the phone's when it means "same as the phone". */
fun AppLanguage.locale(): Locale =
    tag?.let(Locale::forLanguageTag) ?: Locale.getDefault()

/**
 * Runs [content] in the chosen language, right to left included.
 *
 * Every string in the app comes from the resources of the context it is read with, so the
 * choice is applied by handing the whole app a context configured for it: one place, and no
 * screen has to know which language is on. The layout direction is provided with it, because
 * Compose takes that from the composition rather than from the resources.
 */
@Composable
fun InLanguage(
    language: AppLanguage,
    content: @Composable () -> Unit,
) {
    val base = LocalContext.current
    if (language == AppLanguage.SYSTEM) {
        content()
        return
    }
    val locale = remember(language) { language.locale() }
    val configuration = remember(language) {
        Configuration(base.resources.configuration).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
    }
    // The same guard as the activity's: a context that cannot be made leaves the screen in
    // the phone's language rather than taking the app down.
    val localized = remember(language) {
        runCatching { base.createConfigurationContext(configuration) }.getOrDefault(base)
    }
    CompositionLocalProvider(
        LocalContext provides localized,
        LocalConfiguration provides configuration,
        LocalLayoutDirection provides if (language.isRightToLeft) {
            LayoutDirection.Rtl
        } else {
            LayoutDirection.Ltr
        },
    ) {
        content()
    }
}
