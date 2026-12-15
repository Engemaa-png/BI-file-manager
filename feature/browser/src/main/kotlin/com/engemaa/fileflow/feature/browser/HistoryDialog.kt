package com.engemaa.fileflow.feature.browser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.model.JournalEntry
import com.engemaa.fileflow.core.model.JournalState
import com.engemaa.fileflow.core.model.LoggedOperation

/**
 * What the app has done lately, newest first, with Undo where undo is honest.
 *
 * A delete is listed and says it cannot be undone, because there is no recycle
 * bin: the files left the device. Saying that plainly is better than offering an
 * undo that quietly does nothing.
 */
@Composable
internal fun HistoryDialog(
    history: List<LoggedOperation>,
    unfinished: List<JournalEntry> = emptyList(),
    onUndo: (LoggedOperation) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("History") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (history.isEmpty()) {
                    Text(
                        text = "Nothing has been done yet in this session.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                history.forEach { operation ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = operation.summary,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            val hint = operation.undoHint
                            Text(
                                text = hint ?: "Deleted for good: there is nothing left to put back.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (operation.undoable) {
                            TextButton(onClick = { onUndo(operation) }) { Text("Undo") }
                        }
                    }
                    HorizontalDivider()
                }

                if (unfinished.isNotEmpty()) {
                    Text(
                        text = "Operations that did not simply finish",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                    Text(
                        text = "From the operation journal, so a notice that was dismissed " +
                            "is still here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    unfinished.forEach { entry ->
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = entry.operation + ": " + entry.source,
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
                    TextButton(
                        onClick = onClear,
                        modifier = Modifier.padding(top = 8.dp),
                    ) {
                        Text("Clear the list")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

/** One line for a journal entry: its state in words, and how far it got. */
internal fun journalStateLabel(entry: JournalEntry): String {
    val progress = entry.completed.toString() + " of " + entry.total + " items finished" +
        if (entry.failed > 0) ", " + entry.failed + " failed" else ""
    val state = when (entry.state) {
        JournalState.SUCCEEDED -> "Finished"
        JournalState.PARTIALLY_SUCCEEDED -> "Partly done"
        JournalState.FAILED -> "Failed"
        JournalState.CANCELLED -> "Stopped"
        JournalState.NEEDS_RECOVERY -> "Outcome unknown"
        JournalState.RUNNING -> "Interrupted while running"
        JournalState.QUEUED -> "Never started"
    }
    return state + " - " + progress
}
