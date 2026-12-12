package com.engemaa.fileflow.feature.browser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import com.engemaa.fileflow.core.model.Treemap
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * The read-only tools: a checksum, empty folders, the biggest files.
 *
 * Everything runs on the folder being browsed and reports in plain lines, so
 * the answer can be read without leaving the screen. The only action that
 * changes anything is deleting the empty folders a scan found, and that goes
 * through the normal delete confirmation.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ToolsDialog(
    state: ToolsState,
    onChecksums: () -> Unit,
    onEmptyFolders: () -> Unit,
    onLargestFiles: () -> Unit,
    onDuplicates: () -> Unit,
    onSpace: () -> Unit,
    onDeleteEmptyFolders: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tools") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Each tool looks at this folder and everything under it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // Wraps instead of running off the side of the dialog: five
                // labels do not fit one line on a narrow screen, and a tool that
                // cannot be reached is a tool that is not there.
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onChecksums) { Text("SHA-256") }
                    TextButton(onClick = onEmptyFolders) { Text("Empty folders") }
                    TextButton(onClick = onLargestFiles) { Text("Largest files") }
                    TextButton(onClick = onDuplicates) { Text("Duplicates") }
                    TextButton(onClick = onSpace) { Text("Space") }
                }

                if (state.running != null) {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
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
                        Text("Delete these " + state.emptyFolders.size + " folders")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

/**
 * The folders of this place drawn by how much room they take.
 *
 * Every block's area is its share of the space, and the blocks together are the
 * whole box, so a folder that is half the space looks like half the box. Only a
 * block with room for a name gets one: a label squeezed into a sliver would be
 * unreadable and would say less than the shape already does.
 */
@Composable
private fun TreemapChart(items: List<Pair<String, Long>>, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val primary = MaterialTheme.colorScheme.primary
    val onBlock = MaterialTheme.colorScheme.onPrimary
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = onBlock)
    Canvas(modifier = modifier) {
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
