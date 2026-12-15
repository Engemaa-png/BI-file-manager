package com.engemaa.fileflow.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** One thing the theme editor can change, and where its editor lives. */
internal enum class ThemeEditorSection(val label: String, val summary: String) {
    MODE("Mode and accent", "Light, dark or the phone's own, and the colour the app builds from"),
    TEXT("Text and letters", "The text colour, the letter shapes and the surface behind the list"),
    BACKGROUND("Background", "The picture behind the interface, and how far the panels let it through"),
    MENU("The file menu", "The colours of the sheet that opens on a long press"),
    SETTINGS("The Settings screen", "The colours of this page, kept apart from the rest"),
}

/**
 * The theme, edited on a draft.
 *
 * Nothing here reaches the app until Save: he can open a section, try colours, look at
 * the old and the new, and leave without a change if he does not like it. The one thing
 * that does reach the app before saving is the preview, and only while he is holding it
 * open.
 */
@Composable
internal fun ThemeEditor(
    saved: ThemeSettings,
    onSave: (ThemeSettings) -> Unit,
    onClose: () -> Unit,
    onPreview: (ThemeSettings?) -> Unit,
) {
    var draft by remember { mutableStateOf(saved) }
    var editing by remember { mutableStateOf<ThemeEditorSection?>(null) }
    var askingToSave by remember { mutableStateOf(false) }
    val changed = draft != saved

    val section = editing
    if (section != null) {
        ThemeSectionScreen(
            section = section,
            draft = draft,
            saved = saved,
            onDraft = { draft = it },
            onPreview = onPreview,
            onSave = { editing = null },
            onCancel = {
                // Leaving the section keeps what he had done in the other sections, so
                // only the changes made here are dropped.
                draft = draftOf(saved, draft, section)
                editing = null
            },
        )
        return
    }

    // No scroll of its own: Settings already scrolls the section, and a scroll inside a
    // scroll is measured with an unbounded height and takes the app down.
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (changed) askingToSave = true else onClose() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to settings")
            }
            Text("The theme", style = MaterialTheme.typography.titleMedium)
        }
        Text(
            text = if (changed) {
                "You have changes that are not saved yet."
            } else {
                "Nothing is applied until you save."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ThemeEditorSection.entries.forEach { entry ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { editing = entry },
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(entry.label, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = entry.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(onClick = { editing = entry }) { Text("Open") }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    onPreview(null)
                    onSave(draft)
                },
                enabled = changed,
            ) { Text("Save") }
            OutlinedButton(
                onClick = { if (changed) askingToSave = true else onClose() },
            ) { Text("Cancel") }
        }
    }

    if (askingToSave) {
        AlertDialog(
            onDismissRequest = { askingToSave = false },
            title = { Text("Save your changes first?") },
            text = {
                Text(
                    "The theme has changes that are not saved. Saving keeps them; leaving " +
                        "without saving puts the old theme back.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        askingToSave = false
                        onPreview(null)
                        onSave(draft)
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        askingToSave = false
                        onPreview(null)
                        onClose()
                    },
                ) { Text("Leave without saving") }
            },
        )
    }
}

/** One section's editor, with the old and the new at the top and a way out. */
@Composable
private fun ThemeSectionScreen(
    section: ThemeEditorSection,
    draft: ThemeSettings,
    saved: ThemeSettings,
    onDraft: (ThemeSettings) -> Unit,
    onPreview: (ThemeSettings?) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    var showingOld by remember { mutableStateOf(false) }
    val shown = if (showingOld) saved else draft
    // The app itself wears what this screen says it is showing, from the moment the
    // section opens, so the change is seen where it will be used and the sentence under
    // the button is true.
    LaunchedEffect(shown) { onPreview(shown) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onPreview(null); onCancel() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to the theme")
            }
            Text(section.label, style = MaterialTheme.typography.titleMedium)
        }
        // The whole app takes the preview while it is on, so what he sees is the real
        // thing rather than a sample drawn in a box.
        Button(onClick = { showingOld = !showingOld }) {
            Text(if (showingOld) "Show the new one" else "Show the old one")
        }
        Text(
            text = if (showingOld) {
                "You are looking at the theme as it is now."
            } else {
                "You are looking at your changes, which are not saved yet."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 480.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (section) {
                ThemeEditorSection.MODE -> ThemeModeAccentEditor(shown, onDraft)
                ThemeEditorSection.TEXT -> ThemeTextLettersEditor(shown, onDraft)
                ThemeEditorSection.BACKGROUND -> ThemeBackgroundEditor(shown, onDraft)
                ThemeEditorSection.MENU -> FileMenuSection(shown, onDraft)
                ThemeEditorSection.SETTINGS -> SettingsColoursSection(shown, onDraft)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { onPreview(null); onSave() },
                enabled = draft != saved,
            ) { Text("Save") }
            OutlinedButton(onClick = { onPreview(null); onCancel() }) { Text("Cancel") }
        }
    }
}

/**
 * The draft as it stands, with the section's own fields put back the way they were.
 *
 * Cancelling a section must not throw away work done in the others, so only the fields
 * that section edits are taken from [saved].
 */
private fun draftOf(
    saved: ThemeSettings,
    draft: ThemeSettings,
    section: ThemeEditorSection,
): ThemeSettings = when (section) {
    ThemeEditorSection.MODE -> draft.copy(mode = saved.mode, accentSeed = saved.accentSeed)
    ThemeEditorSection.TEXT -> draft.copy(
        textColour = saved.textColour,
        typeface = saved.typeface,
        surfaceTint = saved.surfaceTint,
    )
    ThemeEditorSection.BACKGROUND -> draft.copy(
        backgroundUri = saved.backgroundUri,
        backgroundDim = saved.backgroundDim,
        panelAlpha = saved.panelAlpha,
    )
    ThemeEditorSection.MENU -> draft.copy(menuSurface = saved.menuSurface, menuText = saved.menuText)
    ThemeEditorSection.SETTINGS -> draft.copy(
        settingsSurface = saved.settingsSurface,
        settingsText = saved.settingsText,
    )
}
