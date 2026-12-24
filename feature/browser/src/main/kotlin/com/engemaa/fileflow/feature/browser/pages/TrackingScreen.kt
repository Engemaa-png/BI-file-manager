package com.engemaa.fileflow.feature.browser.pages

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.model.TrackChange
import com.engemaa.fileflow.core.model.TrackEvent
import com.engemaa.fileflow.feature.browser.R
import com.engemaa.fileflow.feature.browser.ports.WatchedFile

/**
 * Everything the app follows, and what changed about it.
 *
 * He asked for a place on the right holding everything being tracked, organised, with a log
 * for each one listing the edits, the additions and the removals, including the ones made
 * outside the app. Each thing shows its newest line and opens to the whole log, because the
 * newest line is the news and the log is the record.
 */
@Composable
fun TrackingScreen(
    things: List<WatchedFile>,
    onClose: () -> Unit,
) {
    BackHandler { onClose() }
    var opened by remember { mutableStateOf<String?>(null) }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.tracking_close),
                    )
                }
                Text(
                    text = stringResource(R.string.tracking_title),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            if (things.isEmpty()) {
                Text(
                    text = stringResource(R.string.tracking_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                return@Column
            }
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(things, key = { it.providerId + "/" + it.fileId }) { thing ->
                    val newest = thing.log.lastOrNull()
                    val open = opened == thing.fileId
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { opened = if (open) null else thing.fileId }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = thing.name,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(
                                if (thing.isFolder) {
                                    R.string.tracking_a_folder
                                } else {
                                    R.string.tracking_a_file
                                },
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = if (newest == null) {
                                stringResource(R.string.tracking_nothing_yet)
                            } else {
                                word(newest)
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                        // The whole log, newest first, once he opens it.
                        if (open) {
                            thing.log.asReversed().forEach { line ->
                                Text(
                                    text = word(line),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

/** One line of a log, in the language that is on. */
@Composable
private fun word(event: TrackEvent): String = when (event.change) {
    TrackChange.EDITED -> stringResource(R.string.tracking_line_edited, event.name)
    TrackChange.ADDED -> stringResource(R.string.tracking_line_added, event.name)
    TrackChange.NOT_FOUND -> stringResource(R.string.tracking_line_not_found, event.name)
    TrackChange.RENAMED -> stringResource(
        R.string.tracking_line_renamed,
        event.from ?: event.name,
        event.name,
    )
    TrackChange.MOVED -> stringResource(R.string.tracking_line_moved, event.name, event.to ?: "")
    TrackChange.UNCHECKED -> stringResource(R.string.tracking_line_unchecked, event.name)
}
