package com.engemaa.fileflow.app

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.engemaa.fileflow.feature.browser.DialogBody
import com.engemaa.fileflow.core.model.RecoveryChoice
import com.engemaa.fileflow.core.model.RecoveryNotice

/**
 * What the app says about an operation that did not finish.
 *
 * It is a summary, not a wizard: what was being done, how far it got, what the
 * app cannot prove, and only the choices it can actually carry out. Dismissing
 * it does not pretend the work succeeded; the entry stays in the journal and in
 * the operation history.
 */
@Composable
internal fun RecoveryDialog(
    notice: RecoveryNotice,
    onChoice: (RecoveryChoice) -> Unit,
) {
    AlertDialog(
        onDismissRequest = { onChoice(RecoveryChoice.DISMISS) },
        title = { Text(notice.title) },
        text = {
            DialogBody {
                Text(
                    text = notice.detail,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        },
        confirmButton = {
            val keep = notice.choices.contains(RecoveryChoice.KEEP_PARTIAL)
            TextButton(
                onClick = {
                    onChoice(
                        if (keep) RecoveryChoice.KEEP_PARTIAL else RecoveryChoice.DISMISS,
                    )
                },
            ) {
                Text(if (keep) "Keep what finished" else "Close")
            }
        },
        dismissButton = if (notice.choices.contains(RecoveryChoice.KEEP_PARTIAL)) {
            {
                TextButton(onClick = { onChoice(RecoveryChoice.DISMISS) }) { Text("Dismiss") }
            }
        } else {
            null
        },
    )
}
