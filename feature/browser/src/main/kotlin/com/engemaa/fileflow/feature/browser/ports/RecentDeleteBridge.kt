package com.engemaa.fileflow.feature.browser.ports

import com.engemaa.fileflow.core.model.StorageFile

/**
 * The copy a delete leaves behind for five minutes when the bin is off.
 *
 * The browser knows a delete can be taken back; the app owns the storage that makes it
 * possible. Nothing here is a bin: the file leaves its folder at once, and what this keeps is
 * a way back for as long as the history row promises.
 */
interface RecentDeleteBridge {

    /** Copies what is about to be deleted, and gives back the id the undo needs. */
    suspend fun hold(file: StorageFile, parentId: String, parentName: String): String?

    /** Whether that held copy is still there, and when it stops being one. */
    fun held(holdId: String): HeldDelete?

    /** Puts it back where it came from. */
    suspend fun restore(holdId: String): Boolean

    fun drop(holdId: String)

    /** Drops every held copy whose five minutes are up. */
    fun purge()
}

/** One held delete, as the screen needs to word it. */
data class HeldDelete(
    /** What the folder it came from is called. */
    val parentName: String,
    val name: String,
    val expiresAt: Long,
)
