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

/** Remembers which language he chose. Following the phone is the default. */
class LanguageStore(context: Context) {

    private val preferences =
        context.applicationContext.getSharedPreferences("catfe_language", Context.MODE_PRIVATE)

    fun chosen(): AppLanguage = AppLanguage.of(preferences.getString(KEY, null))

    fun save(language: AppLanguage) {
        preferences.edit().putString(KEY, language.name).apply()
    }

    private companion object {
        const val KEY = "language"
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
    val localized = remember(language) { base.createConfigurationContext(configuration) }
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
