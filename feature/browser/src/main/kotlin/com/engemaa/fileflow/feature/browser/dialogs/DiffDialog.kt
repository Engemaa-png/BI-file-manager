package com.engemaa.fileflow.feature.browser.dialogs

import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.model.DiffKind
import com.engemaa.fileflow.core.model.DiffLine

/**
 * Two text files side by side as one column of lines.
 *
 * Added and removed lines are marked with a sign as well as a colour, because
 * colour alone is not readable for everybody, and the sign is what a person
 * scanning the list actually follows.
 */
@Composable
internal fun DiffDialog(
    firstName: String,
    secondName: String,
    lines: List<DiffLine>,
    onDismiss: () -> Unit,
) {
    val added = lines.count { it.kind == DiffKind.ADDED }
    val removed = lines.count { it.kind == DiffKind.REMOVED }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Compare") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = firstName + "  and  " + secondName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                Text(
                    text = if (added == 0 && removed == 0) {
                        "The two files hold the same lines."
                    } else {
                        added.toString() + " lines only in the second file, " +
                            removed.toString() + " only in the first."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                lines.forEach { line ->
                    val marker = when (line.kind) {
                        DiffKind.SAME -> "  "
                        DiffKind.ADDED -> "+ "
                        DiffKind.REMOVED -> "- "
                    }
                    Text(
                        text = marker + line.text,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = when (line.kind) {
                            DiffKind.SAME -> MaterialTheme.colorScheme.onSurfaceVariant
                            DiffKind.ADDED -> MaterialTheme.colorScheme.primary
                            DiffKind.REMOVED -> MaterialTheme.colorScheme.error
                        },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}
