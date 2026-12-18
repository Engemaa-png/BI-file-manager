package com.engemaa.fileflow.feature.browser.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.model.DiffKind
import com.engemaa.fileflow.core.model.DiffLine
import com.engemaa.fileflow.feature.browser.R

/**
 * Two text files, in three parts.
 *
 * What both hold is one band at the top; what only one of them holds sits under it, one
 * column per file, so the answer to "what is different" is a shape rather than a list of
 * signs to read through. Each part says how many lines are in it, and a part with nothing in
 * it says so instead of leaving a gap.
 */
@Composable
internal fun DiffDialog(
    firstName: String,
    secondName: String,
    lines: List<DiffLine>,
    onDismiss: () -> Unit,
) {
    val shared = lines.filter { it.kind == DiffKind.SAME }
    val onlyFirst = lines.filter { it.kind == DiffKind.REMOVED }
    val onlySecond = lines.filter { it.kind == DiffKind.ADDED }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.compare_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = firstName + "  ·  " + secondName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                // The part they share, first: it is the one both files agree on.
                Part(
                    title = stringResource(R.string.compare_in_both),
                    count = shared.size,
                    emptyLine = stringResource(R.string.compare_nothing_in_both),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lines = shared,
                )

                // Then what is each one's own, side by side. In Arabic the row mirrors
                // itself, so the first file stays on the reading side.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        Part(
                            title = stringResource(R.string.compare_only_first, firstName),
                            count = onlyFirst.size,
                            emptyLine = stringResource(R.string.compare_nothing_here),
                            color = MaterialTheme.colorScheme.error,
                            lines = onlyFirst,
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        Part(
                            title = stringResource(R.string.compare_only_second, secondName),
                            count = onlySecond.size,
                            emptyLine = stringResource(R.string.compare_nothing_here),
                            color = MaterialTheme.colorScheme.primary,
                            lines = onlySecond,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) }
        },
    )
}

/** One part of the comparison: what it holds, and the lines themselves. */
@Composable
private fun Part(
    title: String,
    count: Int,
    emptyLine: String,
    color: Color,
    lines: List<DiffLine>,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = pluralStringResource(R.plurals.compare_lines, count, count),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (lines.isEmpty()) {
            Text(
                text = emptyLine,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        lines.forEach { line ->
            Text(
                text = line.text.ifEmpty { " " },
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = color,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
