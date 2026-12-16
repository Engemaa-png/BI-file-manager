package com.engemaa.fileflow.app

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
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
 * Two things happen when a language is picked. The phone is told, on Android 13 and up, with
 * its own per-app language: the system keeps that choice and applies it itself before any of
 * this app's code runs, so nothing here has to touch the activity while it is being attached -
 * which is the one moment where a mistake cannot be caught and the app never opens again.
 * And the choice is written down here as well, because the screens apply it themselves and
 * because Android below 13 has no per-app language to tell.
 *
 * Following the phone is the default. A change is written down twice: once as the choice, and
 * once as a choice that is still being proven - a screen has to be drawn in it before the mark
 * is cleared. A mark left over by a launch that did not survive the change is dropped on the
 * next start, and the phone's own language is used instead. A file manager must not be
 * unopenable because of a display setting.
 */
class LanguageStore(context: Context) {

    private val appContext = context.applicationContext
    private val preferences =
        appContext.getSharedPreferences("catfe_language", Context.MODE_PRIVATE)

    fun chosen(): AppLanguage {
        // The proof comes first, because the phone would otherwise keep handing back a
        // language that killed the last launch. A mark left by a launch that did not survive
        // is dropped here, here and on the phone, before anything reads the choice.
        val pending = preferences.getString(PENDING, null)
        if (pending != null && pending != applying) {
            forget()
            return AppLanguage.SYSTEM
        }
        // Android 13 and up keeps the app's language itself and has already applied it, so it
        // is what the screens are speaking. It also lets him change it from the phone's own
        // settings, which this record has to follow rather than argue with.
        platformChoice()?.let { fromPhone ->
            if (preferences.getString(KEY, null) != fromPhone.name) {
                preferences.edit().putString(KEY, fromPhone.name).commit()
            }
            return fromPhone
        }
        return AppLanguage.of(preferences.getString(KEY, null))
    }

    fun save(language: AppLanguage) {
        remember(language)
        tellThePhone(language)
    }

    /**
     * Writes the choice down, without telling the phone.
     *
     * Kept apart from [tellThePhone] because the two happen at different moments on Android
     * 13 and up: the phone may recreate or finish the activity while it applies the language,
     * so the app writes everything it needs first and hands the choice over last, when there
     * is nothing left of its own to do.
     */
    fun remember(language: AppLanguage) {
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

    /**
     * Forgets the choice, here and on the phone.
     *
     * Used when a launch did not survive a language: the phone must not keep applying it
     * either, or the app would be as unopenable on the next start as it was on the last.
     */
    private fun forget() {
        preferences.edit().remove(PENDING).remove(KEY).commit()
        tellThePhone(AppLanguage.SYSTEM)
    }

    /** The language the phone keeps for this app, or null where it keeps none. */
    private fun platformChoice(): AppLanguage? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        return runCatching {
            val manager = appContext.getSystemService(LocaleManager::class.java) ?: return@runCatching null
            val locales = manager.applicationLocales
            if (locales.isEmpty) return@runCatching null
            val tag = locales[0]?.language ?: return@runCatching null
            AppLanguage.entries.firstOrNull { it.tag == tag }
        }.getOrNull()
    }

    /**
     * Hands the choice to the phone, which is what makes it survive a restart without this
     * app doing anything at startup. A phone that will not take it is not an error: the
     * screens apply the choice themselves, so the app still speaks it.
     */
    fun tellThePhone(language: AppLanguage) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        // Once, on the main thread: the phone applies a language by recreating what is on
        // screen, and calling this off the main thread is not something it promises to
        // survive.
        val main = android.os.Looper.getMainLooper()
        if (android.os.Looper.myLooper() != main) {
            android.os.Handler(main).post { tellThePhone(language) }
            return
        }
        runCatching {
            val manager = appContext.getSystemService(LocaleManager::class.java) ?: return@runCatching
            val wanted = language.tag?.let { LocaleList.forLanguageTags(it) }
                ?: LocaleList.getEmptyLocaleList()
            if (manager.applicationLocales != wanted) {
                manager.setApplicationLocales(wanted)
            }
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
 * The context to read a string with when there is no composition to take it from.
 *
 * A notification is built from a service, which has no screen around it, so the language has
 * to be asked for where the sentence is made. Nothing in the app's startup path calls this:
 * an activity's base context is left exactly as the platform made it, because that is the one
 * place a mistake leaves the app unopenable.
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
    // On Android 13 and up the phone keeps the app's language and has already applied it
    // before any of this code ran, so the screens are speaking it: applying it a second time
    // here would be two mechanisms on one job, and the phone is the one that owns it.
    val spoken = LocalConfiguration.current.locales[0]
    if (spoken.language == language.tag) {
        CompositionLocalProvider(
            LocalLayoutDirection provides if (language.isRightToLeft) {
                LayoutDirection.Rtl
            } else {
                LayoutDirection.Ltr
            },
        ) {
            content()
        }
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
    // Read before the context is replaced. A context made with createConfigurationContext is
    // not a wrapper around the activity, so its chain holds no Activity at all: anything that
    // walks the context to find one - the activity-result launchers do exactly that - finds
    // nothing and throws. The owner the activity already provides is handed on unchanged, so
    // every launcher under this wrapper keeps working in any language.
    val resultOwner = androidx.activity.compose.LocalActivityResultRegistryOwner.current
    CompositionLocalProvider(
        LocalContext provides localized,
        LocalConfiguration provides configuration,
        LocalLayoutDirection provides if (language.isRightToLeft) {
            LayoutDirection.Rtl
        } else {
            LayoutDirection.Ltr
        },
    ) {
        if (resultOwner == null) {
            content()
        } else {
            CompositionLocalProvider(
                androidx.activity.compose.LocalActivityResultRegistryOwner provides resultOwner,
            ) {
                content()
            }
        }
    }
}
