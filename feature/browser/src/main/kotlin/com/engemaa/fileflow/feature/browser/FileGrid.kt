package com.engemaa.fileflow.feature.browser

import androidx.compose.foundation.ExperimentalFoundationApi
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
import com.engemaa.fileflow.app.locale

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
) {
    val gridState = rememberLazyGridState()
    var draggingIndex by remember { mutableStateOf<Int?>(null) }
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
            val dragging = draggingIndex == index
            FileTile(
                file = file,
                selected = file.id in selection,
                onOpen = onOpen,
                onMore = onMore,
                chosenIcon = iconFor(file),
                manualMode = manualMode,
                modifier = Modifier
                    .zIndex(if (dragging) 1f else 0f)
                    .graphicsLayer {
                        if (dragging) {
                            translationX = dragDelta.x
                            translationY = dragDelta.y
                            scaleX = 1.05f
                            scaleY = 1.05f
                        }
                    }
                    .pointerInput(file.id, index, manualMode) {
                        if (!manualMode) return@pointerInput
                        detectDragGesturesAfterLongPress(
                            onDragStart = { local ->
                                draggingIndex = index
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
                                val from = draggingIndex
                                val point = dragOrigin + dragDelta
                                val target = gridState.layoutInfo.visibleItemsInfo
                                    .firstOrNull { item ->
                                        point.x >= item.offset.x &&
                                            point.x <= item.offset.x + item.size.width &&
                                            point.y >= item.offset.y &&
                                            point.y <= item.offset.y + item.size.height
                                    }
                                    ?.index
                                draggingIndex = null
                                dragDelta = Offset.Zero
                                if (from != null && target != null && from != target) {
                                    onMove(from, target)
                                }
                            },
                            onDragCancel = {
                                draggingIndex = null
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
                // In manual mode a long press belongs to the drag.
                onLongClick = if (manualMode) null else ({ onMore(file) }),
            ),
        colors = colors,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ItemIcon(file = file, choice = chosenIcon, size = 40.dp)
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
