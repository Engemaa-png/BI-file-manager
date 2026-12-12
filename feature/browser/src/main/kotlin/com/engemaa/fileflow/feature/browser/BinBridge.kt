package com.engemaa.fileflow.feature.browser

import com.engemaa.fileflow.core.bin.BinTrigger
import com.engemaa.fileflow.core.model.StorageFile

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
     * A folder is not offered: the bin holds files, and a folder's contents would
     * have to be copied one by one, which is the next step rather than this one.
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
}
