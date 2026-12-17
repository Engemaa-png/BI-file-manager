package com.engemaa.fileflow.app.screens

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.engemaa.fileflow.feature.browser.dialogs.DialogBody
import com.engemaa.fileflow.core.model.RecoveryChoice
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
    val keep = notice.choices.contains(RecoveryChoice.KEEP_PARTIAL)
    AlertDialog(
        onDismissRequest = { onChoice(RecoveryChoice.DISMISS) },
        title = { Text(notice.title) },
        text = {
            DialogBody {
                Text(
                    text = notice.detail,
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (canTryAgain) {
                    Text(
                        text = "Finishing it runs the same files into the same place and " +
                            "leaves anything that already arrived where it is.",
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
                    when {
                        canTryAgain -> "Finish it"
                        keep -> "Keep what finished"
                        else -> "Close"
                    },
                )
            }
        },
        dismissButton = {
            Row {
                if (keep && canTryAgain) {
                    TextButton(onClick = { onChoice(RecoveryChoice.KEEP_PARTIAL) }) {
                        Text("Keep what finished")
                    }
                }
                TextButton(onClick = { onChoice(RecoveryChoice.DISMISS) }) { Text("Dismiss") }
            }
        },
    )
}
