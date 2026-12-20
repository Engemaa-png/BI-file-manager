package com.engemaa.fileflow.app.screens

import android.content.Context
import androidx.annotation.StringRes
import com.engemaa.fileflow.core.index.IndexFrequency
import com.engemaa.fileflow.core.index.IndexGroup
import com.engemaa.fileflow.core.index.IndexGroupRules
import com.engemaa.fileflow.core.index.IndexScope
import com.engemaa.fileflow.core.index.IndexScopeKind
import com.engemaa.fileflow.core.index.IndexState
import com.engemaa.fileflow.core.index.IndexUpdateMode
import com.engemaa.fileflow.app.R

/**
 * The words of an index group.
 *
 * The group, its scope and its last build say what they are, in data; the sentences are
 * made here, in the language the app is speaking. They take a Context rather than being
 * composables because a rebuild writes its report line in a coroutine, before it is shown.
 */

/** What an index covers, as one line. */
internal fun IndexScope.describe(context: Context): String = when (kind) {
    IndexScopeKind.EVERYTHING -> context.getString(R.string.index_scope_everything)
    IndexScopeKind.FOLDER -> when (folders.size) {
        0 -> context.getString(R.string.index_scope_no_folder)
        1 -> folders[0].name
        else -> context.resources.getQuantityString(
            R.plurals.index_scope_folders,
            folders.size,
            folders.size,
        )
    }

    IndexScopeKind.EXTENSIONS -> if (extensions.isEmpty()) {
        context.getString(R.string.index_scope_no_types)
    } else {
        context.getString(
            R.string.index_scope_only_types,
            extensions.sorted().joinToString(context.getString(R.string.index_scope_separator)) {
                "." + it
            },
        )
    }
}

/** How old a group's build is, as one line. */
internal fun IndexState.describe(context: Context, now: Long): String {
    if (!exists) return context.getString(R.string.index_state_none)
    val age = now - builtAt
    val whenText = when {
        age < MINUTE -> context.getString(R.string.index_built_moment)
        age < HOUR -> context.resources.getQuantityString(
            R.plurals.index_built_minutes,
            (age / MINUTE).toInt(),
            (age / MINUTE).toInt(),
        )

        age < DAY -> context.resources.getQuantityString(
            R.plurals.index_built_hours,
            (age / HOUR).toInt(),
            (age / HOUR).toInt(),
        )

        else -> context.resources.getQuantityString(
            R.plurals.index_built_days,
            (age / DAY).toInt(),
            (age / DAY).toInt(),
        )
    }
    val items = context.resources.getQuantityString(R.plurals.index_items, entries, entries)
    return context.getString(R.string.index_built, items, whenText)
}

private const val MINUTE = 60L * 1000L
private const val HOUR = 60L * MINUTE
private const val DAY = 24L * HOUR

/** What a group covers and when it rebuilds, as one line. */
internal fun IndexGroup.describe(context: Context): String {
    val update = when (updateMode) {
        IndexUpdateMode.MANUAL -> context.getString(R.string.index_update_manual)
        IndexUpdateMode.AUTOMATIC -> when (frequency) {
            IndexFrequency.ON_OPEN -> context.getString(R.string.index_rebuilt_on_open)
            IndexFrequency.ON_FOLDER_OPEN -> context.getString(R.string.index_rebuilt_folder_open)
            // The number he picked is part of the line: "every 3 hours" is what he set.
            IndexFrequency.HOURLY,
            IndexFrequency.DAILY,
            IndexFrequency.WEEKLY,
            -> context.getString(R.string.index_rebuilt_every, every.describe(context, frequency))
        }
    }
    return context.getString(
        R.string.index_describe,
        scope.describe(context),
        update,
    )
}

/** The two ways a group can keep itself up to date. */
@StringRes
internal fun IndexUpdateMode.labelRes(): Int = when (this) {
    IndexUpdateMode.MANUAL -> R.string.index_update_manual_label
    IndexUpdateMode.AUTOMATIC -> R.string.index_update_auto_label
}

/** How often an automatic group rebuilds. */
@StringRes
internal fun IndexFrequency.labelRes(): Int = when (this) {
    IndexFrequency.ON_OPEN -> R.string.index_freq_on_open
    IndexFrequency.HOURLY -> R.string.index_freq_hourly
    IndexFrequency.DAILY -> R.string.index_freq_daily
    IndexFrequency.WEEKLY -> R.string.index_freq_weekly
    IndexFrequency.ON_FOLDER_OPEN -> R.string.index_freq_folder_open
}

/** How many hours, days or weeks, in the language the app is speaking. */
internal fun Int.describe(context: Context, frequency: IndexFrequency): String {
    val count = coerceAtLeast(1)
    val plurals = when (frequency) {
        IndexFrequency.HOURLY -> R.plurals.index_every_hours
        IndexFrequency.DAILY -> R.plurals.index_every_days
        IndexFrequency.WEEKLY -> R.plurals.index_every_weeks
        IndexFrequency.ON_OPEN,
        IndexFrequency.ON_FOLDER_OPEN,
        -> return ""
    }
    return context.resources.getQuantityString(plurals, count, count)
}

/** Why a name cannot be used, in the language the app is speaking. */
internal fun IndexGroupRules.NameProblem.describe(context: Context, name: String): String =
    when (this) {
        IndexGroupRules.NameProblem.BLANK -> context.getString(R.string.index_problem_blank)
        IndexGroupRules.NameProblem.TOO_LONG -> context.getString(R.string.index_problem_long)
        IndexGroupRules.NameProblem.TAKEN ->
            context.getString(R.string.index_problem_taken, name.trim())
    }

/** The name a new group starts with, before he types over it. */
internal fun defaultIndexName(context: Context, existing: List<IndexGroup>): String {
    val number = IndexGroupRules.nextNumber(existing) {
        context.getString(R.string.index_default_name, it)
    }
    return context.getString(R.string.index_default_name, number)
}
