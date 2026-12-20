package com.engemaa.fileflow.feature.browser.dialogs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import com.engemaa.fileflow.core.model.Treemap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material3.IconButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.feature.browser.pages.BrowserTool
import com.engemaa.fileflow.feature.browser.R
import com.engemaa.fileflow.feature.browser.ToolsState
import androidx.compose.ui.res.pluralStringResource

/**
 * The tools, one under the other.
 *
 * They used to sit side by side in a row that wrapped, which made five different tools read
 * as one strip of labels: a tool is a thing he picks and then reads the result of, so each one
 * gets its own row, its own sentence, and the whole width to be pressed.
 *
 * Which tools appear is his choice in Settings; [tools] is that choice.
 */
@Composable
internal fun ToolsDialog(
    state: ToolsState,
    tools: List<BrowserTool>,
    onRun: (BrowserTool) -> Unit,
    onOpenFull: (BrowserTool) -> Unit = {},
    onDeleteEmptyFolders: () -> Unit,
    onDismiss: () -> Unit,
    /** The sheet's own surface colour, or null for the theme's. */
    surface: androidx.compose.ui.graphics.Color? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = surface ?: MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(stringResource(R.string.tools_dialog_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.tools_dialog_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                tools.forEach { tool ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onRun(tool) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(tool.title), style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = stringResource(tool.detail),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { onOpenFull(tool) }) {
                                Icon(
                                    imageVector = Icons.Default.Fullscreen,
                                    contentDescription = stringResource(R.string.tools_open_full, stringResource(tool.title)),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                if (state.running != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.padding(end = 12.dp))
                        Text(text = state.running, style = MaterialTheme.typography.bodyMedium)
                    }
                }

                if (state.treemap.isNotEmpty()) {
                    TreemapChart(
                        items = state.treemap,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .padding(top = 8.dp),
                    )
                }

                state.error?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                state.lines.forEach { line ->
                    Text(text = line, style = MaterialTheme.typography.bodySmall)
                }

                if (state.emptyFolders.isNotEmpty()) {
                    TextButton(onClick = onDeleteEmptyFolders) {
                        Text(
                            pluralStringResource(
                                R.plurals.tools_dialog_delete_empty,
                                state.emptyFolders.size,
                                state.emptyFolders.size,
                            ),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.tools_dialog_close)) }
        },
    )
}

@Composable
internal fun TreemapChart(
    items: List<Pair<String, Long>>,
    modifier: Modifier = Modifier,
    /**
     * A tap on a tile, with the tile's place in [items].
     *
     * He asked to be able to press a block and be taken inside the folder it stands for,
     * rather than having to find the same folder again in the list underneath. The block is
     * a rectangle worked out by the same layout the drawing uses, so the tile he touches is
     * the tile that opens.
     */
    onTap: ((Int) -> Unit)? = null,
) {
    val measurer = rememberTextMeasurer()
    val primary = MaterialTheme.colorScheme.primary
    val onBlock = MaterialTheme.colorScheme.onPrimary
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = onBlock)
    val tapModifier = if (onTap == null) {
        modifier
    } else {
        modifier.pointerInput(items, onTap) {
            detectTapGestures { at ->
                val slices = Treemap.layout(
                    items = items,
                    width = size.width.toFloat(),
                    height = size.height.toFloat(),
                )
                val hit = slices.indexOfFirst { slice ->
                    at.x >= slice.rect.left && at.x <= slice.rect.right &&
                        at.y >= slice.rect.top && at.y <= slice.rect.bottom
                }
                if (hit >= 0) onTap(hit)
            }
        }
    }
    Canvas(modifier = tapModifier) {
        val slices = Treemap.layout(
            items = items,
            width = size.width,
            height = size.height,
        )
        slices.forEachIndexed { index, slice ->
            val share = if (slices.isEmpty()) 1f else index.toFloat() / slices.size
            val colour = lerp(primary, primary.copy(alpha = 0.35f), share)
            val rect = slice.rect
            drawRect(
                color = colour,
                topLeft = Offset(rect.left, rect.top),
                size = Size(
                    width = (rect.width - 2f).coerceAtLeast(0f),
                    height = (rect.height - 2f).coerceAtLeast(0f),
                ),
            )
            val hasRoom = rect.width > 84f && rect.height > 30f
            if (hasRoom) {
                drawText(
                    textMeasurer = measurer,
                    text = slice.label,
                    topLeft = Offset(rect.left + 6f, rect.top + 6f),
                    style = labelStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    size = Size(rect.width - 12f, rect.height - 12f),
                )
            }
        }
    }
}
