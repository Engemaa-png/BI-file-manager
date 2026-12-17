package com.engemaa.fileflow.app.data

import android.content.Context
import com.engemaa.fileflow.core.archive.ArchiveType

/**
 * Which archive types the app offers when it asks what to compress with.
 *
 * The rule he set: a type that is switched off never appears in the question, and
 * when only one is left the question is not asked at all. The last one cannot be
 * switched off, because a Create action with nothing to create with is not a
 * choice.
 */
class ArchiveTypeStore(context: Context) {

    private val preferences =
        context.applicationContext.getSharedPreferences("archive-types", Context.MODE_PRIVATE)

    fun enabled(): List<ArchiveType> {
        val names = preferences.getStringSet(KEY_ENABLED, null)
            ?: return ArchiveType.DEFAULT_ENABLED
        val chosen = ArchiveType.entries.filter { it.name in names }
        return chosen.ifEmpty { listOf(ArchiveType.ZIP) }
    }

    fun setEnabled(type: ArchiveType, enabled: Boolean) {
        val now = enabled().toMutableSet()
        if (enabled) now += type else now -= type
        // The last one stays on: an empty list would leave Create with no format.
        if (now.isEmpty()) now += type
        preferences.edit().putStringSet(KEY_ENABLED, now.map { it.name }.toSet()).apply()
    }

    private companion object {
        const val KEY_ENABLED = "enabled"
    }
}
