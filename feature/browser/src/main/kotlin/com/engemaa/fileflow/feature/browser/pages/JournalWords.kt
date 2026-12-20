package com.engemaa.fileflow.feature.browser.pages

import android.content.Context
import com.engemaa.fileflow.feature.browser.R

/**
 * What the journal calls an operation, in the language that is on.
 *
 * The journal keeps a word for what it was doing, and rows written by older builds keep the
 * word those builds used, so the stored word is read rather than replaced: the ones this app
 * writes are mapped to their line, and anything else - a label that was already in the user's
 * language when it was written, or a word from a build before this one - is shown as it was
 * kept, because showing it is better than showing nothing.
 */
object JournalWords {

    fun operation(context: Context, stored: String): String = when (stored) {
        "Copy" -> context.getString(R.string.kind_copy)
        "Move" -> context.getString(R.string.kind_move)
        "Delete" -> context.getString(R.string.kind_delete)
        "Rename" -> context.getString(R.string.kind_rename)
        "Rename by pattern" -> context.getString(R.string.kind_rename_pattern)
        "Replace in the comparison" -> context.getString(R.string.kind_replace_compare)
        "Edit a line in the comparison" -> context.getString(R.string.kind_edit_line)
        "Extract" -> context.getString(R.string.kind_extract)
        else -> stored
    }
}
