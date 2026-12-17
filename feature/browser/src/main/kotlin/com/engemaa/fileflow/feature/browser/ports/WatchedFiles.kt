package com.engemaa.fileflow.feature.browser.ports

import com.engemaa.fileflow.core.model.StorageFile

/**
 * A file he asked the app to keep an eye on, as it looked when he asked.
 *
 * Only the facts that say whether it changed: its size and the moment it was last changed.
 * Where it sits is kept too, so a file that was moved is told apart from one that was edited.
 */
data class WatchedFile(
    val providerId: String,
    val fileId: String,
    val name: String,
    val size: Long?,
    val modifiedAt: Long?,
    val parentId: String?,
)

/** What became of a watched file, checked the next time the app opens. */
enum class WatchState {
    /** Still there, same size, same moment. */
    UNCHANGED,

    /** Still there, but its size or its moment is different. */
    CHANGED,

    /** Still there, in a different folder. */
    MOVED,

    /** Not there any more. */
    GONE,
}

/**
 * Where a watched file is kept between runs of the app.
 *
 * A plain interface, so the browser does not know whether it is a preferences file or
 * something else, and so the check can be tested without one.
 */
interface WatchedFilesRepository {
    fun all(providerId: String): List<WatchedFile>
    fun add(file: WatchedFile)
    fun remove(providerId: String, fileId: String)
    fun isWatched(providerId: String, fileId: String): Boolean
}

/**
 * Comparing a file with the way it was when he picked it.
 *
 * A file that is gone is not a change: it is the stronger thing to be told, so it wins. A
 * move is checked before an edit, because a moved file's new folder is the part he cannot
 * guess from the row it used to be on.
 */
object WatchedFiles {

    fun stateOf(watched: WatchedFile, now: StorageFile?): WatchState = when {
        now == null -> WatchState.GONE
        now.parentId != null && watched.parentId != null && now.parentId != watched.parentId ->
            WatchState.MOVED
        now.size != watched.size || now.modifiedAt != watched.modifiedAt -> WatchState.CHANGED
        else -> WatchState.UNCHANGED
    }

    /** The record to keep for [file], from the place it was picked in. */
    fun record(providerId: String, file: StorageFile): WatchedFile = WatchedFile(
        providerId = providerId,
        fileId = file.id,
        name = file.name,
        size = file.size,
        modifiedAt = file.modifiedAt,
        parentId = file.parentId,
    )
}
