package com.engemaa.fileflow.feature.browser.ports

import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.feature.browser.ports.BinBridge.BinKeep

/**
 * What a delete does with each file it was given.
 *
 * A file the bin takes is copied into the bin and then removed from where it
 * was: putting a file aside is not the same as leaving it in place, which is
 * what it used to do, so the file stayed in the folder and the delete looked
 * like it had not happened. A file the bin does not keep goes for good, and a
 * file the bin could not copy is left where it is, because removing it then
 * would lose it.
 */
data class DeletePlan(
    /** In the bin now, and to be removed from where it was. */
    val held: List<StorageFile>,
    /** Not kept by the bin, so removed from the device for good. */
    val gone: List<StorageFile>,
    /** Left alone: the bin could not take a copy. */
    val leftAlone: List<StorageFile>,
) {
    /** Everything the delete has to remove from the device. */
    val toDelete: List<StorageFile> get() = held + gone

    val isEmpty: Boolean get() = toDelete.isEmpty() && leftAlone.isEmpty()
}

/**
 * Sorts the bin's answers for one delete into what is removed and what stays.
 *
 * A file with no answer was not offered to the bin at all, which means the user
 * has the bin off for deletes, so it goes for good.
 */
fun planDelete(files: List<StorageFile>, outcomes: Map<String, BinKeep>): DeletePlan {
    val held = mutableListOf<StorageFile>()
    val gone = mutableListOf<StorageFile>()
    val leftAlone = mutableListOf<StorageFile>()
    files.forEach { file ->
        when (outcomes[file.id]) {
            BinKeep.KEPT -> held += file
            BinKeep.REFUSED, null -> gone += file
            BinKeep.FAILED -> leftAlone += file
        }
    }
    return DeletePlan(held = held, gone = gone, leftAlone = leftAlone)
}
