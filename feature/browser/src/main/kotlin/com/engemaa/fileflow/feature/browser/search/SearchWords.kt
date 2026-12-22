package com.engemaa.fileflow.feature.browser.search

import android.content.Context
import com.engemaa.fileflow.core.index.RevalidationVerdict
import androidx.annotation.StringRes
import com.engemaa.fileflow.core.index.SearchMode
import com.engemaa.fileflow.core.model.IndexAge
import com.engemaa.fileflow.core.model.SearchKind
import com.engemaa.fileflow.core.model.SearchNote
import com.engemaa.fileflow.core.model.SearchSummary
import com.engemaa.fileflow.feature.browser.R

/**
 * The words of a search.
 *
 * The engine and the index say what happened as data, because neither of them has string
 * resources and a sentence built there could only ever be English. This is where the counts
 * become a line, with the shapes Arabic asks for and the age of a build said the way the
 * rest of the app says it.
 */
internal object SearchWords {

    private const val MINUTE = 60L * 1000L
    private const val HOUR = 60L * MINUTE
    private const val DAY = 24L * HOUR

    /** The count line above the results, or "Scanning" while there is nothing yet. */
    fun summary(context: Context, summary: SearchSummary?): String = when (summary) {
        null -> context.getString(R.string.search_scanning)
        is SearchSummary.LiveScan -> {
            val matches = if (summary.hits == 0) {
                context.getString(R.string.search_no_matches)
            } else {
                context.resources.getQuantityString(
                    R.plurals.search_matches,
                    summary.hits,
                    summary.hits,
                )
            }
            when {
                summary.hits == 0 && summary.stoppedEarly -> context.resources.getQuantityString(
                    R.plurals.search_none_in_first,
                    summary.scanned,
                    summary.scanned,
                )

                summary.hits == 0 -> context.resources.getQuantityString(
                    R.plurals.search_none_in,
                    summary.scanned,
                    summary.scanned,
                )

                summary.stoppedEarly -> context.getString(
                    R.string.search_stopped_after,
                    matches,
                    context.resources.getQuantityString(
                        R.plurals.search_items,
                        summary.scanned,
                        summary.scanned,
                    ),
                )

                else -> context.getString(
                    R.string.search_in_items,
                    matches,
                    context.resources.getQuantityString(
                        R.plurals.search_items,
                        summary.scanned,
                        summary.scanned,
                    ),
                )
            }
        }

        is SearchSummary.FromIndexes -> {
            val matches = if (summary.hits == 0) {
                context.getString(R.string.search_no_matches)
            } else {
                context.resources.getQuantityString(
                    R.plurals.search_matches,
                    summary.hits,
                    summary.hits,
                )
            }
            context.resources.getQuantityString(
                R.plurals.search_in_indexes,
                summary.asked,
                matches,
                summary.asked,
            )
        }

        is SearchSummary.FromGroup -> if (summary.hits == 0) {
            context.getString(R.string.search_none_in_group, summary.groupName)
        } else {
            context.getString(
                R.string.search_in_group,
                context.resources.getQuantityString(
                    R.plurals.search_matches,
                    summary.hits,
                    summary.hits,
                ),
                summary.groupName,
            )
        }
    }

    /** Where the results came from, or nothing when there is nothing to say. */
    fun note(context: Context, note: SearchNote?): String = when (note) {
        null -> ""
        is SearchNote.LiveScan -> context.getString(
            if (note.fellBack) R.string.search_note_fell_back else R.string.search_note_live,
        )

        is SearchNote.FromOneGroup -> context.getString(
            R.string.search_note_one,
            note.groupName,
            age(context, note.age),
        )

        is SearchNote.FromNewest -> context.getString(
            R.string.search_note_newest,
            note.groups,
            age(context, note.age),
        )

        is SearchNote.IndexThenFolders -> context.getString(R.string.search_note_then_folders)
    }

    /** How old an index build is, with what it holds. */
    fun age(context: Context, age: IndexAge): String {
        if (!age.exists) return context.getString(R.string.search_index_none)
        val items = context.resources.getQuantityString(
            R.plurals.search_index_items,
            age.entries,
            age.entries,
        )
        val now = System.currentTimeMillis()
        val since = (now - age.builtAt).coerceAtLeast(0L)
        val whenText = when {
            since < MINUTE -> context.getString(R.string.search_index_moment)
            since < HOUR -> context.resources.getQuantityString(
                R.plurals.search_index_minutes,
                (since / MINUTE).toInt(),
                (since / MINUTE).toInt(),
            )

            since < DAY -> context.resources.getQuantityString(
                R.plurals.search_index_hours,
                (since / HOUR).toInt(),
                (since / HOUR).toInt(),
            )

            else -> context.resources.getQuantityString(
                R.plurals.search_index_days,
                (since / DAY).toInt(),
                (since / DAY).toInt(),
            )
        }
        return context.getString(R.string.search_index_built, items, whenText)
    }

    /** What a revalidation found when a result was opened. */
    fun verdict(context: Context, verdict: RevalidationVerdict): String = context.getString(
        when (verdict) {
            RevalidationVerdict.PRESENT -> R.string.search_still_there
            RevalidationVerdict.GONE -> R.string.search_gone
        },
    )

    /** The word on a kind's chip. */
    @StringRes
    fun kind(kind: SearchKind): Int = when (kind) {
        SearchKind.ALL -> R.string.search_kind_all
        SearchKind.FOLDERS -> R.string.search_kind_folders
        SearchKind.FILES -> R.string.search_kind_files
        SearchKind.IMAGES -> R.string.search_kind_pictures
        SearchKind.TEXT -> R.string.search_kind_text
        SearchKind.AUDIO -> R.string.search_kind_audio
        SearchKind.VIDEO -> R.string.search_kind_video
        SearchKind.ARCHIVES -> R.string.search_kind_archives
    }

    /** The word on a search mode's chip. */
    @StringRes
    fun mode(mode: SearchMode): Int = when (mode) {
        SearchMode.SMART -> R.string.search_mode_smart
        SearchMode.IN_GROUP -> R.string.search_mode_in_group
        SearchMode.FULL -> R.string.search_mode_full
    }

    /** The word on a scope's chip. */
    @StringRes
    fun scope(scope: SearchScope): Int = when (scope) {
        SearchScope.FOLDER -> R.string.search_scope_folder
        SearchScope.STORAGE -> R.string.search_scope_storage
    }
}
