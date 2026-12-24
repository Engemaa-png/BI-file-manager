package com.engemaa.fileflow.feature.browser.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.model.JournalEntry
import com.engemaa.fileflow.core.model.LoggedOperation
import com.engemaa.fileflow.core.model.OperationLogRules
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.engemaa.fileflow.core.model.LoggedOperationKind
import com.engemaa.fileflow.core.model.JournalState
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import com.engemaa.fileflow.feature.browser.R
import com.engemaa.fileflow.feature.browser.RedoOffer
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.clickable

/**
 * The record of what the app did, as a page rather than a dialog.
 *
 * A dialog could hold a line per operation and nothing else. A page holds what each one
 * touched, when it happened and whether it can still be undone, and it has room for the two
 * choices that decide what the record is: whether it records at all, and how far back it
 * remembers. The undo stays where it was, next to the operation it belongs to.
 */
/**
 * What a finished operation is called on the history page.
 *
 * The record holds what happened - which kind, how many, which names, where to - and this
 * turns that into a sentence in the language that is on. A sentence stored with the record
 * was English for ever, whatever language the page was read in.
 */
object HistoryWords {

    @Composable
    fun line(operation: LoggedOperation): String {
        // A row recorded before the facts were kept has its own sentence, in the language the
        // app spoke then. Showing it is better than showing nothing.
        operation.legacySummary?.let { return it }
        val count = operation.entries.size
        val first = operation.entries.firstOrNull()?.name.orEmpty()
        val to = operation.destinationName
        return when (operation.kind) {
            LoggedOperationKind.CREATE ->
                if (operation.madeFolder) {
                    stringResource(R.string.history_made_folder, first)
                } else {
                    stringResource(R.string.history_made_file, first)
                }
            LoggedOperationKind.RENAME ->
                if (count == 1) {
                    stringResource(R.string.history_renamed_one, first)
                } else {
                    pluralStringResource(R.plurals.history_renamed, count, count)
                }
            LoggedOperationKind.COPY ->
                if (count == 1) {
                    if (to != null) {
                        stringResource(R.string.history_copied_one_to, first, to)
                    } else {
                        stringResource(R.string.history_copied_one, first)
                    }
                } else if (to != null) {
                    pluralStringResource(R.plurals.history_copied, count, count, to)
                } else {
                    pluralStringResource(R.plurals.history_copied_anywhere, count, count)
                }
            LoggedOperationKind.MOVE ->
                if (count == 1) {
                    if (to != null) {
                        stringResource(R.string.history_moved_one_to, first, to)
                    } else {
                        stringResource(R.string.history_moved_one, first)
                    }
                } else if (to != null) {
                    pluralStringResource(R.plurals.history_moved, count, count, to)
                } else {
                    pluralStringResource(R.plurals.history_moved_anywhere, count, count)
                }
            LoggedOperationKind.ZIP ->
                if (to != null) {
                    pluralStringResource(R.plurals.history_compressed, count, count, to)
                } else {
                    pluralStringResource(R.plurals.history_compressed_anywhere, count, count)
                }
            LoggedOperationKind.EXTRACTED ->
                if (to != null) {
                    pluralStringResource(R.plurals.history_unpacked, count, count, to)
                } else {
                    pluralStringResource(R.plurals.history_unpacked_anywhere, count, count)
                }
            // One row is one group, so there is no count to put in the plural forms here.
            LoggedOperationKind.INDEX_BUILD ->
                stringResource(R.string.history_index_built_one, first)
            LoggedOperationKind.INDEX_DELETE ->
                stringResource(R.string.history_index_deleted_one, first)
            LoggedOperationKind.DELETE -> {
                val said = if (count == 1) {
                    stringResource(R.string.history_deleted_one, first)
                } else {
                    pluralStringResource(R.plurals.history_deleted, count, count)
                }
                // A delete that was kept says how long it can be taken back; one that was
                // not says that instead of leaving him to find out by trying.
                val until = operation.heldUntil
                if (until == null) {
                    said
                } else {
                    val left = ((until - System.currentTimeMillis()) / 60000L).coerceAtLeast(0L)
                    if (left > 0L) {
                        said + " " + pluralStringResource(R.plurals.history_delete_held, left.toInt(), left.toInt())
                    } else {
                        said + " " + stringResource(R.string.history_delete_expired)
                    }
                }
            }

            // Something the app follows changed while it was closed. The row says which
            // thing and that it was not the app that changed it, because that is the part he
            // cannot see anywhere else.
            LoggedOperationKind.TRACKED -> stringResource(R.string.history_tracked, first)
            // A replace says how many places changed and which files it touched, because a
            // rewrite with no trace is the one thing on this page that would not fit.
            LoggedOperationKind.REPLACE -> {
                val places = operation.entries.sumOf { it.replacedPlaces }
                val said = if (count == 1) {
                    pluralStringResource(
                        R.plurals.history_replaced_one_file,
                        places,
                        places,
                        first,
                    )
                } else {
                    pluralStringResource(
                        R.plurals.history_replaced_files,
                        count,
                        count,
                        places,
                    )
                }
                said
            }
        }
    }

    /**
     * The name of the thing that changed, which is what the row leads with.
     *
     * The first entry's name, because that is the item he acted on; the destination when the
     * row has entries without names; and the sentence only for a row old enough to carry one.
     */
    fun what(operation: LoggedOperation): String {
        val first = operation.entries.firstOrNull()?.name
        return first
            ?: operation.destinationName
            ?: operation.legacySummary
            ?: ""
    }

    /**
     * Where it was and where it went.
     *
     * Built from the names the row kept, which is what a rename and a copy can say exactly. A
     * folder trail is not kept on the row yet, so a row says the name rather than inventing a
     * path it does not have.
     */
    fun where(operation: LoggedOperation): String {
        val arrow = " \u2192 "
        val first = operation.entries.firstOrNull()
        val many = operation.entries.size - 1
        val tail = if (many > 0) " (+" + many + ")" else ""
        // The paths the row kept, when it kept them: that is the sentence he asked for, and
        // it is what a delete can say once the file itself is gone.
        val from = first?.fromPath
        val to = first?.toPath
        if (from != null || to != null) {
            return when (operation.kind) {
                LoggedOperationKind.RENAME, LoggedOperationKind.MOVE ->
                    (from ?: "") + arrow + (to ?: "") + tail
                LoggedOperationKind.COPY ->
                    (from ?: "") + arrow + (to ?: "") + tail
                LoggedOperationKind.DELETE -> from ?: (to ?: "") + tail
                LoggedOperationKind.CREATE -> (to ?: "") + tail
                LoggedOperationKind.ZIP, LoggedOperationKind.EXTRACTED -> (to ?: "") + tail
                LoggedOperationKind.INDEX_BUILD, LoggedOperationKind.INDEX_DELETE -> ""
                LoggedOperationKind.TRACKED -> to ?: from ?: ""
                LoggedOperationKind.REPLACE -> (to ?: from ?: "") + tail
            }
        }
        return when (operation.kind) {
            LoggedOperationKind.RENAME -> {
                val was = first?.originalName ?: first?.name ?: return ""
                was + arrow + (first?.name ?: "")
            }
            LoggedOperationKind.COPY, LoggedOperationKind.MOVE -> {
                val name = first?.name ?: return ""
                val to = operation.destinationName ?: return name
                name + arrow + to
            }
            LoggedOperationKind.REPLACE -> {
                val name = first?.name ?: return ""
                val places = operation.entries.sumOf { it.replacedPlaces }
                places.toString() + " " + name + tail
            }
            // The name is already the row's heading, and a delete's folder trail is not kept
            // on the row yet, so the second line stays empty rather than saying it twice.
            LoggedOperationKind.DELETE -> ""
            LoggedOperationKind.CREATE -> (first?.name ?: "") + tail
            LoggedOperationKind.ZIP -> operation.destinationName ?: (first?.name ?: "")
            LoggedOperationKind.EXTRACTED -> operation.destinationName ?: (first?.name ?: "")
            // The row's heading already names the group, so the second line stays empty.
            LoggedOperationKind.INDEX_BUILD, LoggedOperationKind.INDEX_DELETE -> ""
            // What changed is the heading's own sentence, so the second line says where.
            LoggedOperationKind.TRACKED -> first?.fromPath ?: ""
        }
    }

    /** What undo will do for [kind], or null when there is nothing to say. */
    @StringRes
    fun undoHint(kind: LoggedOperationKind): Int = when (kind) {
        LoggedOperationKind.RENAME -> R.string.history_undo_rename
        LoggedOperationKind.MOVE -> R.string.history_undo_move
        LoggedOperationKind.COPY -> R.string.history_undo_copy
        LoggedOperationKind.CREATE -> R.string.history_undo_create
        LoggedOperationKind.ZIP -> R.string.history_undo_zip
        LoggedOperationKind.EXTRACTED -> R.string.history_undo_extract
        LoggedOperationKind.DELETE -> R.string.history_undo_delete
        // Nothing to undo: the change was made by something else, not by the app.
        LoggedOperationKind.TRACKED -> R.string.history_kind_tracked
        LoggedOperationKind.REPLACE -> R.string.history_undo_replace
        LoggedOperationKind.INDEX_BUILD, LoggedOperationKind.INDEX_DELETE -> 0
    }
}

/**
 * What the history page is showing: everything, or one kind of thing.
 *
 * [kind] of null is "all". The kinds offered are the ones the record actually holds, so a
 * filter never sits there with nothing behind it.
 */
object HistoryFilters {

    fun kinds(history: List<LoggedOperation>): List<LoggedOperationKind> =
        LoggedOperationKind.entries.filter { kind -> history.any { it.kind == kind } }

    fun matching(history: List<LoggedOperation>, kind: LoggedOperationKind?): List<LoggedOperation> =
        if (kind == null) history else history.filter { it.kind == kind }

    /** The word for one kind, in the language that is on. */
    @StringRes
    fun label(kind: LoggedOperationKind): Int = when (kind) {
        LoggedOperationKind.CREATE -> R.string.history_kind_create
        LoggedOperationKind.RENAME -> R.string.history_kind_rename
        LoggedOperationKind.COPY -> R.string.history_kind_copy
        LoggedOperationKind.MOVE -> R.string.history_kind_move
        LoggedOperationKind.ZIP -> R.string.history_kind_zip
        LoggedOperationKind.EXTRACTED -> R.string.history_kind_extract
        LoggedOperationKind.DELETE -> R.string.history_kind_delete
        LoggedOperationKind.TRACKED -> R.string.history_kind_tracked
        LoggedOperationKind.REPLACE -> R.string.history_kind_replace
        LoggedOperationKind.INDEX_BUILD -> R.string.history_kind_index_build
        LoggedOperationKind.INDEX_DELETE -> R.string.history_kind_index_delete
    }
}

/**
 * The colour each kind of change is tagged with.
 *
 * His colours, and his to change: every one of them is a theme colour, so a theme carries them
 * with it and a backup brings them back. He named green for a rename and orange for a rename as
 * well, which cannot both be true of one kind, so green is the rename and orange is what he did
 * not name: a file or folder made, and a replace.
 */
data class HistoryTagColours(
    val copy: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color(0xFF2F6FD0),
    val delete: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color(0xFFC0392B),
    val move: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color(0xFF7B3FA0),
    val rename: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color(0xFF2E7D32),
    /** Brown: what came out of an archive. */
    val unpacked: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color(0xFF6D4C41),
    /** Yellow: what went into one. */
    val packed: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color(0xFFB8860B),
    /** The rest: a file or folder made, and a replace. */
    val other: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color(0xFFE07B00),
) {
    fun of(kind: LoggedOperationKind): androidx.compose.ui.graphics.Color = when (kind) {
        LoggedOperationKind.COPY -> copy
        LoggedOperationKind.DELETE -> delete
        LoggedOperationKind.MOVE -> move
        LoggedOperationKind.RENAME -> rename
        LoggedOperationKind.EXTRACTED -> unpacked
        LoggedOperationKind.ZIP -> packed
        LoggedOperationKind.CREATE, LoggedOperationKind.REPLACE -> other
        LoggedOperationKind.INDEX_BUILD -> packed
        LoggedOperationKind.INDEX_DELETE -> delete
        LoggedOperationKind.TRACKED -> other
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    history: List<LoggedOperation>,
    unfinished: List<JournalEntry> = emptyList(),
    keep: Int = OperationLogRules.MAX_ENTRIES,
    recording: Boolean = true,
    onKeep: (Int) -> Unit = {},
    onRecording: (Boolean) -> Unit = {},
    onUndo: (LoggedOperation) -> Unit,
    /** Takes back the undo he just did, while the five minutes last. */
    onRedo: () -> Unit = {},
    /** The undo that can still be taken back, if there is one. */
    redo: RedoOffer? = null,
    /** Drops the offer without redoing anything. */
    onDismissRedo: () -> Unit = {},
    onClear: () -> Unit,
    onBack: () -> Unit,
    /** The tag colours, which the theme owns and he can change there. */
    colours: HistoryTagColours = HistoryTagColours(),
    /** Keeps a row in the saved part, or lets it go. */
    onSave: (LoggedOperation, Boolean) -> Unit = { _, _ -> },
    /**
     * Removes the rows he picked from the history.
     *
     * He asked for this: there was clear-all and nothing else, so dropping part of the list
     * meant dropping all of it. This removes the rows and nothing else - no file is touched,
     * because the history is a record of what happened, not the thing that happened.
     */
    onDeleteEntries: (Set<String>) -> Unit = {},
    /** Puts the rows he picked out of sight, or brings them back. */
    onHideEntries: (Set<String>, Boolean) -> Unit = { _, _ -> },
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val undoable = history.count { it.undoable }
    var chosen by remember { mutableStateOf<LoggedOperationKind?>(null) }
    // He asked for the saved rows to be a tab of their own that opens its own screen,
    // rather than a part of this list: what he keeps is looked for on purpose, not passed
    // on the way down.
    var showingSaved by remember { mutableStateOf(false) }
    // The third part: rows he hid. It is a place of its own because hiding is not deleting -
    // what he hid has to be findable again, or hiding would be deleting with a softer word.
    var showingHidden by remember { mutableStateOf(false) }
    val hiddenRows = history.filter { it.hidden }
    // Bringing the last hidden row back takes the Hidden part away with it, so the record
    // comes forward rather than leaving him on a page that no longer has a tab.
    LaunchedEffect(hiddenRows.isEmpty()) {
        if (hiddenRows.isEmpty()) showingHidden = false
    }
    // Picking rows to remove them: on until he leaves it, so the bar cannot sit there with
    // nothing behind it.
    var picking by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf(setOf<String>()) }
    // Dates follow the language the app is speaking rather than the phone's own.
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.history_back),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.history_title), style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = when {
                            history.isEmpty() -> stringResource(R.string.history_empty)
                            undoable == 0 -> stringResource(R.string.history_none_undoable, history.size)
                            undoable == 1 -> stringResource(R.string.history_one_undoable, history.size)
                            else -> stringResource(R.string.history_some_undoable, history.size, undoable)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // The two settings this page used to carry live in Settings now, where the
                // rest of them are: he said a page that is a record should not also be a form.
                Text(
                    text = stringResource(R.string.history_settings_in_settings),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                if (history.isEmpty()) {
                    Text(
                        text = stringResource(R.string.history_nothing_yet),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (history.isNotEmpty()) {
                    // One chip per kind the record holds, with "All" first: a filter that
                    // offers a kind nothing was ever done of is a filter that leads nowhere.
                    Text(
                        text = stringResource(R.string.history_filter),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        AssistChip(
                            onClick = { chosen = null },
                            label = { Text(stringResource(R.string.history_filter_all)) },
                            leadingIcon = if (chosen == null) {
                                { Text("✓") }
                            } else {
                                null
                            },
                        )
                        HistoryFilters.kinds(history).forEach { kind ->
                            AssistChip(
                                onClick = { chosen = kind },
                                label = { Text(stringResource(HistoryFilters.label(kind))) },
                                leadingIcon = if (chosen == kind) {
                                    { Text("✓") }
                                } else {
                                    null
                                },
                            )
                        }
                    }
                    val shown = HistoryFilters.matching(history, chosen)
                    if (shown.isEmpty()) {
                        Text(
                            text = stringResource(R.string.history_filter_none),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // What he just undid, with a way back: five minutes, and then it goes.
                redo?.let { offer ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.history_undone) + " " +
                                HistoryWords.line(offer.operation),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onRedo) { Text(stringResource(R.string.history_redo)) }
                        TextButton(onClick = onDismissRedo) {
                            Text(stringResource(R.string.common_close))
                        }
                    }
                    HorizontalDivider()
                }

                // Two screens, chosen by the tab: what happened, and what he kept. The
                // saved rows used to sit above the list, which still meant scrolling past
                // everything that happened since to reach the thing he had marked.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = !showingSaved && !showingHidden,
                        onClick = {
                            showingSaved = false
                            showingHidden = false
                        },
                        label = { Text(stringResource(R.string.history_title)) },
                    )
                    // Hidden is offered only when something is hidden: a part of the history
                    // that leads to an empty page is not a part he needs to see.
                    if (hiddenRows.isNotEmpty()) {
                        FilterChip(
                            selected = showingHidden,
                            onClick = {
                                showingHidden = true
                                showingSaved = false
                            },
                            label = {
                                Text(
                                    stringResource(R.string.history_hidden_section) + " " +
                                        hiddenRows.size,
                                )
                            },
                        )
                    }
                    FilterChip(
                        selected = showingSaved,
                        onClick = {
                            showingSaved = true
                            showingHidden = false
                        },
                        label = {
                            val kept = history.count { it.saved }
                            Text(
                                if (kept == 0) {
                                    stringResource(R.string.history_saved_section)
                                } else {
                                    stringResource(R.string.history_saved_section) + " " + kept
                                },
                            )
                        },
                    )
                }
                if (showingHidden) {
                    val kept = HistoryFilters.matching(hiddenRows, chosen)
                    if (kept.isEmpty()) {
                        Text(
                            text = if (hiddenRows.isEmpty()) {
                                stringResource(R.string.history_hidden_nothing)
                            } else {
                                stringResource(R.string.history_filter_none)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    kept.forEach { operation ->
                        HistoryRow(
                            operation = operation,
                            colour = colours.of(operation.kind),
                            whenItHappened = whenItHappened(operation.atMillis, locale),
                            onUndo = { onUndo(operation) },
                            onSave = { onSave(operation, !operation.saved) },
                            picked = if (picking) operation.id in picked else null,
                            onToggle = if (picking) {
                                {
                                    picked = if (operation.id in picked) {
                                        picked - operation.id
                                    } else {
                                        picked + operation.id
                                    }
                                }
                            } else {
                                null
                            },
                        )
                    }
                } else if (showingSaved) {
                    // The same filter as the record beside it. It used to reach only what
                    // happened and leave what he kept untouched, so choosing copied changed
                    // one screen and not the other.
                    val kept = HistoryFilters.matching(
                        history.filter { it.saved && !it.hidden },
                        chosen,
                    )
                    if (kept.isEmpty()) {
                        Text(
                            text = if (history.any { it.saved && !it.hidden }) {
                                stringResource(R.string.history_filter_none)
                            } else {
                                stringResource(R.string.history_saved_nothing)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    kept.forEach { operation ->
                        HistoryRow(
                            operation = operation,
                            colour = colours.of(operation.kind),
                            whenItHappened = whenItHappened(operation.atMillis, locale),
                            onUndo = { onUndo(operation) },
                            onSave = { onSave(operation, false) },
                            picked = if (picking) operation.id in picked else null,
                            onToggle = if (picking) {
                                {
                                    picked = if (operation.id in picked) {
                                        picked - operation.id
                                    } else {
                                        picked + operation.id
                                    }
                                }
                            } else {
                                null
                            },
                        )
                    }
                } else {
                    HistoryFilters.matching(
                        history.filterNot { it.saved || it.hidden },
                        chosen,
                    ).forEach { operation ->
                        HistoryRow(
                            operation = operation,
                            colour = colours.of(operation.kind),
                            whenItHappened = whenItHappened(operation.atMillis, locale),
                            onUndo = { onUndo(operation) },
                            onSave = { onSave(operation, true) },
                            picked = if (picking) operation.id in picked else null,
                            onToggle = if (picking) {
                                {
                                    picked = if (operation.id in picked) {
                                        picked - operation.id
                                    } else {
                                        picked + operation.id
                                    }
                                }
                            } else {
                                null
                            },
                        )
                    }
                }

                if (unfinished.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.history_unfinished),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                    Text(
                        text = stringResource(R.string.history_unfinished_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    unfinished.forEach { entry ->
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = context.getString(
                                    R.string.journal_line,
                                    JournalWords.operation(context, entry.operation),
                                    entry.source,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                text = journalStateLabel(entry),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        HorizontalDivider()
                    }
                }

                if (history.isNotEmpty()) {
                    Row(
                        modifier = Modifier.padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = {
                                if (picking) {
                                    picking = false
                                    picked = emptySet()
                                } else {
                                    picking = true
                                }
                            },
                        ) {
                            Text(
                                stringResource(
                                    if (picking) R.string.cancel else R.string.history_select,
                                ),
                            )
                        }
                        if (picking) {
                            Text(
                                text = pluralStringResource(
                                    R.plurals.history_selected,
                                    picked.size,
                                    picked.size,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            // Two different things, said as two different things: hiding
                            // puts the rows away and they come back from the Hidden part,
                            // deleting removes them for good.
                            TextButton(
                                onClick = {
                                    onHideEntries(picked, !showingHidden)
                                    picking = false
                                    picked = emptySet()
                                },
                                enabled = picked.isNotEmpty(),
                            ) {
                                Text(
                                    stringResource(
                                        if (showingHidden) {
                                            R.string.history_show_again
                                        } else {
                                            R.string.history_hide_chosen
                                        },
                                    ),
                                )
                            }
                            TextButton(
                                onClick = {
                                    onDeleteEntries(picked)
                                    picking = false
                                    picked = emptySet()
                                },
                                enabled = picked.isNotEmpty(),
                            ) { Text(stringResource(R.string.history_delete_chosen)) }
                        } else {
                            TextButton(onClick = onClear) {
                                Text(stringResource(R.string.history_clear))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * One change, as a tag and what it says.
 *
 * His shape: a coloured square with the kind of change in it, the thing's name on top in that
 * same colour so the eye lands on it, the time under it, and under that where it was and where
 * it went. Undo sits at the end of the row and only when it can still act.
 */
@Composable
private fun HistoryRow(
    operation: LoggedOperation,
    colour: androidx.compose.ui.graphics.Color,
    whenItHappened: String,
    onUndo: () -> Unit,
    onSave: () -> Unit = {},
    /** Whether this row is picked, or null when nothing is being picked. */
    picked: Boolean? = null,
    onToggle: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onToggle != null) Modifier.clickable(onClick = onToggle) else Modifier)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        if (picked != null) {
            Checkbox(checked = picked, onCheckedChange = { onToggle?.invoke() })
        }
        // The tag: a coloured square with the kind in it, readable on its own colour.
        Box(
            modifier = Modifier
                .padding(end = 10.dp)
                .size(84.dp, 42.dp)
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(6.dp))
                .background(colour),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(HistoryFilters.label(operation.kind)),
                style = MaterialTheme.typography.labelMedium,
                color = androidx.compose.ui.graphics.Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = HistoryWords.what(operation),
                style = MaterialTheme.typography.titleSmall,
                color = colour,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = whenItHappened,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = HistoryWords.where(operation),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = when {
                        operation.undoable -> stringResource(HistoryWords.undoHint(operation.kind))
                        operation.kind == LoggedOperationKind.INDEX_BUILD ||
                            operation.kind == LoggedOperationKind.INDEX_DELETE ->
                            stringResource(R.string.history_index_no_undo)
                        else -> stringResource(R.string.history_gone_for_good)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                // Keeping a row is not about whether it can still be undone: the point of
                // saving one is to remember what happened, so it stays offered either way.
                TextButton(onClick = onSave) {
                    Text(
                        stringResource(
                            if (operation.saved) R.string.history_saved else R.string.history_save,
                        ),
                    )
                }
                // Only when it can still act: a button that cannot undo is a lie.
                if (operation.undoable) {
                    TextButton(onClick = onUndo) { Text(stringResource(R.string.history_undo)) }
                }
            }
        }
    }
    HorizontalDivider()
}

/**
 * How far an unfinished operation got, said in the language that is on.
 *
 * It was English in the dialog this page replaced: a state name and a count built as text.
 */
@Composable
internal fun journalStateLabel(entry: JournalEntry): String {
    val state = stringResource(
        when (entry.state) {
            JournalState.SUCCEEDED -> R.string.journal_succeeded
            JournalState.PARTIALLY_SUCCEEDED -> R.string.journal_partly
            JournalState.FAILED -> R.string.journal_failed
            JournalState.CANCELLED -> R.string.journal_stopped
            JournalState.NEEDS_RECOVERY -> R.string.journal_unknown
            JournalState.RUNNING -> R.string.journal_interrupted
            JournalState.QUEUED -> R.string.journal_never_started
        },
    )
    val progress = stringResource(R.string.journal_progress, entry.completed, entry.total)
    val failed = if (entry.failed > 0) {
        " · " + stringResource(R.string.journal_failed_count, entry.failed)
    } else {
        ""
    }
    return state + " · " + progress + failed
}

/**
 * When it happened, short enough for one line and exact enough to tell two apart.
 *
 * The month name is written in the language the app is speaking, not the phone's: a page in
 * Arabic that names the month in English would be half translated.
 */
private fun whenItHappened(atMillis: Long, locale: Locale): String =
    SimpleDateFormat("d MMM yyyy, HH:mm", locale).format(Date(atMillis))
