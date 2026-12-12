package com.engemaa.fileflow.app

import com.engemaa.fileflow.core.index.IndexGroup
import com.engemaa.fileflow.core.index.IndexScopeKind
import com.engemaa.fileflow.core.storage.StorageProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Building one group, in the one place both routes use.
 *
 * A folder group starts its walk at that folder, so the paths it writes down are
 * the folder's own; everything else starts at the top of the place the app can
 * reach. The rows land in one transaction and the group records when it ran.
 */
internal suspend fun buildIndexGroup(
    store: SearchIndexStore,
    provider: StorageProvider,
    rootFolderId: String,
    rootFolderName: String,
    group: IndexGroup,
): IndexBuildResult = withContext(Dispatchers.IO) {
    val startId = when (group.scope.kind) {
        IndexScopeKind.FOLDER -> group.scope.folderId ?: rootFolderId
        else -> rootFolderId
    }
    val startName = when (group.scope.kind) {
        IndexScopeKind.FOLDER -> group.scope.folderPath
        else -> rootFolderName
    }
    val built = IndexBuilder(provider).build(startId, startName, group.scope)
    store.replaceEntries(group.id, built.entries, System.currentTimeMillis())
    built
}

/** What a build did, in one line, for the page and for the report. */
internal fun buildReportLine(group: IndexGroup, built: IndexBuildResult): String = buildString {
    append(group.name)
    append(": ")
    append(built.entries.size)
    append(if (built.entries.size == 1) " item" else " items")
    if (built.stoppedEarly) append(", stopped at the limit")
    if (built.foldersSkipped > 0) {
        append(", ")
        append(built.foldersSkipped)
        append(
            if (built.foldersSkipped == 1) {
                " folder could not be read"
            } else {
                " folders could not be read"
            },
        )
    }
}
