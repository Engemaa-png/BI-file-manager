package com.engemaa.fileflow.app.services

import android.content.Context
import com.engemaa.fileflow.core.index.IndexGroup
import com.engemaa.fileflow.core.storage.StorageProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.engemaa.fileflow.app.data.SearchIndexStore
import com.engemaa.fileflow.app.R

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
    onScanFinished: () -> Unit = {},
    /** How many items the walk has found so far, for the line on the main screen. */
    onProgress: (Int) -> Unit = {},
): IndexBuildResult = withContext(Dispatchers.IO) {
    val built = IndexBuilder(provider).build(
        rootId = rootFolderId,
        rootName = rootFolderName,
        scope = group.scope,
        onProgress = onProgress,
    )
    // What was there before this build, so the line can say what changed. It is read
    // before the rows are replaced, because after that they are gone.
    val before = store.entryKeys(group.id)
    store.replaceEntries(group.id, built.entries, System.currentTimeMillis())
    val counted = built.copy(
        newItems = if (before.isEmpty()) 0 else built.entries.count { store.entryKey(it) !in before },
        sameItems = if (before.isEmpty()) 0 else built.entries.count { store.entryKey(it) in before },
    )
    // The scan is finished and its rows are written: a rule that asked to run after a scan
    // runs now. One hook, in the one place both routes build an index.
    onScanFinished()
    counted
}

/**
 * What a build did, in one line, for the page and for the report.
 *
 * It takes a Context because it is written in a coroutine, when the build finishes, and
 * only then shown; the counts go through the plural resources so a language that says two
 * differently from three gets its own word.
 */
internal fun buildReportLine(
    context: Context,
    group: IndexGroup,
    built: IndexBuildResult,
): String {
    var line = context.getString(
        R.string.index_report,
        group.name,
        context.resources.getQuantityString(
            R.plurals.index_items,
            built.entries.size,
            built.entries.size,
        ),
    )
    if (built.stoppedEarly) line = context.getString(R.string.index_report_stopped, line)
    // A rebuild says what it changed. A first build has nothing to compare with, so it says
    // nothing rather than claiming every item is new.
    if (built.sameItems > 0) {
        line = context.getString(
            R.string.index_report_changed,
            line,
            context.resources.getQuantityString(
                R.plurals.index_new_items,
                built.newItems,
                built.newItems,
            ),
            context.resources.getQuantityString(
                R.plurals.index_same_items,
                built.sameItems,
                built.sameItems,
            ),
        )
    }
    if (built.foldersSkipped > 0) {
        line = context.getString(
            R.string.index_report_and,
            line,
            context.resources.getQuantityString(
                R.plurals.index_folders_unread,
                built.foldersSkipped,
                built.foldersSkipped,
            ),
        )
    }
    return line
}
