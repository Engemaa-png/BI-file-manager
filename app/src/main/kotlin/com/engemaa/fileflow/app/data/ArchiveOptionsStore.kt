package com.engemaa.fileflow.app.data

import android.content.Context
import com.engemaa.fileflow.core.archive.ArchiveCharset
import com.engemaa.fileflow.core.archive.ExistingNameChoice
import com.engemaa.fileflow.core.archive.ArchiveDefaults
import com.engemaa.fileflow.core.archive.ArchiveType
import com.engemaa.fileflow.core.archive.CompressionLevel
import com.engemaa.fileflow.core.archive.LimitBehaviour
import com.engemaa.fileflow.core.archive.OversizedFile
import com.engemaa.fileflow.feature.browser.ports.ArchiveOptions
import com.engemaa.fileflow.feature.browser.ports.ArchiveOptionsRepository

/**
 * The archive settings, kept in the app's own preferences.
 *
 * Two kinds of thing live here. The two folder choices default to on, because an archive
 * that opens as one folder is what people expect of it. The creation defaults are what the
 * creation screen starts with so the same answers are not chosen again every time; the
 * password is deliberately not among them, because his own rule is that a password is never
 * stored, and a preferences file is plain text on the disk.
 */
class ArchiveOptionsStore(context: Context) : ArchiveOptionsRepository {

    private val preferences =
        context.applicationContext.getSharedPreferences("archive-options", Context.MODE_PRIVATE)

    override fun read(): ArchiveOptions = ArchiveOptions(
        wrapOnCreate = preferences.getBoolean(KEY_CREATE, true),
        wrapOnExtract = preferences.getBoolean(KEY_EXTRACT, true),
        conflictDefault = readConflictDefault(),
        limitBehaviour = LimitBehaviour.entries.firstOrNull {
            it.name == preferences.getString(KEY_LIMIT_BEHAVIOUR, null)
        } ?: LimitBehaviour.STOP,
        zipCharset = ArchiveCharset.ofName(preferences.getString(KEY_ZIP_CHARSET, null)),
        oversizedFile = OversizedFile.entries.firstOrNull {
            it.name == preferences.getString(KEY_OVERSIZED, null)
        } ?: OversizedFile.STOP,
        defaults = readDefaults(),
    )

    override fun write(options: ArchiveOptions) {
        val defaults = options.defaults.cleanExceptions()
        preferences.edit()
            .putBoolean(KEY_CREATE, options.wrapOnCreate)
            .putBoolean(KEY_EXTRACT, options.wrapOnExtract)
            .putString(KEY_CONFLICT, options.conflictDefault.name)
            .putString(KEY_LIMIT_BEHAVIOUR, options.limitBehaviour.name)
            .putString(KEY_ZIP_CHARSET, options.zipCharset.name)
            .putString(KEY_OVERSIZED, options.oversizedFile.name)
            .putString(KEY_DEFAULT_TYPE, defaults.type.name)
            .putString(KEY_DEFAULT_LEVEL, defaults.level.name)
            .putBoolean(KEY_DEFAULT_WRAP, defaults.wrapInFolder)
            // Zero is the one value a size cannot have, so it stands for "one file".
            .putLong(KEY_DEFAULT_SPLIT, defaults.splitBytes ?: 0L)
            .putStringSet(KEY_DEFAULT_EXCEPTIONS, defaults.exceptions.toSet())
            .putBoolean(KEY_DEFAULT_STORE_COMPRESSED, defaults.storeAlreadyCompressed)
            .putString(KEY_DEFAULT_NAME, defaults.name)
            .apply()
    }

    /**
     * The stored answer, including the ones this app used to store under other names.
     *
     * The setting had its own four words once - Ask me, Rename one of them, Overwrite, Add a
     * number - and they meant the same four things. Rename one of them never applied anything
     * by itself, it only ever asked, so it comes back as Ask me rather than as a fifth answer
     * that no longer exists.
     */
    private fun readConflictDefault(): ExistingNameChoice {
        val stored = preferences.getString(KEY_CONFLICT, null) ?: return ExistingNameChoice.ASK
        ExistingNameChoice.entries.firstOrNull { it.name == stored }?.let { return it }
        return when (stored) {
            "OVERWRITE" -> ExistingNameChoice.REPLACE_ALL
            "SUFFIX" -> ExistingNameChoice.RENAME_ALL
            "RENAME" -> ExistingNameChoice.ASK
            else -> ExistingNameChoice.ASK
        }
    }

    private fun readDefaults(): ArchiveDefaults {
        val stored = ArchiveDefaults()
        return ArchiveDefaults(
            type = ArchiveType.entries.firstOrNull {
                it.name == preferences.getString(KEY_DEFAULT_TYPE, null)
            } ?: stored.type,
            level = CompressionLevel.entries.firstOrNull {
                it.name == preferences.getString(KEY_DEFAULT_LEVEL, null)
            } ?: stored.level,
            wrapInFolder = preferences.getBoolean(KEY_DEFAULT_WRAP, stored.wrapInFolder),
            splitBytes = preferences.getLong(KEY_DEFAULT_SPLIT, 0L).takeIf { it > 0L },
            exceptions = preferences.getStringSet(KEY_DEFAULT_EXCEPTIONS, null)
                ?.sorted()
                ?: stored.exceptions,
            storeAlreadyCompressed = preferences.getBoolean(
                KEY_DEFAULT_STORE_COMPRESSED,
                stored.storeAlreadyCompressed,
            ),
            name = preferences.getString(KEY_DEFAULT_NAME, null) ?: stored.name,
        )
    }

    private companion object {
        const val KEY_CREATE = "wrap-on-create"
        const val KEY_EXTRACT = "wrap-on-extract"
        const val KEY_CONFLICT = "conflict-default"
        const val KEY_LIMIT_BEHAVIOUR = "limit-behaviour"
        const val KEY_ZIP_CHARSET = "zip-charset"
        const val KEY_OVERSIZED = "oversized-file"
        const val KEY_DEFAULT_TYPE = "default-type"
        const val KEY_DEFAULT_LEVEL = "default-level"
        const val KEY_DEFAULT_WRAP = "default-wrap"
        const val KEY_DEFAULT_SPLIT = "default-split"
        const val KEY_DEFAULT_EXCEPTIONS = "default-exceptions"
        const val KEY_DEFAULT_STORE_COMPRESSED = "default-store-compressed"
        const val KEY_DEFAULT_NAME = "default-name"
    }
}
