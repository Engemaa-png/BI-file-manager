package com.engemaa.fileflow.app.screens

import androidx.annotation.StringRes
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.Delete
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
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.app.R
import com.engemaa.fileflow.app.ThemeSettings

/**
 * One thing the theme editor can change, and where its editor lives.
 *
 * The words live in the resources rather than on the enum: an enum that carries English
 * puts that English on an Arabic screen, whatever the screen does with it.
 */
internal enum class ThemeEditorSection(
    @StringRes val label: Int,
    @StringRes val summary: Int,
) {
    MODE(R.string.theme_section_mode, R.string.theme_section_mode_summary),
    TEXT(R.string.theme_section_text, R.string.theme_section_text_summary),
    BACKGROUND(R.string.theme_section_background, R.string.theme_section_background_summary),
    FRAME(R.string.theme_section_frame, R.string.theme_section_frame_summary),
    FOLDERS(R.string.theme_section_folders, R.string.theme_section_folders_summary),
    MENU(R.string.theme_section_menu, R.string.theme_section_menu_summary),
    SETTINGS(R.string.theme_section_settings, R.string.theme_section_settings_summary),
    HISTORY(R.string.theme_section_history, R.string.theme_section_history_summary),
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
    /** The themes he keeps by name, which live in the same preferences file as the theme. */
    themes: List<com.engemaa.fileflow.app.SavedTheme> = emptyList(),
    onKeepTheme: (String, ThemeSettings) -> Unit = { _, _ -> },
    onForgetTheme: (String) -> Unit = {},
    /**
     * A theme to start the draft from, when he picked a kept one before the editor opened.
     *
     * The kept themes are on the Themes page as well as in here, so a tap there has to hand
     * the editor the colours it should open on; without this the editor opened on the saved
     * theme and the tap looked like it had done nothing.
     */
    startFrom: ThemeSettings? = null,
) {
    var draft by remember { mutableStateOf(startFrom ?: saved) }
    var editing by remember { mutableStateOf<ThemeEditorSection?>(null) }
    var askingToSave by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf(false) }
    // The kept themes are a screen of their own, not a block inside the list: he asked for a
    // tab that opens a page holding them, their names and the way to add one.
    var showingThemes by remember { mutableStateOf(false) }
    val changed = draft != saved

    // Every way out asks, not only the arrow. The system back gesture left the editor
    // without a word before this, which is the hole he was describing: a warning on one way
    // out and not on another teaches him to trust it and then loses an edit. It is declared
    // here, above the branches that return early for a part or the saved themes, because a
    // handler written below them would never be registered while one of them is open.
    BackHandler {
        when {
            showingThemes -> showingThemes = false
            editing != null -> editing = null
            changed -> askingToSave = true
            else -> onClose()
        }
    }

    if (showingThemes) {
        SavedThemesScreen(
            themes = themes,
            onLoad = { settings ->
                draft = settings
                showingThemes = false
            },
            onForget = onForgetTheme,
            onKeep = { naming = true },
            onBack = { showingThemes = false },
        )
        return
    }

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
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.theme_editor_back),
                )
            }
            Text(
                stringResource(R.string.theme_editor_title),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        Text(
            text = stringResource(
                if (changed) R.string.theme_editor_changed else R.string.theme_editor_unchanged,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // The themes he kept, above the sections. He asked for exactly this: name a theme
        // and keep it, switch between them with one tap. A saved theme is put into the draft
        // rather than onto the app, so the old/new comparison and Save still decide what he
        // ends up with.
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showingThemes = true },
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.theme_saved_title),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = if (themes.isEmpty()) {
                            stringResource(R.string.theme_saved_none)
                        } else {
                            pluralStringResource(
                                R.plurals.theme_saved_count,
                                themes.size,
                                themes.size,
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(onClick = { showingThemes = true }) {
                    Text(stringResource(R.string.theme_editor_open))
                }
            }
        }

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
                        Text(
                            stringResource(entry.label),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = stringResource(entry.summary),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(onClick = { editing = entry }) {
                        Text(stringResource(R.string.theme_editor_open))
                    }
                }
            }
        }
        // No Save here: each section has the one Save that matters, and this list is a
        // list of sections. Two Saves in one place is what he asked to be rid of.
    }

    if (naming) {
        ThemeNameDialog(
            onKeep = { name ->
                onKeepTheme(name, draft)
                naming = false
            },
            onDismiss = { naming = false },
        )
    }

    if (askingToSave) {
        AlertDialog(
            onDismissRequest = { askingToSave = false },
            title = { Text(stringResource(R.string.theme_editor_leave_title)) },
            text = { Text(stringResource(R.string.theme_editor_leave_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        askingToSave = false
                        onPreview(null)
                        onSave(draft)
                    },
                ) { Text(stringResource(R.string.theme_editor_save)) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        askingToSave = false
                        onPreview(null)
                        onClose()
                    },
                ) { Text(stringResource(R.string.theme_editor_leave)) }
            },
        )
    }
}

/**
 * A button that shows something while it is held.
 *
 * A press shows the version, letting go puts back what was pinned, and a tap pins the
 * version he tapped. Both are useful: holding is for comparing, a tap is for looking
 * around the screen without keeping a finger on it.
 */
@Composable
private fun HoldToShowButton(
    label: String,
    pinned: Boolean,
    onHold: (Boolean) -> Unit,
    onTap: () -> Unit,
) {
    // The button's own press state is what is watched, rather than a gesture laid over it:
    // a gesture on the modifier never saw the press, because the button consumed it.
    val source = remember { MutableInteractionSource() }
    var pressedAt by remember { mutableStateOf(0L) }
    LaunchedEffect(source) {
        source.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    pressedAt = System.currentTimeMillis()
                    onHold(true)
                }
                is PressInteraction.Release, is PressInteraction.Cancel -> onHold(false)
                else -> Unit
            }
        }
    }
    // A quick tap pins the version he tapped; a real hold only compares, so letting go
    // after looking at it for a while puts his own change back rather than leaving him
    // stuck on the old one.
    val onClick = {
        if (System.currentTimeMillis() - pressedAt < TAP_MILLIS) onTap()
    }
    if (pinned) {
        Button(onClick = onClick, interactionSource = source) { Text(label) }
    } else {
        OutlinedButton(onClick = onClick, interactionSource = source) { Text(label) }
    }
}

/** How short a press still counts as a tap rather than a hold. */
private const val TAP_MILLIS = 400L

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
    // While a button is held, that version is what the app wears; letting go puts back
    // whichever one he had pinned with a tap.
    var holding by remember { mutableStateOf<Boolean?>(null) }
    val shown = if (holding ?: showingOld) saved else draft
    // The app itself wears what this screen says it is showing, from the moment the
    // section opens, so the change is seen where it will be used and the sentence under
    // the button is true.
    LaunchedEffect(shown) { onPreview(shown) }

    // The button under Old and New opens the thing this section colours on a screen of its
    // own, because Settings is not where a list's colours are judged. Holding compares in
    // place, a tap pins the version, and the two no longer do each other's job.
    var previewing by remember { mutableStateOf<Boolean?>(null) }
    val opened = previewing
    if (opened != null) {
        ThemePreviewScreen(
            section = section,
            shown = shown,
            showingOld = opened,
            onShowOld = { showingOld = true; previewing = true },
            onShowNew = { showingOld = false; previewing = false },
            onClose = { previewing = null },
        )
        return
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Back keeps what he changed in this part and returns to the list, where the
            // one Save and the warning live. It used to revert this part in silence, which
            // is an edit lost without a word - the thing he asked to be warned about.
            IconButton(onClick = { onPreview(null); onSave() }) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.theme_editor_back_to_theme),
                )
            }
            Text(
                stringResource(section.label),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        // The whole app takes the preview while it is on, so what he sees is the real
        // thing rather than a sample drawn in a box. Holding a button shows that version
        // for as long as his finger is down, which is how two colours are compared; a tap
        // pins the one he tapped, so it stays while he looks around.
        // Which version is on screen, said first and in one line, because that was the
        // part he had to work out: two buttons that look alike and a sentence underneath.
        Text(
            text = stringResource(
                if (shown == saved) {
                    R.string.theme_editor_showing_old
                } else {
                    R.string.theme_editor_showing_new
                },
            ),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HoldToShowButton(
                label = stringResource(R.string.theme_editor_old),
                pinned = showingOld,
                onHold = { down -> holding = if (down) true else null },
                // A tap pins the version, so it stays while he looks around; the screen of
                // its own is the button beside these, because a tap that jumped away was the
                // part that made these two unclear.
                onTap = { showingOld = true },
            )
            HoldToShowButton(
                label = stringResource(R.string.theme_editor_new),
                pinned = !showingOld,
                onHold = { down -> holding = if (down) false else null },
                onTap = { showingOld = false },
            )
            OutlinedButton(onClick = { previewing = showingOld }) {
                Text(stringResource(R.string.theme_editor_open_screen))
            }
        }
        Text(
            text = stringResource(R.string.theme_editor_old_new_note),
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
            // The editors always edit the draft, whatever version is on screen. They used
            // to be handed whichever version was showing, so editing while looking at the
            // saved theme wrote a change that started from the saved theme and quietly
            // dropped everything done in the other parts - which read as "it does not work".
            when (section) {
                ThemeEditorSection.MODE -> ThemeModeAccentEditor(draft, onDraft)
                ThemeEditorSection.TEXT -> ThemeTextLettersEditor(draft, onDraft)
                ThemeEditorSection.BACKGROUND -> ThemeBackgroundEditor(draft, onDraft)
                ThemeEditorSection.FRAME -> ThemeFrameEditor(draft, onDraft)
                ThemeEditorSection.FOLDERS -> FoldersToolsSection(draft, onDraft)
                ThemeEditorSection.MENU -> FileMenuSection(draft, onDraft)
                ThemeEditorSection.SETTINGS -> SettingsColoursSection(draft, onDraft)
                ThemeEditorSection.HISTORY -> HistoryColoursSection(draft, onDraft)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { onPreview(null); onSave() },
                enabled = draft != saved,
            ) { Text(stringResource(R.string.theme_editor_save)) }
            OutlinedButton(onClick = { onPreview(null); onCancel() }) {
                Text(stringResource(R.string.theme_editor_cancel))
            }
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
        textWeight = saved.textWeight,
        surfaceTint = saved.surfaceTint,
    )
    ThemeEditorSection.BACKGROUND -> draft.copy(
        backgroundUri = saved.backgroundUri,
        backgroundDim = saved.backgroundDim,
        panelAlpha = saved.panelAlpha,
        backgroundColour = saved.backgroundColour,
    )
    ThemeEditorSection.FRAME -> draft.copy(frameSurface = saved.frameSurface)
    ThemeEditorSection.FOLDERS -> draft.copy(
        folderColour = saved.folderColour,
        toolsSurface = saved.toolsSurface,
    )
    ThemeEditorSection.MENU -> draft.copy(menuSurface = saved.menuSurface, menuText = saved.menuText)
    ThemeEditorSection.SETTINGS -> draft.copy(
        settingsSurface = saved.settingsSurface,
        settingsText = saved.settingsText,
        separatorColour = saved.separatorColour,
    )
    ThemeEditorSection.HISTORY -> draft.copy(
        historyCopy = saved.historyCopy,
        historyDelete = saved.historyDelete,
        historyMove = saved.historyMove,
        historyRename = saved.historyRename,
        historyUnpacked = saved.historyUnpacked,
        historyPacked = saved.historyPacked,
        historyOther = saved.historyOther,
    )
}

/**
 * The themes he kept, as a list he can load or forget.
 *
 * It is drawn twice: inside the editor, where a tap puts the theme into the draft, and on
 * the Themes page with the editor closed, where a tap opens the editor on that theme. He
 * kept a theme, went back, and found nothing - the list was only ever inside the editor, so
 * keeping one looked like it had saved a name and no more. The same list is in both places
 * now, and only the editor offers Keep, because only it has a draft to keep.
 */
@Composable
internal fun SavedThemesBlock(
    themes: List<com.engemaa.fileflow.app.SavedTheme>,
    onLoad: (ThemeSettings) -> Unit,
    onForget: (String) -> Unit,
    onKeep: (() -> Unit)? = null,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.theme_saved_title),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f),
        )
        if (onKeep != null) {
            TextButton(onClick = onKeep) {
                Text(stringResource(R.string.theme_saved_keep))
            }
        }
    }
    if (themes.isEmpty()) {
        Text(
            text = stringResource(R.string.theme_saved_none),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    themes.forEach { theme ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onLoad(theme.settings) }
                    .padding(vertical = 6.dp),
            ) {
                Text(text = theme.name, style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = stringResource(R.string.theme_saved_load),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = { onForget(theme.name) }) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = stringResource(R.string.theme_saved_forget),
                )
            }
        }
    }
}

/**
 * The themes he keeps, on a screen of their own.
 *
 * Each one says its name and offers itself to the draft; adding one asks for a name and keeps
 * the draft as it stands; the bin beside a name forgets it. Back returns to the editor with
 * the draft as it was, so looking at what he has kept costs nothing.
 */
@Composable
private fun SavedThemesScreen(
    themes: List<com.engemaa.fileflow.app.SavedTheme>,
    onLoad: (ThemeSettings) -> Unit,
    onForget: (String) -> Unit,
    onKeep: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.theme_saved_back),
                )
            }
            Text(
                stringResource(R.string.theme_saved_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onKeep) {
                Text(stringResource(R.string.theme_saved_keep))
            }
        }
        if (themes.isEmpty()) {
            Text(
                text = stringResource(R.string.theme_saved_none),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }
        themes.forEach { theme ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onLoad(theme.settings) }
                            .padding(vertical = 4.dp),
                    ) {
                        Text(text = theme.name, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = stringResource(R.string.theme_saved_load),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { onForget(theme.name) }) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = stringResource(R.string.theme_saved_forget),
                        )
                    }
                }
            }
        }
    }
}

/**
 * The name a theme is kept under.
 *
 * The name is the whole of what he is asked: the colours are the draft he already made, and
 * the editor is still open behind this, so a name he does not like costs him nothing.
 */
@Composable
private fun ThemeNameDialog(
    onKeep: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    val valid = name.trim().isNotEmpty()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.theme_saved_keep)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.theme_saved_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                androidx.compose.material3.OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.theme_saved_name)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onKeep(name.trim()) },
                enabled = valid,
            ) { Text(stringResource(R.string.theme_saved_keep_action)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.theme_editor_cancel)) }
        },
    )
}
