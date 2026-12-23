package com.engemaa.fileflow.feature.browser.ports

import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.model.TrackChange
import com.engemaa.fileflow.core.model.TrackDiff
import com.engemaa.fileflow.core.model.TrackEntry
import com.engemaa.fileflow.core.model.TrackSnapshot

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
    /** Whether what he follows is a folder, which is measured by what is inside it. */
    val isFolder: Boolean = false,
    /** The fingerprint of the contents, when the app has taken one. */
    val sha: String? = null,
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

    /**
     * What became of it, asked of the same rule the track log uses.
     *
     * Two answers to "did this change" would drift apart - one notice saying nothing happened
     * while the log says a line - so the decision is made once, in [TrackDiff], and this only
     * words it for the notice the app already shows.
     */
    fun stateOf(watched: WatchedFile, now: StorageFile?): WatchState {
        val before = TrackSnapshot(
            self = TrackEntry(
                id = watched.fileId,
                name = watched.name,
                isFolder = watched.isFolder,
                parentId = watched.parentId,
                size = watched.size,
                modifiedAt = watched.modifiedAt,
                sha = watched.sha,
            ),
        )
        val after = now?.let {
            TrackSnapshot(
                self = TrackEntry(
                    id = it.id,
                    name = it.name,
                    isFolder = it.isDirectory,
                    parentId = it.parentId,
                    size = it.size,
                    modifiedAt = it.modifiedAt,
                    // A fingerprint is only comparable with another of the same file; the
                    // check that takes one fills it in before asking.
                    sha = watched.sha,
                ),
            )
        }
        return when (TrackDiff.between(before, after).firstOrNull()?.change) {
            null -> WatchState.UNCHANGED
            TrackChange.MOVED -> WatchState.MOVED
            TrackChange.DELETED -> WatchState.GONE
            TrackChange.EDITED, TrackChange.RENAMED, TrackChange.ADDED -> WatchState.CHANGED
        }
    }

    /** The record to keep for [file], from the place it was picked in. */
    fun record(providerId: String, file: StorageFile, sha: String? = null): WatchedFile = WatchedFile(
        providerId = providerId,
        fileId = file.id,
        name = file.name,
        size = file.size,
        modifiedAt = file.modifiedAt,
        parentId = file.parentId,
        isFolder = file.isDirectory,
        sha = sha,
    )
}
