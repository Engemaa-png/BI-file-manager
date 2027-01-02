package com.engemaa.fileflow.app.screens

import androidx.activity.compose.BackHandler
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.annotation.StringRes
import com.engemaa.fileflow.core.model.OperationLogRules
import com.engemaa.fileflow.core.secret.SecretFolder
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.toArgb
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Switch
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.engemaa.fileflow.app.extras.Extras
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import com.engemaa.fileflow.app.data.DeveloperOptions
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.feature.browser.ports.ArchiveOptions
import com.engemaa.fileflow.feature.browser.ports.DetailField
import com.engemaa.fileflow.feature.browser.ports.DetailSettings
import com.engemaa.fileflow.feature.browser.ports.FolderContents
import com.engemaa.fileflow.feature.browser.dialogs.DialogBody
import com.engemaa.fileflow.core.archive.ExistingNameChoice
import com.engemaa.fileflow.core.archive.ArchiveType
import com.engemaa.fileflow.core.bin.BinPolicy
import com.engemaa.fileflow.core.model.AppTextWeight
import com.engemaa.fileflow.core.model.AppTypeface
import com.engemaa.fileflow.core.automation.AutomationRule
import com.engemaa.fileflow.core.bin.BinKeeper
import com.engemaa.fileflow.core.model.LoggedOperation
import com.engemaa.fileflow.core.model.Numbers
import com.engemaa.fileflow.core.model.FileIconChoice
import com.engemaa.fileflow.core.model.FileIconKey
import com.engemaa.fileflow.core.model.IconOverrides
import com.engemaa.fileflow.core.model.SurfaceTint
import com.engemaa.fileflow.core.model.ThemeAccents
import com.engemaa.fileflow.feature.browser.pages.BrowserTool
import com.engemaa.fileflow.core.model.ThemeText
import com.engemaa.fileflow.feature.browser.dialogs.IconChoicePicker
import com.engemaa.fileflow.feature.browser.dialogs.IconChoiceSwatch
import com.engemaa.fileflow.feature.browser.ports.SelectionAction
import com.engemaa.fileflow.feature.browser.ports.SheetItem
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import com.engemaa.fileflow.app.automation.AutomationsSection
import com.engemaa.fileflow.app.automation.CopyMemoryStore
import com.engemaa.fileflow.app.data.BackgroundPictureStore
import com.engemaa.fileflow.app.AppBackup
import com.engemaa.fileflow.app.AppLanguage
import com.engemaa.fileflow.app.BackgroundImage
import com.engemaa.fileflow.app.LocalBarBackdrop
import com.engemaa.fileflow.app.R
import com.engemaa.fileflow.app.ThemeMode
import com.engemaa.fileflow.app.ThemeSettings
import com.engemaa.fileflow.app.activityBehind
import com.engemaa.fileflow.app.applyBarIcons
import com.engemaa.fileflow.app.isDarkBehind
import com.engemaa.fileflow.app.sftp.SftpConnection
import com.engemaa.fileflow.app.sftp.SftpConnectionStore
import com.engemaa.fileflow.app.sftp.SftpSection

/**
 * Everything that is about the app rather than about one folder.
 *
 * Two things live here: the icons saved for a whole kind of file, so they can be
 * changed from one place instead of by finding a file of that kind, and the
 * theme, laid out as a page rather than squeezed into a dialog.
 */
/**
 * The sections of settings, each a place of its own.
 *
 * One long page of every control at once is hard to read and hard to come back
 * to, so settings is a list of four lines and each line opens the section it
 * names. Back goes up one level: from a section to the list, and from the list to
 * the files.
 */
private enum class SettingsSection(
    @StringRes val title: Int,
    @StringRes val summary: Int,
) {
    ICONS(R.string.section_icons, R.string.section_icons_summary),
    THEME(R.string.section_theme, R.string.section_theme_summary),
    LANGUAGE(R.string.section_language, R.string.section_language_summary),
    BIN(R.string.section_bin, R.string.section_bin_summary),
    HISTORY(R.string.section_history, R.string.section_history_summary),
    SECRETS(R.string.section_secrets, R.string.section_secrets_summary),
    ARCHIVES(R.string.section_archives, R.string.section_archives_summary),
    INDEXES(R.string.section_indexes, R.string.section_indexes_summary),
    ROWS(R.string.section_rows, R.string.section_rows_summary),
    SORTING(R.string.section_sorting, R.string.section_sorting_summary),
    AUTOMATIONS(R.string.section_automations, R.string.section_automations_summary),
    TOOLS(R.string.section_tools, R.string.section_tools_summary),
    SHEET(R.string.section_sheet, R.string.section_sheet_summary),
    SELECTION(R.string.section_selection, R.string.section_selection_summary),
    SFTP(R.string.section_sftp, R.string.section_sftp_summary),
    BACKUP(R.string.section_backup, R.string.section_backup_summary),

    // Everything that is not the app itself: the full edition has these, the simple one has
    // none, and the screen says which it is looking at.
    PLUGINS(R.string.section_plugins, R.string.section_plugins_summary),

    // What another app handed over the last time one opened a file here. A diagnostic,
    // next to the guide because it is also read rather than changed.
    INCOMING(R.string.section_incoming, R.string.section_incoming_summary),

    // Last, because it is the thing you read once you have looked at everything else.
    GUIDE(R.string.section_guide, R.string.section_guide_summary),
}

@Composable
internal fun SettingsScreen(
    toolsShown: List<BrowserTool> = BrowserTool.entries,
    onToolShown: (BrowserTool, Boolean) -> Unit = { _, _ -> },
    /** Which lines the side sheet offers, and where a change goes. */
    sheetShown: List<SheetItem> = SheetItem.entries,
    onSheetItemShown: (SheetItem, Boolean) -> Unit = { _, _ -> },
    /** Which actions the row above a selection offers, and where a change goes. */
    selectionShown: List<SelectionAction> = SelectionAction.entries,
    onSelectionActionShown: (SelectionAction, Boolean) -> Unit = { _, _ -> },
    theme: ThemeSettings,
    onThemeChange: (ThemeSettings) -> Unit,
    /**
     * The theme as saved, when [theme] is a change being previewed.
     *
     * The editor compares the two, so it needs the saved one even while this screen is
     * wearing the draft. Without this the screen kept the saved colours while he was looking
     * at the new ones, which is exactly what he reported: the controls changed and the page
     * did not.
     */
    savedTheme: ThemeSettings = theme,
    /** The themes he keeps by name, shown above the editor's sections. */
    savedThemes: List<com.engemaa.fileflow.app.SavedTheme> = emptyList(),
    onKeepTheme: (String, ThemeSettings) -> Unit = { _, _ -> },
    onForgetTheme: (String) -> Unit = {},
    /** The order the list is in, and where a change to it goes. */
    sort: com.engemaa.fileflow.core.model.SortSpec =
        com.engemaa.fileflow.core.model.SortSpec(),
    onSortChange: (com.engemaa.fileflow.core.model.SortSpec) -> Unit = {},
    overrides: IconOverrides,
    onExtensionIcon: (String, FileIconChoice?) -> Unit,
    bin: BinPolicy,
    onBinChange: (BinPolicy) -> Unit,
    /** The folders he has hidden, with the way to take one back out. */
    secretFolders: List<SecretFolder> = emptyList(),
    onRevealSecret: (String) -> Unit = {},
    onForgetSecret: (String) -> Unit = {},
    /** What the history keeps and whether it keeps anything, moved here from its page. */
    historyKeep: Int = OperationLogRules.MAX_ENTRIES,
    historyRecording: Boolean = true,
    onHistoryKeep: (Int) -> Unit = {},
    onHistoryRecording: (Boolean) -> Unit = {},
    archiveTypes: List<ArchiveType>,
    onArchiveTypeChange: (ArchiveType, Boolean) -> Unit,
    archiveOptions: ArchiveOptions = ArchiveOptions(),
    onArchiveOptionsChange: (ArchiveOptions) -> Unit = {},
    detailSettings: DetailSettings = DetailSettings(),
    onDetailField: (DetailField, Boolean) -> Unit = { _, _ -> },
    onDetailContents: (FolderContents) -> Unit = {},
    automationRules: List<AutomationRule> = emptyList(),
    sftpConnections: SftpConnectionStore? = null,
    onBrowseSftp: (SftpConnection) -> Unit = {},
    openSection: String? = null,
    onAutomationRules: (List<AutomationRule>) -> Unit = {},
    automationStartFolder: String = "",
    automationCopyMemory: CopyMemoryStore? = null,
    automationBinKeeper: () -> BinKeeper? = { null },
    onAutomationHistory: (List<LoggedOperation>) -> Unit = {},
    onAutomationRan: (String, Int, Int) -> Unit = { _, _, _ -> },
    onOpenIndexGroups: () -> Unit,
    onBackup: (Set<AppBackup.Part>) -> Unit = {},
    /** Shows a theme that is not saved yet, while the editor holds it open. */
    onPreviewTheme: (ThemeSettings?) -> Unit = {},
    /** A run a notification named, opened straight away. */
    openAutomationRun: String? = null,
    onAutomationRunOpened: () -> Unit = {},
    /** The language the app speaks, and where a new choice goes. */
    language: AppLanguage = AppLanguage.SYSTEM,
    onLanguageChange: (AppLanguage) -> Unit = {},
    onRestore: () -> Unit = {},
    backupMessage: String? = null,
    onBack: () -> Unit,
) {
    var openSection by rememberSaveable { mutableStateOf(openSection) }
    var themeEditorOpen by rememberSaveable { mutableStateOf(false) }
    // The archive settings have a page of their own, opened from the archive section. It is
    // the whole screen while it is open: the page draws its own header and its own scroll, and
    // putting it inside this screen's scrolling column would give it an endless height.
    var archiveSettingsOpen by rememberSaveable { mutableStateOf(false) }
    /** The last errors page, reached from the developer drawer. */
    var lastErrorsOpen by rememberSaveable { mutableStateOf(false) }
    // The kept theme he tapped on the Themes page, which the editor opens on. Cleared when
    // the editor closes, so opening it again starts from the theme the app is wearing.
    var themeStart by remember { mutableStateOf<ThemeSettings?>(null) }
    // A notification tap lands on the run it was about, not on the top of the list.
    LaunchedEffect(openAutomationRun) {
        if (openAutomationRun != null) openSection = SettingsSection.AUTOMATIONS.name
    }
    // Closing settings while a section editor was showing an unsaved theme must not
    // leave the app wearing it.
    DisposableEffect(Unit) { onDispose { onPreviewTheme(null) } }
    var editingExtension by remember { mutableStateOf<String?>(null) }
    val section = SettingsSection.entries.firstOrNull { it.name == openSection }

    BackHandler {
        when {
            archiveSettingsOpen -> archiveSettingsOpen = false
            section != null -> openSection = null
            else -> onBack()
        }
    }

    // The screen's own colours, when he has chosen them: the surface and the text he
    // picked, and the dim tone the descriptions use mixed from that text so they stay
    // readable on his surface instead of keeping the rest of the app's brown.
    val baseScheme = MaterialTheme.colorScheme
    val settingsSurfaceColour = theme.settingsSurface?.let { Color(it) } ?: baseScheme.background
    val settingsTextColour = theme.settingsText?.let { Color(it) } ?: baseScheme.onBackground
    val scheme = baseScheme.copy(
        background = settingsSurfaceColour,
        surface = settingsSurfaceColour,
        onBackground = settingsTextColour,
        onSurface = settingsTextColour,
        onSurfaceVariant = settingsTextColour.copy(alpha = 0.78f),
        // Every divider in this screen is drawn from this one colour, so the lines between
        // the parts can be painted without touching each row.
        outlineVariant = theme.separatorColour?.let { Color(it) } ?: baseScheme.outlineVariant,
    )
    // While this screen is open its own surface is what the status bar sits on, so the icons
    // follow it: a dark Settings surface gets light icons even when the app behind it is light.
    val barView = LocalView.current
    val barWindow = remember(barView) { barView.context.activityBehind()?.window }
    val appBackdrop = LocalBarBackdrop.current
    DisposableEffect(settingsSurfaceColour, appBackdrop) {
        applyBarIcons(barWindow, barView, lightIcons = isDarkBehind(settingsSurfaceColour))
        onDispose { applyBarIcons(barWindow, barView, lightIcons = isDarkBehind(appBackdrop)) }
    }
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = settingsSurfaceColour,
        contentColor = settingsTextColour,
    ) {
    MaterialTheme(colorScheme = scheme) {
    if (archiveSettingsOpen) {
        ArchiveSettingsScreen(
            options = archiveOptions,
            onChange = onArchiveOptionsChange,
            enabledTypes = archiveTypes,
            onBack = { archiveSettingsOpen = false },
        )
    } else {
    // The surface paints the whole window, so his colour reaches the bars; the content sits
    // inside them, and the back arrow is never under the clock.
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
            IconButton(
                onClick = { if (section != null) openSection = null else onBack() },
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = if (section != null) {
                        stringResource(R.string.settings_back_to_settings)
                    } else {
                        stringResource(R.string.settings_back_to_files)
                    },
                )
            }
            Text(
                text = section?.let { stringResource(it.title) } ?: stringResource(R.string.settings),
                style = MaterialTheme.typography.titleLarge,
            )
        }

        if (section == null) {
            SettingsList(
                onOpen = { openSection = it.name },
                onOpenIndexGroups = onOpenIndexGroups,
                onLastErrors = { lastErrorsOpen = true },
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (section) {
                    SettingsSection.ICONS -> IconsSection(
                        overrides = overrides,
                        onEdit = { editingExtension = it },
                        onRemove = { onExtensionIcon(it, null) },
                    )

                    SettingsSection.THEME -> if (themeEditorOpen) {
                        ThemeEditor(
                            saved = savedTheme,
                            onSave = { saved ->
                                onThemeChange(saved)
                                themeEditorOpen = false
                                themeStart = null
                            },
                            onClose = {
                                themeEditorOpen = false
                                themeStart = null
                            },
                            onPreview = onPreviewTheme,
                            themes = savedThemes,
                            onKeepTheme = onKeepTheme,
                            onForgetTheme = onForgetTheme,
                            startFrom = themeStart,
                        )
                    } else {
                        // The kept themes are here as well as inside the editor. He kept one,
                        // came back out, and there was no sign of it: the list only lived in
                        // the editor, so the theme he named looked like a name and nothing
                        // else. A tap here opens the editor already wearing it.
                        SavedThemesBlock(
                            themes = savedThemes,
                            onLoad = {
                                themeStart = it
                                themeEditorOpen = true
                            },
                            onForget = onForgetTheme,
                        )
                        ThemeEditorEntry(
                            theme = theme,
                            onOpen = { themeEditorOpen = true },
                            onQuickChange = onThemeChange,
                        )
                    }

                    SettingsSection.SECRETS -> SecretsSection(
                        folders = secretFolders,
                        onReveal = onRevealSecret,
                        onForget = onForgetSecret,
                    )
                    SettingsSection.HISTORY -> HistorySection(
                        keep = historyKeep,
                        recording = historyRecording,
                        onKeep = onHistoryKeep,
                        onRecording = onHistoryRecording,
                    )
                    SettingsSection.BIN -> BinSection(
                        policy = bin,
                        onPolicyChange = onBinChange,
                    )

                    SettingsSection.ARCHIVES -> ArchiveSection(
                        enabled = archiveTypes,
                        onChange = onArchiveTypeChange,
                        options = archiveOptions,
                        onOptionsChange = onArchiveOptionsChange,
                        onOpenSettings = { archiveSettingsOpen = true },
                    )

                    SettingsSection.SFTP -> sftpConnections?.let { store ->
                        SftpSection(store = store, onBrowse = onBrowseSftp)
                    }
                    SettingsSection.AUTOMATIONS -> AutomationsSection(
                        openRunId = openAutomationRun,
                        onRunOpened = onAutomationRunOpened,
                        rules = automationRules,
                        onRulesChange = onAutomationRules,
                        startFolder = automationStartFolder,
                        copyMemory = automationCopyMemory,
                        binKeeper = automationBinKeeper,
                        onHistory = onAutomationHistory,
                        onRan = onAutomationRan,
                        // The guide explains the rules in the same words the screens use, and
                        // it is one tap from the place the rules are made.
                        onOpenGuide = { openSection = SettingsSection.GUIDE.name },
                    )
                    SettingsSection.SORTING -> SortingSection(
                        folders = sort.folders,
                        onFolders = { order -> onSortChange(sort.copy(folders = order)) },
                    )

                    SettingsSection.TOOLS -> ToolsSection(
                        shown = toolsShown,
                        onShown = onToolShown,
                    )

                    SettingsSection.SHEET -> SheetItemsSection(
                        shown = sheetShown,
                        onShown = onSheetItemShown,
                    )
                    SettingsSection.SELECTION -> SelectionActionsSection(
                        shown = selectionShown,
                        onShown = onSelectionActionShown,
                    )
                    SettingsSection.LANGUAGE -> LanguageSection(
                        language = language,
                        onChange = onLanguageChange,
                    )

                    SettingsSection.ROWS -> RowsSection(
                        settings = detailSettings,
                        onChange = onDetailField,
                        onContentsChange = onDetailContents,
                    )

                    // Not a section of its own: it opens the index groups page, so
                    // there is one place to change them and two ways to reach it.
                    SettingsSection.INDEXES -> Unit

                    SettingsSection.BACKUP -> BackupSection(
                        message = backupMessage,
                        onBackup = onBackup,
                        onRestore = onRestore,
                    )

                    SettingsSection.PLUGINS -> PluginsSection()

                    SettingsSection.INCOMING -> IncomingSection()

                    SettingsSection.GUIDE -> GuideSection()
                }
            }
        }
    }
    }
    }
    }

    if (lastErrorsOpen) {
        LastErrorsPage(onClose = { lastErrorsOpen = false })
        return
    }

    editingExtension?.let { extension ->
        AlertDialog(
            onDismissRequest = { editingExtension = null },
            title = { Text(extensionLabel(extension)) },
            text = {
                DialogBody {
                    IconChoicePicker(
                        selected = overrides.byExtension[extension],
                        onPick = { choice ->
                            onExtensionIcon(extension, choice)
                            editingExtension = null
                        },
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { editingExtension = null }) { Text(stringResource(R.string.settings_close)) }
            },
        )
    }
}

/**
 * The secret folders: what he hid, and the way out of one.
 *
 * The line under the heading is the honest part: these files are in the app's own storage,
 * so uninstalling the app takes them, and nothing here is encrypted.
 */
@Composable
private fun SecretsSection(
    folders: List<SecretFolder>,
    onReveal: (String) -> Unit,
    onForget: (String) -> Unit,
) {
    Text(
        text = stringResource(R.string.secrets_intro),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (folders.isEmpty()) {
        Text(text = stringResource(R.string.secrets_none), style = MaterialTheme.typography.bodyMedium)
        return
    }
    folders.forEach { folder ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = folder.name, style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = pluralStringResource(
                        com.engemaa.fileflow.feature.browser.R.plurals.secrets_files,
                        folder.files,
                        folder.files,
                        folder.originalPath,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = { onReveal(folder.id) }) {
                Text(stringResource(R.string.secrets_reveal))
            }
            TextButton(onClick = { onForget(folder.id) }) {
                Text(stringResource(R.string.secrets_forget))
            }
        }
        HorizontalDivider()
    }
}

/**
 * What the history keeps.
 *
 * These two lived on the history page itself, which is a record of what happened. He asked
 * for them here, with the rest of the settings, so the page stays a page of events.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistorySection(
    keep: Int,
    recording: Boolean,
    onKeep: (Int) -> Unit,
    onRecording: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(com.engemaa.fileflow.feature.browser.R.string.history_record), style = MaterialTheme.typography.bodyLarge)
            Text(
                text = if (recording) {
                    stringResource(com.engemaa.fileflow.feature.browser.R.string.history_record_on)
                } else {
                    stringResource(com.engemaa.fileflow.feature.browser.R.string.history_record_off)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = recording, onCheckedChange = onRecording)
    }

    SectionTitle(stringResource(com.engemaa.fileflow.feature.browser.R.string.history_keep))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        OperationLogRules.KEEP_CHOICES.forEach { choice ->
            FilterChip(
                selected = choice == keep,
                onClick = { onKeep(choice) },
                label = { Text(choice.toString()) },
            )
        }
    }
    Text(
        text = stringResource(com.engemaa.fileflow.feature.browser.R.string.history_keep_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * The bin's own settings: whether it is used at all, how long it keeps things,
 * and the two cases he named, each behind its own switch.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BinSection(policy: BinPolicy, onPolicyChange: (BinPolicy) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = stringResource(R.string.bin_keep), style = MaterialTheme.typography.bodyLarge)
            Text(
                text = stringResource(R.string.bin_keep_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = policy.enabled, onCheckedChange = { onPolicyChange(policy.copy(enabled = it)) })
    }

    SectionTitle(stringResource(R.string.bin_how_long))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        BinPolicy.RETENTION_CHOICES.forEach { days ->
            FilterChip(
                selected = policy.retentionDays == days,
                onClick = { onPolicyChange(policy.copy(retentionDays = days)) },
                label = {
                    Text(
                        when (days) {
                            0 -> stringResource(R.string.bin_until_emptied)
                            1 -> stringResource(R.string.bin_one_day)
                            else -> stringResource(R.string.bin_days, days)
                        },
                    )
                },
            )
        }
    }

    SectionTitle(stringResource(R.string.bin_what_else))
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = stringResource(R.string.bin_a_move), style = MaterialTheme.typography.bodyLarge)
            Text(
                text = stringResource(R.string.bin_move_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = policy.cutCountsAsDelete,
            onCheckedChange = { onPolicyChange(policy.copy(cutCountsAsDelete = it)) },
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = stringResource(R.string.bin_a_rename), style = MaterialTheme.typography.bodyLarge)
            Text(
                text = stringResource(R.string.bin_rename_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = policy.editCountsAsDelete,
            onCheckedChange = { onPolicyChange(policy.copy(editCountsAsDelete = it)) },
        )
    }
    Text(
        text = stringResource(R.string.bin_compress_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * Which archive types the Compress question offers.
 *
 * A type switched off never appears in the question, and the last one cannot be
 * switched off: a Create action with no format to create in is not a choice.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ArchiveSection(
    enabled: List<ArchiveType>,
    onChange: (ArchiveType, Boolean) -> Unit,
    options: ArchiveOptions,
    onOptionsChange: (ArchiveOptions) -> Unit,
    onOpenSettings: () -> Unit,
) {
    Text(
        text = stringResource(R.string.archive_intro),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    ArchiveType.entries.forEach { type ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = type.label, style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = stringResource(R.string.archive_extension, type.extension),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = type in enabled,
                onCheckedChange = { on -> onChange(type, on) },
                enabled = !(type in enabled && enabled.size == 1),
            )
        }
    }

    SectionTitle(stringResource(R.string.archive_when_compressing))
    Text(
        text = stringResource(R.string.archive_wrap_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FilterChip(
            selected = options.wrapOnCreate,
            onClick = { onOptionsChange(options.copy(wrapOnCreate = true)) },
            label = { Text(stringResource(R.string.archive_inside_folder)) },
        )
        FilterChip(
            selected = !options.wrapOnCreate,
            onClick = { onOptionsChange(options.copy(wrapOnCreate = false)) },
            label = { Text(stringResource(R.string.archive_as_they_are)) },
        )
    }

    SectionTitle(stringResource(R.string.archive_when_same_name))
    Text(
        text = stringResource(R.string.archive_same_name_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ExistingNameChoice.entries.forEach { option ->
            FilterChip(
                selected = options.conflictDefault == option,
                onClick = { onOptionsChange(options.copy(conflictDefault = option)) },
                label = { Text(stringResource(option.labelRes())) },
            )
        }
    }

    SectionTitle(stringResource(R.string.archive_when_extracting))
    Text(
        text = stringResource(R.string.archive_extract_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FilterChip(
            selected = options.wrapOnExtract,
            onClick = { onOptionsChange(options.copy(wrapOnExtract = true)) },
            label = { Text(stringResource(R.string.archive_inside_folder)) },
        )
        FilterChip(
            selected = !options.wrapOnExtract,
            onClick = { onOptionsChange(options.copy(wrapOnExtract = false)) },
            label = { Text(stringResource(R.string.archive_straight_out)) },
        )
    }

    // The two choices above are the ones made most often, so they stay here. Everything else
    // about archives - what an extraction does at the limit, and what a new archive starts
    // with - is on its own page, one tap away.
    Spacer(Modifier.height(8.dp))
    Button(onClick = onOpenSettings) { Text(stringResource(R.string.archive_settings_title)) }
}

/**
 * Which of the small details appear under a file name.
 *
 * The last one cannot be switched off: a row with nothing under it is a row he
 * cannot tell apart from the next, so the switch that would empty it stays on.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun RowsSection(
    settings: DetailSettings,
    onChange: (DetailField, Boolean) -> Unit,
    onContentsChange: (FolderContents) -> Unit = {},
) {
    Text(
        text = stringResource(R.string.rows_intro),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    DetailField.entries.forEach { field ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(field.label),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = settings.shows(field),
                onCheckedChange = { on -> onChange(field, on) },
                enabled = !(settings.shows(field) && settings.fields.size == 1),
            )
        }
    }
    // What a folder says about what is inside it. He asked for the choice to live here
    // rather than in a setting of its own: it is the same question as the rest of the row.
    Text(
        text = stringResource(R.string.detail_folder_contents),
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.padding(top = 12.dp),
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FolderContents.entries.forEach { choice ->
            FilterChip(
                selected = settings.folderContents == choice,
                onClick = { onContentsChange(choice) },
                label = { Text(stringResource(choice.label)) },
            )
        }
    }
}

/** The list of sections, one row each, with what the section is for underneath. */
@Composable
private fun SettingsList(
    onOpen: (SettingsSection) -> Unit,
    onOpenIndexGroups: () -> Unit,
    onLastErrors: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 8.dp),
    ) {
        SettingsSection.entries
            .filterNot { it == SettingsSection.INCOMING }
            .forEach { section ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (section == SettingsSection.INDEXES) {
                            onOpenIndexGroups()
                        } else {
                            onOpen(section)
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(section.title),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = stringResource(section.summary),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HorizontalDivider()
        }
        // What this build is, where he looks when he wants to say which one he is on.
        //
        // A release says its version and nothing else: the build number is a thing to compare
        // while testing, not something to read out of a published app. A debug build keeps it,
        // because it is the number that says which test build he is holding.
        val context = androidx.compose.ui.platform.LocalContext.current
        val debuggable = remember(context) {
            (context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
        }
        val version = remember(context) {
            runCatching {
                val info = context.packageManager.getPackageInfo(context.packageName, 0)
                info.versionName.orEmpty() to info.longVersionCode
            }.getOrNull()
        }
        var taps by remember { mutableStateOf(0) }
        var drawerOpen by remember { mutableStateOf(DeveloperOptions.unlocked(context)) }
        Text(
            text = if (version == null) {
                stringResource(R.string.settings_version_unknown)
            } else if (debuggable) {
                stringResource(R.string.settings_version, version.first, version.second)
            } else {
                stringResource(R.string.settings_version_release, version.first)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    // Three taps open the diagnostics drawer. It is not a gesture anybody
                    // finds by accident, which is the point: it is for a tester who was told.
                    taps++
                    if (taps >= DeveloperOptions.TAPS) {
                        DeveloperOptions.unlock(context)
                        drawerOpen = true
                    }
                }
                .padding(horizontal = 12.dp, vertical = 16.dp),
        )
        if (drawerOpen) {
            DeveloperDrawer(
                onSection = { picked -> onOpen(picked) },
                onLastErrors = onLastErrors,
            )
        }
    }
}

/**
 * The kinds Catfe already draws an icon for, and which icon that is.
 *
 * The same choices the list makes for a file with nothing set: a folder, a document, a
 * picture, a video, a piece of music, an archive, a PDF and code.
 */
private val BuiltInKinds: List<Pair<String, FileIconKey>> = listOf(
    "txt" to FileIconKey.DOCUMENT,
    "md" to FileIconKey.DOCUMENT,
    "pdf" to FileIconKey.PDF,
    "jpg" to FileIconKey.IMAGE,
    "png" to FileIconKey.IMAGE,
    "mp4" to FileIconKey.VIDEO,
    "mp3" to FileIconKey.MUSIC,
    "zip" to FileIconKey.ARCHIVE,
    "json" to FileIconKey.CODE,
)

/** Where folders sit in the list: above the files, below them, or mixed in. */
@Composable
private fun SortingSection(
    folders: com.engemaa.fileflow.core.model.FolderOrder,
    onFolders: (com.engemaa.fileflow.core.model.FolderOrder) -> Unit,
) {
    Text(
        text = stringResource(R.string.sorting_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    com.engemaa.fileflow.core.model.FolderOrder.entries.forEach { order ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onFolders(order) }
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = folders == order, onClick = { onFolders(order) })
            Text(
                text = stringResource(
                    when (order) {
                        com.engemaa.fileflow.core.model.FolderOrder.FOLDERS_FIRST ->
                            R.string.sorting_folders_first
                        com.engemaa.fileflow.core.model.FolderOrder.FILES_FIRST ->
                            R.string.sorting_files_first
                        com.engemaa.fileflow.core.model.FolderOrder.MIXED ->
                            R.string.sorting_mixed
                    },
                ),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

/** The icons saved for a whole kind of file, with a way to change each one. */
@Composable
private fun IconsSection(
    overrides: IconOverrides,
    onEdit: (String) -> Unit,
    onRemove: (String) -> Unit,
) {
    // A kind can be added from here, not only changed once something else already set it:
    // he said the section could only ever change what was there.
    var newExtension by remember { mutableStateOf("") }
    Text(
        text = stringResource(R.string.icons_intro),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    // The kinds the app already draws with its own icons are listed too, so this page says
    // what is in use rather than only what he has changed. An empty page read as "there are
    // no icons", which was not true: md, txt and a folder all have one.
    BuiltInKinds.forEach { (extension, builtIn) ->
        if (extension !in overrides.byExtension) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IconChoiceSwatch(choice = FileIconChoice.Builtin(builtIn), size = 26.dp)
                Text(
                    text = extensionLabel(extension),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { onEdit(extension) }) {
                    Text(stringResource(R.string.icons_change))
                }
            }
            HorizontalDivider()
        }
    }
    if (overrides.byExtension.isNotEmpty()) {
        overrides.byExtension.toSortedMap().forEach { (extension, choice) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IconChoiceSwatch(choice = choice, size = 26.dp)
                Text(
                    text = extensionLabel(extension),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { onEdit(extension) }) { Text(stringResource(R.string.icons_change)) }
                IconButton(onClick = { onRemove(extension) }) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(
                            R.string.icons_remove,
                            extensionLabel(extension),
                        ),
                    )
                }
            }
            HorizontalDivider()
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = newExtension,
            onValueChange = { newExtension = it },
            label = { Text(stringResource(R.string.icons_add_hint)) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            onClick = {
                val clean = newExtension.trim().removePrefix(".").lowercase()
                if (clean.isNotEmpty()) {
                    onEdit(clean)
                    newExtension = ""
                }
            },
            enabled = newExtension.trim().removePrefix(".").isNotEmpty(),
        ) {
            Text(stringResource(R.string.icons_add))
        }
    }
}

/** Mode, colours, letters, the surface behind the list, the picture, transparency. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ThemeModeAccentEditor(
    theme: ThemeSettings,
    onThemeChange: (ThemeSettings) -> Unit,
) {
    Text(text = stringResource(R.string.theme_mode), style = MaterialTheme.typography.titleSmall)
    // Wraps rather than overflowing: three chips fit a phone at the normal text
    // size, and at a large one the last of them, System, was pushed off the right
    // edge where it could not be chosen.
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ThemeMode.entries.forEach { mode ->
            FilterChip(
                selected = theme.mode == mode,
                onClick = { onThemeChange(theme.copy(mode = mode)) },
                label = { Text(themeModeLabel(mode)) },
            )
        }
    }

    Text(text = stringResource(R.string.theme_accent), style = MaterialTheme.typography.titleSmall)
    SwatchRow(
        presets = ThemeAccents.presets.map { it.name to it.seed },
        selected = theme.accentSeed,
        onPick = { onThemeChange(theme.copy(accentSeed = it)) },
    )
    ColourSliders(
        colour = theme.accentSeed,
        onChange = { onThemeChange(theme.copy(accentSeed = it)) },
    )
}

/** The text colour, the letters and the surface behind the list. */
@Composable
internal fun ThemeTextLettersEditor(
    theme: ThemeSettings,
    onThemeChange: (ThemeSettings) -> Unit,
) {
    Text(
        text = stringResource(R.string.theme_text_colour),
        style = MaterialTheme.typography.titleSmall,
    )
    Text(
        text = stringResource(R.string.theme_text_colour_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = theme.textColour == null,
            onClick = { onThemeChange(theme.copy(textColour = null)) },
            label = { Text(stringResource(R.string.theme_own_colour)) },
        )
    }
    SwatchRow(
        presets = ThemeText.presets.map { it.name to it.colour },
        selected = theme.textColour,
        onPick = { onThemeChange(theme.copy(textColour = it)) },
    )
    theme.textColour?.let { chosen ->
        ColourSliders(
            colour = chosen,
            onChange = { onThemeChange(theme.copy(textColour = it)) },
        )
    }

    Text(text = stringResource(R.string.theme_letters), style = MaterialTheme.typography.titleSmall)
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppTypeface.entries.forEach { face ->
            FilterChip(
                selected = theme.typeface == face,
                onClick = { onThemeChange(theme.copy(typeface = face)) },
                label = { Text(typefaceLabel(face)) },
            )
        }
    }

    Text(
        text = stringResource(R.string.theme_weight),
        style = MaterialTheme.typography.titleSmall,
    )
    Text(
        text = stringResource(R.string.theme_weight_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppTextWeight.entries.forEach { weight ->
            FilterChip(
                selected = theme.textWeight == weight,
                onClick = { onThemeChange(theme.copy(textWeight = weight)) },
                label = { Text(weightLabel(weight)) },
            )
        }
    }

    Text(
        text = stringResource(R.string.theme_surface_behind_list),
        style = MaterialTheme.typography.titleSmall,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = theme.surfaceTint == null,
            onClick = { onThemeChange(theme.copy(surfaceTint = null)) },
            label = { Text(stringResource(R.string.theme_none)) },
        )
    }
    SwatchRow(
        presets = SurfaceTint.presets.map { it.name to it.colour },
        selected = theme.surfaceTint,
        onPick = { onThemeChange(theme.copy(surfaceTint = it)) },
    )
    theme.surfaceTint?.let { chosen ->
        ColourSliders(
            colour = chosen,
            onChange = { onThemeChange(theme.copy(surfaceTint = it)) },
        )
    }
}

/** The picture behind the interface, and how far the panels let it through. */
@Composable
internal fun ThemeBackgroundEditor(
    theme: ThemeSettings,
    onThemeChange: (ThemeSettings) -> Unit,
) {
    Text(
        text = stringResource(R.string.theme_app_background),
        style = MaterialTheme.typography.titleSmall,
    )
    Text(
        text = stringResource(R.string.theme_app_background_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = theme.backgroundColour == null,
            onClick = { onThemeChange(theme.copy(backgroundColour = null)) },
            label = { Text(stringResource(R.string.theme_own_colour)) },
        )
    }
    SwatchRow(
        presets = SurfaceTint.presets.map { it.name to it.colour },
        selected = theme.backgroundColour,
        onPick = { onThemeChange(theme.copy(backgroundColour = it)) },
    )
    theme.backgroundColour?.let { chosen ->
        ColourSliders(
            colour = chosen,
            onChange = { onThemeChange(theme.copy(backgroundColour = it)) },
        )
    }

    Text(
        text = stringResource(R.string.theme_background_picture),
        style = MaterialTheme.typography.titleSmall,
    )
    BackgroundPictureSection(settings = theme, onChange = onThemeChange)

    Text(
        text = stringResource(R.string.theme_transparency),
        style = MaterialTheme.typography.titleSmall,
    )
    Text(
        text = stringResource(R.string.theme_transparency_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Slider(
        value = theme.panelAlpha,
        onValueChange = { onThemeChange(theme.copy(panelAlpha = it.coerceIn(0.5f, 1f))) },
        valueRange = 0.5f..1f,
        modifier = Modifier.fillMaxWidth(),
    )
    Text(
        // The number and its sign stay in that order in Arabic: the pair goes through
        // Numbers, which is the one place that keeps a figure and its unit together.
        text = stringResource(
            R.string.theme_panels_solid,
            Numbers.withUnit((theme.panelAlpha * 100).roundToInt().toString() + "%"),
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** The surface and text colours of the sheet that opens on a long press. */
@Composable
internal fun FileMenuSection(
    theme: ThemeSettings,
    onThemeChange: (ThemeSettings) -> Unit,
) {
    Text(
        text = stringResource(R.string.theme_menu_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
        text = stringResource(R.string.theme_menu_surface),
        style = MaterialTheme.typography.titleSmall,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = theme.menuSurface == null,
            onClick = { onThemeChange(theme.copy(menuSurface = null)) },
            label = { Text(stringResource(R.string.theme_own_colour)) },
        )
    }
    SwatchRow(
        presets = SurfaceTint.presets.map { it.name to it.colour },
        selected = theme.menuSurface,
        onPick = { onThemeChange(theme.copy(menuSurface = it)) },
    )
    theme.menuSurface?.let { chosen ->
        ColourSliders(
            colour = chosen,
            onChange = { onThemeChange(theme.copy(menuSurface = it)) },
        )
    }

    Text(
        text = stringResource(R.string.theme_menu_text),
        style = MaterialTheme.typography.titleSmall,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = theme.menuText == null,
            onClick = { onThemeChange(theme.copy(menuText = null)) },
            label = { Text(stringResource(R.string.theme_own_colour)) },
        )
    }
    SwatchRow(
        presets = ThemeText.presets.map { it.name to it.colour },
        selected = theme.menuText,
        onPick = { onThemeChange(theme.copy(menuText = it)) },
    )
    theme.menuText?.let { chosen ->
        ColourSliders(
            colour = chosen,
            onChange = { onThemeChange(theme.copy(menuText = it)) },
        )
    }
}

/** The surface and text colours of this screen, kept apart from the rest of the app. */
@Composable
internal fun SettingsColoursSection(
    theme: ThemeSettings,
    onThemeChange: (ThemeSettings) -> Unit,
) {
    Text(
        text = stringResource(R.string.theme_settings_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
        text = stringResource(R.string.theme_settings_surface),
        style = MaterialTheme.typography.titleSmall,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = theme.settingsSurface == null,
            onClick = { onThemeChange(theme.copy(settingsSurface = null)) },
            label = { Text(stringResource(R.string.theme_own_colour)) },
        )
    }
    SwatchRow(
        presets = SurfaceTint.presets.map { it.name to it.colour },
        selected = theme.settingsSurface,
        onPick = { onThemeChange(theme.copy(settingsSurface = it)) },
    )
    theme.settingsSurface?.let { chosen ->
        ColourSliders(
            colour = chosen,
            onChange = { onThemeChange(theme.copy(settingsSurface = it)) },
        )
    }

    Text(
        text = stringResource(R.string.theme_settings_text),
        style = MaterialTheme.typography.titleSmall,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = theme.settingsText == null,
            onClick = { onThemeChange(theme.copy(settingsText = null)) },
            label = { Text(stringResource(R.string.theme_own_colour)) },
        )
    }
    SwatchRow(
        presets = ThemeText.presets.map { it.name to it.colour },
        selected = theme.settingsText,
        onPick = { onThemeChange(theme.copy(settingsText = it)) },
    )
    theme.settingsText?.let { chosen ->
        ColourSliders(
            colour = chosen,
            onChange = { onThemeChange(theme.copy(settingsText = it)) },
        )
    }

    Text(
        text = stringResource(R.string.theme_settings_separator),
        style = MaterialTheme.typography.titleSmall,
    )
    Text(
        text = stringResource(R.string.theme_settings_separator_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = theme.separatorColour == null,
            onClick = { onThemeChange(theme.copy(separatorColour = null)) },
            label = { Text(stringResource(R.string.theme_own_colour)) },
        )
    }
    SwatchRow(
        presets = SurfaceTint.presets.map { it.name to it.colour },
        selected = theme.separatorColour,
        onPick = { onThemeChange(theme.copy(separatorColour = it)) },
    )
    theme.separatorColour?.let { chosen ->
        ColourSliders(
            colour = chosen,
            onChange = { onThemeChange(theme.copy(separatorColour = it)) },
        )
    }
}

/** The band at the top and the bottom of the app, which is the frame the list sits in. */
@Composable
internal fun ThemeFrameEditor(
    theme: ThemeSettings,
    onThemeChange: (ThemeSettings) -> Unit,
) {
    Text(
        text = stringResource(R.string.theme_frame_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
        text = stringResource(R.string.theme_frame_surface),
        style = MaterialTheme.typography.titleSmall,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = theme.frameSurface == null,
            onClick = { onThemeChange(theme.copy(frameSurface = null)) },
            label = { Text(stringResource(R.string.theme_own_colour)) },
        )
    }
    SwatchRow(
        presets = SurfaceTint.presets.map { it.name to it.colour },
        selected = theme.frameSurface,
        onPick = { onThemeChange(theme.copy(frameSurface = it)) },
    )
    theme.frameSurface?.let { chosen ->
        ColourSliders(
            colour = chosen,
            onChange = { onThemeChange(theme.copy(frameSurface = it)) },
        )
    }
}

/** The folders' own colour, and the surface of the Tools sheet. */
@Composable
internal fun FoldersToolsSection(
    theme: ThemeSettings,
    onThemeChange: (ThemeSettings) -> Unit,
) {
    Text(
        text = stringResource(R.string.theme_folders_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
        text = stringResource(R.string.theme_folder_colour),
        style = MaterialTheme.typography.titleSmall,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = theme.folderColour == null,
            onClick = { onThemeChange(theme.copy(folderColour = null)) },
            label = { Text(stringResource(R.string.theme_folder_accent)) },
        )
    }
    SwatchRow(
        presets = ThemeAccents.presets.map { it.name to it.seed },
        selected = theme.folderColour,
        onPick = { onThemeChange(theme.copy(folderColour = it)) },
    )
    theme.folderColour?.let { chosen ->
        ColourSliders(
            colour = chosen,
            onChange = { onThemeChange(theme.copy(folderColour = it)) },
        )
    }

    Text(
        text = stringResource(R.string.theme_tools_surface),
        style = MaterialTheme.typography.titleSmall,
    )
    Text(
        text = stringResource(R.string.theme_tools_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = theme.toolsSurface == null,
            onClick = { onThemeChange(theme.copy(toolsSurface = null)) },
            label = { Text(stringResource(R.string.theme_own_colour)) },
        )
    }
    SwatchRow(
        presets = SurfaceTint.presets.map { it.name to it.colour },
        selected = theme.toolsSurface,
        onPick = { onThemeChange(theme.copy(toolsSurface = it)) },
    )
    theme.toolsSurface?.let { chosen ->
        ColourSliders(
            colour = chosen,
            onChange = { onThemeChange(theme.copy(toolsSurface = it)) },
        )
    }
}

/** How a kind of file is named in this screen. */
@Composable
internal fun extensionLabel(extension: String): String =
    if (extension.isEmpty()) {
        stringResource(R.string.icons_no_extension)
    } else {
        stringResource(R.string.icons_every_file, extension)
    }

/** How heavy a weight is called, in the language that is on. */
@Composable
internal fun weightLabel(weight: AppTextWeight): String = when (weight) {
    AppTextWeight.LIGHT -> stringResource(R.string.theme_weight_light)
    AppTextWeight.NORMAL -> stringResource(R.string.theme_weight_normal)
    AppTextWeight.MEDIUM -> stringResource(R.string.theme_weight_medium)
    AppTextWeight.BOLD -> stringResource(R.string.theme_weight_bold)
}

@Composable
internal fun typefaceLabel(face: AppTypeface): String = when (face) {
    AppTypeface.DEFAULT -> stringResource(R.string.theme_typeface_app)
    AppTypeface.SANS -> stringResource(R.string.theme_typeface_sans)
    AppTypeface.SERIF -> stringResource(R.string.theme_typeface_serif)
    AppTypeface.MONO -> stringResource(R.string.theme_typeface_mono)
}

/**
 * The word for a starting colour, in the language the app is speaking.
 *
 * The presets are named in code, in English, and their names are what a screen
 * reader says on a swatch. A name with no word of its own comes back as 0 and the
 * swatch keeps the name it was saved with, rather than showing nothing.
 */
@StringRes
internal fun presetNameRes(name: String): Int = when (name) {
    "Catfe" -> R.string.colour_catfe
    "Forest" -> R.string.colour_forest
    "Ocean" -> R.string.colour_ocean
    "Violet" -> R.string.colour_violet
    "Amber" -> R.string.colour_amber
    "Rose" -> R.string.colour_rose
    "Slate" -> R.string.colour_slate
    "Ink" -> R.string.colour_ink
    "Navy" -> R.string.colour_navy
    "Plum" -> R.string.colour_plum
    "Espresso" -> R.string.colour_espresso
    "Steel" -> R.string.colour_steel
    "Paper" -> R.string.colour_paper
    "Sand" -> R.string.colour_sand
    "Mint" -> R.string.colour_mint
    "Sky" -> R.string.colour_sky
    else -> 0
}

/**
 * The guide, group by group: what a thing is called, and what it does.
 *
 * It reads as prose rather than as switches, because it is the one screen with nothing to
 * change. The words are the same ones the screens use, so a person who reads it here meets
 * the same label on the row above the list.
 */
/**
 * The extras this build carries, and plainly when it carries none.
 *
 * An extra that is not built yet is listed as coming soon rather than hidden: the folder exists
 * so the arrangement is visible, and a list that hid the placeholders would hide the arrangement
 * with them.
 */
@Composable
private fun PluginsSection() {
    val extras = remember { Extras.all() }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (extras.isEmpty()) {
            Text(
                text = stringResource(R.string.extras_none),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }
        extras.forEach { extra ->
            Column {
                Text(extra.title, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = extra.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!extra.available) {
                    Text(
                        text = stringResource(R.string.extras_coming_soon),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

/**
 * The last file another app handed over, and which route claimed it.
 *
 * He reported that opening a file from another app lands him on the ordinary screen as if
 * nothing had happened. Three faults look the same from the outside, so the app writes down
 * what arrived and what it did with it, and this page shows it: he can read it out or send a
 * picture of it. It changes nothing - the routing is exactly as it was.
 */
@Composable
private fun IncomingSection() {
    val context = LocalContext.current
    val trace = remember { com.engemaa.fileflow.app.data.IncomingTrace.read(context) }
    Text(
        text = stringResource(R.string.incoming_intro),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (trace == null) {
        Text(
            text = stringResource(R.string.incoming_none),
            style = MaterialTheme.typography.bodyMedium,
        )
        return
    }
    IncomingLine(stringResource(R.string.incoming_when), trace.at)
    IncomingLine(stringResource(R.string.incoming_action), trace.action)
    IncomingLine(stringResource(R.string.incoming_type), trace.type)
    IncomingLine(
        stringResource(R.string.incoming_data),
        stringResource(if (trace.hasData) R.string.incoming_yes else R.string.incoming_no),
    )
    IncomingLine(stringResource(R.string.incoming_name), trace.name)
    IncomingLine(stringResource(R.string.incoming_route), trace.route)
}

/** One line of the trace: what it is on the left, what it said on the right. */
@Composable
private fun IncomingLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1.4f),
        )
    }
}

@Composable
internal fun GuideSection() {
    // One tab per group, with the picture of the thing it explains beside the word, and the
    // lines of that group under it. It used to be every group stacked in one column, which
    // made the guide a page to scroll rather than a page to look something up in.
    var chosen by rememberSaveable { mutableStateOf(0) }
    val index = chosen.coerceIn(0, Guide.groups.lastIndex)
    Column(modifier = Modifier.fillMaxWidth()) {
        ScrollableTabRow(
            selectedTabIndex = index,
            edgePadding = 0.dp,
            divider = {},
        ) {
            Guide.groups.forEachIndexed { position, group ->
                Tab(
                    selected = position == index,
                    onClick = { chosen = position },
                    text = {
                        Text(
                            text = stringResource(group.title),
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                    },
                    icon = {
                        Icon(
                            imageVector = group.icon,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Guide.groups[index].entries.forEach { entry ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                ) {
                    Text(
                        text = stringResource(entry.title),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = stringResource(entry.body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 8.dp),
    )
}

/**
 * The colours history tags its rows with.
 *
 * One row per kind of change, each with the swatches and the sliders the rest of the theme
 * uses, so a colour is chosen the same way everywhere. They are part of the theme: a theme he
 * keeps carries them, and a backup brings them back.
 */
@Composable
internal fun HistoryColoursSection(
    theme: ThemeSettings,
    onThemeChange: (ThemeSettings) -> Unit,
) {
    Text(
        text = stringResource(R.string.theme_history_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val defaults = com.engemaa.fileflow.feature.browser.pages.HistoryTagColours()
    val rows = listOf(
        Triple(R.string.theme_history_copy, theme.historyCopy, defaults.copy),
        Triple(R.string.theme_history_delete, theme.historyDelete, defaults.delete),
        Triple(R.string.theme_history_move, theme.historyMove, defaults.move),
        Triple(R.string.theme_history_rename, theme.historyRename, defaults.rename),
        Triple(R.string.theme_history_unpacked, theme.historyUnpacked, defaults.unpacked),
        Triple(R.string.theme_history_packed, theme.historyPacked, defaults.packed),
        Triple(R.string.theme_history_other, theme.historyOther, defaults.other),
    )
    rows.forEach { (label, chosen, fallback) ->
        val colour = chosen ?: fallback.toArgb()
        Text(
            text = stringResource(label),
            style = MaterialTheme.typography.titleSmall,
        )
        SwatchRow(
            presets = SurfaceTint.presets.map { it.name to it.colour },
            selected = colour,
            onPick = { picked ->
                onThemeChange(
                    when (label) {
                        R.string.theme_history_copy -> theme.copy(historyCopy = picked)
                        R.string.theme_history_delete -> theme.copy(historyDelete = picked)
                        R.string.theme_history_move -> theme.copy(historyMove = picked)
                        R.string.theme_history_rename -> theme.copy(historyRename = picked)
                        R.string.theme_history_unpacked -> theme.copy(historyUnpacked = picked)
                        R.string.theme_history_packed -> theme.copy(historyPacked = picked)
                        else -> theme.copy(historyOther = picked)
                    },
                )
            },
        )
        ColourSliders(
            colour = colour,
            onChange = { picked ->
                onThemeChange(
                    when (label) {
                        R.string.theme_history_copy -> theme.copy(historyCopy = picked)
                        R.string.theme_history_delete -> theme.copy(historyDelete = picked)
                        R.string.theme_history_move -> theme.copy(historyMove = picked)
                        R.string.theme_history_rename -> theme.copy(historyRename = picked)
                        R.string.theme_history_unpacked -> theme.copy(historyUnpacked = picked)
                        R.string.theme_history_packed -> theme.copy(historyPacked = picked)
                        else -> theme.copy(historyOther = picked)
                    },
                )
            },
        )
    }
}

@Composable
private fun SwatchRow(
    presets: List<Pair<String, Int>>,
    selected: Int?,
    onPick: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        presets.forEach { (name, colour) ->
            val isSelected = selected == colour
            // The name is spoken rather than drawn, so it is spoken in the language
            // the app is in.
            val word = presetNameRes(name)
            val spoken = if (word == 0) name else stringResource(word)
            // The circle is 40dp, the area a finger has to hit is 48dp: the
            // smallest target Android asks for. A swatch sized to its picture was
            // four pixels short of it on every side.
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clickable { onPick(colour) }
                    .semantics { contentDescription = spoken },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(colour))
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            shape = CircleShape,
                        ),
                )
            }
        }
    }
}

/** Red, green and blue for one colour, applied as the sliders move. */
@Composable
private fun ColourSliders(colour: Int, onChange: (Int) -> Unit) {
    val red = (colour shr 16) and 0xFF
    val green = (colour shr 8) and 0xFF
    val blue = colour and 0xFF
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(colour)),
        )
        Column(modifier = Modifier.padding(start = 12.dp)) {
            ColourSlider(stringResource(R.string.theme_red), red) {
                onChange(seedOf(it, green, blue))
            }
            ColourSlider(stringResource(R.string.theme_green), green) {
                onChange(seedOf(red, it, blue))
            }
            ColourSlider(stringResource(R.string.theme_blue), blue) {
                onChange(seedOf(red, green, it))
            }
        }
    }
}

@Composable
private fun ColourSlider(label: String, value: Int, onChange: (Int) -> Unit) {
    // The colour of this slider's own channel at the value it is set to, so the picture
    // beside a slider is that slider's colour and not another one's. He reported the swatch
    // beside a slider disagreeing with it; one swatch for the three channels cannot say which
    // channel a slider is moving, and this one can.
    val channel = Color(0xFF000000.toInt() or (value shl 16) or (value shl 8) or value)
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(channel),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            // A minimum width, not a fixed one: "Green" needs more than 48dp at a
            // large text size, and a fixed width cut the word instead of moving.
            modifier = Modifier.widthIn(min = 48.dp).padding(start = 6.dp),
        )
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt().coerceIn(0, 255)) },
            valueRange = 0f..255f,
            // Weight, not fillMaxWidth: a slider told to fill the whole width next
            // to a label made the row wider than the screen, which put the top of
            // the range, 255, past the right edge where no finger reaches.
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp),
        )
    }
}

private fun seedOf(red: Int, green: Int, blue: Int): Int =
    0xFF000000.toInt() or (red shl 16) or (green shl 8) or blue

/**
 * Chooses a picture to sit behind the interface, or removes it.
 *
 * The picker grants a lasting read permission, so the choice survives a restart
 * instead of turning into a broken link the next time the app opens.
 */
@Composable
internal fun BackgroundPictureSection(
    settings: ThemeSettings,
    onChange: (ThemeSettings) -> Unit,
) {
    val context = LocalContext.current
    val store = remember { BackgroundPictureStore(context) }
    var problem by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            // The picture is copied into the app's own storage, because the
            // address the picker returns is only readable while this screen is
            // alive, which is why a chosen picture used to vanish.
            val saved = store.save(uri)
            if (saved == null) {
                problem = context.getString(R.string.theme_picture_problem)
            } else {
                problem = null
                onChange(settings.copy(backgroundUri = saved))
            }
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        val current = settings.backgroundUri
        if (current != null) {
            BackgroundPreview(uriString = current)
        }
        TextButton(onClick = { picker.launch(arrayOf("image/*")) }) {
            Text(
                stringResource(
                    if (settings.backgroundUri == null) {
                        R.string.theme_picture_choose
                    } else {
                        R.string.theme_picture_change
                    },
                ),
            )
        }
        if (settings.backgroundUri != null) {
            TextButton(
                onClick = {
                    store.clear()
                    problem = null
                    onChange(settings.copy(backgroundUri = null))
                },
            ) {
                Text(stringResource(R.string.theme_picture_remove))
            }
        }
    }

    problem?.let { message ->
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }

    if (settings.backgroundUri != null) {
        Text(
            text = stringResource(R.string.theme_picture_dimming),
            style = MaterialTheme.typography.bodySmall,
        )
        Slider(
            value = settings.backgroundDim,
            onValueChange = { onChange(settings.copy(backgroundDim = it.coerceIn(0f, 1f))) },
            valueRange = 0f..1f,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = stringResource(R.string.theme_picture_dimming_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * A thumbnail of the picture that is in use.
 *
 * It is here so a picture that cannot be read shows up as a plain box with a
 * sentence, in the place where the choice is made, instead of as an app that
 * quietly looks exactly the same as before.
 */
@Composable
private fun BackgroundPreview(uriString: String) {
    val context = LocalContext.current
    var image by remember(uriString) { mutableStateOf<ImageBitmap?>(null) }
    var failed by remember(uriString) { mutableStateOf(false) }

    LaunchedEffect(uriString) {
        val loaded = BackgroundImage.load(
            context = context,
            uriString = uriString,
            targetWidth = BackgroundImage.THUMBNAIL_WIDTH,
        )
        image = loaded
        failed = loaded == null
    }

    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
        contentAlignment = Alignment.Center,
    ) {
        val bitmap = image
        when {
            bitmap != null -> Image(
                bitmap = bitmap,
                contentDescription = stringResource(R.string.theme_picture_chosen),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )

            failed -> Icon(
                imageVector = Icons.Default.BrokenImage,
                contentDescription = stringResource(R.string.theme_picture_broken),
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
internal fun themeModeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.SYSTEM -> stringResource(R.string.theme_mode_system)
    ThemeMode.LIGHT -> stringResource(R.string.theme_mode_light)
    ThemeMode.DARK -> stringResource(R.string.theme_mode_dark)
}

/**
 * Saving a copy of what a wiped phone would take with it, and bringing one back.
 *
 * The two buttons open the system's own save and open dialogs, so the file goes
 * wherever the user points it: this screen never writes to a folder of its own.
 */
@Composable
internal fun BackupSection(
    message: String?,
    onBackup: (Set<AppBackup.Part>) -> Unit,
    onRestore: () -> Unit,
) {
    // Everything is ticked to begin with: the common case is "all of it", and a part
    // he does not want is one tap away.
    var chosen by remember { mutableStateOf(AppBackup.Part.entries.toSet()) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.backup_intro),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AppBackup.Part.entries.forEach { part ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        chosen = if (part in chosen) chosen - part else chosen + part
                    }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = part in chosen, onCheckedChange = { on ->
                    chosen = if (on) chosen + part else chosen - part
                })
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(part.labelRes()),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = stringResource(
                            R.string.backup_holds,
                            stringResource(part.holdsRes()),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Button(
            onClick = { onBackup(chosen) },
            enabled = chosen.isNotEmpty(),
        ) { Text(stringResource(R.string.backup_save)) }
        OutlinedButton(onClick = onRestore) {
            Text(stringResource(R.string.backup_restore))
        }
        message?.let { said ->
            Text(
                text = said,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * The way into the theme editor, and the one thing worth changing without it.
 *
 * The mode is here as well because switching between light and dark is the change he
 * makes most, and it is one tap either way.
 */
@Composable
internal fun ThemeEditorEntry(
    theme: ThemeSettings,
    onOpen: () -> Unit,
    onQuickChange: (ThemeSettings) -> Unit,
) {
    Text(
        text = stringResource(R.string.theme_entry_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(text = stringResource(R.string.theme_mode), style = MaterialTheme.typography.titleSmall)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ThemeMode.entries.forEach { mode ->
            FilterChip(
                selected = theme.mode == mode,
                onClick = { onQuickChange(theme.copy(mode = mode)) },
                label = { Text(themeModeLabel(mode)) },
            )
        }
    }
    Button(onClick = onOpen) { Text(stringResource(R.string.theme_open_editor)) }
}

/**
 * Which tools the Tools page offers.
 *
 * Every tool has a switch and a line saying what it does, so the choice is made with the
 * description in front of him rather than from a name. The last one that is left cannot be
 * switched off: an empty Tools page is not a tool page.
 */
@Composable
private fun ToolsSection(
    shown: List<BrowserTool>,
    onShown: (BrowserTool, Boolean) -> Unit,
) {
    Text(
        text = stringResource(R.string.tools_intro),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    BrowserTool.entries.forEach { tool ->
        val isShown = shown.any { it.id == tool.id }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(tool.title), style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = stringResource(tool.detail),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = isShown, onCheckedChange = { on -> onShown(tool, on) })
        }
    }
}

/**
 * Which lines the side sheet offers.
 *
 * The same shape as the tools' own choice, and the same rule: nothing is deleted, a line
 * switched off is one switch away from coming back.
 */
@Composable
private fun SheetItemsSection(
    shown: List<SheetItem>,
    onShown: (SheetItem, Boolean) -> Unit,
) {
    Text(
        text = stringResource(R.string.sheet_intro),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    SheetItem.entries.forEach { item ->
        val isShown = shown.any { it.id == item.id }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(item.title), style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = stringResource(item.detail),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = isShown, onCheckedChange = { on -> onShown(item, on) })
        }
    }
}

/**
 * Which actions the row above a selection offers.
 *
 * Copy, cut and delete are not switches: a selection without a way to move it or delete it is
 * not a selection, so they stay whatever he turns off, and the section says so rather than
 * showing a switch that would refuse to move.
 */
@Composable
private fun SelectionActionsSection(
    shown: List<SelectionAction>,
    onShown: (SelectionAction, Boolean) -> Unit,
) {
    Text(
        text = stringResource(R.string.selection_intro),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    SelectionAction.entries.forEach { action ->
        val isShown = shown.any { it.id == action.id }
        val kept = action in SelectionAction.ALWAYS
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(action.title), style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = if (kept) {
                        stringResource(R.string.selection_action_kept)
                    } else {
                        stringResource(action.detail)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = isShown,
                onCheckedChange = { on -> onShown(action, on) },
                enabled = !kept,
            )
        }
    }
}

/**
 * Which language the app speaks.
 *
 * Each language is named in itself, so the row he needs is readable whatever the app is
 * currently showing. Arabic turns the whole interface around, so the row says so rather than
 * letting the change arrive as a surprise.
 */
@Composable
private fun LanguageSection(
    language: AppLanguage,
    onChange: (AppLanguage) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AppLanguage.entries.forEach { option ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onChange(option) }
                    .padding(vertical = 12.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = option == language, onClick = { onChange(option) })
                Column(modifier = Modifier.weight(1f).padding(start = 8.dp)) {
                    Text(
                        text = if (option == AppLanguage.SYSTEM) {
                            stringResource(R.string.language_system)
                        } else {
                            option.ownName
                        },
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
        }
    }
}

/** The archive types, as words the app can say in the language it is speaking. */
@StringRes
internal fun ArchiveType.labelRes(): Int = when (this) {
    ArchiveType.ZIP -> R.string.archive_type_zip
    ArchiveType.SEVEN_Z -> R.string.archive_type_seven_z
    ArchiveType.TAR -> R.string.archive_type_tar
}

/** The name of one part of a backup, in the language the app is speaking. */
@StringRes
internal fun AppBackup.Part.labelRes(): Int = when (this) {
    AppBackup.Part.THEMES -> R.string.backup_part_themes
    AppBackup.Part.AUTOMATIONS -> R.string.backup_part_automations
    AppBackup.Part.INDEX_GROUPS -> R.string.backup_part_index_groups
    AppBackup.Part.SERVERS -> R.string.backup_part_servers
    AppBackup.Part.ICONS -> R.string.backup_part_icons
    AppBackup.Part.GENERAL -> R.string.backup_part_general
}

/** What one part of a backup holds, in the language the app is speaking. */
@StringRes
internal fun AppBackup.Part.holdsRes(): Int = when (this) {
    AppBackup.Part.THEMES -> R.string.backup_holds_themes
    AppBackup.Part.AUTOMATIONS -> R.string.backup_holds_automations
    AppBackup.Part.INDEX_GROUPS -> R.string.backup_holds_index_groups
    AppBackup.Part.SERVERS -> R.string.backup_holds_servers
    AppBackup.Part.ICONS -> R.string.backup_holds_icons
    AppBackup.Part.GENERAL -> R.string.backup_holds_general
}

/**
 * What a file holds, in the language the app is speaking.
 *
 * It takes a Context rather than being a composable because the message is made when a
 * file is opened, in a coroutine, and only then shown.
 */
internal fun AppBackup.Held.describe(context: Context): String = when (this) {
    AppBackup.Held.Unreadable -> context.getString(R.string.backup_unreadable)
    AppBackup.Held.Empty -> context.getString(R.string.backup_empty)
    is AppBackup.Held.Parts -> context.getString(
        R.string.backup_holds_list,
        parts.joinToString(context.getString(R.string.backup_list_separator)) {
            context.getString(it.labelRes())
        },
    )
}

/** What a restore did, in the language the app is speaking. */
internal fun AppBackup.RestoreResult.describe(context: Context): String {
    if (refused) return context.getString(R.string.restore_refused)
    val names = written.joinToString(context.getString(R.string.backup_list_separator)) {
        context.getString(it.labelRes())
    }
    // A count of one is not the same word as a count of three, and Arabic has more
    // shapes of it than that, so the counts come from the plural resources.
    val counts = buildList {
        if (rules > 0) {
            add(context.resources.getQuantityString(R.plurals.backup_rules, rules, rules))
        }
        if (groups > 0) {
            add(
                context.resources.getQuantityString(
                    R.plurals.backup_index_groups,
                    groups,
                    groups,
                ),
            )
        }
    }
    return if (counts.isEmpty()) {
        context.getString(R.string.restore_done_reopen, names)
    } else {
        context.getString(
            R.string.restore_done_counts_reopen,
            names,
            counts.joinToString(context.getString(R.string.backup_and)),
        )
    }
}

/** What happens inside an archive when two entries want one name. */
@StringRes
internal fun ExistingNameChoice.labelRes(): Int = when (this) {
    ExistingNameChoice.ASK -> R.string.archive_conflict_ask
    ExistingNameChoice.REPLACE_ALL -> R.string.archive_conflict_replace
    ExistingNameChoice.SKIP_ALL -> R.string.archive_conflict_skip
    ExistingNameChoice.RENAME_ALL -> R.string.archive_conflict_keep_both
}

/**
 * The diagnostics drawer, under the version number.
 *
 * Four lines, plainly drawn: what went wrong lately, what another app handed over, which extras
 * this build has not finished, and where the code lives. It is a drawer and not a section, so it
 * is not in the list and nobody meets it by accident.
 */
@Composable
private fun DeveloperDrawer(
    onSection: (SettingsSection) -> Unit,
    onLastErrors: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val extras = remember { com.engemaa.fileflow.app.extras.Extras.all() }
    val unfinished = extras.filterNot { it.available }
    var showUnfinished by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.developer_options),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
        DeveloperRow(stringResource(R.string.developer_last_errors), onLastErrors)
        DeveloperRow(
            label = stringResource(R.string.developer_incoming),
            onClick = { onSection(SettingsSection.INCOMING) },
        )
        DeveloperRow(
            label = stringResource(R.string.developer_unfinished_extras, unfinished.size),
            onClick = { showUnfinished = !showUnfinished },
        )
        if (showUnfinished) {
            if (unfinished.isEmpty()) {
                Text(
                    text = stringResource(R.string.developer_unfinished_none),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                )
            } else {
                unfinished.forEach { extra ->
                    Text(
                        text = extra.title + " - " + extra.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                    )
                }
            }
        }
        DeveloperRow(
            label = stringResource(R.string.developer_repository),
            onClick = {
                runCatching {
                    context.startActivity(
                        android.content.Intent(
                            android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse("https://github.com/Engemaa-png/BI-file-manager"),
                        ),
                    )
                }
            },
        )
    }
}

@Composable
private fun DeveloperRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * What the app wrote down when it stopped, for somebody who was asked to send it on.
 *
 * It is the crash screen the next launch already shows, opened on demand: the same trace, the
 * same Copy button, no second way of saying the same thing.
 */
@Composable
private fun LastErrorsPage(onClose: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val trace = remember { com.engemaa.fileflow.app.screens.CrashLog.read(context) }
    if (trace.isNullOrBlank()) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.developer_no_errors),
                    style = MaterialTheme.typography.bodyMedium,
                )
                TextButton(onClick = onClose) {
                    Text(stringResource(R.string.settings_close))
                }
            }
        }
    } else {
        CrashScreen(trace = trace, onDismiss = onClose)
    }
}

