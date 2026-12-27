package com.engemaa.fileflow.feature.browser

import android.content.Context
import com.engemaa.fileflow.core.archive.ArchiveProblem
import com.engemaa.fileflow.core.model.formatSize

/**
 * Why an archive could not be read or written, in the language that is on.
 *
 * The kind is the useful part: "this ZIP is damaged" and "there is no room to open it" are
 * different problems, and a generic line would throw that away.
 */
object ArchiveWords {

    fun problem(context: Context, problem: ArchiveProblem, limit: Long?): String = when (problem) {
        ArchiveProblem.TOO_MANY_ENTRIES ->
            context.getString(R.string.archive_too_many_entries, limit ?: 0L)
        ArchiveProblem.TOO_MUCH_UNCOMPRESSED ->
            context.getString(R.string.archive_too_much, formatSize(limit ?: 0L))
        ArchiveProblem.ENTRY_TOO_LARGE -> context.getString(R.string.archive_entry_too_large)
        ArchiveProblem.EXPANDS_TOO_FAR -> context.getString(R.string.archive_expands_too_far)
        ArchiveProblem.NO_ROOM_TO_OPEN -> context.getString(R.string.archive_no_room_open)
        ArchiveProblem.NO_ROOM_TO_BUILD -> context.getString(R.string.archive_no_room_build)
        ArchiveProblem.ENTRY_UNWRITABLE -> context.getString(R.string.archive_entry_unwritable)
        ArchiveProblem.NEEDS_PASSWORD -> context.getString(R.string.msg_archive_password_needed)
        ArchiveProblem.WRONG_PASSWORD -> context.getString(R.string.msg_archive_password_wrong)
        ArchiveProblem.DAMAGED_ZIP -> context.getString(R.string.archive_damaged_zip)
        ArchiveProblem.DAMAGED_SEVEN_Z -> context.getString(R.string.archive_damaged_seven_z)
        ArchiveProblem.UNSAFE_ENTRY -> context.getString(R.string.archive_unsafe_entry)
        ArchiveProblem.BOMB -> context.getString(R.string.archive_bomb)
        ArchiveProblem.UNSAFE_ENTRY_TYPE -> context.getString(R.string.archive_linked_entry)
        ArchiveProblem.MISSING_PART -> context.getString(R.string.archive_missing_part)
        ArchiveProblem.NOTHING_TO_CHECK -> context.getString(R.string.archive_nothing_to_check)
        ArchiveProblem.CHECK_FOUND_DIFFERENT -> context.getString(R.string.archive_check_different)
    }
}
