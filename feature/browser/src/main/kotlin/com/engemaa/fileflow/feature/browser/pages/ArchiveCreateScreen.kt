package com.engemaa.fileflow.feature.browser.pages

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.Text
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
import com.engemaa.fileflow.core.archive.ArchiveType
import com.engemaa.fileflow.feature.browser.R

/**
 * Making an archive: the screen he drew.
 *
 * The name starts as the folder's own name, which is what he asked for, and the format is one
 * of the formats he has left switched on in the archive settings. The password is a checkbox
 * that opens its field underneath rather than a second question after this one, so the whole
 * thing is one screen and one button.
 *
 * The rest of his layout - the level, the split, the exceptions with their + list - is not on
 * this screen yet: this one is the part the creator can already do, so nothing here is a
 * control that does nothing. The others arrive with the code behind them.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArchiveCreateScreen(
    /** The name the archive starts with, which is the folder he is standing in. */
    suggestedName: String,
    /** The formats switched on in the archive settings; one of them is always there. */
    types: List<ArchiveType>,
    defaultType: ArchiveType,
    onCreate: (type: ArchiveType, name: String, password: String?) -> Unit,
    onCancel: () -> Unit,
) {
    BackHandler { onCancel() }
    var name by remember { mutableStateOf(suggestedName) }
    var type by remember {
        mutableStateOf(if (defaultType in types) defaultType else types.firstOrNull() ?: defaultType)
    }
    var usePassword by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }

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
                            selected = type == choice,
                            onClick = { type = choice },
                            label = { Text(choice.label) },
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = usePassword,
                        onCheckedChange = { on ->
                            usePassword = on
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
                        onValueChange = { password = it },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        placeholder = { Text(stringResource(R.string.archive_create_password_hint)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = stringResource(R.string.archive_create_password_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            HorizontalDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        onCreate(
                            type,
                            name.trim(),
                            if (usePassword && password.isNotEmpty()) password else null,
                        )
                    },
                    enabled = name.isNotBlank() || suggestedName.isNotBlank(),
                ) {
                    Text(stringResource(R.string.archive_create_action))
                }
            }
        }
    }
}
