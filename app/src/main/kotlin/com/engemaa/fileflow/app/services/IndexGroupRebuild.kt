package com.engemaa.fileflow.app.services

import android.content.Context
import android.os.Environment
import com.engemaa.fileflow.core.index.IndexQuery
import com.engemaa.fileflow.core.storage.StorageProvider
import com.engemaa.fileflow.core.storage.filesystem.FileSystemStorageProvider
import com.engemaa.fileflow.app.automation.IndexGroupRebuilder
import com.engemaa.fileflow.app.automation.ReindexOutcome
import com.engemaa.fileflow.app.data.SearchIndexStore
import com.engemaa.fileflow.app.R

/**
 * Rebuilding one index group from inside an automation run.
 *
 * The one rule this keeps: a rebuild an automation asked for runs no rule. The walk it
 * makes is the action's own, so the "after a scan" hook is left out on purpose - with it
 * in, a rule whose trigger is "after a scan" and whose action rebuilds a group would set
 * itself off again every time it finished, for as long as the phone was on. That is the
 * loop this class exists to prevent, and the test next to it is what holds it.
 */
internal object IndexGroupRebuild {

    /** The rebuilder a run uses, over the phone's own storage. */
    fun of(
        context: Context,
        provider: StorageProvider = deviceProvider(context),
        rootFolderId: String = rootFolder(context),
        rootFolderName: String = "Internal storage",
        /**
         * What to do when a walk finishes.
         *
         * Left empty by an automation action, which must not set rules off. Wired by the
         * clock, because a rebuild it starts is a scan the app began on its own, the same
         * as one he started, and "after a scan" means after any scan.
         */
        onScanFinished: () -> Unit = {},
    ): IndexGroupRebuilder = object : IndexGroupRebuilder {
        override suspend fun rebuild(groupId: String): ReindexOutcome {
            val store = SearchIndexStore(context)
            val group = store.group(groupId)
                ?: return ReindexOutcome(
                    false,
                    context.getString(R.string.index_rebuild_gone),
                )
            // A group whose files came from another place (a server) is not rebuilt over
            // the phone's storage: it would replace its entries with the wrong ones.
            val foreign = store.search(listOf(groupId), IndexQuery(text = ""), limit = 1)
                .firstOrNull { it.providerId != provider.providerId }
            if (foreign != null) {
                return ReindexOutcome(
                    false,
                    context.getString(R.string.index_rebuild_foreign),
                )
            }
            val built = buildIndexGroup(
                store = store,
                provider = provider,
                rootFolderId = rootFolderId,
                rootFolderName = rootFolderName,
                group = group,
                onScanFinished = onScanFinished,
            )
            return ReindexOutcome(true, buildReportLine(context, group, built))
        }
    }

    private fun deviceProvider(context: Context): StorageProvider = FileSystemStorageProvider(
        context = context.applicationContext,
        shareAuthority = context.packageName + ".files",
    )

    private fun rootFolder(context: Context): String =
        Environment.getExternalStorageDirectory()?.absolutePath ?: "/storage/emulated/0"
}
