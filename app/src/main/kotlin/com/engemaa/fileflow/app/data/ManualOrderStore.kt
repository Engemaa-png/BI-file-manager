package com.engemaa.fileflow.app.data

import android.content.Context
import com.engemaa.fileflow.feature.browser.list.ManualOrderRepository

/**
 * Manual arrangements, one per folder, kept in the app's own preferences.
 *
 * The arrangement is stored on its own and is never rewritten by changing the
 * active sort, so switching to name or date and back returns the exact order
 * the user set.
 */
class ManualOrderStore(context: Context) : ManualOrderRepository {

    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun order(providerId: String, folderId: String): List<String> {
        val stored = preferences.getString(key(providerId, folderId), null) ?: return emptyList()
        if (stored.isEmpty()) return emptyList()
        return stored.split(SEPARATOR).filter { it.isNotEmpty() }
    }

    override fun saveOrder(providerId: String, folderId: String, orderedIds: List<String>) {
        preferences.edit()
            .putString(key(providerId, folderId), orderedIds.joinToString(SEPARATOR.toString()))
            .apply()
    }

    private fun key(providerId: String, folderId: String): String = providerId + SEPARATOR + folderId

    private companion object {
        const val PREFERENCES_NAME = "catfe_manual_order"

        /** A control character no file id contains, so ids never split wrongly. */
        val SEPARATOR = 31.toChar()
    }
}
