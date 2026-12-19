package com.engemaa.fileflow.feature.browser.pages

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
) {
    val partial = (firstCompared in 1 until firstTotal) ||
        (secondCompared in 1 until secondTotal) ||
        cutByBytes.isNotEmpty()
    BackHandler { onDismiss() }
    // Each file's own text, rebuilt from the edit script: what both share goes in both, a
    // removed line belongs to the first file, an added one to the second.
    val first = lines.filter { it.kind != DiffKind.ADDED }
    val second = lines.filter { it.kind != DiffKind.REMOVED }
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
                        changed > 0 -> stringResource(R.string.compare_changed, changed)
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
            Row(modifier = Modifier.fillMaxSize()) {
                Panel(
                    title = firstName,
                    lines = first,
                    mark = DiffKind.REMOVED,
                    modifier = Modifier.weight(1f),
                )
                VerticalDivider(modifier = Modifier.fillMaxHeight().width(1.dp))
                Panel(
                    title = secondName,
                    lines = second,
                    mark = DiffKind.ADDED,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** One file's lines, in its own order, with its own changes marked. */
@Composable
private fun Panel(
    title: String,
    lines: List<DiffLine>,
    mark: DiffKind,
    modifier: Modifier = Modifier,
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
                itemsIndexed(lines) { index, line ->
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
                            text = (index + 1).toString(),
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
                    }
                }
            }
        }
    }
}
