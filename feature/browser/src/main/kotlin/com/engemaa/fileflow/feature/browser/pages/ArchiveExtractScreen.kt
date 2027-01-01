package com.engemaa.fileflow.feature.browser.pages

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.archive.ExistingNameChoice
import com.engemaa.fileflow.core.archive.LimitBehaviour
import com.engemaa.fileflow.feature.browser.R
import com.engemaa.fileflow.feature.browser.ArchiveDestination
import com.engemaa.fileflow.feature.browser.ports.ArchiveExtractSetup

/**
 * Taking an archive apart: the answers he asked for before any of it runs.
 *
 * The folder name starts as the archive's own name, which is what extracting has always done;
 * clearing it puts the contents straight into the folder he is standing in. The size limit and
 * what to do when it is passed come from the archive settings page, and the four answers about
 * a name that is already there are his to pick for this archive.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArchiveExtractScreen(
    /** The archive being taken apart, so the screen can name it. */
    archiveName: String,
    /** The folder name it starts with, which is the archive's own name. */
    suggestedFolder: String,
    /** What the archive settings say about passing the limit. */
    limitBehaviour: LimitBehaviour,
    /** The folder he picked to land in, or null for the one he is standing in. */
    destination: ArchiveDestination? = null,
    /** Opens the folder tree. */
    onPickFolder: () -> Unit = {},
    /** Puts the destination back to here. */
    onClearFolder: () -> Unit = {},
    onExtract: (ArchiveExtractSetup) -> Unit,
    onCancel: () -> Unit,
) {
    BackHandler { onCancel() }
    var folder by remember { mutableStateOf(suggestedFolder) }
    var limitChoice by remember { mutableStateOf(ExtractLimit.NONE) }
    // A size he types himself, in MB. The chips are the sizes most people want; this is for
    // the one he wants and they do not have.
    var customMb by remember { mutableStateOf("") }
    // The archive goes only if he says so here, before the work: the question after it
    // finished is gone, and a switch set in advance is an answer he can change his mind about
    // by switching it off again rather than by answering a dialog he has already left.
    var deleteAfter by remember { mutableStateOf(false) }
    val maxBytes: Long? = if (limitChoice == ExtractLimit.CUSTOM) {
        customMb.trim().toLongOrNull()?.takeIf { it > 0L }?.times(1024L * 1024L)
    } else {
        limitChoice.bytes
    }
    val sizeAnswered = limitChoice != ExtractLimit.CUSTOM || maxBytes != null
    // Keep both is the default because it is the one that cannot lose a file; ask is the
    // answer for somebody who would rather decide once, in one question, before anything runs.
    var conflict by remember { mutableStateOf(ExistingNameChoice.RENAME_ALL) }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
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
                IconButton(onClick = onCancel) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.archive_extract_cancel),
                    )
                }
                Text(
                    text = stringResource(R.string.archive_extract_title),
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            HorizontalDivider()

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.archive_extract_of, archiveName),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Text(
                    text = stringResource(R.string.archive_extract_where),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = destination?.path
                        ?: stringResource(R.string.archive_extract_where_here),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onPickFolder) {
                        Text(stringResource(R.string.archive_extract_choose_folder))
                    }
                    if (destination != null) {
                        TextButton(onClick = onClearFolder) {
                            Text(stringResource(R.string.archive_extract_where_reset))
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.archive_extract_folder),
                    style = MaterialTheme.typography.bodyLarge,
                )
                OutlinedTextField(
                    value = folder,
                    onValueChange = { folder = it },
                    singleLine = true,
                    placeholder = { Text(suggestedFolder) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = stringResource(R.string.archive_extract_folder_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Text(
                    text = stringResource(R.string.archive_extract_max),
                    style = MaterialTheme.typography.bodyLarge,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExtractLimit.entries.forEach { choice ->
                        FilterChip(
                            selected = limitChoice == choice,
                            onClick = { limitChoice = choice },
                            label = { Text(stringResource(choice.labelRes())) },
                        )
                    }
                }
                if (limitChoice == ExtractLimit.CUSTOM) {
                    OutlinedTextField(
                        value = customMb,
                        onValueChange = { typed -> customMb = typed.filter { it.isDigit() }.take(6) },
                        singleLine = true,
                        isError = !sizeAnswered,
                        placeholder = { Text(stringResource(R.string.archive_extract_max_custom_hint)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (!sizeAnswered) {
                        Text(
                            text = stringResource(R.string.archive_extract_max_custom_missing),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                Text(
                    text = stringResource(
                        if (limitBehaviour == LimitBehaviour.ASK) {
                            R.string.archive_extract_max_asks
                        } else {
                            R.string.archive_extract_max_stops
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Text(
                    text = stringResource(R.string.archive_extract_conflict),
                    style = MaterialTheme.typography.bodyLarge,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExistingNameChoice.entries.forEach { choice ->
                        FilterChip(
                            selected = conflict == choice,
                            onClick = { conflict = choice },
                            label = { Text(stringResource(choice.labelRes())) },
                        )
                    }
                }
                if (conflict == ExistingNameChoice.ASK) {
                    Text(
                        text = stringResource(R.string.archive_extract_conflict_ask_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.archive_delete_after_extract),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            text = stringResource(R.string.archive_delete_after_extract_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = deleteAfter, onCheckedChange = { deleteAfter = it })
                }
            }

            HorizontalDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onCancel) {
                    Text(stringResource(R.string.archive_extract_cancel))
                }
                Button(
                    onClick = {
                        onExtract(
                            ArchiveExtractSetup(
                                folderName = folder.trim(),
                                maxBytes = maxBytes,
                                conflict = conflict,
                                destinationFolderId = destination?.folderId,
                                destinationFolderName = destination?.name,
                                deleteArchiveAfter = deleteAfter,
                            ),
                        )
                    },
                    // A custom size that is empty or zero is not an answer: it would mean
                    // "no limit", which is a different thing from what he asked for.
                    enabled = sizeAnswered,
                ) {
                    Text(stringResource(R.string.archive_extract_action))
                }
            }
        }
    }
}

/** The size limits he can pick, with "no limit" first. */
private enum class ExtractLimit(val bytes: Long?) {
    NONE(null),
    HUNDRED_MB(100L * 1024 * 1024),
    FIVE_HUNDRED_MB(500L * 1024 * 1024),
    ONE_GB(1024L * 1024 * 1024),

    /** Whatever he types, in MB. [bytes] is null because the number is his. */
    CUSTOM(null),
    ;

    @androidx.annotation.StringRes
    fun labelRes(): Int = when (this) {
        NONE -> R.string.archive_extract_max_none
        HUNDRED_MB -> R.string.archive_extract_max_100
        FIVE_HUNDRED_MB -> R.string.archive_extract_max_500
        ONE_GB -> R.string.archive_extract_max_1g
        CUSTOM -> R.string.archive_extract_max_custom
    }
}


