package com.engemaa.fileflow.app.data

import android.content.Context
import com.engemaa.fileflow.core.archive.ArchiveConflictDefault
import com.engemaa.fileflow.feature.browser.ports.ArchiveOptions
import com.engemaa.fileflow.feature.browser.ports.ArchiveOptionsRepository

/**
 * The two folder choices about archives, kept in the app's own preferences.
 *
 * Both default to on, because an archive that opens as one folder is what people
 * expect of it; the setting is there for the times they do not.
 */
class ArchiveOptionsStore(context: Context) : ArchiveOptionsRepository {

    private val preferences =
        context.applicationContext.getSharedPreferences("archive-options", Context.MODE_PRIVATE)

    override fun read(): ArchiveOptions = ArchiveOptions(
        wrapOnCreate = preferences.getBoolean(KEY_CREATE, true),
        wrapOnExtract = preferences.getBoolean(KEY_EXTRACT, true),
        conflictDefault = ArchiveConflictDefault.entries.firstOrNull {
            it.name == preferences.getString(KEY_CONFLICT, null)
        } ?: ArchiveConflictDefault.ASK,
    )

    override fun write(options: ArchiveOptions) {
        preferences.edit()
            .putBoolean(KEY_CREATE, options.wrapOnCreate)
            .putBoolean(KEY_EXTRACT, options.wrapOnExtract)
            .putString(KEY_CONFLICT, options.conflictDefault.name)
            .apply()
    }

    private companion object {
        const val KEY_CREATE = "wrap-on-create"
        const val KEY_EXTRACT = "wrap-on-extract"
        const val KEY_CONFLICT = "conflict-default"
    }
}
