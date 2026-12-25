package com.engemaa.fileflow.app.automation

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.app.R

/**
 * One line in the builder saying how many files the rule catches right now.
 *
 * He asked for a counter that updates while he edits, and the point of it is trust: the
 * number comes from the same walk and the same matcher a run uses, so what it says is what
 * pressing run would do. It says plainly when it could not look, and when the folders hold
 * more than the rule reads, because a confident number that is wrong is worse than no number.
 */
@Composable
internal fun LiveCountLine(
    count: LiveCount?,
    looked: Boolean,
    valid: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!valid) return
    val text = when {
        !looked -> stringResource(R.string.automation_live_checking)
        count == null -> stringResource(R.string.automation_live_problem)
        count.files == 0 -> stringResource(R.string.automation_live_none)
        else -> buildString {
            append(
                pluralStringResource(
                    R.plurals.automation_live_files,
                    count.files,
                    count.files,
                ),
            )
            if (count.truncated) append(" ").append(stringResource(R.string.automation_live_truncated))
            if (count.unreadable > 0) {
                append(" ").append(
                    pluralStringResource(
                        R.plurals.automation_live_unreadable,
                        count.unreadable,
                        count.unreadable,
                    ),
                )
            }
        }
    }
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp),
    )
}
