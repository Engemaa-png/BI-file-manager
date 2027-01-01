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
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.archive.ArchiveDefaults
import com.engemaa.fileflow.core.archive.ArchiveType
import com.engemaa.fileflow.core.archive.CompressionLevel
import com.engemaa.fileflow.feature.browser.R

/**
 * Making an archive: the screen he drew.
 *
 * Everything on it starts from the archive settings page rather than from a value picked here,
 * which is the point of that page: the name is the folder's own name, the format is the one he
 * set there, and whether what goes in is wrapped in a folder comes from there too. Changing
 * anything on this screen changes it for this archive only.
 *
 * The password is a checkbox that opens its field underneath rather than a second question
 * after this one, so the whole thing is one screen and one button. Ticking the box and leaving
 * the field empty is refused with a line rather than quietly making a plain archive, because
 * that would be ignoring what he just asked for.
 *
 * The rest of his layout - the level, the split, the exceptions with their + list - is not here
 * yet: this is the part the creator can already do, so nothing on this screen is a control that
 * does nothing.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArchiveCreateScreen(
    /** The name the archive starts with, which is the folder he is standing in. */
    suggestedName: String,
    /** The formats switched on in the archive settings; one of them is always there. */
    types: List<ArchiveType>,
    /** What the archive settings page holds, which is what this screen opens with. */
    defaults: ArchiveDefaults,
    /** [deleteOriginals] is the switch he set before the work: the files go once it checks out. */
    onCreate: (
        name: String,
        password: String?,
        settings: ArchiveDefaults,
        deleteOriginals: Boolean,
    ) -> Unit,
    onCancel: () -> Unit,
) {
    BackHandler { onCancel() }
    var name by remember { mutableStateOf(suggestedName) }
    var chosen by remember {
        mutableStateOf(
            defaults.copy(
                type = if (defaults.type in types) defaults.type else types.firstOrNull() ?: defaults.type,
            ),
        )
    }
    var exceptionDraft by remember { mutableStateOf("") }
    var usePassword by remember { mutableStateOf(false) }
    // The files go only if he says so before the archive is written. It is a switch rather
    // than a question afterwards because it is his rule, decided once, not a decision to make
    // again after every archive.
    var deleteOriginals by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var passwordMissing by remember { mutableStateOf(false) }
    // tar is the one format that is not compressed and cannot carry a password. Offering
    // either control while it is chosen would be offering buttons that do something else
    // than they say, so they are not there at all in that state.
    val packed = chosen.type != ArchiveType.TAR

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
                        contentDescription = stringResource(R.string.archive_create_cancel),
                    )
                }
                Text(
                    text = stringResource(R.string.archive_create_title),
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
                    text = stringResource(R.string.archive_create_name),
                    style = MaterialTheme.typography.bodyLarge,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    placeholder = { Text(suggestedName) },
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = stringResource(R.string.archive_create_format),
                    style = MaterialTheme.typography.bodyLarge,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    types.forEach { choice ->
                        FilterChip(
                            selected = chosen.type == choice,
                            onClick = {
                                chosen = chosen.copy(type = choice)
                                if (choice == ArchiveType.TAR) {
                                    usePassword = false
                                    password = ""
                                    passwordMissing = false
                                }
                            },
                            label = { Text(choice.label) },
                        )
                    }
                }

                if (packed) {
                    Text(
                        text = stringResource(R.string.archive_create_level),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CompressionLevel.entries.forEach { level ->
                            FilterChip(
                                selected = chosen.level == level,
                                onClick = { chosen = chosen.copy(level = level) },
                                label = { Text(level.label) },
                            )
                        }
                    }
                } else {
                    Text(
                        text = stringResource(R.string.archive_create_tar_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (packed) Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.archive_create_store_packed),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            text = stringResource(R.string.archive_create_store_packed_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = chosen.storeAlreadyCompressed,
                        onCheckedChange = { on ->
                            chosen = chosen.copy(storeAlreadyCompressed = on)
                        },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.archive_delete_after_create),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            text = stringResource(R.string.archive_delete_after_create_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = deleteOriginals, onCheckedChange = { deleteOriginals = it })
                }

                Text(
                    text = stringResource(R.string.archive_create_exceptions),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = stringResource(R.string.archive_create_exceptions_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = exceptionDraft,
                        onValueChange = { exceptionDraft = it },
                        singleLine = true,
                        placeholder = { Text(stringResource(R.string.archive_create_exceptions_hint)) },
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = {
                            val added = exceptionDraft.trim()
                            if (added.isNotEmpty()) {
                                chosen = chosen.copy(
                                    exceptions = (chosen.exceptions + added).distinct(),
                                )
                                exceptionDraft = ""
                            }
                        },
                    ) {
                        Text(stringResource(R.string.archive_create_add))
                    }
                }
                if (chosen.exceptions.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        chosen.exceptions.forEach { pattern ->
                            FilterChip(
                                selected = true,
                                onClick = {
                                    chosen = chosen.copy(
                                        exceptions = chosen.exceptions - pattern,
                                    )
                                },
                                label = { Text(pattern) },
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.archive_create_wrap),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = chosen.wrapInFolder,
                        onCheckedChange = { on -> chosen = chosen.copy(wrapInFolder = on) },
                    )
                }

                if (packed) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = usePassword,
                        onCheckedChange = { on ->
                            usePassword = on
                            passwordMissing = false
                            if (!on) password = ""
                        },
                    )
                    Text(
                        text = stringResource(R.string.archive_create_password),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                if (usePassword) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { typed ->
                            password = typed
                            if (typed.isNotEmpty()) passwordMissing = false
                        },
                        singleLine = true,
                        isError = passwordMissing,
                        visualTransformation = PasswordVisualTransformation(),
                        placeholder = { Text(stringResource(R.string.archive_create_password_hint)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (passwordMissing) {
                        Text(
                            text = stringResource(R.string.archive_create_password_missing),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Text(
                        text = stringResource(R.string.archive_create_password_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.archive_create_password_kept),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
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
                    Text(stringResource(R.string.archive_create_cancel))
                }
                Button(
                    onClick = {
                        // A ticked box with nothing in it is an answer he gave, and making a
                        // plain archive from it would silently drop it.
                        if (packed && usePassword && password.isEmpty()) {
                            passwordMissing = true
                        } else {
                            onCreate(
                                name.trim(),
                                if (packed && usePassword) password else null,
                                chosen.copy(name = name.trim()).cleanExceptions(),
                                deleteOriginals,
                            )
                        }
                    },
                    enabled = name.isNotBlank() || suggestedName.isNotBlank(),
                ) {
                    Text(stringResource(R.string.archive_create_action))
                }
            }
        }
    }
}
