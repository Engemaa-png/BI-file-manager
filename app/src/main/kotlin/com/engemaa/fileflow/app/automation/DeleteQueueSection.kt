package com.engemaa.fileflow.app.automation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.app.R
import com.engemaa.fileflow.core.automation.QueuedForDeletion

/**
 * The files a rule wants deleted, inside the bin, waiting for him to say yes.
 *
 * It is a part of the bin rather than a place of its own because both answer the same
 * question - what is about to leave the folder - and a second store of pending deletions
 * would be one more thing to check before trusting the bin.
 *
 * Each row says the file, the rule that caught it and the condition that matched, because a
 * list of names with no reasons is a list he approves blindly. The answers are three, not two:
 * "not sure" is how he says "not now" without the rule taking the file away, and a rejection is
 * remembered so the same rule does not ask about the same file again.
 */
@Composable
fun DeleteQueueSection(
    entries: List<QueuedForDeletion>,
    selected: Set<String>,
    onToggle: (String) -> Unit,
    onApprove: (Set<String>) -> Unit,
    onReject: (Set<String>) -> Unit,
    onNotSure: (Set<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (entries.isEmpty()) return
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.delete_queue_title, entries.size),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
        )
        Text(
            text = stringResource(R.string.delete_queue_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        entries.forEach { entry ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = entry.id in selected,
                        onValueChange = { onToggle(entry.id) },
                    )
                    .padding(start = 8.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = entry.id in selected, onCheckedChange = null)
                Column(modifier = Modifier.padding(start = 4.dp)) {
                    Text(
                        text = entry.file.name,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (entry.reason.isBlank()) {
                            stringResource(R.string.delete_queue_reason_rule, entry.ruleName)
                        } else {
                            stringResource(
                                R.string.delete_queue_reason,
                                entry.ruleName,
                                entry.reason,
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val chosen = selected.filter { id -> entries.any { it.id == id } }.toSet()
            TextButton(onClick = { onNotSure(chosen) }, enabled = chosen.isNotEmpty()) {
                Text(stringResource(R.string.delete_queue_not_sure))
            }
            TextButton(onClick = { onReject(chosen) }, enabled = chosen.isNotEmpty()) {
                Text(stringResource(R.string.delete_queue_reject))
            }
            TextButton(onClick = { onApprove(chosen) }, enabled = chosen.isNotEmpty()) {
                Text(stringResource(R.string.delete_queue_approve))
            }
        }
        HorizontalDivider()
    }
}
