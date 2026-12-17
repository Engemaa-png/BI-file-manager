package com.engemaa.fileflow.feature.browser.ports

import com.engemaa.fileflow.core.bin.BinItem
import com.engemaa.fileflow.core.bin.BinTrigger
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.bin.BinSummary

/**
 * The browser knows a delete should be recoverable but not where the bin keeps
 * its files, so the app supplies this. A delete asks here first: when the bin
 * takes a copy, the delete removes the original; when the settings do not keep
 * that kind of work, the file goes for good; and when the copy fails, the file
 * stays where it is rather than being lost.
 */
interface BinBridge {

    /** What became of one file offered to the bin. */
    enum class BinKeep {
        /** The bin has a copy, so the file can be removed from where it was. */
        KEPT,
        /** The user's settings do not keep this kind of work. */
        REFUSED,
        /** The copy could not be made, so the file must stay where it is. */
        FAILED,
    }

    /** Whether work of this kind goes to the bin under the user's settings. */
    fun keeps(trigger: BinTrigger): Boolean

    /**
     * Offers one file to the bin and says what became of it.
     *
     * A folder is held as one archive of its contents, so a delete of a folder is
     * recoverable in the same way a file is. A caller removes the file only when
     * the answer is [BinKeep.KEPT]: a refused file goes for good by the caller's
     * own rules, and a failed copy leaves the file where it is.
     */
    suspend fun keep(
        file: StorageFile,
        folderId: String,
        path: String,
        trigger: BinTrigger,
    ): BinKeep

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
