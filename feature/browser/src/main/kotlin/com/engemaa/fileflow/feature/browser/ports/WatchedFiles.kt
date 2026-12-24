package com.engemaa.fileflow.feature.browser.ports

import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.model.TrackChange
import com.engemaa.fileflow.core.model.TrackDiff
import com.engemaa.fileflow.core.model.TrackEntry
import com.engemaa.fileflow.core.model.TrackEvent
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
    /**
     * What has happened to it since he started following it, newest last.
     *
     * He asked for a log per tracked thing, kept, so a change noticed once is still there to
     * read a week later - the notice he gets when the app opens is only the newest line.
     */
    val log: List<TrackEvent> = emptyList(),
    /**
     * Folders only: what was inside it the last time the app looked.
     *
     * A folder is not followed by its own size - that is its children's - but by what is in
     * it, so the snapshot is the list of children and the comparison is against that.
     */
    val inside: List<TrackEntry> = emptyList(),
)

/** What became of a watched file, checked the next time the app opens. */
enum class WatchState {
    /** Still there, same size, same moment. */
    UNCHANGED,

    /** Still there, but its size or its moment is different. */
    CHANGED,

    /** Still there, in a different folder. */
    MOVED,

    /** Not where it was the last time it was seen. Not the same as deleted. */
    GONE,

    /** The app could not look: an offline server, a revoked grant, a folder it cannot read. */
    UNCHECKED,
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

    /** How many lines of a thing's log are kept. Older lines fall off the front. */
    const val LOG_LIMIT = 100

    /** Everything the rule found, stamped with the moment it was noticed. */
    fun events(
        watched: WatchedFile,
        now: StorageFile?,
        atMillis: Long,
        children: List<StorageFile> = emptyList(),
        elsewhere: Map<String, String> = emptyMap(),
        couldNotLook: Boolean = false,
        couldNotList: Boolean = false,
    ): List<TrackEvent> =
        TrackDiff.between(
            before = before(watched),
            after = after(watched, now, children),
            elsewhere = elsewhere,
            couldNotLook = couldNotLook,
            couldNotList = couldNotList,
        ).map { it.copy(atMillis = atMillis) }

    /** The record with these lines added, dropping the oldest past the cap. */
    fun withLog(
        watched: WatchedFile,
        events: List<TrackEvent>,
        cap: Int = LOG_LIMIT,
    ): WatchedFile = watched.copy(log = (watched.log + events).takeLast(cap))

    /** The record brought up to what the file looks like now, which is what the next check compares with. */
    fun refreshed(
        watched: WatchedFile,
        now: StorageFile,
        sha: String?,
        children: List<StorageFile> = emptyList(),
    ): WatchedFile = watched.copy(
        name = now.name,
        size = now.size,
        modifiedAt = now.modifiedAt,
        parentId = now.parentId ?: watched.parentId,
        sha = sha ?: watched.sha,
        inside = children.map { entry(it) },
    )

    /** One child, as the next check needs to remember it. */
    fun entry(file: StorageFile): TrackEntry = TrackEntry(
        id = file.id,
        name = file.name,
        isFolder = file.isDirectory,
        parentId = file.parentId,
        size = file.size,
        modifiedAt = file.modifiedAt,
    )

    private fun before(watched: WatchedFile): TrackSnapshot = TrackSnapshot(
        self = TrackEntry(
            id = watched.fileId,
            name = watched.name,
            isFolder = watched.isFolder,
            parentId = watched.parentId,
            size = watched.size,
            modifiedAt = watched.modifiedAt,
            sha = watched.sha,
        ),
        inside = watched.inside.associateBy { it.id },
    )

    private fun after(
        watched: WatchedFile,
        now: StorageFile?,
        children: List<StorageFile>,
    ): TrackSnapshot? = now?.let {
        TrackSnapshot(
            self = TrackEntry(
                id = it.id,
                name = it.name,
                isFolder = it.isDirectory,
                parentId = it.parentId,
                size = it.size,
                modifiedAt = it.modifiedAt,
                // A fingerprint is only comparable with another of the same file; the check
                // that takes one fills it in before asking.
                sha = watched.sha,
            ),
            inside = children.map(::entry).associateBy { child -> child.id },
        )
    }

    /**
     * What became of it, asked of the same rule the track log uses.
     *
     * Two answers to "did this change" would drift apart - one notice saying nothing happened
     * while the log says a line - so the decision is made once, in [TrackDiff], and this only
     * words it for the notice the app already shows.
     */
    fun stateOf(
        watched: WatchedFile,
        now: StorageFile?,
        children: List<StorageFile> = emptyList(),
    ): WatchState {
        return when (
            TrackDiff.between(before(watched), after(watched, now, children)).firstOrNull()?.change
        ) {
            null -> WatchState.UNCHANGED
            TrackChange.MOVED -> WatchState.MOVED
            TrackChange.NOT_FOUND -> WatchState.GONE
            TrackChange.EDITED, TrackChange.RENAMED, TrackChange.ADDED -> WatchState.CHANGED
            TrackChange.NOT_FOUND -> WatchState.GONE
            TrackChange.UNCHECKED -> WatchState.UNCHECKED
        }
    }

    /** The record to keep for [file], from the place it was picked in. */
    fun record(
        providerId: String,
        file: StorageFile,
        sha: String? = null,
        children: List<StorageFile> = emptyList(),
    ): WatchedFile = WatchedFile(
        providerId = providerId,
        fileId = file.id,
        name = file.name,
        size = file.size,
        modifiedAt = file.modifiedAt,
        parentId = file.parentId,
        isFolder = file.isDirectory,
        sha = sha,
        // A folder's first look is taken when he starts following it, so its log begins
        // empty instead of opening with everything inside it added at once.
        inside = children.map(::entry),
    )
}
