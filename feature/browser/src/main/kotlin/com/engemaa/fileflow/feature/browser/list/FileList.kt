package com.engemaa.fileflow.feature.browser.list

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import com.engemaa.fileflow.core.secret.SecretGesture
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.isActive
import androidx.compose.ui.zIndex
import com.engemaa.fileflow.core.model.FileIconChoice
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.feature.browser.ports.DetailField
import com.engemaa.fileflow.feature.browser.ports.DetailSettings
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.engemaa.fileflow.feature.browser.FolderTally
import com.engemaa.fileflow.feature.browser.ports.FolderContents
import com.engemaa.fileflow.feature.browser.R

/**
 * Row height at the default font size.
 *
 * The row is two lines of text, so it has to be as tall as the font makes those
 * two lines; a row pinned to 64dp cut the second line in half once the phone's
 * text size went up. The drag arithmetic reads the same scaled height, so a
 * reorder still lands where the finger let go.
 */
private val RowHeight = 64.dp

/**
 * The list layout: one row per item.
 *
 * With [manualMode] on, each row carries a drag handle. Dragging lifts that row
 * and moves it with the finger, the rows it passes slide aside to make room,
 * and the arrangement is saved once when the row is dropped where it was let
 * go. Nothing is swapped.
 */
@Composable
fun FileList(
    items: List<StorageFile>,
    selection: Set<String>,
    onOpen: (StorageFile) -> Unit,
    onMore: (StorageFile) -> Unit,
    modifier: Modifier = Modifier,
    manualMode: Boolean = false,
    onMove: (Int, Int) -> Unit = { _, _ -> },
    /** A double tap on a row, for a folder that opens on one particular file. */
    onDoubleTap: (StorageFile) -> Unit = {},
    /** The list reached one of its ends, for a folder that opens there. */
    onReached: (SecretGesture) -> Unit = {},
    iconFor: (StorageFile) -> FileIconChoice? = { null },
    folderCounts: Map<String, FolderTally> = emptyMap(),
    details: DetailSettings = DetailSettings(),
    /** Whether a selection is being made, which makes a folder's icon a way in. */
    selecting: Boolean = false,
    /** Enters a folder while selecting, without dropping what is picked. */
    onEnter: (StorageFile) -> Unit = {},
    /** The colour a folder's icon is drawn in, or null to follow the accent. */
    folderColour: androidx.compose.ui.graphics.Color? = null,
    /**
     * A row to draw already lifted, and how far it is from where it started.
     *
     * A drag cannot be driven from a screenshot test, and the lifted row is exactly the thing
     * a picture settles and a code read does not: this is how the render puts a row in the air
     * without a finger. Null in the app.
     */
    dragPreview: Pair<String, Float>? = null,
    /** A working order to draw, so a render can show a drag halfway through. Null in the app. */
    previewOrder: List<String>? = null,
    /**
     * Whether folders sit above files in this list.
     *
     * The drop keeps a row inside its own kind when the list is grouped, so the drag has to
     * do the same: a preview that lets a folder slide in among files, and a drop that puts it
     * back beside the folders, is a row that jumps the moment he lets go.
     */
    foldersApart: Boolean = false,
) {
    val density = LocalDensity.current
    val rowHeight = RowHeight * density.fontScale
    val rowHeightPx = with(density) { rowHeight.toPx() }
    // The drag follows the row he grabbed, not the place it was in: the list can be rebuilt
    // under his finger, and a remembered position would then be moving a different row.
    val drag = remember {
        ManualDrag().apply {
            dragPreview?.let { (id, offset) ->
                start(id)
                drag(offset)
            }
        }
    }
    val draggingId = drag.id
    val dragOffset = drag.offset

    // The order the rows are drawn in while a finger is down. It starts as the list's own
    // order and follows the drag: every time the lifted row passes the middle of the row
    // below or above it, the two trade places right there, and the lifted row's own offset
    // is shortened by a row so it stays under the finger. Nothing is saved until he lets go.
    //
    // That is the fix for the jumps. Before this, the rows were drawn in the list's order and
    // only slid visually, the drop was read from how far the finger had travelled, and the
    // lifted row was put back to its starting place for a frame before the list reordered -
    // which is the "it goes home, then jumps" he described.
    var order by remember { mutableStateOf(previewOrder ?: items.map { it.id }) }
    val listIds = items.map { it.id }
    LaunchedEffect(listIds) {
        if (drag.id == null) order = listIds
    }
    val byId = items.associateBy { it.id }
    val drawn = order.mapNotNull { byId[it] }
    val kinds = remember(items) { items.associate { it.id to it.isDirectory } }

    val listState = rememberLazyListState()

    // The hidden-folder gesture fires when he pulls past the very end of the list, not when
    // the list happens to be scrolled to its end. He reported the difference: reaching the
    // bottom by scrolling used to be enough, so a plain scroll opened a question nobody
    // asked for. This watches what the list could not consume at its two ends - the pull -
    // and fires once per pull.
    // He said the gesture was still not right: it fired on any drag rather than on a list
    // that is stuck at its edge. Three things are asked of it now, and all three are what a
    // pull past the end means: the list has to be able to move at all, it has to be sitting
    // at that end, and the finger has to keep going after the list stopped taking it, by a
    // distance he would recognise as a pull rather than as the end of a scroll.
    var pulledAt by remember { mutableStateOf<SecretGesture?>(null) }
    var pulledBy by remember { mutableStateOf(0f) }
    val pullNeeded = with(density) { 72.dp.toPx() }
    val overscroll = remember(listState, pullNeeded) {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPostScroll(
                consumed: androidx.compose.ui.geometry.Offset,
                available: androidx.compose.ui.geometry.Offset,
                source: androidx.compose.ui.input.nestedscroll.NestedScrollSource,
            ): androidx.compose.ui.geometry.Offset {
                // A fling is not a pull: only what the finger itself drags counts.
                val byFinger =
                    source == androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput
                // A folder holding three files is at both of its ends at once and has no edge
                // to pull past, so the gesture stays out of its way.
                val hasEdge = listState.canScrollBackward || listState.canScrollForward
                if (!byFinger || !hasEdge) {
                    pulledBy = 0f
                    return androidx.compose.ui.geometry.Offset.Zero
                }
                val atEnd = !listState.canScrollForward
                val atStart = !listState.canScrollBackward
                if (available.y < 0f && atEnd) {
                    pulledBy += -available.y
                    if (pulledBy >= pullNeeded && pulledAt != SecretGesture.BOTTOM) {
                        pulledAt = SecretGesture.BOTTOM
                        onReached(SecretGesture.BOTTOM)
                    }
                } else if (available.y > 0f && atStart) {
                    pulledBy += available.y
                    if (pulledBy >= pullNeeded && pulledAt != SecretGesture.TOP) {
                        pulledAt = SecretGesture.TOP
                        onReached(SecretGesture.TOP)
                    }
                } else {
                    pulledBy = 0f
                    // A movement the list took is not a pull, so the next one can fire.
                    if (consumed.y != 0f) pulledAt = null
                }
                return androidx.compose.ui.geometry.Offset.Zero
            }
        }
    }

    // A drag that reaches the top or the bottom of the screen scrolls the list under the
    // finger. Without it a row could only travel as far as the rows already on screen, so
    // the very top or the very bottom of a long folder was out of reach however long he
    // dragged - which is what he reported, in a list where the gesture had worked before.
    // The trade rule runs on every frame of the scroll as well as on every movement of the
    // finger, because here the rows pass the held one while the finger is still.
    LaunchedEffect(draggingId, rowHeightPx) {
        // A row drawn lifted for a picture has no finger behind it: the render sets one up
        // and the frames would scroll forever, so the scroll only runs for a real drag.
        if (draggingId == null || dragPreview != null) return@LaunchedEffect
        var lastDirection = 0f
        while (isActive) {
            withFrameNanos { }
            val layout = listState.layoutInfo
            val info = layout.visibleItemsInfo.firstOrNull { it.key == draggingId }
            val step = rowHeightPx / 5f
            if (info == null) {
                // It has left the screen, so the list keeps going the way it was going
                // until it comes back.
                if (lastDirection != 0f) {
                    val scrolled = lastDirection * step
                    listState.scrollBy(scrolled)
                    // The list moved under the finger, so the held row moves with it. Without
                    // this the row drifted a little off his finger on every frame of the
                    // scroll and then traded places because of the drift rather than because
                    // he took it there - which is what he saw at the two ends of the list.
                    drag.drag(scrolled)
                    order = drag.settle(order, rowHeightPx, foldersApart, kinds)
                }
                continue
            }
            val top = info.offset + drag.offset
            val bottom = top + info.size
            val delta = when {
                top < layout.viewportStartOffset ->
                    (top - layout.viewportStartOffset).coerceAtLeast(-step)
                bottom > layout.viewportEndOffset ->
                    (bottom - layout.viewportEndOffset).coerceAtMost(step)
                else -> 0f
            }
            if (delta == 0f) {
                lastDirection = 0f
            } else {
                lastDirection = if (delta < 0f) -1f else 1f
                listState.scrollBy(delta)
                drag.drag(delta)
                order = drag.settle(order, rowHeightPx, foldersApart, kinds)
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(overscroll),
        // The New button floats over the bottom of the list, so the last row
        // has to be able to scroll clear of it.
        contentPadding = PaddingValues(bottom = 96.dp),
    ) {
        itemsIndexed(drawn, key = { _, file -> file.id }) { index, file ->
            val dragging = draggingId != null && file.id == draggingId

            // The divider goes under the row: drawn after it, it crossed a lifted row.
            HorizontalDivider()
            // A lifted row is drawn on its own surface: without one its name and the name of
            // the row it is passing over are written on top of each other, which is what he
            // saw in the video. The surface is what makes it a card over the list rather than
            // two rows sharing a line.
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = if (dragging) 8.dp else 0.dp,
                modifier = Modifier
                    .zIndex(if (dragging) 2f else 0f)
                    // A row that is not being held glides to the place the drag gave it;
                    // the held one does not, because it is already under his finger and a
                    // second animation on top of that is what made it lag behind.
                    .then(if (dragging) Modifier else Modifier.animateItem())
                    .graphicsLayer {
                        translationY = if (dragging) dragOffset else 0f
                        scaleX = if (dragging) 1.02f else 1f
                        scaleY = if (dragging) 1.02f else 1f
                    },
            ) {
            FileRow(
                file = file,
                rowHeight = rowHeight,
                selected = file.id in selection,
                onOpen = onOpen,
                onMore = onMore,
                onDoubleTap = onDoubleTap,
                selecting = selecting,
                onEnter = onEnter,
                manualMode = manualMode,
                // Keyed on the position as well as the item: after a reorder the
                // row sits somewhere else, and a drag must start from where it
                // is now, not from where it was when the handler was built.
                chosenIcon = iconFor(file),
                folderColour = folderColour,
                folderCount = if (file.isDirectory) folderCounts[file.id] else null,
                details = details,
                dragHandleModifier = Modifier.pointerInput(file.id) {
                    // The handle is a dedicated grab area, so the drag starts on
                    // touch instead of after a hold: the row follows the finger
                    // from the first movement.
                    detectDragGestures(
                        onDragStart = {
                            drag.start(file.id)
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            drag.drag(amount.y)
                            // Past the middle of a neighbour, the two trade places now,
                            // while the finger is still down.
                            order = drag.settle(order, rowHeightPx, foldersApart, kinds)
                        },
                        onDragEnd = {
                            val held = drag.id
                            val to = held?.let { order.indexOf(it) } ?: -1
                            val from = held?.let { listIds.indexOf(it) } ?: -1
                            drag.stop()
                            // The arrangement he built is saved once, on the way out, and
                            // only when the row actually ended up somewhere else.
                            if (from >= 0 && to >= 0 && to != from) onMove(from, to)
                        },
                        onDragCancel = {
                            order = listIds
                            drag.stop()
                        },
                    )
                },
            )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileRow(
    file: StorageFile,
    rowHeight: Dp,
    selected: Boolean,
    onOpen: (StorageFile) -> Unit,
    onMore: (StorageFile) -> Unit,
    onDoubleTap: (StorageFile) -> Unit,
    selecting: Boolean = false,
    onEnter: (StorageFile) -> Unit = {},
    manualMode: Boolean,
    chosenIcon: FileIconChoice?,
    dragHandleModifier: Modifier,
    folderColour: androidx.compose.ui.graphics.Color? = null,
    folderCount: FolderTally? = null,
    details: DetailSettings = DetailSettings(),
    modifier: Modifier = Modifier,
) {
    // The day on a row is written in the language the app is speaking, not the phone's.
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(rowHeight)
            .combinedClickable(
                onClick = { onOpen(file) },
                onDoubleClick = if (manualMode) null else ({ onDoubleTap(file) }),
                // The action list, in every sort: the drag handle is its own grab area, so
                // the row's long press has nothing else to do, and while arranging a row
                // with no way to act on it is the fault he reported in the grid.
                onLongClick = { onMore(file) },
            )
            .padding(start = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (manualMode) {
            Icon(
                imageVector = Icons.Default.DragHandle,
                contentDescription = "Drag to reorder " + file.name,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = dragHandleModifier.size(28.dp),
            )
        }
        // While selecting, the row ticks and the icon walks in: a folder could be picked but
        // not entered, which left him stuck one level up from what he wanted to select.
        ItemIcon(
            file = file,
            choice = chosenIcon,
            size = 28.dp,
            // A folder can be drawn in its own colour, so the places he goes are told apart
            // from the files at a glance rather than by the shape of the icon alone.
            tint = if (file.isDirectory && folderColour != null) {
                folderColour
            } else {
                MaterialTheme.colorScheme.primary
            },
            // The picture on the row is where the second tap lives. He reported that a single
            // tap on a text file now opens the editor, so a second tap could never arrive and
            // the double tap that opens a hidden folder never fired: a press on the picture
            // opens nothing, which leaves the double tap there for the taking. A folder is
            // not a file to open, so its picture keeps doing what it did: while selecting it
            // is the way into the folder.
            modifier = when {
                selecting && file.isDirectory -> Modifier.clickable { onEnter(file) }
                file.isDirectory || manualMode -> Modifier
                else -> Modifier.combinedClickable(
                    onClick = {},
                    onDoubleClick = { onDoubleTap(file) },
                )
            },
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = file.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val detail = itemDetail(file, details, locale)
            val inside = folderCount
            if (detail.isNotEmpty() || inside != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    // What sits directly inside it, at the far end of the same line, so a
                    // parent can be read without opening it: folders, files, or both, in
                    // the words the app is speaking, because the choice is his.
                    if (inside != null) {
                        Text(
                            text = folderTallyWords(inside, details.folderContents),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "Selected",
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        IconButton(onClick = { onMore(file) }) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = "Actions for " + file.name,
            )
        }
    }
}

/**
 * What a folder row says about what is inside it.
 *
 * Folders only, files only, or both as one line - his choice, kept in the same settings
 * section as the rest of the row. It is worded here rather than built in the caller so the
 * plural and the joining comma are the app's, in the language it is speaking.
 */
@Composable
private fun folderTallyWords(tally: FolderTally, contents: FolderContents): String {
    val folders = pluralStringResource(R.plurals.row_folders, tally.folders, tally.folders)
    val files = pluralStringResource(R.plurals.row_files, tally.files, tally.files)
    return when (contents) {
        FolderContents.FOLDERS -> folders
        FolderContents.FILES -> files
        FolderContents.BOTH -> stringResource(R.string.row_folders_and_files, folders, files)
    }
}

/**
 * The small line under a file name: whichever of size, date and type he chose to
 * see, in that order, separated by a dash. A folder says its date and, when asked,
 * that it is a folder; it has no size to show here.
 */
internal fun itemDetail(
    file: StorageFile,
    settings: DetailSettings = DetailSettings(),
    /** The language to write the day in, taken from the screen rather than the phone. */
    locale: java.util.Locale = java.util.Locale.getDefault(),
): String {
    val parts = mutableListOf<String>()
    if (settings.shows(DetailField.SIZE)) parts += file.displaySize
    if (settings.shows(DetailField.DATE)) {
        parts += file.modifiedAt?.let { ItemFormatting.date(it, locale) }.orEmpty()
    }
    if (settings.shows(DetailField.TYPE)) {
        parts += when {
            file.isDirectory -> "Folder"
            file.extension.isNotEmpty() -> file.extension.uppercase()
            else -> "File"
        }
    }
    return parts.filter { it.isNotEmpty() }.joinToString("  -  ")
}
