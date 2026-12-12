package com.engemaa.fileflow.app

import android.net.Uri
import android.os.Environment
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.engemaa.fileflow.core.storage.StorageRoot
import com.engemaa.fileflow.core.storage.android.SafRootStore
import com.engemaa.fileflow.core.storage.android.SafStorageProvider
import com.engemaa.fileflow.core.storage.filesystem.AllFilesAccess
import com.engemaa.fileflow.core.storage.filesystem.FileSystemStorageProvider
import com.engemaa.fileflow.core.storage.filesystem.StorageLocations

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
    onThemeChange: (ThemeSettings) -> Unit,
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
    val savedRoot = savedRoots.firstOrNull { it.id == activeSavedRootId }

    val lost = revokedRoot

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

        allFilesGranted && !folderModeChosen && deviceRoot != null -> BrowserHost(
            root = deviceRoot,
            provider = FileSystemStorageProvider(
                context = context,
                shareAuthority = context.packageName + ".files",
            ),
            rootOptions = deviceRoots,
            onSelectRoot = { activeDeviceRootId = it.id },
            onSwitchAccess = if (savedRoots.isEmpty()) {
                null
            } else {
                { folderModeChosen = true }
            },
            switchAccessLabel = "Use a single folder instead",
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
            sort = sortStore,
            lastFolder = lastFolderStore,
            viewMode = viewModeStore,
            theme = theme,
            onThemeChange = onThemeChange,
        )

        savedRoot != null -> BrowserHost(
            root = savedRoot,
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
            switchAccessLabel = "Use all files access",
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
            sort = sortStore,
            lastFolder = lastFolderStore,
            viewMode = viewModeStore,
            theme = theme,
            onThemeChange = onThemeChange,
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
}
