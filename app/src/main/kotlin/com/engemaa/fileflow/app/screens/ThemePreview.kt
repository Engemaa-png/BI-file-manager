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
    /**
     * The theme version on screen, colours and all.
     *
     * The app is dressed in it while this is open, so MaterialTheme already carries most of
     * it; the parts a theme keeps outside the colour scheme - the folder colour, the tools
     * surface, the history tags - are read from here, because a sample that does not show
     * them is a sample that does not answer the question he opened it to ask.
     */
    shown: com.engemaa.fileflow.app.ThemeSettings,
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
            // One sample per section, and the section's own colours in it: a preview that
            // shows the same list for six different editors answers nothing.
            when (section) {
                ThemeEditorSection.MENU -> MenuSample(shown)
                ThemeEditorSection.SETTINGS -> SettingsSample(shown)
                ThemeEditorSection.TEXT -> TextSample(shown)
                ThemeEditorSection.FOLDERS -> FolderSample(shown)
                ThemeEditorSection.HISTORY -> HistorySample(shown)
                ThemeEditorSection.FRAME -> FrameSample(shown)
                ThemeEditorSection.BACKGROUND -> BackgroundSample(shown)
                ThemeEditorSection.MODE -> ListSample()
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

/** The letters themselves: the typeface, the weight and the text colour he chose. */
@Composable
private fun TextSample(shown: com.engemaa.fileflow.app.ThemeSettings) {
    val colour = shown.textColour?.let { Color(it) }
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        Text(
            text = stringResource(R.string.theme_preview_heading),
            style = MaterialTheme.typography.headlineSmall,
            color = colour ?: MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.theme_preview_body),
            style = MaterialTheme.typography.bodyLarge,
            color = colour ?: MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            text = stringResource(R.string.theme_preview_detail),
            style = MaterialTheme.typography.bodySmall,
            color = colour ?: MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

/** A folder and a file with the folder colour and the tools surface he set. */
@Composable
private fun FolderSample(shown: com.engemaa.fileflow.app.ThemeSettings) {
    val folder = shown.folderColour?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
    Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        SampleRow(
            icon = { Icon(Icons.Default.Folder, null, tint = folder) },
            name = stringResource(R.string.theme_preview_folder),
            detail = stringResource(R.string.theme_preview_folders),
            selected = false,
        )
        SampleRow(
            icon = { Icon(Icons.Default.Folder, null, tint = folder) },
            name = stringResource(R.string.theme_preview_folder_two),
            detail = stringResource(R.string.theme_preview_folders),
            selected = false,
        )
        Surface(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            color = shown.toolsSurface?.let { Color(it) } ?: MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Text(
                text = stringResource(R.string.theme_preview_tools),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

/** History rows in the colours he gave the kinds of change. */
@Composable
private fun HistorySample(shown: com.engemaa.fileflow.app.ThemeSettings) {
    val copy = shown.historyCopy?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
    val delete = shown.historyDelete?.let { Color(it) } ?: MaterialTheme.colorScheme.error
    Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        HistorySampleRow(copy, stringResource(R.string.theme_preview_history_copy))
        HorizontalDivider()
        HistorySampleRow(delete, stringResource(R.string.theme_preview_history_delete))
    }
}

@Composable
private fun HistorySampleRow(colour: Color, label: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(84.dp, 42.dp)
                .background(colour, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White)
        }
        Text(
            text = stringResource(R.string.theme_preview_history_row),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
    }
}

/** The band the list sits in, above and below it. */
@Composable
private fun FrameSample(shown: com.engemaa.fileflow.app.ThemeSettings) {
    val frame = shown.frameSurface?.let { Color(it) } ?: MaterialTheme.colorScheme.surfaceVariant
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().background(frame).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.theme_preview_frame_top),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
        }
        ListSample()
        Row(
            modifier = Modifier.fillMaxWidth().background(frame).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.theme_preview_frame_bottom),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

/** The picture behind the list, with a panel over it at the see-through he chose. */
@Composable
private fun BackgroundSample(shown: com.engemaa.fileflow.app.ThemeSettings) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(shown.backgroundColour?.let { Color(it) } ?: MaterialTheme.colorScheme.background),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = shown.panelAlpha),
            ) {
                Text(
                    text = stringResource(R.string.theme_preview_panel),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(16.dp),
                )
            }
            Text(
                text = stringResource(R.string.theme_preview_dim, (shown.backgroundDim * 100).toInt()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

/** The menu that opens on a file, which is its own set of colours. */
@Composable
private fun MenuSample(shown: com.engemaa.fileflow.app.ThemeSettings) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(24.dp),
        contentAlignment = Alignment.TopStart,
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = shown.menuSurface?.let { Color(it) } ?: MaterialTheme.colorScheme.surfaceVariant,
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
private fun SettingsSample(shown: com.engemaa.fileflow.app.ThemeSettings) {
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
