package com.engemaa.fileflow.feature.browser.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.archive.ExistingNameChoice
import com.engemaa.fileflow.feature.browser.ArchiveConflictAsk
import com.engemaa.fileflow.feature.browser.R

/**
 * The one question about names that are already in the folder.
 *
 * It is asked before anything is written, which is why cancelling costs nothing: the archive
 * has been listed and planned, and not a byte has landed. Every name that clashes is here with
 * its own answer, and the three buttons above the list answer all of them at once, so forty
 * clashes are two taps rather than forty questions. Keep both is what each name starts at,
 * because it is the only answer that cannot lose a file.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArchiveConflictAskDialog(
    ask: ArchiveConflictAsk,
    onResolve: (Map<String, ExistingNameChoice>) -> Unit,
    onCancel: () -> Unit,
) {
    // Every name starts at keep both, and the buttons above the list change them all.
    val answers = remember(ask.clashing) {
        mutableStateMapOf<String, ExistingNameChoice>().apply {
            ask.clashing.forEach { path -> put(path, ExistingNameChoice.RENAME_ALL) }
        }
    }
    val count = ask.clashing.size

    AlertDialog(
        onDismissRequest = onCancel,
        title = {
            Text(stringResource(R.string.archive_conflict_ask_title, count))
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.archive_conflict_ask_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExistingNameChoice.entries
                        .filterNot { it == ExistingNameChoice.ASK }
                        .forEach { choice ->
                            TextButton(
                                onClick = {
                                    ask.clashing.forEach { path -> answers[path] = choice }
                                },
                            ) {
                                // The button says what it does to the whole list, count and
                                // all: he is about to overwrite files he already has, and the
                                // number is the reassurance that it is all of them and no more.
                                Text(stringResource(choice.allLabelRes(), count))
                            }
                        }
                }
                ask.clashing.forEach { path ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = path,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExistingNameChoice.entries
                                .filterNot { it == ExistingNameChoice.ASK }
                                .forEach { choice ->
                                    FilterChip(
                                        selected = answers[path] == choice,
                                        onClick = { answers[path] = choice },
                                        label = { Text(stringResource(choice.labelRes())) },
                                    )
                                }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onResolve(answers.toMap()) }) {
                Text(stringResource(R.string.archive_conflict_ask_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) {
                Text(stringResource(R.string.archive_conflict_ask_cancel))
            }
        },
    )
}

/** The same three answers, said as what they do to every name at once. */
@androidx.annotation.StringRes
internal fun ExistingNameChoice.allLabelRes(): Int = when (this) {
    ExistingNameChoice.ASK -> R.string.archive_conflict_all_keep
    ExistingNameChoice.REPLACE_ALL -> R.string.archive_conflict_all_replace
    ExistingNameChoice.SKIP_ALL -> R.string.archive_conflict_all_skip
    ExistingNameChoice.RENAME_ALL -> R.string.archive_conflict_all_keep
}

/** The four answers about a name that is already in the folder. */
@androidx.annotation.StringRes
internal fun ExistingNameChoice.labelRes(): Int = when (this) {
    ExistingNameChoice.ASK -> R.string.archive_extract_conflict_ask
    ExistingNameChoice.REPLACE_ALL -> R.string.archive_extract_conflict_replace
    ExistingNameChoice.SKIP_ALL -> R.string.archive_extract_conflict_skip
    ExistingNameChoice.RENAME_ALL -> R.string.archive_extract_conflict_rename
}
