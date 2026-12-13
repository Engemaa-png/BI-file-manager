package com.engemaa.fileflow.app

import android.content.Context
import com.engemaa.fileflow.feature.browser.ArchiveOptions
import com.engemaa.fileflow.feature.browser.ArchiveOptionsRepository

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
    )

    override fun write(options: ArchiveOptions) {
        preferences.edit()
            .putBoolean(KEY_CREATE, options.wrapOnCreate)
            .putBoolean(KEY_EXTRACT, options.wrapOnExtract)
            .apply()
    }

    private companion object {
        const val KEY_CREATE = "wrap-on-create"
        const val KEY_EXTRACT = "wrap-on-extract"
    }
}
