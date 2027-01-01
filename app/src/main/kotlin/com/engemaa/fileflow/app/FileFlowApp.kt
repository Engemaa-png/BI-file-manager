package com.engemaa.fileflow.app

import android.net.Uri
import android.os.Environment
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.engemaa.fileflow.core.model.JournalState
import com.engemaa.fileflow.core.model.RecoveryChoice
import com.engemaa.fileflow.core.model.RecoveryRules
import com.engemaa.fileflow.core.model.RepeatRequest
import com.engemaa.fileflow.core.storage.StorageRoot
import com.engemaa.fileflow.core.storage.android.SafRootStore
import com.engemaa.fileflow.core.storage.android.SafStorageProvider
import com.engemaa.fileflow.core.storage.filesystem.AllFilesAccess
import com.engemaa.fileflow.core.storage.filesystem.FileSystemStorageProvider
import com.engemaa.fileflow.core.storage.filesystem.StorageLocations
import com.engemaa.fileflow.app.automation.AutomationReconcile
import com.engemaa.fileflow.app.automation.AutomationReportSync
import com.engemaa.fileflow.app.automation.AutomationRuleStore
import com.engemaa.fileflow.app.automation.AutomationWatchService
import com.engemaa.fileflow.app.automation.ReportScheduleStore
import com.engemaa.fileflow.app.data.AccessHintStore
import com.engemaa.fileflow.app.data.BinPolicyStore
import com.engemaa.fileflow.app.data.BinStore
import com.engemaa.fileflow.app.data.CollectionStore
import com.engemaa.fileflow.app.data.FavouritesStore
import com.engemaa.fileflow.app.data.HiddenFilesStore
import com.engemaa.fileflow.app.data.IconPictureFiles
import com.engemaa.fileflow.app.data.IconStore
import com.engemaa.fileflow.app.data.JournalStore
import com.engemaa.fileflow.app.data.LastFolderStore
import com.engemaa.fileflow.app.data.ManualOrderStore
import com.engemaa.fileflow.app.data.OperationHistoryStore
import com.engemaa.fileflow.app.data.SearchIndexStore
import com.engemaa.fileflow.app.data.SortStore
import com.engemaa.fileflow.app.data.TagStore
import com.engemaa.fileflow.app.data.ViewModeStore
import com.engemaa.fileflow.app.screens.AccessScreen
import com.engemaa.fileflow.app.screens.RecoveryDialog
import com.engemaa.fileflow.app.screens.RevokedAccessScreen
import com.engemaa.fileflow.app.services.ProviderBinBridge
import com.engemaa.fileflow.app.services.SearchIndexBridge
import com.engemaa.fileflow.app.sftp.HostKeyTrust
import com.engemaa.fileflow.app.sftp.PhoneNetwork
import com.engemaa.fileflow.app.sftp.SftpAuth
import com.engemaa.fileflow.app.sftp.SftpConnection
import com.engemaa.fileflow.app.sftp.SftpConnectionStore
import com.engemaa.fileflow.app.sftp.SftpCredentials
import com.engemaa.fileflow.app.sftp.SftpExitBar
import com.engemaa.fileflow.app.sftp.SftpNoPasswordScreen
import com.engemaa.fileflow.app.sftp.SftpOfflineScreen
import com.engemaa.fileflow.app.sftp.SftpPaths
import com.engemaa.fileflow.app.sftp.SftpStorageProvider
import com.engemaa.fileflow.feature.browser.ports.IncomingArchive

/**
 * The app shell.
 *
 * Two access modes, chosen by what Android actually allows:
 * - All files access: browse internal storage and the SD card directly.
 * - Folder access: browse the one folder the user granted with the system
 *   picker, which is the fallback when All files access is refused.
 *
 * The mode is re-checked whenever the app returns to the foreground, because
 * the permission is switched on in a separate settings screen.
 */
@Composable
fun FileFlowApp(
    theme: ThemeSettings,
    /** The language the app speaks, and where a new choice goes. */
    language: AppLanguage = AppLanguage.SYSTEM,
    onLanguageChange: (AppLanguage) -> Unit = {},
    onThemeChange: (ThemeSettings) -> Unit,
    /** Shows a theme that is not saved yet, or clears it with null. */
    onThemePreview: (ThemeSettings?) -> Unit = {},
    /** The theme being previewed, so a screen that colours itself wears it too. */
    previewTheme: ThemeSettings? = null,
    incomingArchive: Uri? = null,
    onIncomingArchiveDismissed: () -> Unit = {},
    /** A text file another app asked Catfe to open, and the signal that it is closed. */
    incomingText: Uri? = null,
    onIncomingTextDismissed: () -> Unit = {},
    /**
     * A file another app handed over that the app cannot show, by name.
     *
     * He asked for the app to accept any file and deal with it as it is. Saying "I cannot
     * open this kind" is part of dealing with it: the other choice is a screen that looks
     * like nothing happened, which is what he reported for months.
     */
    incomingUnknown: String? = null,
    onIncomingUnknownDismissed: () -> Unit = {},
    /** A run a notification named, to be opened once the app is up. */
    openAutomationRun: String? = null,
    /** The place a launcher shortcut asked for, opened once and then cleared. */
    openPanel: ShortcutTarget? = null,
    onPanelOpened: () -> Unit = {},
    onAutomationRunOpened: () -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val rootStore = remember { SafRootStore(context) }
    val favouritesStore = remember { FavouritesStore(context) }
    val manualOrderStore = remember { ManualOrderStore(context) }
    val accessHintStore = remember { AccessHintStore(context) }
    val iconStore = remember { IconStore(context) }
    val tagStore = remember { TagStore(context) }
    val collectionStore = remember { CollectionStore(context) }
    val historyStore = remember { OperationHistoryStore(context) }
    val sortStore = remember { SortStore(context) }
    val lastFolderStore = remember { LastFolderStore(context) }
    val viewModeStore = remember { ViewModeStore(context) }
    val hiddenFilesStore = remember { HiddenFilesStore(context) }
    val journalStore = remember { JournalStore(context) }
    // One bin for the whole app: the index in SQLite, the files under the app's
    // own storage. The sweep runs on every launch, because a period that only
    // takes effect while the app is open is not a period.
    val binStore = remember { BinStore(context) }
    val binPolicies = remember { BinPolicyStore(context) }
    val binBridge = remember(binStore, binPolicies) { ProviderBinBridge(binStore, binPolicies) }
    // One search index for the whole app: the table and the build behind it.
    val searchIndexStore = remember { SearchIndexStore(context) }
    val indexBridge = remember(searchIndexStore) { SearchIndexBridge(searchIndexStore) }
    remember(binBridge) {
        binBridge.sweep()
        true
    }
    // The startup scan: quiet when there is nothing to say, which is the usual
    // case. It reads the journal before any screen has drawn, so an interrupted
    // operation is explained at the first moment the app is open.
    // Retention: finished entries are trimmed to the newest fifty on every
    // launch, and an entry whose outcome is unknown is never trimmed, because it
    // is the only record of what happened.
    remember {
        journalStore.prune(keep = 50)
        // Icon pictures nobody points at any more are copies the app made and
        // can remove; without this they would pile up for the life of the app.
        IconPictureFiles.prune(context, iconStore.overrides())
        true
    }
    // A Settings section asked for from the server screen: "Disconnect" lands on the list of
    // servers, which is where he would go to connect again.
    var settingsSectionAsked by remember { mutableStateOf<String?>(null) }
    var openOperations by remember {
        mutableStateOf(journalStore.open())
    }
    // An operation he asked the notice to finish. It is handed to the browser screen, which
    // owns the engine that can carry it out.
    var repeatRequest by remember { mutableStateOf<RepeatRequest?>(null) }
    val recoveryNotices = remember(openOperations) {
        val now = System.currentTimeMillis()
        openOperations.mapNotNull { RecoveryRules.noticeFor(it, now) }
    }

    var allFilesGranted by remember { mutableStateOf(AllFilesAccess.isGranted(context)) }
    var savedRoots by remember { mutableStateOf(rootStore.roots()) }
    var activeSavedRootId by remember { mutableStateOf(rootStore.lastUsedRootId()) }
    var folderModeChosen by remember { mutableStateOf(false) }
    var offerAllFiles by remember { mutableStateOf(accessHintStore.shouldOffer()) }
    // A saved folder whose permission Android no longer holds. Tracked apart
    // from the rest, because it needs a different sentence and a different offer.
    var revokedRoot by remember { mutableStateOf<StorageRoot?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                allFilesGranted = AllFilesAccess.isGranted(context)
                val granted = rootStore.grantedRoots()
                val wanted = rootStore.lastUsedRootId()
                revokedRoot = rootStore.roots().firstOrNull { root ->
                    root.id == wanted && granted.none { it.id == root.id }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val deviceRoots = remember(allFilesGranted) {
        if (allFilesGranted) StorageLocations.roots(context) else emptyList()
    }
    var activeDeviceRootId by remember(allFilesGranted) {
        mutableStateOf(deviceRoots.firstOrNull()?.id)
    }

    // The automation rules live in one place and both hosts edit the same list.
    val automationStore = remember { AutomationRuleStore(context) }
    val sftpStore = remember { SftpConnectionStore(context) }
    // The server being looked at, if any. Its id and the visit number survive
    // the screen being rebuilt, so turning the phone does not throw him out
    // of the server he was browsing; the connection itself is read back from
    // the store then, as it was saved.
    var browsingSftpId by rememberSaveable { mutableStateOf<String?>(null) }
    var browsingSftpSession by rememberSaveable { mutableStateOf(0) }
    var sftpOfflineOverride by rememberSaveable { mutableStateOf(false) }
    var browsingSftp by remember {
        mutableStateOf(browsingSftpId?.let { sftpStore.find(it) })
    }

    /** Opens a server as a fresh visit: its own browser, its start folder. */
    fun browseSftp(connection: SftpConnection) {
        browsingSftpSession++
        sftpOfflineOverride = false
        browsingSftpId = connection.id
        browsingSftp = connection
    }

    fun leaveSftp() {
        browsingSftp = null
        browsingSftpId = null
        sftpOfflineOverride = false
    }
    var automationRules by remember { mutableStateOf(automationStore.read()) }

    val pickFolder = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            val root = rootStore.save(uri)
            savedRoots = rootStore.roots()
            rootStore.setLastUsedRootId(root.id)
            activeSavedRootId = root.id
            folderModeChosen = true
            revokedRoot = null
        }
    }

    val requestLegacyStorage = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        allFilesGranted = AllFilesAccess.isGranted(context)
    }

    val askForAllFiles: () -> Unit = {
        if (AllFilesAccess.needsRuntimeRequest()) {
            requestLegacyStorage.launch(AllFilesAccess.runtimePermissions())
        } else {
            AllFilesAccess.openSettings(context)
        }
    }

    val deviceRoot = deviceRoots.firstOrNull { it.id == activeDeviceRootId }
    // Two folders fit side by side from a small tablet up. Below that the browser
    // stays one pane, exactly as it is on a phone.
    val wideEnough = LocalConfiguration.current.screenWidthDp >= 600
    val savedRoot = savedRoots.firstOrNull { it.id == activeSavedRootId }

    val lost = revokedRoot

    // The folder watch runs only while a rule needs it, and stops as soon as none
    // does, so nothing is left running for no reason.
    LaunchedEffect(automationRules) {
        val wanted = automationRules.any { rule ->
            rule.enabled && rule.trigger == com.engemaa.fileflow.core.automation.AutomationTrigger.OnFolderChange
        }
        if (wanted) AutomationWatchService.start(context) else AutomationWatchService.stop(context)
        AutomationReconcile.sync(context, automationRules)
        // The scheduled summary keeps itself in step: switched off means no work waiting.
        AutomationReportSync.sync(context, ReportScheduleStore(context).read())
    }

    // An archive opened from another app: the app is registered for zip and 7z, so
    // this is what that registration is for. Nothing is copied and nothing is
    // unpacked; the contents are listed.
    incomingArchive?.let { uri ->
        com.engemaa.fileflow.feature.browser.ports.IncomingArchive(
            uri = uri,
            onDismiss = onIncomingArchiveDismissed,
            // A RAR opened from another app is listed through the same door the browser
            // uses, so the page and the app agree about what a RAR is.
            rarBridge = com.engemaa.fileflow.app.extras.RarExtras.bridge(),
        )
    }

    // A text file opened from another app: the same page the browser opens a txt or md in,
    // reading and writing through the permission that came with it.
    incomingText?.let { uri ->
        com.engemaa.fileflow.app.screens.IncomingText(uri = uri, onDismiss = onIncomingTextDismissed)
    }

    // A file the app was handed and cannot show. It says which file and why, rather than
    // leaving him on the ordinary screen wondering whether his tap did anything.
    incomingUnknown?.let { name ->
        AlertDialog(
            onDismissRequest = onIncomingUnknownDismissed,
            title = { Text(stringResource(R.string.incoming_unknown_title)) },
            text = {
                Text(stringResource(R.string.incoming_unknown_body, name))
            },
            confirmButton = {
                TextButton(onClick = onIncomingUnknownDismissed) {
                    Text(stringResource(R.string.incoming_unknown_close))
                }
            },
        )
    }

    // Back from the root of a server returns to the list it was opened from.
    BackHandler(enabled = browsingSftp != null) { leaveSftp() }

    /**
     * Whether a saved server has what it needs to sign in.
     *
     * A connection whose password or key was never saved is not offered as a place to
     * carry a file to: the picker would be promising something it cannot do.
     */
    fun canSignIn(connection: com.engemaa.fileflow.app.sftp.SftpConnection): Boolean =
        if (connection.auth == com.engemaa.fileflow.app.sftp.SftpAuth.KEY) {
            sftpStore.hasKey(connection.id)
        } else {
            sftpStore.hasPassword(connection.id)
        }

    /** Opens one saved server, the same way the server's own screen does. */
    fun providerFor(
        connection: com.engemaa.fileflow.app.sftp.SftpConnection,
    ): com.engemaa.fileflow.app.sftp.SftpStorageProvider? {
        val credentials = if (connection.auth == com.engemaa.fileflow.app.sftp.SftpAuth.KEY) {
            com.engemaa.fileflow.app.sftp.SftpCredentials(
                keyText = sftpStore.keyText(connection.id),
                keyPassphrase = sftpStore.keyPassphrase(connection.id),
            )
        } else {
            com.engemaa.fileflow.app.sftp.SftpCredentials(
                password = sftpStore.password(connection.id),
            )
        }
        if (!credentials.usable) return null
        return com.engemaa.fileflow.app.sftp.SftpStorageProvider(
            host = connection.host,
            port = connection.port,
            user = connection.user,
            credentials = credentials,
            trust = object : com.engemaa.fileflow.app.sftp.HostKeyTrust {
                override fun remembered(): String? =
                    sftpStore.find(connection.id)?.fingerprint

                override fun accept(fingerprint: String, replacing: String?): Boolean =
                    sftpStore.rememberFingerprint(connection.id, fingerprint, replacing)
            },
            // Only a sign-in that worked dates the connection: an attempt that never got
            // in is not a use.
            onOpened = { sftpStore.markUsed(connection.id) },
            connectionId = connection.id,
        )
    }

    /** The servers a file can be carried to from the phone, in the order he saved them. */
    val sftpTargets: () -> List<com.engemaa.fileflow.app.sftp.SftpConnection> = {
        sftpStore.all().filter { connection -> canSignIn(connection) }
    }

    val sftpConnection = browsingSftp
    // Bumped by "Try again", so the network is asked again rather than remembered.
    var networkCheck by remember { mutableStateOf(0) }
    if (sftpConnection != null) {
        val online = remember(sftpConnection.id, networkCheck) {
            com.engemaa.fileflow.app.sftp.PhoneNetwork.isOnline(context)
        }
        if (!online && !sftpOfflineOverride) {
            SftpOfflineScreen(
                name = sftpConnection.name,
                onRetry = { networkCheck++ },
                onTryAnyway = { sftpOfflineOverride = true },
                onBack = { leaveSftp() },
            )
            return
        }
        val provider = remember(sftpConnection.id, browsingSftpSession) {
            providerFor(sftpConnection)
        }
        DisposableEffect(provider) {
            onDispose { provider?.close() }
        }
        if (provider == null) {
            SftpNoPasswordScreen(
                name = sftpConnection.name,
                onBack = { leaveSftp() },
                onSettings = {
                    leaveSftp()
                    settingsSectionAsked = "SFTP"
                },
            )
        } else {
            BrowserHost(
                repeatRequest = repeatRequest,
                onRepeatHandled = { repeatRequest = null },
                language = language,
                onLanguageChange = onLanguageChange,
                root = StorageRoot(
                    id = com.engemaa.fileflow.app.sftp.SftpPaths.ROOT,
                    displayName = sftpConnection.name,
                    // This server is its own place, apart from every other
                    // saved server, in the browser and in everything keyed
                    // by place.
                    providerId = provider.providerId,
                ),
                provider = provider,
                // One visit, one browser: opening another server, or this
                // one again, never resumes the last visit's folder, search
                // or - worst - its provider and credentials.
                paneKey = "sftp:" + sftpConnection.id + ":" + browsingSftpSession,
                sftpConnections = sftpStore,
                onBrowseSftp = { connection -> browseSftp(connection) },
                theme = theme,
                onThemeChange = onThemeChange,
                onThemePreview = onThemePreview,
                previewTheme = previewTheme,
                startFolderId = sftpConnection.startPath.takeIf { it.isNotBlank() },
                phoneTransfer = true,
                hiddenFiles = hiddenFilesStore,
                history = historyStore,
                historySettings = historyStore,
                footer = { busy ->
                    SftpExitBar(
                        enabled = !busy,
                        onInternalStorage = { leaveSftp() },
                        onDisconnect = {
                            // Cutting the connection is its own act, and it lands on the list
                            // of servers rather than on his files: that is where he would go
                            // to connect again.
                            provider.close()
                            leaveSftp()
                            settingsSectionAsked = "SFTP"
                        },
                    )
                },
            )
        }
        return
    }

    when {
        lost != null -> RevokedAccessScreen(
            folderName = lost.displayName,
            onChooseAgain = { pickFolder.launch(null) },
            onForget = {
                rootStore.forget(lost)
                savedRoots = rootStore.roots()
                activeSavedRootId = rootStore.lastUsedRootId()
                revokedRoot = null
            },
            onUseAllFiles = if (allFilesGranted) {
                { folderModeChosen = false; revokedRoot = null }
            } else {
                null
            },
        )

        allFilesGranted && !folderModeChosen && deviceRoot != null -> {
            val root0 = deviceRoot
            val fsProvider = remember(root0.id) {
                FileSystemStorageProvider(
                    context = context,
                    shareAuthority = context.packageName + ".files",
                )
            }
            // Two panes are two browsers, each on its own folder, so each one reports
            // where it is and is offered the other one as a place to copy into.
            var leftId by remember { mutableStateOf<String?>(null) }
            var leftName by remember { mutableStateOf("") }
            var rightId by remember { mutableStateOf<String?>(null) }
            var rightName by remember { mutableStateOf("") }
            val pane: @Composable (String?, CarryTarget?, (String, String) -> Unit) -> Unit =
                { key, carry, report ->
                    BrowserHost(
                repeatRequest = repeatRequest,
                onRepeatHandled = { repeatRequest = null },
                language = language,
                onLanguageChange = onLanguageChange,
                root = deviceRoot,
                automationRules = automationRules,
                onAutomationRules = { rules -> automationStore.write(rules); automationRules = rules },
                automationCopyMemory = automationStore,
                automationLastRun = automationStore,
                sftpConnections = sftpStore,
                onBrowseSftp = { connection -> browseSftp(connection) },
                sftpTargets = sftpTargets,
                sftpProvider = { connection -> providerFor(connection) },
                bin = binBridge,
                index = indexBridge,
                indexStore = searchIndexStore,
                provider = fsProvider,
                rootOptions = deviceRoots,
                onSelectRoot = { activeDeviceRootId = it.id },
                onSwitchAccess = if (savedRoots.isEmpty()) {
                    null
                } else {
                    { folderModeChosen = true }
                },
                switchAccessLabel = stringResource(R.string.sheet_use_single_folder),
                shortcuts = if (deviceRoot.id == Environment.getExternalStorageDirectory()?.absolutePath) {
                    StorageLocations.shortcuts()
                } else {
                    emptyList()
                },
                favourites = favouritesStore,
                manualOrder = manualOrderStore,
                icons = iconStore,
                tags = tagStore,
                collections = collectionStore,
                history = historyStore,
                historySettings = historyStore,
                sort = sortStore,
                lastFolder = lastFolderStore,
                viewMode = viewModeStore,
                hiddenFiles = hiddenFilesStore,
                journal = journalStore,
                theme = theme,
                onThemeChange = onThemeChange,
                onThemePreview = onThemePreview,
                openAutomationRun = openAutomationRun,
                onAutomationRunOpened = onAutomationRunOpened,
                openPanel = openPanel,
                onPanelOpened = onPanelOpened,
                startSettingsSection = settingsSectionAsked,
                onSettingsSectionOpened = { settingsSectionAsked = null },
                    paneKey = key,
                    carryTarget = carry,
                    onFolderChanged = report,
                )
            }
            if (wideEnough) {
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.weight(1f)) {
                        pane(
                            "left",
                            CarryTarget(
                                provider = fsProvider,
                                folderId = rightId ?: root0.id,
                                name = rightName.ifBlank { root0.displayName },
                            ),
                        ) { id, name -> leftId = id; leftName = name }
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        pane(
                            "right",
                            CarryTarget(
                                provider = fsProvider,
                                folderId = leftId ?: root0.id,
                                name = leftName.ifBlank { root0.displayName },
                            ),
                        ) { id, name -> rightId = id; rightName = name }
                    }
                }
            } else {
                pane(null, null) { _, _ -> }
            }
        }

        savedRoot != null -> BrowserHost(
            repeatRequest = repeatRequest,
            onRepeatHandled = { repeatRequest = null },
            language = language,
            onLanguageChange = onLanguageChange,
            root = savedRoot,
            automationRules = automationRules,
            onAutomationRules = { rules -> automationStore.write(rules); automationRules = rules },
            automationCopyMemory = automationStore,
            automationLastRun = automationStore,
            sftpConnections = sftpStore,
            onBrowseSftp = { connection -> browseSftp(connection) },
            sftpTargets = sftpTargets,
            sftpProvider = { connection -> providerFor(connection) },
            bin = binBridge,
            index = indexBridge,
            indexStore = searchIndexStore,
            provider = SafStorageProvider(context, Uri.parse(savedRoot.id)),
            rootOptions = savedRoots,
            onSelectRoot = { root ->
                rootStore.setLastUsedRootId(root.id)
                activeSavedRootId = root.id
            },
            onSwitchAccess = if (allFilesGranted && deviceRoots.isNotEmpty()) {
                { folderModeChosen = false }
            } else {
                null
            },
            switchAccessLabel = stringResource(R.string.sheet_use_all_files),
            onRequestAllFiles = if (allFilesGranted) null else askForAllFiles,
            offerAllFiles = !allFilesGranted && offerAllFiles,
            onOpenAccessSettings = {
                accessHintStore.markOffered()
                offerAllFiles = false
                askForAllFiles()
            },
            onDismissAccessOffer = {
                accessHintStore.markOffered()
                offerAllFiles = false
            },
            favourites = favouritesStore,
            manualOrder = manualOrderStore,
            icons = iconStore,
            tags = tagStore,
            collections = collectionStore,
            history = historyStore,
            historySettings = historyStore,
            sort = sortStore,
            lastFolder = lastFolderStore,
            viewMode = viewModeStore,
            hiddenFiles = hiddenFilesStore,
            journal = journalStore,
            theme = theme,
            onThemeChange = onThemeChange,
            onThemePreview = onThemePreview,
            openAutomationRun = openAutomationRun,
            onAutomationRunOpened = onAutomationRunOpened,
            openPanel = openPanel,
            onPanelOpened = onPanelOpened,
            startSettingsSection = settingsSectionAsked,
            onSettingsSectionOpened = { settingsSectionAsked = null },
        )

        else -> AccessScreen(
            allFilesGranted = allFilesGranted,
            onGrantAllFiles = askForAllFiles,
            onChooseFolder = { pickFolder.launch(null) },
            savedRoots = savedRoots,
            onOpenRoot = { root: StorageRoot ->
                rootStore.setLastUsedRootId(root.id)
                activeSavedRootId = root.id
            },
            onForgetRoot = { root: StorageRoot ->
                rootStore.forget(root)
                savedRoots = rootStore.roots()
            },
        )
    }

    recoveryNotices.firstOrNull()?.let { notice ->
        RecoveryDialog(
            notice = notice,
            onChoice = { choice ->
                val entry = openOperations.firstOrNull { it.id == notice.entryId }
                // Finishing is a new run with its own journal entry, so the notice that
                // asked for it is closed here: it has been answered.
                if (choice == RecoveryChoice.TRY_AGAIN) {
                    repeatRequest = entry?.repeat
                }
                if (entry != null) {
                    // Closing the notice does not claim success: an operation
                    // that stopped halfway is recorded as partly done, and a
                    // dismissed one stays in the history.
                    val state = when {
                        entry.completed > 0 -> JournalState.PARTIALLY_SUCCEEDED
                        else -> JournalState.FAILED
                    }
                    journalStore.finish(
                        id = entry.id,
                        state = state,
                        completed = entry.completed,
                        failed = entry.failed,
                        lastMessage = when (choice) {
                            RecoveryChoice.KEEP_PARTIAL -> "Kept what finished"
                            RecoveryChoice.TRY_AGAIN -> "Finishing it"
                            else -> "Dismissed"
                        },
                    )
                }
                openOperations = journalStore.open()
            },
        )
    }
}
