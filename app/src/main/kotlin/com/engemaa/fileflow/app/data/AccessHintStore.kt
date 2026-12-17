package com.engemaa.fileflow.app.data

import android.content.Context

/**
 * Remembers that the app already offered All files access once.
 *
 * The offer is a single, dismissible line, not a banner that stays. Once the
 * user answers it, by opening the settings screen or by saying not now, it is
 * not shown again: nagging someone about a permission they refused is the surest
 * way to make them uninstall the app.
 */
class AccessHintStore(context: Context) {

    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    /** True while the one offer has not been answered yet. */
    fun shouldOffer(): Boolean = !preferences.getBoolean(KEY_OFFERED, false)

    fun markOffered() {
        preferences.edit().putBoolean(KEY_OFFERED, true).apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "catfe_access"
        const val KEY_OFFERED = "all_files_offer_shown"
    }
}
