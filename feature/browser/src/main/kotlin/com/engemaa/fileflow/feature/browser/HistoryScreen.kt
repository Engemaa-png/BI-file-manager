package com.engemaa.fileflow.feature.browser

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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.model.JournalEntry
import com.engemaa.fileflow.core.model.LoggedOperation
import com.engemaa.fileflow.core.model.OperationLogRules
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The record of what the app did, as a page rather than a dialog.
 *
 * A dialog could hold a line per operation and nothing else. A page holds what each one
 * touched, when it happened and whether it can still be undone, and it has room for the two
 * choices that decide what the record is: whether it records at all, and how far back it
 * remembers. The undo stays where it was, next to the operation it belongs to.
 */
@Composable
fun HistoryScreen(
    history: List<LoggedOperation>,
    unfinished: List<JournalEntry> = emptyList(),
    keep: Int = OperationLogRules.MAX_ENTRIES,
    recording: Boolean = true,
    onKeep: (Int) -> Unit = {},
    onRecording: (Boolean) -> Unit = {},
    onUndo: (LoggedOperation) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit,
) {
    val undoable = history.count { it.undoable }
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
                        contentDescription = "Back to the files",
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("History", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = when {
                            history.isEmpty() -> "Nothing has been done yet."
                            undoable == 0 -> history.size.toString() + " operations, none of them can still be undone"
                            undoable == 1 -> history.size.toString() + " operations, one of them can still be undone"
                            else -> history.size.toString() + " operations, " + undoable +
                                " of them can still be undone"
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Record what the app does", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = if (recording) {
                                "New operations are added to the list below."
                            } else {
                                "Nothing new is added. What is already here stays."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = recording, onCheckedChange = onRecording)
                }

                Text("How far back to remember", style = MaterialTheme.typography.bodyLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OperationLogRules.KEEP_CHOICES.forEach { choice ->
                        AssistChip(
                            onClick = { onKeep(choice) },
                            label = { Text(choice.toString()) },
                            leadingIcon = if (choice == keep) {
                                { Text("✓") }
                            } else {
                                null
                            },
                        )
                    }
                }
                Text(
                    text = "The oldest are dropped first. Shortening the list drops them now.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                if (history.isEmpty()) {
                    Text(
                        text = "Nothing has been done yet in this session.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                history.forEach { operation ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(operation.summary, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = whenItHappened(operation.atMillis) + " · " +
                                operation.kind.name.lowercase(Locale.ROOT),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (operation.entries.isNotEmpty()) {
                            val names = operation.entries.take(6).joinToString(", ") { it.name }
                            val more = operation.entries.size - 6
                            Text(
                                text = if (more > 0) names + " and " + more + " more" else names,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = operation.undoHint
                                    ?: "Deleted for good: there is nothing left to put back.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            if (operation.undoable) {
                                TextButton(onClick = { onUndo(operation) }) { Text("Undo") }
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(top = 4.dp))
                    }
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
                    TextButton(onClick = onClear, modifier = Modifier.padding(top = 8.dp)) {
                        Text("Clear the list")
                    }
                }
            }
        }
    }
}

/** When it happened, short enough for one line and exact enough to tell two apart. */
private fun whenItHappened(atMillis: Long): String =
    SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault()).format(Date(atMillis))
