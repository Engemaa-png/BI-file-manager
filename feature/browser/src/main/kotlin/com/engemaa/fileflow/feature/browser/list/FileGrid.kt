package com.engemaa.fileflow.feature.browser.list

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.engemaa.fileflow.core.model.FileIconChoice
import com.engemaa.fileflow.core.model.StorageFile

/**
 * The grid layout: tiles that wrap to the screen width.
 *
 * With [manualMode] on, a long press picks a tile up and it follows the finger;
 * letting go puts it in the slot under it. The other tiles stay where they are
 * while it moves, unlike the list, where the rows slide aside: in a grid every
 * tile would have to move on two axes at once, and a tile that jumps around
 * under the finger is worse than one that waits.
 */
@Composable
internal fun FileGrid(
    items: List<StorageFile>,
    selection: Set<String>,
    onOpen: (StorageFile) -> Unit,
    onMore: (StorageFile) -> Unit,
    modifier: Modifier = Modifier,
    iconFor: (StorageFile) -> FileIconChoice? = { null },
    manualMode: Boolean = false,
    onMove: (Int, Int) -> Unit = { _, _ -> },
    /** Whether a selection is being made, which makes a folder's icon a way in. */
    selecting: Boolean = false,
    /** Enters a folder while selecting, without dropping what is picked. */
    onEnter: (StorageFile) -> Unit = {},
    /** The colour a folder's icon is drawn in, or null to follow the accent. */
    folderColour: androidx.compose.ui.graphics.Color? = null,
) {
    val gridState = rememberLazyGridState()
    // The tile he is holding, by its id: a grid can be rebuilt under a finger too, and a
    // remembered position would then be lifting a different tile.
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragDelta by remember { mutableStateOf(Offset.Zero) }
    var dragOrigin by remember { mutableStateOf(Offset.Zero) }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 104.dp),
        modifier = modifier.fillMaxSize(),
        state = gridState,
        // The New button floats over the bottom of the grid, so the last tile
        // has to be able to scroll clear of it.
        contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 96.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(items, key = { _, file -> file.id }) { index, file ->
            val dragging = draggingId != null && file.id == draggingId
            FileTile(
                file = file,
                selected = file.id in selection,
                onOpen = onOpen,
                onMore = onMore,
                chosenIcon = iconFor(file),
                folderColour = folderColour,
                manualMode = manualMode,
                selecting = selecting,
                onEnter = onEnter,
                modifier = Modifier
                    .zIndex(if (dragging) 2f else 0f)
                    .graphicsLayer {
                        if (dragging) {
                            translationX = dragDelta.x
                            translationY = dragDelta.y
                            scaleX = 1.05f
                            scaleY = 1.05f
                        }
                    },
                // A handle of its own: the tile is clickable, and a long press on it went to
                // the click rather than to the drag, which is why arranging did nothing here.
                dragHandleModifier = Modifier.pointerInput(file.id, index, manualMode) {
                    if (!manualMode) return@pointerInput
                    detectDragGesturesAfterLongPress(
                            onDragStart = { local ->
                                draggingId = file.id
                                dragDelta = Offset.Zero
                                val info = gridState.layoutInfo.visibleItemsInfo
                                    .firstOrNull { it.index == index }
                                dragOrigin = if (info == null) {
                                    local
                                } else {
                                    Offset(info.offset.x + local.x, info.offset.y + local.y)
                                }
                            },
                            onDrag = { change, amount ->
                                change.consume()
                                dragDelta += amount
                            },
                            onDragEnd = {
                                val from = draggingId?.let { id -> items.indexOfFirst { it.id == id } }
                                val point = dragOrigin + dragDelta
                                val target = gridState.layoutInfo.visibleItemsInfo
                                    .firstOrNull { item ->
                                        point.x >= item.offset.x &&
                                            point.x <= item.offset.x + item.size.width &&
                                            point.y >= item.offset.y &&
                                            point.y <= item.offset.y + item.size.height
                                    }
                                    ?.index
                                draggingId = null
                                dragDelta = Offset.Zero
                                if (from != null && from >= 0 && target != null && from != target) {
                                    onMove(from, target)
                                }
                            },
                            onDragCancel = {
                                draggingId = null
                                dragDelta = Offset.Zero
                            },
                    )
                },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileTile(
    file: StorageFile,
    selected: Boolean,
    onOpen: (StorageFile) -> Unit,
    onMore: (StorageFile) -> Unit,
    chosenIcon: FileIconChoice?,
    manualMode: Boolean,
    selecting: Boolean = false,
    onEnter: (StorageFile) -> Unit = {},
    dragHandleModifier: Modifier = Modifier,
    folderColour: androidx.compose.ui.graphics.Color? = null,
    modifier: Modifier = Modifier,
) {
    // The day on a tile is written in the language the app is speaking, not the phone's.
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val colors = CardDefaults.cardColors(
        containerColor = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
    )
    Card(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = { onOpen(file) },
                // A long press opens the action list in both views and in every sort. It
                // used to be taken away while arranging, on the idea that the drag needed
                // it - but the drag has a handle of its own, so taking it away only left
                // him with no way to act on a tile he was looking at.
                onLongClick = { onMore(file) },
            ),
        colors = colors,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // While selecting, the tile ticks and the icon walks in, the same as a row.
            ItemIcon(
                file = file,
                choice = chosenIcon,
                size = 40.dp,
                tint = if (file.isDirectory && folderColour != null) {
                    folderColour
                } else {
                    MaterialTheme.colorScheme.primary
                },
                modifier = if (selecting && file.isDirectory) {
                    Modifier.clickable { onEnter(file) }
                } else {
                    Modifier
                },
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = file.name,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            // The same two facts a row carries under the name, in the room a tile has for
            // them: the size of a file and the day it was last written. A folder has no
            // size worth showing, so it shows the day alone rather than an empty line.
            // Two lines rather than one: a tile is narrow, and "2.3 MB · 15 Nov 2023" was
            // being cut to "15 Nov ..." in the middle of the date.
            listOfNotNull(
                file.displaySize.takeIf { it.isNotBlank() },
                file.modifiedAt?.let { ItemFormatting.date(it, locale) },
            ).forEach { line ->
                Text(
                    text = line,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
            if (manualMode) {
                // The same handle the list gives a row: a grab area of its own, so picking
                // the tile up is not the same gesture as opening it.
                Icon(
                    imageVector = Icons.Default.DragHandle,
                    contentDescription = "Drag to reorder " + file.name,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = dragHandleModifier.size(22.dp),
                )
            }
            if (selected) {
                Spacer(modifier = Modifier.height(4.dp))
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
