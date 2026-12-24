package com.engemaa.fileflow.feature.browser.dialogs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.engemaa.fileflow.core.model.ClashComparison
import com.engemaa.fileflow.core.model.ClashSide
import com.engemaa.fileflow.core.model.ClashVerdict
import com.engemaa.fileflow.core.model.SizeFormat
import com.engemaa.fileflow.core.model.FileNames
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.feature.browser.ports.OperationPlan
import com.engemaa.fileflow.feature.browser.PasteConfirm
import com.engemaa.fileflow.feature.browser.ports.PlannedFile
import com.engemaa.fileflow.feature.browser.R

/**
 * The body of a dialog, kept inside the dialog whatever it holds.
 *
 * Material's dialog body does not scroll, and it cannot grow past the window: a
 * body taller than the space left under the title runs off the bottom edge with
 * nothing to scroll and no way to reach the rest. Every body that can grow goes
 * through here, so a long path or a long explanation costs a scroll instead of
 * hiding the last line and the buttons under the edge.
 */
@Composable
fun DialogBody(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 420.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/** Asks for a name, and says up front when the name cannot be used. */
@Composable
internal fun NameDialog(
    title: String,
    initialValue: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    hint: String? = null,
) {
    var value by remember { mutableStateOf(initialValue) }
    val valid = FileNames.isValid(value)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            DialogBody {
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    singleLine = true,
                    isError = !valid,
                    label = { Text(stringResource(R.string.name_label)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!valid) {
                    Text(
                        text = stringResource(R.string.name_invalid),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else if (hint != null) {
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(value) },
                enabled = valid,
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

/**
 * Deletion confirmation. It says plainly that the files are gone from the
 * device, because that is what happens: there is no recycle bin here yet.
 */
@Composable
fun DeleteDialog(
    files: List<StorageFile>,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val count = files.size
    val subject = if (count == 1) {
        "\"" + files.first().name + "\""
    } else {
        count.toString() + " items"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (count == 1) {
                    stringResource(R.string.delete_one, files.first().name)
                } else {
                    stringResource(R.string.delete_many, count)
                },
            )
        },
        text = {
            DialogBody {
                Text(
                    stringResource(R.string.delete_warning),
                )
                Spacer(Modifier.height(10.dp))
                // Which files, and what happens to each one: a count cannot be checked
                // against anything, a list can.
                PlannedFileList(steps = OperationPlan.delete(files))
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.delete_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

/**
 * Actions for one file, opened from its row menu or a long press.
 *
 * A sheet that rises from the bottom of the screen rather than a dialog in the
 * middle of it: the actions belong to the row the finger is on, and a sheet
 * that slides up from the edge the thumb is nearest keeps that connection. Its
 * own colours are passed in, so the menu can be given a surface and a text
 * colour of its own in Settings.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FileActionsSheet(
    file: StorageFile,
    canExtract: Boolean,
    canRename: Boolean,
    canDelete: Boolean,
    isFavourite: Boolean,
    /** Whether the app is already following this thing. */
    tracked: Boolean = false,
    onToggleTracking: () -> Unit = {},
    onRename: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onShare: () -> Unit,
    onExtract: () -> Unit,
    onProperties: () -> Unit,
    onIcon: () -> Unit,
    onTags: () -> Unit,
    onAddToCollection: () -> Unit,
    onPreview: () -> Unit,
    onCopyPath: () -> Unit,
    onToggleFavourite: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
    containerColour: Color = MaterialTheme.colorScheme.surface,
    textColour: Color = MaterialTheme.colorScheme.onSurface,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    /**
     * Lets the sheet slide down before the action runs.
     *
     * Removing the sheet from the composition first would cut the animation, so
     * every way out of it goes through here: the sheet falls, and only then does
     * the chosen action happen and the screen move on.
     */
    fun leave(action: () -> Unit) {
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            onDismiss()
            action()
        }
    }

    ModalBottomSheet(
        onDismissRequest = { leave {} },
        sheetState = sheetState,
        containerColor = containerColour,
        contentColor = textColour,
        dragHandle = { BottomSheetDefaults.DragHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // Thirteen actions and a title are taller than a short screen at
                // a large font, and a sheet cannot grow past the window: the tail
                // of the list, Delete and Properties among it, sat below the edge
                // where no finger reaches. The sheet scrolls instead.
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = file.name,
                style = MaterialTheme.typography.titleMedium,
                color = textColour,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
            HorizontalDivider()
            if (canRename) {
                SheetAction(Icons.Default.DriveFileRenameOutline, stringResource(R.string.menu_rename), textColour) {
                    leave(onRename)
                }
            }
            SheetAction(Icons.Default.ContentCopy, stringResource(R.string.menu_copy), textColour) { leave(onCopy) }
            SheetAction(Icons.Default.ContentCut, stringResource(R.string.menu_cut), textColour) { leave(onCut) }
            if (!file.isDirectory) {
                SheetAction(Icons.Default.Share, stringResource(R.string.menu_share), textColour) { leave(onShare) }
            }
            if (canExtract) {
                SheetAction(Icons.Default.Unarchive, stringResource(R.string.menu_extract_here), textColour) { leave(onExtract) }
            }
            // A folder is pinned and a single file is bookmarked: same list, different words,
            // because what he gets back differs. A folder is a place to open; a file is one
            // thing to find again.
            SheetAction(
                icon = if (file.isDirectory) Icons.Default.Star else Icons.Default.Bookmark,
                label = when {
                    file.isDirectory && isFavourite -> stringResource(R.string.menu_favourite_remove)
                    file.isDirectory -> stringResource(R.string.menu_favourite_add)
                    isFavourite -> stringResource(R.string.menu_bookmark_remove)
                    else -> stringResource(R.string.menu_bookmark_add)
                },
                colour = textColour,
                onClick = { leave(onToggleFavourite) },
            )
            // Follow this thing: the app looks at it each time it opens and writes down what
            // changed, including changes made outside the app. Offered for a folder as well
            // as a file, because a folder is what he asked to follow.
            SheetAction(
                icon = Icons.Default.TrackChanges,
                label = stringResource(
                    when {
                        tracked && file.isDirectory -> R.string.menu_track_stop_folder
                        tracked -> R.string.menu_track_stop_file
                        file.isDirectory -> R.string.menu_track_folder
                        else -> R.string.menu_track_file
                    },
                ),
                colour = textColour,
                onClick = { leave(onToggleTracking) },
            )
            if (!file.isDirectory) {
                SheetAction(Icons.Default.Visibility, stringResource(R.string.menu_preview), textColour) { leave(onPreview) }
            }
            SheetAction(
                Icons.Default.CollectionsBookmark,
                stringResource(R.string.menu_add_to_collection),
                textColour,
                onClick = { leave(onAddToCollection) },
            )
            SheetAction(Icons.Default.Label, stringResource(R.string.menu_tags), textColour) { leave(onTags) }
            SheetAction(Icons.Default.Link, stringResource(R.string.menu_copy_path), textColour) { leave(onCopyPath) }
            SheetAction(Icons.Default.Image, stringResource(R.string.menu_icon), textColour) { leave(onIcon) }
            SheetAction(Icons.Default.Info, stringResource(R.string.menu_properties), textColour) { leave(onProperties) }
            if (canDelete) {
                SheetAction(
                    icon = Icons.Default.Delete,
                    label = stringResource(R.string.menu_delete),
                    colour = MaterialTheme.colorScheme.error,
                    onClick = { leave(onDelete) },
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

/** One line of the file sheet: a picture, a word, and the whole row tappable. */
@Composable
private fun SheetAction(
    icon: ImageVector,
    label: String,
    colour: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = colour)
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = colour)
    }
}

/**
 * What is about to happen, one file at a time.
 *
 * Long lists are cut with a count rather than a scroll that hides the last line: a dialog
 * that scrolls silently looks like it showed everything.
 */
@Composable
private fun PlannedFileList(
    steps: List<PlannedFile>,
    /** Offered only for a name that is taken: nothing else has a second file to compare. */
    onCompare: ((PlannedFile) -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 260.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        steps.take(OperationPlan.SHOWN).forEach { step ->
            Text(step.name, style = MaterialTheme.typography.bodyMedium)
            Text(
                step.outcome,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(bottom = 6.dp),
            )
            if (step.taken && onCompare != null) {
                TextButton(
                    onClick = { onCompare(step) },
                    modifier = Modifier.padding(bottom = 6.dp),
                ) {
                    Text(stringResource(R.string.paste_compare))
                }
            }
        }
        val hidden = steps.size - OperationPlan.SHOWN
        if (hidden > 0) {
            Text(
                "and " + hidden + " more, the same way",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

/**
 * A paste, before it happens.
 *
 * The question is what the files will be called afterwards, because that is the part he
 * cannot see from the folder he is looking at: a name already there gets a number rather
 * than being replaced.
 */
@Composable
fun PasteDialog(
    request: PasteConfirm,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    /** Asked about one name that is taken, so the two files can be put side by side. */
    onCompare: ((String) -> Unit)? = null,
) {
    val verb = if (request.moving) {
        stringResource(R.string.paste_move)
    } else {
        stringResource(R.string.paste_copy)
    }
    val count = request.files.size
    val subject = if (count == 1) {
        "\"" + request.files.first().name + "\""
    } else {
        count.toString() + " files"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (count == 1) {
                    stringResource(R.string.paste_one_title, verb, request.files.first().name)
                } else {
                    stringResource(R.string.paste_many_title, verb, count)
                },
            )
        },
        text = {
            DialogBody {
                Text(
                    if (request.moving) {
                        stringResource(R.string.paste_move_note)
                    } else {
                        stringResource(R.string.paste_copy_note)
                    },
                )
                Spacer(Modifier.height(10.dp))
                PlannedFileList(
                    steps = request.steps.filterNot { it.name in request.skipped },
                    onCompare = onCompare?.let { ask ->
                        { step: PlannedFile -> ask(step.name) }
                    },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(verb) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

/**
 * The password for a protected archive.
 *
 * Asked once, when the archive says it needs one, and never stored: a password kept after
 * the extraction it opened would be a secret kept for no reason.
 */
@Composable
fun ArchivePasswordDialog(
    archiveName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var typed by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.archive_password_title, archiveName)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    stringResource(R.string.archive_password_note),
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    singleLine = true,
                    label = { Text(stringResource(R.string.archive_password_label)) },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(typed) },
                enabled = typed.isNotEmpty(),
            ) { Text(stringResource(R.string.archive_extract)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

/**
 * Two files that want the same name, put side by side.
 *
 * A name clash is a question about contents, and the app answers it with the facts it has:
 * the size and date of each, and whether the SHA-256 fingerprints match. It says plainly when
 * the contents were not compared rather than implying they match, and each choice it offers
 * says what happens to the file that is already there.
 */
@Composable
fun ClashDialog(
    comparison: ClashComparison,
    onSkip: () -> Unit,
    onReplace: () -> Unit,
    onKeepBoth: () -> Unit,
) {
    val identical = comparison.verdict == ClashVerdict.IDENTICAL
    AlertDialog(
        onDismissRequest = onKeepBoth,
        title = { Text(stringResource(R.string.clash_title, comparison.incoming.name)) },
        text = {
            DialogBody {
                Text(clashSentence(comparison), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(10.dp))
                SideBySide(label = stringResource(R.string.clash_coming_in), side = comparison.incoming)
                Spacer(Modifier.height(8.dp))
                SideBySide(label = stringResource(R.string.clash_already_here), side = comparison.existing)
                Spacer(Modifier.height(10.dp))
                Text(
                    clashAdvice(comparison.verdict),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            // What is worth doing first depends on what the comparison found: the same file
            // twice makes leaving it out the useful choice, and different files make the
            // question which one he wants.
            if (identical) {
                TextButton(onClick = onSkip) { Text(stringResource(R.string.clash_skip)) }
            } else {
                TextButton(onClick = onReplace) { Text(stringResource(R.string.clash_replace)) }
            }
        },
        dismissButton = {
            Row {
                if (!identical) {
                    TextButton(onClick = onSkip) { Text(stringResource(R.string.clash_skip)) }
                }
                TextButton(onClick = onKeepBoth) { Text(stringResource(R.string.clash_keep_both)) }
            }
        },
    )
}

/** What the two files are, in the language the app is speaking. */
@Composable
private fun clashSentence(comparison: ClashComparison): String = when (comparison.verdict) {
    ClashVerdict.IDENTICAL ->
        stringResource(R.string.clash_same_file, clashSize(comparison.incoming.size))

    ClashVerdict.DIFFERENT -> stringResource(R.string.clash_different_files)

    ClashVerdict.SAME_SIZE_UNCHECKED ->
        stringResource(R.string.clash_same_size, clashSize(comparison.incoming.size))

    ClashVerdict.DIFFERENT_SIZE -> stringResource(
        R.string.clash_different_sizes,
        clashSize(comparison.incoming.size),
        clashSize(comparison.existing.size),
    )

    ClashVerdict.UNKNOWN -> stringResource(R.string.clash_not_enough)
}

/** What that means for the decision in front of him. */
@Composable
private fun clashAdvice(verdict: ClashVerdict): String = when (verdict) {
    ClashVerdict.IDENTICAL -> stringResource(R.string.clash_advice_identical)
    ClashVerdict.DIFFERENT -> stringResource(R.string.clash_advice_different)
    ClashVerdict.SAME_SIZE_UNCHECKED -> stringResource(R.string.clash_advice_same_size)
    ClashVerdict.DIFFERENT_SIZE, ClashVerdict.UNKNOWN -> stringResource(R.string.clash_advice_unknown)
}

/** A size a person reads, or the plain words for not knowing one. */
@Composable
private fun clashSize(bytes: Long?): String =
    if (bytes == null) stringResource(R.string.clash_unknown_size) else SizeFormat.of(bytes)

/** One file's facts, labelled, with the fingerprint shortened to something readable. */
@Composable
private fun SideBySide(label: String, side: ClashSide) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(side.name, style = MaterialTheme.typography.bodyMedium)
        Text(
            text = clashSize(side.size) + "  ·  " + whenItWas(side.modifiedAt),
            style = MaterialTheme.typography.bodySmall,
        )
        Text(
            text = side.sha256?.let { "SHA-256 " + it.take(16) + "…" }
                ?: stringResource(R.string.clash_no_fingerprint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * A date a person reads, or plain words when the provider did not give one.
 *
 * The month name follows the language the app is speaking rather than the phone's.
 */
@Composable
private fun whenItWas(at: Long?): String =
    if (at == null || at <= 0) {
        stringResource(R.string.clash_date_unknown)
    } else {
        val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
        java.text.SimpleDateFormat("d MMM yyyy, HH:mm", locale).format(java.util.Date(at))
    }
