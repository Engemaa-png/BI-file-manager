package com.engemaa.fileflow.feature.browser.pages

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.model.DiffKind
import com.engemaa.fileflow.core.model.DiffLine
import com.engemaa.fileflow.feature.browser.R

/**
 * Two files, one beside the other, each as it stands.
 *
 * His sketch for this was two tall panels with a line between them, the first file on one
 * side and the second on the other. The comparison used to be one column that showed what
 * they share and then the differences underneath, which is a report about the two files
 * rather than the two files.
 *
 * Each panel holds that file's own lines in its own order: a line both have appears in both
 * panels, a line only the first has is marked on the left, a line only the second has is
 * marked on the right. Nothing is changed by looking at it.
 */
@Composable
fun CompareScreen(
    firstName: String,
    secondName: String,
    lines: List<DiffLine>,
    onDismiss: () -> Unit,
    /** How much of each file was compared, so a partial answer cannot read as a whole one. */
    firstTotal: Int = 0,
    secondTotal: Int = 0,
    firstCompared: Int = 0,
    secondCompared: Int = 0,
    /** The files of which only the start was read, and how much that was. */
    cutByBytes: List<String> = emptyList(),
    byteCap: Int = 0,
    /** Which lines to show, and how strictly two of them were matched. */
    filter: com.engemaa.fileflow.feature.browser.DiffFilter =
        com.engemaa.fileflow.feature.browser.DiffFilter.ALL,
    strictness: com.engemaa.fileflow.core.model.DiffStrictness =
        com.engemaa.fileflow.core.model.DiffStrictness.LITERAL,
    onFilter: (com.engemaa.fileflow.feature.browser.DiffFilter) -> Unit = {},
    onStrictness: (com.engemaa.fileflow.core.model.DiffStrictness) -> Unit = {},
    onCopy: () -> Unit = {},
    /** True when the rows are lined up with every match facing its pair. */
    linedUp: Boolean = false,
    onLineUp: (Boolean) -> Unit = {},
    /** Opens the smart replace question. */
    onReplace: () -> Unit = {},
    /** Opens the question about carrying one file's lines across so the two match. */
    onMatch: () -> Unit = {},
    /** The files after the first, each with a panel of its own. Empty for a pair. */
    others: List<com.engemaa.fileflow.feature.browser.DiffPanel> = emptyList(),
    /** Opens one line for editing: which file, and which line of it. Null leaves the panels read-only. */
    onEditLine: ((Int, Int) -> Unit)? = null,
    /** The line being edited, and his add-to-all switch. */
    editOpen: Boolean = false,
    editText: String = "",
    editLine: Int = 0,
    editFileIndex: Int = 0,
    editAddToAll: Boolean = false,
    onEditText: (String) -> Unit = {},
    onEditAddToAll: (Boolean) -> Unit = {},
    onEditCancel: () -> Unit = {},
    onEditSave: () -> Unit = {},
) {
    val partial = (firstCompared in 1 until firstTotal) ||
        (secondCompared in 1 until secondTotal) ||
        cutByBytes.isNotEmpty()
    BackHandler { onDismiss() }
    // Each file's own text, rebuilt from the edit script: what both share goes in both, a
    // removed line belongs to the first file, an added one to the second.
    // The two panels are built from the alignment, then narrowed to what he asked to see:
    // only the differences, only the matches, or everything. It is the same alignment either
    // way, which is why one choice is all it takes.
    // What the filter keeps, in one place: the pair's rows and every other file's panel both
    // ask this, so one chip changes everything he can see.
    fun kept(line: DiffLine): Boolean = when (filter) {
        com.engemaa.fileflow.feature.browser.DiffFilter.ALL -> true
        com.engemaa.fileflow.feature.browser.DiffFilter.DIFFERENCES ->
            line.kind != DiffKind.SAME
        com.engemaa.fileflow.feature.browser.DiffFilter.SAME -> line.kind == DiffKind.SAME
    }
    val shown = lines.filter { kept(it) }
    // Each panel's rows carry the line's own number in its file. The number is counted
    // before the filter, so hiding the matches or the differences cannot move it.
    val firstRows = mutableListOf<Pair<Int, DiffLine>>()
    val secondRows = mutableListOf<Pair<Int, DiffLine>>()
    run {
        var firstLine = 0
        var secondLine = 0
        lines.forEach { line ->
            when (line.kind) {
                DiffKind.SAME -> {
                    firstRows += firstLine++ to line
                    secondRows += secondLine++ to line
                }
                DiffKind.REMOVED -> firstRows += firstLine++ to line
                DiffKind.ADDED -> secondRows += secondLine++ to line
            }
        }
    }
    val visible: (DiffLine) -> Boolean = { line ->
        when (filter) {
            com.engemaa.fileflow.feature.browser.DiffFilter.ALL -> true
            com.engemaa.fileflow.feature.browser.DiffFilter.DIFFERENCES ->
                line.kind != DiffKind.SAME
            com.engemaa.fileflow.feature.browser.DiffFilter.SAME -> line.kind == DiffKind.SAME
        }
    }
    val first = firstRows.filter { visible(it.second) }
    val second = secondRows.filter { visible(it.second) }
    val changed = lines.count { it.kind != DiffKind.SAME }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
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
                IconButton(onClick = onDismiss) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.compare_close),
                    )
                }
                Text(
                    text = stringResource(R.string.compare_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    // A verdict about part of a file says so: "the same" over the first five
                    // thousand lines of a longer file is a sentence he would trust and should
                    // not, so a partial comparison never gets the plain verdict.
                    text = when {
                        changed > 0 -> pluralStringResource(
                            R.plurals.compare_changed_lines,
                            changed,
                            changed,
                        )
                        partial -> stringResource(R.string.compare_same_so_far)
                        else -> stringResource(R.string.compare_identical)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 12.dp),
                    maxLines = 1,
                )
            }
            HorizontalDivider()
            if (partial) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    if (firstCompared in 1 until firstTotal ||
                        secondCompared in 1 until secondTotal
                    ) {
                        Text(
                            text = stringResource(
                                R.string.compare_partial_lines,
                                minOf(firstCompared, secondCompared),
                                firstName,
                                firstTotal,
                                secondName,
                                secondTotal,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    if (cutByBytes.isNotEmpty()) {
                        Text(
                            text = stringResource(
                                R.string.compare_partial_bytes,
                                byteCap / 1024,
                                cutByBytes.joinToString(", "),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                HorizontalDivider()
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Three ways to look at the same alignment, and the copy that takes whatever
                // is on screen with it.
                FilterChip(
                    selected = filter == com.engemaa.fileflow.feature.browser.DiffFilter.ALL,
                    onClick = {
                        onFilter(com.engemaa.fileflow.feature.browser.DiffFilter.ALL)
                    },
                    label = { Text(stringResource(R.string.compare_show_all)) },
                )
                FilterChip(
                    selected = filter == com.engemaa.fileflow.feature.browser.DiffFilter.DIFFERENCES,
                    onClick = {
                        onFilter(com.engemaa.fileflow.feature.browser.DiffFilter.DIFFERENCES)
                    },
                    label = { Text(stringResource(R.string.compare_show_differences)) },
                )
                FilterChip(
                    selected = filter == com.engemaa.fileflow.feature.browser.DiffFilter.SAME,
                    onClick = {
                        onFilter(com.engemaa.fileflow.feature.browser.DiffFilter.SAME)
                    },
                    label = { Text(stringResource(R.string.compare_show_same)) },
                )
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = onMatch, enabled = others.isEmpty()) {
                    Text(stringResource(R.string.compare_match))
                }
                // Editing a line and matching two files both need a single other file to
                // mean anything, so with more than two they are off rather than dead.
                TextButton(onClick = onReplace, enabled = others.isEmpty()) {
                    Text(stringResource(R.string.compare_edit))
                }
                TextButton(onClick = onCopy) {
                    Text(stringResource(R.string.compare_copy))
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = strictness ==
                        com.engemaa.fileflow.core.model.DiffStrictness.LITERAL,
                    onClick = {
                        onStrictness(com.engemaa.fileflow.core.model.DiffStrictness.LITERAL)
                    },
                    label = { Text(stringResource(R.string.compare_literal)) },
                )
                FilterChip(
                    selected = strictness ==
                        com.engemaa.fileflow.core.model.DiffStrictness.LOOSE,
                    onClick = {
                        onStrictness(com.engemaa.fileflow.core.model.DiffStrictness.LOOSE)
                    },
                    label = { Text(stringResource(R.string.compare_loose)) },
                )
            }
            // Lining two files up is a question about a pair, so it is not offered for more.
            if (others.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // His third: every two matching lines face each other and the rest go below.
                    FilterChip(
                        selected = linedUp,
                        onClick = { onLineUp(!linedUp) },
                        label = { Text(stringResource(R.string.compare_line_up)) },
                    )
                }
            }
            HorizontalDivider()
            if (others.isNotEmpty()) {
                // More than two files: one panel each, the first file as the measure, and the
                // row scrolls sideways so he sees the side he wants without anything being
                // lined up for him. The filter above reaches every panel, not only the two
                // of a pair: a chip that changes nothing is a chip that is not working.
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    Panel(
                        title = firstName,
                        lines = numbered(
                            lines.filter { it.kind != DiffKind.ADDED }.filter { kept(it) },
                        ),
                        mark = DiffKind.REMOVED,
                        modifier = Modifier.width(260.dp),
                    )
                    others.forEach { other ->
                        VerticalDivider(modifier = Modifier.fillMaxHeight().width(1.dp))
                        Panel(
                            title = other.name,
                            lines = numbered(
                                other.lines.filter { it.kind != DiffKind.REMOVED }
                                    .filter { kept(it) },
                            ),
                            mark = DiffKind.ADDED,
                            modifier = Modifier.width(260.dp),
                        )
                    }
                }
            } else if (linedUp) {
                val rows = com.engemaa.fileflow.core.model.CompareRows.linedUp(shown)
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = firstName,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(10.dp),
                            )
                            VerticalDivider(modifier = Modifier.fillMaxHeight().width(1.dp))
                            Text(
                                text = secondName,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(10.dp),
                            )
                        }
                        HorizontalDivider()
                    }
                    itemsIndexed(rows) { _, row ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            PairedLine(
                                line = row.first,
                                mine = DiffKind.REMOVED,
                                modifier = Modifier.weight(1f),
                            )
                            VerticalDivider(modifier = Modifier.fillMaxHeight().width(1.dp))
                            PairedLine(
                                line = row.second,
                                mine = DiffKind.ADDED,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            } else Row(modifier = Modifier.fillMaxSize()) {
                Panel(
                    title = firstName,
                    lines = first,
                    mark = DiffKind.REMOVED,
                    modifier = Modifier.weight(1f),
                    onEdit = onEditLine?.let { edit -> { line: Int -> edit(0, line) } },
                )
                VerticalDivider(modifier = Modifier.fillMaxHeight().width(1.dp))
                Panel(
                    title = secondName,
                    lines = second,
                    mark = DiffKind.ADDED,
                    modifier = Modifier.weight(1f),
                    onEdit = onEditLine?.let { edit -> { line: Int -> edit(1, line) } },
                )
            }
            if (editOpen) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = onEditCancel,
                    title = { Text(stringResource(R.string.compare_edit_line_title, editLine + 1)) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = editText,
                                onValueChange = onEditText,
                                singleLine = false,
                                label = { Text(stringResource(R.string.compare_edit_line)) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            // His add-to-all: the same words in the same place in the other file.
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Switch(checked = editAddToAll, onCheckedChange = onEditAddToAll)
                                Text(
                                    text = stringResource(R.string.compare_add_to_all),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = onEditSave) {
                            Text(stringResource(R.string.compare_edit_save))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = onEditCancel) {
                            Text(stringResource(R.string.compare_replace_cancel))
                        }
                    },
                )
            }
        }
    }
}

/** One file's lines, in its own order, with its own changes marked. */
@Composable
private fun Panel(
    title: String,
    lines: List<Pair<Int, DiffLine>>,
    mark: DiffKind,
    modifier: Modifier = Modifier,
    onEdit: ((Int) -> Unit)? = null,
) {
    Column(modifier = modifier.fillMaxHeight()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
        )
        HorizontalDivider()
        if (lines.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(10.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                Text(
                    text = stringResource(R.string.compare_empty_file),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                itemsIndexed(lines) { _, row ->
                    val line = row.second
                    val mine = line.kind == mark
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (mine) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.background
                                },
                            ),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = (row.first + 1).toString(),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 6.dp, top = 2.dp),
                        )
                        Text(
                            text = line.text.ifEmpty { " " },
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                            ),
                            color = if (mine) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onBackground
                            },
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 6.dp, top = 2.dp),
                        )
                        if (onEdit != null) {
                            // The line is his to change: one tap opens it, and the file is
                            // written when he saves rather than while he types.
                            TextButton(
                                onClick = { onEdit(row.first) },
                                contentPadding = PaddingValues(horizontal = 4.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.compare_edit_line),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One side of a lined-up row: the line, or nothing when this file has none here. */
@Composable
private fun PairedLine(
    line: DiffLine?,
    mine: DiffKind,
    modifier: Modifier = Modifier,
) {
    val marked = line != null && line.kind == mine
    Box(
        modifier = modifier
            .background(
                if (marked) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.background,
            )
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = line?.text ?: "",
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = if (marked) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onBackground
            },
        )
    }
}

/**
 * Lines with their own numbers, for a panel that is only being read.
 *
 * The pair view counts the numbers itself so they survive the filter; a panel of a third
 * file has no such problem, and this is the same shape for it.
 */
private fun numbered(lines: List<DiffLine>): List<Pair<Int, DiffLine>> =
    lines.mapIndexed { index, line -> index to line }
