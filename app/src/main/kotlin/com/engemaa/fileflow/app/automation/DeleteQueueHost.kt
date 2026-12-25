package com.engemaa.fileflow.app.automation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.engemaa.fileflow.app.data.DeleteQueueStore
import com.engemaa.fileflow.core.automation.DeleteQueue
import com.engemaa.fileflow.core.automation.QueueState
import com.engemaa.fileflow.core.automation.QueuedForDeletion
import com.engemaa.fileflow.core.bin.BinKeeper
import com.engemaa.fileflow.core.bin.BinKind
import com.engemaa.fileflow.core.bin.BinOutcome
import com.engemaa.fileflow.core.bin.BinTrigger
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The delete queue as the bin shows it, with the three answers wired to the files.
 *
 * Approving is the only one that touches a file, and it does what the bin always does with
 * a delete: the file is copied into the bin first and removed only once the bin has it, so an
 * approval that fails half way leaves the file where it was and the entry in the queue.
 * Rejecting and "not sure" only change the entry, because neither of them is a decision about
 * the file.
 */
@Composable
fun DeleteQueueHost(
    keeper: () -> BinKeeper?,
    onChanged: () -> Unit = {},
) {
    val context = LocalContext.current
    val store = remember { DeleteQueueStore(context) }
    val scope = rememberCoroutineScope()
    var version by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf(emptySet<String>()) }
    val entries = remember(version) { DeleteQueue.asking(store.read()) }

    DeleteQueueSection(
        entries = entries,
        selected = selected,
        onToggle = { id ->
            selected = if (id in selected) selected - id else selected + id
        },
        onApprove = { ids ->
            scope.launch {
                val went = withContext(Dispatchers.IO) { approve(ids, store, keeper()) }
                if (went.isNotEmpty()) store.remove(went)
                selected = emptySet()
                version++
                onChanged()
            }
        },
        onReject = { ids ->
            store.setState(ids, QueueState.REJECTED)
            selected = emptySet()
            version++
            onChanged()
        },
        onNotSure = { ids ->
            store.setState(ids, QueueState.NOT_SURE)
            selected = emptySet()
            version++
            onChanged()
        },
    )
}

/**
 * Moving the approved files into the bin, and saying which of them made it.
 *
 * A file the bin would not take keeps its entry: the queue is the only place that says the
 * rule still wants it gone, and dropping the entry would quietly forget that.
 */
private fun approve(
    ids: Set<String>,
    store: DeleteQueueStore,
    keeper: BinKeeper?,
): Set<String> {
    if (keeper == null) return emptySet()
    val entries: List<QueuedForDeletion> = store.read().filter { it.id in ids }
    val went = mutableSetOf<String>()
    entries.forEach { entry ->
        val file = File(entry.file.id)
        if (!file.isFile) {
            // Nothing to keep: the file is already gone, so the entry has nothing left to ask.
            went += entry.id
            return@forEach
        }
        val outcome = keeper.keep(
            name = file.name,
            originalFolderId = entry.file.folderPath,
            originalPath = entry.file.id,
            kind = BinKind.FILE,
            originalBytes = file.length(),
            trigger = BinTrigger.DELETE,
        ) { output -> file.inputStream().use { it.copyTo(output) } }
        if (outcome is BinOutcome.Kept && file.delete()) went += entry.id
    }
    return went
}
