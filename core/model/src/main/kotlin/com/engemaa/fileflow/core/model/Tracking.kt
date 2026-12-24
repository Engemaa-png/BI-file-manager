package com.engemaa.fileflow.core.model

/**
 * What a tracked thing looked like at one moment, and what changed since.
 *
 * He asked for tracking on Dec 16 and again on Dec 23: pick a folder or a file, and on each
 * open the app goes and looks, records what changed - including changes made outside the app -
 * and keeps a log per tracked thing. The hard part is not noticing that something changed; it
 * is saying which change it was. A file that is no longer where it was may have been moved,
 * renamed or deleted, and those are three different sentences in a log, so the decision is
 * here, on its own, away from the screens and the storage, where it can be tested.
 */

/** One item as it was seen: what it is called, where it sits, and what it holds. */
data class TrackEntry(
    val id: String,
    val name: String,
    val isFolder: Boolean = false,
    val parentId: String? = null,
    val size: Long? = null,
    val modifiedAt: Long? = null,
    /** The fingerprint of the contents. A file's own, or a folder's whole subtree. */
    val sha: String? = null,
)

/** A tracked thing at one moment: itself, and, for a folder, what is inside it. */
data class TrackSnapshot(
    val self: TrackEntry,
    val inside: Map<String, TrackEntry> = emptyMap(),
)

/** The kinds of change a log records. */
enum class TrackChange {
    /** A file's contents changed. */
    EDITED,

    /** Something is inside the tracked folder that was not there before. */
    ADDED,

    /** Something that was there is gone and is not anywhere the app can see. */
    DELETED,

    /** The same thing, in the same place, with a new name. */
    RENAMED,

    /** The same thing, somewhere else. */
    MOVED,
}

/** One line of a track log. */
data class TrackEvent(
    val change: TrackChange,
    /** The id of the thing that changed: the tracked thing itself, or something inside it. */
    val id: String,
    /** What it is called now, or was called when it went. */
    val name: String,
    /** Where it was, and where it is, for a move; the old name and the new one for a rename. */
    val from: String? = null,
    val to: String? = null,
    val isFolder: Boolean = false,
    /** When it was noticed. The rule is pure and does not know the time; the check stamps it. */
    val atMillis: Long = 0L,
)

object TrackDiff {

    /**
     * What changed between two looks at the same tracked thing.
     *
     * [before] null is the first look: it is the baseline, and nothing is reported, because
     * everything would otherwise be news. [after] null is the tracked thing itself being gone.
     *
     * [elsewhere] maps the id of something that has left this place to the name of the other
     * tracked place that now holds it. That is what turns "gone" into "moved": the app only
     * knows what it is looking at, so a file that left a tracked folder and turned up in
     * another tracked folder is a move, and one that left and turned up nowhere is a delete.
     */
    fun between(
        before: TrackSnapshot?,
        after: TrackSnapshot?,
        elsewhere: Map<String, String> = emptyMap(),
    ): List<TrackEvent> {
        if (before == null) return emptyList()
        if (after == null) {
            val was = before.self
            val nowAt = elsewhere[was.id]
            return listOf(
                if (nowAt != null) {
                    TrackEvent(
                        change = TrackChange.MOVED,
                        id = was.id,
                        name = was.name,
                        from = was.parentId,
                        to = nowAt,
                        isFolder = was.isFolder,
                    )
                } else {
                    TrackEvent(
                        change = TrackChange.DELETED,
                        id = was.id,
                        name = was.name,
                        from = was.parentId,
                        isFolder = was.isFolder,
                    )
                },
            )
        }
        val events = mutableListOf<TrackEvent>()
        // The tracked thing itself.
        events += own(before.self, after.self, elsewhere)
        // And everything inside it, when it is a folder.
        before.inside.forEach { (id, was) ->
            val now = after.inside[id]
            if (now == null) {
                val nowAt = elsewhere[id]
                events += if (nowAt != null) {
                    TrackEvent(TrackChange.MOVED, id, was.name, was.parentId, nowAt, was.isFolder)
                } else {
                    TrackEvent(TrackChange.DELETED, id, was.name, was.parentId, null, was.isFolder)
                }
            } else {
                events += own(was, now, elsewhere)
            }
        }
        after.inside.forEach { (id, now) ->
            if (id !in before.inside) {
                val cameFrom = elsewhere[id]
                events += if (cameFrom != null) {
                    TrackEvent(TrackChange.MOVED, id, now.name, cameFrom, now.parentId, now.isFolder)
                } else {
                    TrackEvent(TrackChange.ADDED, id, now.name, null, now.parentId, now.isFolder)
                }
            }
        }
        return events
    }

    /** What changed about one item that is present in both looks. */
    private fun own(
        was: TrackEntry,
        now: TrackEntry,
        elsewhere: Map<String, String>,
    ): List<TrackEvent> {
        val events = mutableListOf<TrackEvent>()
        // A provider that will not say which folder a file is in is not evidence that it
        // moved: the place is only different when both answers are known and differ.
        val moved = was.parentId != null && now.parentId != null && was.parentId != now.parentId
        if (moved) {
            // A thing that is somewhere else is a move, even if it was renamed on the way:
            // one line saying where it went is what a log is for.
            events += TrackEvent(
                change = TrackChange.MOVED,
                id = now.id,
                name = now.name,
                from = was.parentId,
                to = elsewhere[now.id] ?: now.parentId,
                isFolder = now.isFolder,
            )
        } else if (was.name != now.name) {
            events += TrackEvent(
                change = TrackChange.RENAMED,
                id = now.id,
                name = now.name,
                from = was.name,
                to = now.name,
                isFolder = now.isFolder,
            )
        }
        // A fingerprint says it exactly, but it is not always there: hashing every file of a
        // followed folder on every open would cost more than the log is worth, so the two
        // facts a file carries - its size and when it was last written - stand in for it.
        val edited = if (was.sha != null && now.sha != null) {
            was.sha != now.sha
        } else {
            was.size != now.size || was.modifiedAt != now.modifiedAt
        }
        if (edited) {
            events += TrackEvent(
                change = TrackChange.EDITED,
                id = now.id,
                name = now.name,
                from = was.sha,
                to = now.sha,
                isFolder = now.isFolder,
            )
        }
        return events
    }
}
