package com.engemaa.fileflow.app

import android.content.Context

/** Which theme the app uses. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/**
 * Remembers the theme choice. System means follow the device setting, which is
 * the default until the user says otherwise.
 */
class ThemeStore(context: Context) {

    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun mode(): ThemeMode {
        val stored = preferences.getString(KEY_MODE, null) ?: return ThemeMode.SYSTEM
        return ThemeMode.entries.firstOrNull { it.name == stored } ?: ThemeMode.SYSTEM
    }

    fun setMode(mode: ThemeMode) {
        preferences.edit().putString(KEY_MODE, mode.name).apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "catfe_theme"
        const val KEY_MODE = "mode"
    }
}
