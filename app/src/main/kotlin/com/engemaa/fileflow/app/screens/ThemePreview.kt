package com.engemaa.fileflow.app.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.app.R

/**
 * The thing whose colours he just changed, on a screen of its own.
 *
 * Holding a button in the editor already dresses the whole app in a version, but he is
 * standing in Settings while it does, so what he sees is settings rows. This shows the
 * surface the section is about - a list, the file menu, a settings page - in whichever
 * version he picked, with the way back where it always is. Nothing here changes anything:
 * it is a look, and Back returns to the editor with the draft as it was.
 */
@Composable
internal fun ThemePreviewScreen(
    section: ThemeEditorSection,
    showingOld: Boolean,
    onShowOld: () -> Unit,
    onShowNew: () -> Unit,
    onClose: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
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
                IconButton(onClick = onClose) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.theme_preview_back),
                    )
                }
                Text(
                    text = stringResource(R.string.theme_preview_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // The version on screen is the filled one; the other is a way to switch to
                // it. Both stay tappable, since the point of this screen is going back and
                // forth between the two until one is right.
                if (showingOld) {
                    Button(onClick = onShowOld) { Text(stringResource(R.string.theme_editor_show_old)) }
                    OutlinedButton(onClick = onShowNew) { Text(stringResource(R.string.theme_editor_show_new)) }
                } else {
                    OutlinedButton(onClick = onShowOld) { Text(stringResource(R.string.theme_editor_show_old)) }
                    Button(onClick = onShowNew) { Text(stringResource(R.string.theme_editor_show_new)) }
                }
            }
            Text(
                text = stringResource(R.string.theme_preview_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            HorizontalDivider()
            when (section) {
                ThemeEditorSection.MENU -> MenuSample()
                ThemeEditorSection.SETTINGS -> SettingsSample()
                else -> ListSample()
            }
        }
    }
}

/** A folder and a file as the list draws them, one of them picked. */
@Composable
private fun ListSample() {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        SampleRow(
            icon = { Icon(Icons.Default.Folder, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            name = stringResource(R.string.theme_preview_folder),
            detail = stringResource(R.string.theme_preview_folders),
            selected = false,
        )
        HorizontalDivider()
        SampleRow(
            icon = { Icon(Icons.Default.InsertDriveFile, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            name = stringResource(R.string.theme_preview_file),
            detail = stringResource(R.string.theme_preview_size),
            selected = true,
        )
        HorizontalDivider()
        SampleRow(
            icon = { Icon(Icons.Default.InsertDriveFile, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            name = stringResource(R.string.theme_preview_file_two),
            detail = stringResource(R.string.theme_preview_size),
            selected = false,
        )
    }
}

@Composable
private fun SampleRow(
    icon: @Composable () -> Unit,
    name: String,
    detail: String,
    selected: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        icon()
        Column(modifier = Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The menu that opens on a file, which is its own set of colours. */
@Composable
private fun MenuSample() {
    Box(
        modifier = Modifier.fillMaxWidth().padding(24.dp),
        contentAlignment = Alignment.TopStart,
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            tonalElevation = 4.dp,
        ) {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                listOf(
                    stringResource(R.string.theme_preview_open),
                    stringResource(R.string.theme_preview_rename),
                ).forEach { line ->
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.theme_preview_delete),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                )
            }
        }
    }
}

/** A settings page, for the section that colours settings rows. */
@Composable
private fun SettingsSample() {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text(
            text = stringResource(R.string.theme_preview_section),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        listOf(
            stringResource(R.string.theme_preview_setting_one),
            stringResource(R.string.theme_preview_setting_two),
        ).forEach { line ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(line, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Switch(checked = true, onCheckedChange = null)
            }
            HorizontalDivider()
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}
