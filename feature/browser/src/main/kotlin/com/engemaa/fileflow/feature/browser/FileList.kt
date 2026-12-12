package com.engemaa.fileflow.feature.browser

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.engemaa.fileflow.core.model.StorageFile
import kotlin.math.roundToInt

/** Fixed row height keeps the drag arithmetic honest. */
private val RowHeight = 64.dp

/**
 * The list layout: one row per item.
 *
 * When [manualMode] is on, a long press picks a row up and dragging moves it
 * through the list, reporting each move through [onMove] so the arrangement is
 * saved as it changes.
 */
@Composable
internal fun FileList(
    items: List<StorageFile>,
    selection: Set<String>,
    onOpen: (StorageFile) -> Unit,
    onMore: (StorageFile) -> Unit,
    modifier: Modifier = Modifier,
    manualMode: Boolean = false,
    onMove: (Int, Int) -> Unit = { _, _ -> },
) {
    val rowHeightPx = with(LocalDensity.current) { RowHeight.toPx() }
    var draggingIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffset by remember { mutableStateOf(0f) }

    LazyColumn(modifier = modifier.fillMaxSize()) {
        itemsIndexed(items, key = { _, file -> file.id }) { index, file ->
            val dragging = draggingIndex == index
            FileRow(
                file = file,
                selected = file.id in selection,
                onOpen = onOpen,
                onMore = onMore,
                modifier = Modifier
                    .zIndex(if (dragging) 1f else 0f)
                    .graphicsLayer { translationY = if (dragging) dragOffset else 0f }
                    .then(
                        if (manualMode) {
                            Modifier.pointerInput(file.id) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        draggingIndex = index
                                        dragOffset = 0f
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        dragOffset += amount.y
                                        val shift = (dragOffset / rowHeightPx).roundToInt()
                                        if (shift != 0) {
                                            val target = (index + shift).coerceIn(items.indices)
                                            if (target != index) {
                                                onMove(index, target)
                                                draggingIndex = target
                                                dragOffset = 0f
                                            }
                                        }
                                    },
                                    onDragEnd = {
                                        draggingIndex = null
                                        dragOffset = 0f
                                    },
                                    onDragCancel = {
                                        draggingIndex = null
                                        dragOffset = 0f
                                    },
                                )
                            }
                        } else {
                            Modifier
                        },
                    ),
            )
            HorizontalDivider()
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileRow(
    file: StorageFile,
    selected: Boolean,
    onOpen: (StorageFile) -> Unit,
    onMore: (StorageFile) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(RowHeight)
            .combinedClickable(
                onClick = { onOpen(file) },
                onLongClick = { onMore(file) },
            )
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = FileIcons.forFile(file),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(28.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = file.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val detail = itemDetail(file)
            if (detail.isNotEmpty()) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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

/** "2.4 MB - 12 Dec 2026", or just the date for folders. */
internal fun itemDetail(file: StorageFile): String {
    val size = file.displaySize
    val date = file.modifiedAt?.let { ItemFormatting.date(it) } ?: ""
    return listOf(size, date).filter { it.isNotEmpty() }.joinToString("  -  ")
}
