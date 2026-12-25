package com.engemaa.fileflow.feature.browser.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.bin.BinItem
import com.engemaa.fileflow.core.bin.BinRows
import com.engemaa.fileflow.core.bin.BinStorage
import com.engemaa.fileflow.core.bin.BinSummary
import com.engemaa.fileflow.core.model.SizeFormat
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.res.stringResource
import com.engemaa.fileflow.feature.browser.R

/**
 * What the bin holds, said in the language that is on.
 *
 * The count, the size and the period are facts; the sentence around them is the screen's.
 */
@Composable
private fun binSummaryLine(summary: BinSummary): String {
    if (summary.count == 0) return stringResource(R.string.bin_empty_title)
    val items = pluralStringResource(R.plurals.bin_items, summary.count, summary.count)
    val size = SizeFormat.of(summary.heldBytes)
    val period = if (summary.retentionDays <= 0) {
        stringResource(R.string.bin_kept_until_emptied)
    } else {
        pluralStringResource(R.plurals.bin_kept_days, summary.retentionDays, summary.retentionDays)
    }
    return stringResource(R.string.bin_summary, items, size, period)
}

/**
 * The bin, as a place of its own rather than a dialog.
 *
 * It covers the list instead of floating over it, so the folder behind it does
 * not move while it is open, and the way back is in the same corner as on every
 * other screen. Each row says what the item is and whether it can come back: a
 * held file always can, a note only while the file it points at is still there.
 */
@Composable
fun BinScreen(
    items: List<BinItem>,
    summary: BinSummary,
    enabled: Boolean = true,
    gone: Set<String>,
    onBack: () -> Unit,
    onRestore: (BinItem) -> Unit,
    onDrop: (BinItem) -> Unit,
    onEmpty: () -> Unit,
    /** The files a rule wants deleted, drawn above the held ones when there are any. */
    queueSection: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 8.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.bin_back),
                    )
                }
                Text(
                    text = stringResource(R.string.bin_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                if (items.isNotEmpty()) {
                    TextButton(onClick = onEmpty) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(stringResource(R.string.bin_empty_action))
                    }
                }
            }
            Text(
                text = binSummaryLine(summary),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            HorizontalDivider()
            queueSection?.invoke()
            if (items.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Default.Restore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(48.dp),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.bin_empty_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.bin_empty_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            } else {
                if (!enabled) {
                Text(
                    text = stringResource(R.string.bin_off_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(items, key = { it.id }) { item ->
                        BinRow(
                            item = item,
                            stillThere = item.id !in gone,
                            onRestore = { onRestore(item) },
                            onDrop = { onDrop(item) },
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

/**
 * What one row says about how the item is held, in the language that is on.
 */
@Composable
private fun binRowLine(row: BinRows.Row, stillThere: Boolean): String = when {
    row.storage == BinStorage.REFERENCE && stillThere ->
        stringResource(
            R.string.bin_row_reference,
            row.referencePath ?: stringResource(R.string.bin_row_reference_unknown),
        )
    row.storage == BinStorage.REFERENCE -> stringResource(R.string.bin_row_reference_gone)
    row.storage == BinStorage.COMPRESSED ->
        stringResource(
            R.string.bin_row_compressed,
            SizeFormat.of(row.originalBytes),
            SizeFormat.of(row.storedBytes),
        )
    else -> stringResource(R.string.bin_row_stored)
}

@Composable
private fun BinRow(
    item: BinItem,
    stillThere: Boolean,
    onRestore: () -> Unit,
    onDrop: () -> Unit,
) {
    // A note is only restorable while the file it points at is still there, so
    // the button is shown only when pressing it would work.
    val row = BinRows.describe(item, fileStillThere = stillThere)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = binRowLine(row, stillThere),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (row.canRestore) {
            IconButton(onClick = onRestore) {
                Icon(
                    imageVector = Icons.Default.Restore,
                    contentDescription = stringResource(R.string.bin_restore_item, item.name),
                )
            }
        }
        IconButton(onClick = onDrop) {
            Icon(
                imageVector = Icons.Default.DeleteForever,
                contentDescription = stringResource(R.string.bin_drop_item, item.name),
            )
        }
    }
}
