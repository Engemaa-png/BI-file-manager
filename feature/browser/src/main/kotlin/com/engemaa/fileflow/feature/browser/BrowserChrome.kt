package com.engemaa.fileflow.feature.browser

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.runtime.CompositionLocalProvider
import com.engemaa.fileflow.feature.browser.list.SortMenu
import com.engemaa.fileflow.feature.browser.search.PathEntry
import com.engemaa.fileflow.feature.browser.ports.SelectionAction

/** Height of the one row of controls above the path, kept small on purpose. */
private val ControlRowHeight = 56.dp

/**
 * The one row above the path.
 *
 * A round search button sits at the leading end, with the controls for this
 * folder beside it. With something selected the row turns into the selection:
 * the count and a way out at the leading end, the actions at the far end, which
 * is the opposite end from the search button. Those actions scroll sideways
 * rather than wrapping, so no action can be pushed off the row on a narrow
 * screen.
 */
@Composable
internal fun BrowserControls(
    state: BrowserUiState,
    actions: BrowserActions,
    searchOpen: Boolean,
    onSearchOpenChange: (Boolean) -> Unit,
    /**
     * The name of the place the search would look in, already in the language that is on.
     *
     * It cannot be read off the state: the top of internal storage is stored under the name
     * the provider gave it, and the screen is what turns that into the words he reads.
     */
    placeName: String = state.currentName,
    /** Whether the field should take the focus and the keyboard as it appears. */
    focusSearch: Boolean = false,
    onSearchFocused: () -> Unit = {},
    onOpenSheet: () -> Unit,
    onCreateArchive: () -> Unit,
    /** Asked before a selection is deleted, when the screen wants a question first. */
    onDelete: ((List<com.engemaa.fileflow.core.model.StorageFile>) -> Unit)? = null,
    /** Which actions the selection row offers; copy, cut and delete are always in it. */
    selectionShown: Set<String> = SelectionAction.ALWAYS_IDS,
) {
    if (state.selectionMode) {
        SelectionRow(
            state = state,
            actions = actions,
            onCreateArchive = onCreateArchive,
            onDelete = onDelete,
            selectionShown = selectionShown,
        )
        return
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            // A minimum rather than a fixed height: the search field and the
            // buttons grow with the font, and a row pinned to 56dp cut them off
            // at the top and the bottom instead of making room.
            .heightIn(min = ControlRowHeight)
            .padding(start = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (searchOpen) {
            val focusRequester = remember { FocusRequester() }
            val keyboard = LocalSoftwareKeyboardController.current
            LaunchedEffect(focusSearch) {
                if (focusSearch) {
                    focusRequester.requestFocus()
                    keyboard?.show()
                    onSearchFocused()
                }
            }
            // A path is read left to right even on a right-to-left screen: "/DCIM" drawn in an
            // Arabic paragraph puts the slash at the end, which is a different path. The field
            // keeps the screen's direction for a search, where the words are his own language.
            val typingAPath = PathEntry.looksLikeAPath(state.searchQuery)
            val direction = if (typingAPath) LayoutDirection.Ltr else LocalLayoutDirection.current
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = actions.updateSearchQuery,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester),
                singleLine = true,
                placeholder = {
                    // One field for both: a word looks, and a path goes. Saying so is the
                    // difference between a field he can use for a path and one he has to guess at.
                    Text(
                        text = stringResource(R.string.chrome_search_or_path, placeName),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { actions.submitTypedPath() }),
            )
            }
            IconButton(onClick = { onSearchOpenChange(false) }) {
                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.chrome_close_search))
            }
            StopButton(state = state, actions = actions)
            // The way into the places and settings stays in the row while
            // searching too: a search is exactly when a jump to another place is
            // wanted, and a control that vanishes is a control that is missed.
            IconButton(onClick = onOpenSheet) {
                MenuLines()
            }
        } else {
            // No size override: a fixed 40dp took the touch target down with the
            // picture. Material draws the circle at 40dp inside a 48dp target,
            // which is the minimum a finger can be expected to hit.
            FilledTonalIconButton(
                onClick = { onSearchOpenChange(true) },
                shape = CircleShape,
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = stringResource(R.string.chrome_search),
                    modifier = Modifier.size(20.dp),
                )
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SortMenu(
                    sort = state.sort,
                    onFieldSelected = actions.setSortField,
                    onToggleDirection = actions.toggleSortDirection,
                    handlesShown = state.manualHandles,
                    onToggleHandles = actions.toggleManualHandles,
                )
                IconButton(
                    onClick = {
                        actions.setViewMode(
                            if (state.viewMode == ViewMode.LIST) ViewMode.GRID else ViewMode.LIST,
                        )
                    },
                ) {
                    if (state.viewMode == ViewMode.LIST) {
                        Icon(Icons.Default.GridView, contentDescription = stringResource(R.string.chrome_grid))
                    } else {
                        Icon(
                            Icons.AutoMirrored.Filled.ViewList,
                            contentDescription = stringResource(R.string.chrome_list),
                        )
                    }
                }
                IconButton(onClick = actions.enterSelectionMode) {
                    Icon(Icons.Default.SelectAll, contentDescription = stringResource(R.string.chrome_select_files))
                }
                if (state.clipboard != null) {
                    IconButton(onClick = actions.paste) {
                        Icon(Icons.Default.ContentPaste, contentDescription = stringResource(R.string.chrome_paste_here))
                    }
                    // The way out, right beside the paste he just pressed: a copy in
                    // progress keeps that button on screen, and the row is wide enough that
                    // a way out further along it can be off the edge on a phone.
                    StopButton(state = state, actions = actions)
                }
                IconButton(onClick = actions.refresh) {
                    Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.chrome_refresh))
                }
            }
            // The same way out for a copy, a move or an unzip that was started without a
            // paste on screen, at the top and only while there is something to stop.
            if (state.clipboard == null) StopButton(state = state, actions = actions)
            // Outside the scrolling part on purpose: the way into the places and
            // settings is the one control that must never scroll out of reach.
            IconButton(onClick = onOpenSheet) {
                MenuLines()
            }
        }
    }
}

/**
 * The way into the side sheet: two short lines, the way the picture he sent
 * draws it. Drawn rather than taken from an icon set, because the sets offer a
 * hamburger of three lines and a vertical dot column, and neither is this.
 */
@Composable
private fun MenuLines() {
    // Read before the semantics block: what is said about a view is not composed.
    val places = stringResource(R.string.chrome_places)
    Column(
        modifier = Modifier
            .size(width = 18.dp, height = 20.dp)
            .semantics { contentDescription = places },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(width = 18.dp, height = 2.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(MaterialTheme.colorScheme.onSurface),
        )
        Spacer(modifier = Modifier.height(5.dp))
        Box(
            modifier = Modifier
                .size(width = 18.dp, height = 2.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(MaterialTheme.colorScheme.onSurface),
        )
    }
}

/** What can be done with the selection, at the end of the row away from search. */
@Composable
private fun SelectionRow(
    state: BrowserUiState,
    actions: BrowserActions,
    onCreateArchive: () -> Unit,
    selectionShown: Set<String> = SelectionAction.ALWAYS_IDS,
    /** Asked before a selection is deleted, when the screen wants a question first. */
    onDelete: ((List<com.engemaa.fileflow.core.model.StorageFile>) -> Unit)? = null,
) {
    fun shows(action: SelectionAction): Boolean =
        action.id in selectionShown || action in SelectionAction.ALWAYS

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ControlRowHeight)
            .padding(start = 4.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = actions.clearSelection) {
            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.chrome_clear_selection))
        }
        Text(
            text = state.picked.size.toString() + " selected",
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
        )
        // What is selected is not only what is on screen any more, so there is a list of it:
        // the name and the folder of every item, and a way to drop one.
        StopButton(state = state, actions = actions)
        IconButton(onClick = actions.openSelectionList) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.List,
                contentDescription = stringResource(R.string.selection_list_title),
            )
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SelectionAction(Icons.Default.ContentCopy, stringResource(R.string.menu_copy)) { actions.copy(state.selectedFiles) }
            SelectionAction(Icons.Default.ContentCut, stringResource(R.string.menu_cut)) { actions.cut(state.selectedFiles) }
            if (state.capabilities.canRename && shows(SelectionAction.RENAME_PATTERN)) {
                SelectionAction(
                    Icons.Default.DriveFileRenameOutline,
                    stringResource(R.string.chrome_rename_by_pattern),
                ) { actions.openBatchRename() }
            }
            if (shows(SelectionAction.ADD_TO_COLLECTION)) {
                SelectionAction(
                    Icons.Default.PlaylistAdd,
                    stringResource(R.string.chrome_add_to_collection),
                ) { actions.startAddSelectionToCollection() }
            }
            if (shows(SelectionAction.TAG)) {
                SelectionAction(
                    Icons.Default.Sell,
                    stringResource(R.string.selection_tag_title),
                ) { actions.openSelectionTags() }
            }
            if (shows(SelectionAction.ARCHIVE)) {
                SelectionAction(Icons.Default.FolderZip, stringResource(R.string.chrome_create_archive)) { onCreateArchive() }
            }
            if (shows(SelectionAction.SHARE)) {
                SelectionAction(Icons.Default.Share, stringResource(R.string.menu_share)) { actions.share(state.selectedFiles) }
            }
            if (state.capabilities.canDelete) {
                SelectionAction(Icons.Default.Delete, stringResource(R.string.menu_delete)) {
                    (onDelete ?: actions.delete)(state.selectedFiles)
                }
            }
            if (shows(SelectionAction.SELECT_ALL)) {
                SelectionAction(Icons.Default.Check, stringResource(R.string.chrome_select_all)) { actions.selectAll() }
            }
        }
    }
}

/**
 * Stops what is running, from the top of the screen.
 *
 * A copy, a move or an unzip can take a while, and the line that says it is running scrolls
 * with the list: the way to stop it belongs where it cannot scroll away.
 */
@Composable
private fun StopButton(state: BrowserUiState, actions: BrowserActions) {
    if (!state.isBusy) return
    IconButton(onClick = actions.cancelOperation) {
        Icon(
            imageVector = Icons.Default.Close,
            contentDescription = stringResource(R.string.chrome_stop_operation),
        )
    }
}

@Composable
private fun SelectionAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(imageVector = icon, contentDescription = label)
    }
}

/**
 * The path above the list: one slim line, each step tappable, the one you are
 * in marked. It scrolls sideways rather than wrapping, so a deep path costs one
 * line and never two.
 */
@Composable
internal fun PathStrip(
    crumbs: List<Crumb>,
    onCrumbClick: (Crumb) -> Unit,
    /** The root folder, when the app says its own word for it instead of the given name. */
    deviceStorageRootId: String? = null,
) {
    val rootWord = stringResource(R.string.chrome_internal_storage)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        crumbs.forEachIndexed { index, crumb ->
            if (index > 0) {
                Text(
                    text = "/",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val isCurrent = index == crumbs.lastIndex
            Text(
                text = if (crumb.id == deviceStorageRootId) rootWord else crumb.name,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (isCurrent) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier
                    .clickable { onCrumbClick(crumb) }
                    .padding(horizontal = 2.dp, vertical = 4.dp),
            )
        }
    }
}

/**
 * The places and settings that are not about the current folder.
 *
 * It is a sheet over the list rather than a panel beside it, so opening it
 * never moves the files: the list keeps the width it had, and the sheet takes a
 * quarter of the screen on the side the three-dot control sits on.
 */
@Composable
internal fun BrowserSideSheet(
    open: Boolean,
    onDismiss: () -> Unit,
    state: BrowserUiState,
    actions: BrowserActions,
    extras: (@Composable ColumnScope.(close: () -> Unit) -> Unit)?,
) {
    val dismissInteraction = remember { MutableInteractionSource() }
    // The sheet sits at the end edge, which is the left one in a right-to-left
    // layout. The slide has to start on that same side: with a fixed positive
    // offset the sheet sat on the left and slid in from the right, crossing the
    // screen it was not coming from.
    val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
    val offscreen = { width: Int -> if (mirrored) -width else width }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = open,
            enter = fadeIn(animationSpec = tween(durationMillis = 180)),
            exit = fadeOut(animationSpec = tween(durationMillis = 140)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.32f))
                    .clickable(
                        interactionSource = dismissInteraction,
                        indication = null,
                        onClick = onDismiss,
                    ),
            )
        }
        AnimatedVisibility(
            visible = open,
            enter = slideInHorizontally(
                initialOffsetX = { width -> offscreen(width) },
                animationSpec = tween(durationMillis = 220),
            ),
            exit = slideOutHorizontally(
                targetOffsetX = { width -> offscreen(width) },
                animationSpec = tween(durationMillis = 180),
            ),
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
        Surface(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.34f),
            // Opaque on purpose. The theme makes the panels slightly see-through
            // so a background picture reads through them, and a sheet over the
            // list with the list showing through it is unreadable.
            color = opaque(MaterialTheme.colorScheme.surface),
            tonalElevation = 3.dp,
            shadowElevation = 12.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    // Down from the top edge: the first entry used to sit against
                    // it, where it read as part of the status bar.
                    .padding(top = 40.dp, bottom = 12.dp),
            ) {
                SheetEntry(Icons.Default.CollectionsBookmark, stringResource(R.string.chrome_collections)) {
                    onDismiss()
                    actions.openCollections()
                }
                // A collection is a place of its own, so the way back has to be a
                // row he can see rather than a gesture he has to find.
                if (state.inCollectionPlace) {
                    SheetEntry(Icons.Default.Storage, stringResource(R.string.chrome_internal_storage)) {
                        onDismiss()
                        actions.leaveCollection()
                    }
                }
                SheetEntry(Icons.Default.History, stringResource(R.string.history_title)) {
                    onDismiss()
                    actions.openHistory()
                }
                SheetEntry(Icons.Default.Handyman, stringResource(R.string.chrome_tools)) {
                    onDismiss()
                    actions.openTools()
                }

                if (state.favourites.isNotEmpty() || state.autoFavourites.isNotEmpty()) {
                    SheetHeading(stringResource(R.string.chrome_favourites))
                    state.favourites.forEach { favourite ->
                        SheetEntry(
                            icon = if (favourite.isFile) Icons.Default.Bookmark else Icons.Default.Star,
                            label = favourite.name,
                            onClick = {
                                onDismiss()
                                actions.openFavourite(favourite.id, favourite.name)
                            },
                            // The cross he asked for: a thing saved here comes off here,
                            // rather than by finding it in its folder first.
                            onRemove = { actions.removeFavourite(favourite) },
                        )
                    }
                    // The folders the device already has, as rows like his own
                    // favourites, with one difference: a cross that removes one
                    // for good, so the list stays his.
                    state.autoFavourites.forEach { folder ->
                        SheetEntry(
                            icon = Icons.Default.Folder,
                            label = folder.name,
                            onClick = {
                                onDismiss()
                                actions.openFavourite(folder.id, folder.name)
                            },
                            onRemove = { actions.removeAutoFavourite(folder) },
                        )
                    }
                }

                extras?.invoke(this, onDismiss)
            }
        }
        }
    }
}

/** A small heading inside the sheet, so its groups read apart. */
@Composable
fun SheetHeading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 4.dp),
    )
}

/**
 * One destination in the sheet: the picture above its name.
 *
 * The sheet is a quarter of the screen wide, so a name gets two short lines
 * instead of one long one, and the picture is what carries the meaning when the
 * name has to be cut.
 */
@Composable
fun SheetEntry(
    icon: ImageVector,
    label: String,
    onRemove: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val body: @Composable (Modifier) -> Unit = { modifier ->
        Column(
            modifier = modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    if (onRemove == null) {
        body(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick),
        )
        return
    }
    // A row he can take away as well as open: the entry itself goes there, and the
    // small cross is the only part that removes it.
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        body(
            Modifier
                .weight(1f)
                .clickable(onClick = onClick),
        )
        IconButton(onClick = onRemove) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = stringResource(R.string.chrome_remove_favourite, label),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** The colour without its alpha, for a surface that has to hide what is behind it. */
private fun opaque(colour: Color): Color = Color(colour.red, colour.green, colour.blue)
