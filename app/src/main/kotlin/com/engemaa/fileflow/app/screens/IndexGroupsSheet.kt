package com.engemaa.fileflow.app.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.index.IndexGroup
import com.engemaa.fileflow.core.storage.StorageProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.launch
import com.engemaa.fileflow.app.data.SearchIndexStore
import com.engemaa.fileflow.app.R
import com.engemaa.fileflow.app.services.IndexBuilds
import com.engemaa.fileflow.app.services.buildReportLine
import com.engemaa.fileflow.app.screens.describe

/**
 * The quick way into the index groups: a sheet from the side sheet, the way Tools
 * opens.
 *
 * It is the same groups as the page Settings reaches, and the same form edits
 * them, so the two routes cannot disagree; this one is just shorter to get to for
 * the thing he does most, which is rebuilding one or changing what it covers.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun IndexGroupsSheet(
    store: SearchIndexStore,
    provider: StorageProvider,
    rootFolderId: String,
    rootFolderName: String,
    currentFolderId: String?,
    currentFolderPath: String,
    onBuilt: () -> Unit = {},
    /** A group that was thrown away is written into the history, the same as on the page. */
    onRecorded: (com.engemaa.fileflow.core.model.LoggedOperationKind, String) -> Unit = { _, _ -> },
    onOpenFullPage: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var groups by remember { mutableStateOf(store.groups()) }
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<IndexGroup?>(null) }
    var resultLine by remember { mutableStateOf("") }
    val context = androidx.compose.ui.platform.LocalContext.current
    // The same runner the index page uses, so a build started here keeps going when the
    // sheet is closed and the main screen shows how far it has got. It used to run on this
    // sheet's own job, which meant closing the sheet stopped the build, so the sheet had to
    // be waited on: that is the wait he reported, and the page in Settings never had it.
    val runner = remember(store, provider.providerId, rootFolderId) {
        IndexBuilds.of(
            context = context,
            store = store,
            provider = provider,
            rootFolderId = rootFolderId,
            rootFolderName = rootFolderName,
        )
    }
    val buildProgress by runner.progress.collectAsState()
    val buildingId = buildProgress?.takeIf { it.running }?.groupId
    // The groups waiting behind the one that is building: this sheet queues too, so a second
    // build is not refused here while the page would accept it.
    val waitingIds by runner.waiting.collectAsState()
    val now = System.currentTimeMillis()
    // A sheet cannot grow past the window, so it is given the room it needs and
    // scrolls inside: a little more than half the screen, which is enough for
    // three or four indexes without covering the whole list behind it.
    val sheetHeight = (LocalConfiguration.current.screenHeightDp * 0.62f).dp

    fun leave(action: () -> Unit) {
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            onDismiss()
            action()
        }
    }

    fun reload() {
        groups = store.groups()
    }

    // When a build lands, the line says what it did, whether it was started here or on the
    // index page, and the rows re-read so the new build time shows without pulling anything.
    LaunchedEffect(buildProgress?.running, buildProgress?.groupId) {
        val finished = buildProgress ?: return@LaunchedEffect
        if (finished.running) return@LaunchedEffect
        val group = store.group(finished.groupId) ?: return@LaunchedEffect
        val built = runner.lastResult
        resultLine = if (built == null) {
            context.getString(R.string.index_build_failed, group.name)
        } else {
            buildReportLine(context, group, built)
        }
        reload()
        onBuilt()
    }

    ModalBottomSheet(
        onDismissRequest = { leave {} },
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(sheetHeight)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
        ) {
            Text(
                text = stringResource(R.string.index_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
            HorizontalDivider()

            if (groups.isEmpty()) {
                Text(
                    text = stringResource(R.string.index_none),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                )
            }

            groups.forEach { group ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                ) {
                    Text(text = group.name, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = group.describe(context),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = group.state.describe(context, now),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (buildingId == group.id) {
                        Text(
                            text = stringResource(R.string.index_building, group.name),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (group.id in waitingIds) {
                        Text(
                            text = stringResource(R.string.index_waiting),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = {
                                resultLine = ""
                                if (!runner.start(group)) {
                                    resultLine = context.getString(R.string.index_build_busy)
                                }
                            },
                            // One group at a time is what builds; the rest wait their turn.
                            enabled = buildingId != group.id && group.id !in waitingIds,
                        ) { Text(stringResource(R.string.index_rebuild)) }
                        TextButton(
                            onClick = { editing = group },
                            enabled = buildingId != group.id,
                        ) { Text(stringResource(R.string.index_change)) }
                        TextButton(
                            onClick = {
                                store.deleteGroup(group.id)
                                reload()
                                onBuilt()
                                onRecorded(
                                    com.engemaa.fileflow.core.model.LoggedOperationKind.INDEX_DELETE,
                                    group.name,
                                )
                            },
                            enabled = buildingId != group.id,
                        ) { Text(stringResource(R.string.index_delete)) }
                    }
                }
                HorizontalDivider()
            }

            if (resultLine.isNotEmpty()) {
                Text(
                    text = resultLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = { creating = true },
                    enabled = buildingId == null,
                ) { Text(stringResource(R.string.index_new)) }
                TextButton(onClick = { leave(onOpenFullPage) }) {
                    Text(stringResource(R.string.index_open_page))
                }
            }
        }
    }

    if (creating || editing != null) {
        val editingGroup = editing
        IndexGroupDialog(
            group = editingGroup,
            existing = groups,
            provider = provider,
            rootFolderId = rootFolderId,
            rootFolderName = rootFolderName,
            currentFolderId = currentFolderId,
            currentFolderPath = currentFolderPath,
            onDismiss = {
                creating = false
                editing = null
            },
            onSave = { group ->
                store.saveGroup(group)
                reload()
                onBuilt()
                creating = false
                editing = null
            },
        )
    }
}
