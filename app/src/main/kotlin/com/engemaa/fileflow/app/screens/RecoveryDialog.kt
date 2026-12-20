package com.engemaa.fileflow.app.screens

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.engemaa.fileflow.feature.browser.dialogs.DialogBody
import com.engemaa.fileflow.app.R
import com.engemaa.fileflow.core.model.RecoveryChoice
import com.engemaa.fileflow.core.model.RecoveryKind
import com.engemaa.fileflow.core.model.RecoveryNotice

/**
 * What the app says about an operation that did not finish.
 *
 * It is a summary, not a wizard: what was being done, how far it got, what the app cannot
 * prove, and only the choices it can actually carry out. When the app kept enough of the
 * request to run the rest of the job, finishing it is the first thing on offer, because that
 * is usually what he wants. Dismissing it does not pretend the work succeeded; the entry stays
 * in the journal and in the operation history.
 */
@Composable
internal fun RecoveryDialog(
    notice: RecoveryNotice,
    onChoice: (RecoveryChoice) -> Unit,
) {
    val canTryAgain = notice.choices.contains(RecoveryChoice.TRY_AGAIN)
    val facts = notice.facts
    // The journal kept a word for the operation; this is the same word in the language that
    // is on, and a word from an older build is shown as it was kept.
    val operation = com.engemaa.fileflow.feature.browser.pages.JournalWords.operation(
        androidx.compose.ui.platform.LocalContext.current,
        facts.operation,
    )
    // The notice is facts, not a sentence: the core has no language, so the sentence is
    // written here, in the language that is on.
    val title = stringResource(
        when (notice.kind) {
            RecoveryKind.NOT_STARTED -> R.string.recovery_not_started
            RecoveryKind.INTERRUPTED -> R.string.recovery_interrupted
            RecoveryKind.UNFINISHED -> R.string.recovery_unfinished
        },
        operation,
    )
    // Read out of the facts once: a property of another module's class cannot be smart cast.
    val destination = facts.destination
    val head = if (destination != null) {
        stringResource(R.string.recovery_head, operation, facts.source, destination)
    } else {
        stringResource(R.string.recovery_head_plain, operation, facts.source)
    }
    val age = (facts.now - facts.startedAt).coerceAtLeast(0)
    val started = when {
        age < 60_000L -> stringResource(R.string.recovery_started_moment)
        age < 60 * 60_000L ->
            stringResource(R.string.recovery_started_minutes, (age / 60_000L).toInt())
        age < 24 * 60 * 60_000L ->
            stringResource(R.string.recovery_started_hours, (age / (60 * 60_000L)).toInt())
        else -> stringResource(R.string.recovery_started_days, (age / (24 * 60 * 60_000L)).toInt())
    }
    val counts = when {
        facts.nothingAttempted -> stringResource(R.string.recovery_counts_nothing)
        facts.uncertain -> stringResource(
            R.string.recovery_counts_uncertain,
            facts.completed,
            facts.total,
            facts.unaccounted,
        )
        facts.allAttempted && facts.failed > 0 -> stringResource(
            R.string.recovery_counts_failed,
            facts.completed,
            facts.total,
            facts.failed,
        )
        else -> stringResource(R.string.recovery_counts_done, facts.completed, facts.total)
    }
    val tail = when {
        facts.allAttempted && facts.failed == 0 -> stringResource(R.string.recovery_tail_none)
        facts.failed > 0 -> stringResource(R.string.recovery_tail_kept)
        else -> stringResource(R.string.recovery_tail_rest)
    }
    val detail = listOf(head, started, counts, tail).joinToString(" ")
    val keep = notice.choices.contains(RecoveryChoice.KEEP_PARTIAL)
    AlertDialog(
        onDismissRequest = { onChoice(RecoveryChoice.DISMISS) },
        title = { Text(title) },
        text = {
            DialogBody {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (canTryAgain) {
                    Text(
                        text = stringResource(R.string.recovery_finish_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onChoice(
                        when {
                            canTryAgain -> RecoveryChoice.TRY_AGAIN
                            keep -> RecoveryChoice.KEEP_PARTIAL
                            else -> RecoveryChoice.DISMISS
                        },
                    )
                },
            ) {
                Text(
                    stringResource(
                        when {
                            canTryAgain -> R.string.recovery_finish
                            keep -> R.string.recovery_keep
                            else -> R.string.recovery_close
                        },
                    ),
                )
            }
        },
        dismissButton = {
            Row {
                if (keep && canTryAgain) {
                    TextButton(onClick = { onChoice(RecoveryChoice.KEEP_PARTIAL) }) {
                        Text(stringResource(R.string.recovery_keep))
                    }
                }
                TextButton(onClick = { onChoice(RecoveryChoice.DISMISS) }) {
                    Text(stringResource(R.string.recovery_dismiss))
                }
            }
        },
    )
}
