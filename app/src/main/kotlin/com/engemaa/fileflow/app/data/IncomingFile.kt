package com.engemaa.fileflow.app.data

import com.engemaa.fileflow.app.screens.TextFiles

/**
 * What another app handed Catfe, decided from the intent alone.
 *
 * The decisions are here rather than in the activity so they can be tested without one, and
 * because the two questions have to agree: a document is either an archive to list or a text
 * to read, never both and never neither. A file that is neither is left alone - the app
 * opened, and the browser is what he sees.
 */
object IncomingFile {

    private val ARCHIVE_TYPES = setOf(
        "application/zip",
        "application/x-zip-compressed",
        "application/x-7z-compressed",
    )

    /** Whether the intent is one that asks this app to open something. */
    fun isView(action: String?): Boolean =
        action == android.content.Intent.ACTION_VIEW

    /** Whether a viewed file is an archive, by type or by its ending. */
    fun isArchive(type: String?, name: String?): Boolean {
        if (type?.lowercase() in ARCHIVE_TYPES) return true
        val ending = TextFiles.extensionOf(name)
        return ending == "zip" || ending == "7z"
    }

    /** Whether a viewed file is a CatScript rule: a .cat file, whatever type it claims. */
    fun isScript(name: String?): Boolean = TextFiles.extensionOf(name) == "cat"

    /** Whether a viewed file is a text to read in the editor. */
    fun isText(type: String?, name: String?): Boolean =
        !isArchive(type, name) && !isScript(name) && TextFiles.wantsIncoming(name, type)
}
