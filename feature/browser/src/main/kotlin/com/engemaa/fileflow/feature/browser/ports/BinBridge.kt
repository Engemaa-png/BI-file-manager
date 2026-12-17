package com.engemaa.fileflow.feature.browser.ports

import com.engemaa.fileflow.core.bin.BinItem
import com.engemaa.fileflow.core.bin.BinTrigger
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.bin.BinSummary

/**
 * The browser knows a delete should be recoverable but not where the bin keeps
 * its files, so the app supplies this. A delete asks here first: when the bin
 * holds the file, the delete can go ahead; when it cannot be held, the file is
 * left where it is rather than removed for good.
 */
interface BinBridge {

    /** Whether work of this kind goes to the bin under the user's settings. */
    fun keeps(trigger: BinTrigger): Boolean

    /**
     * Offers one file to the bin and says whether it is held there now.
     *
     * A folder is held as one archive of its contents, so a delete of a folder is
     * recoverable in the same way a file is.
     */
    suspend fun keep(
        file: StorageFile,
        folderId: String,
        path: String,
        trigger: BinTrigger,
    ): Boolean

    /**
     * Records that a file was moved or renamed rather than removed.
     *
     * Nothing is copied: the file is still on the device. [pathBefore] is where it
     * came from and [pathNow] where it is, so a restore can copy it back and the
     * bin can say plainly when the file has moved again since.
     */
    suspend fun note(
        file: StorageFile,
        folderId: String,
        pathBefore: String,
        pathNow: String,
        trigger: BinTrigger,
    ): Boolean

    /** Whether the file a note points at is still where the note says it is. */
    suspend fun stillThere(item: BinItem): Boolean

    /** Everything the bin is holding or pointing at, newest first. */
    fun items(): List<BinItem>

    /** The line above the list: how much, how many, for how long. */
    fun facts(): BinSummary

    /**
     * Puts one item back into the folder the user is looking at.
     *
     * A held file is written out of the bin; a note is copied from where the file
     * lives now. False means it could not be done, and the message says why
     * rather than leaving a row that looks restored.
     */
    suspend fun restore(id: String, intoFolderId: String): Boolean

    /** Forgets one item. For a note that only means dropping the row. */
    fun drop(id: String): Boolean

    /** Empties the bin, and says how many went. */
    fun empty(): Int
}
