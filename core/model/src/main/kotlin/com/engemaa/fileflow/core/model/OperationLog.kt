package com.engemaa.fileflow.core.model

/** The operations worth remembering, in the order a person thinks of them. */
enum class LoggedOperationKind {
    CREATE,
    RENAME,
    COPY,
    MOVE,
    ZIP,
    EXTRACTED,
    DELETE,
    REPLACE,

    /** An index built for a group, which is work on the app's own records. */
    INDEX_BUILD,

    /** An index thrown away, with the group it belonged to named. */
    INDEX_DELETE,

    /**
     * Something the app was asked to follow changed while it was closed.
     *
     * Nothing moved by the app's own hand, which is why the row says "outside the app" and
     * why there is nothing to undo: the file was changed by something else, and putting it
     * back would be a change the app has no right to make.
     */
    TRACKED,
}

/**
 * One item as it was before an operation, so the operation can be reversed.
 *
 * [fileId] is the item after the operation where the provider gave us one, and
 * [name] is what it is called now, which is how an item is found again in a
 * destination folder. [originalParentId] and [originalName] are what it was.
 */
data class LoggedEntry(
    val fileId: String? = null,
    val name: String,
    val originalParentId: String? = null,
    val originalName: String? = null,
    /**
     * What the file held before a replace, so the replace can be taken back.
     *
     * Null on everything else, and null on a replace whose file was too big to keep a copy
     * of: the entry then says the text was too large to keep, and undo is not offered for it
     * rather than being offered and failing.
     */
    val previousText: String? = null,
    /** How many places a replace changed in this file. */
    val replacedPlaces: Int = 0,
    /**
     * Where it was and where it went, as a person reads a path.
     *
     * Kept as text rather than worked out later: an id is a real path on the phone but a
     * document id for a folder picked through the system picker, and a row has to still say
     * where a file was after the file has gone. Null on rows written before this was kept.
     */
    val fromPath: String? = null,
    val toPath: String? = null,
)

/**
 * A record of something that finished, kept so it can be undone or read back.
 *
 * Undo is only offered where it is honest. A rename can be renamed back, a move
 * can be moved back, a copy can have its copies removed, and a file or folder
 * the app created can be deleted again. A delete comes back only when the bin
 * took it, because that is where the file still is; one that was deleted for
 * good has nothing left to point at, and says so.
 */
data class LoggedOperation(
    val id: String,
    val kind: LoggedOperationKind,
    val atMillis: Long,
    val destinationParentId: String? = null,
    /**
     * What the destination is called, when the operation had one.
     *
     * A name, not a sentence: the page words the whole line, because only the page knows
     * which language is on. Storing "Copied 3 files to DCIM" made every history row English
     * on an Arabic screen.
     */
    val destinationName: String? = null,
    /** A create that made a folder rather than a file, which the count cannot say. */
    val madeFolder: Boolean = false,
    /**
     * When a held copy of a delete stops being recoverable.
     *
     * Null on everything but a delete that was kept, and null on a delete that was not: the
     * row says which, because a way back that has expired is not a way back.
     */
    val heldUntil: Long? = null,
    /**
     * The sentence an older build stored with this row, kept so it still says what happened.
     *
     * New rows leave it empty and are worded from their facts in the language that is on. A
     * row with neither would show nothing at all, which reads as broken.
     */
    val legacySummary: String? = null,
    val entries: List<LoggedEntry> = emptyList(),
    /**
     * Whether he asked to keep this one.
     *
     * A saved row is never dropped to make room: the list is a window on the last fifty
     * things that happened, and this is the one he said mattered.
     */
    val saved: Boolean = false,
    /**
     * Whether he put this one out of sight without deleting it.
     *
     * He asked to pick several rows and hide them. Hiding is not deleting: the row keeps
     * everything it knows, and the Hidden part of the history is where it comes back from.
     */
    val hidden: Boolean = false,
) {
    /**
     * Whether the bin took these deletes, which is the only way a delete comes back.
     *
     * The entries of a bin delete carry the bin item's id; a permanent delete has nothing
     * to point at, so it stays as it is.
     */
    val fromBin: Boolean
        get() = kind == LoggedOperationKind.DELETE &&
            entries.isNotEmpty() &&
            entries.all { it.fileId != null }

    val undoable: Boolean
        get() = entries.isNotEmpty() && when (kind) {
            LoggedOperationKind.DELETE -> fromBin
            // A replace comes back only when the text it overwrote was kept.
            LoggedOperationKind.REPLACE -> entries.all { it.previousText != null }
            // An index is the app's own record of files, not the files: there is nothing in
            // the folders to put back, so it is not offered.
            LoggedOperationKind.INDEX_BUILD, LoggedOperationKind.INDEX_DELETE -> false
            else -> true
        }

}

/**
 * How long an undo can be taken back.
 *
 * He asked for five minutes: long enough to notice a mistake he undid by mistake, short
 * enough that a redo never lands on a folder that has moved on since.
 */
object RedoRules {

    const val WINDOW_MILLIS = 5 * 60 * 1000L

    fun canRedo(undoneAt: Long, now: Long): Boolean =
        now - undoneAt in 0..WINDOW_MILLIS
}

/** How many operations the history keeps. */
object OperationLogRules {

    const val MAX_ENTRIES = 50

    /** The sizes he can choose from: how many operations the history keeps. */
    val KEEP_CHOICES = listOf(50, 100, 250, 500)

    /** Adds [operation] at the front and drops the oldest past the limit. */
    fun withOperation(
        history: List<LoggedOperation>,
        operation: LoggedOperation,
        keep: Int = MAX_ENTRIES,
    ): List<LoggedOperation> {
        val others = history.filterNot { it.id == operation.id }
        val recent = others.filterNot { it.saved }.take((keep.coerceAtLeast(1) - 1).coerceAtLeast(0))
        val saved = others.filter { it.saved }
        // Newest first, as it was; the saved rows keep their place behind it and never count
        // against the window, so the one he said mattered cannot fall off the end.
        return listOf(operation) + saved + recent
    }

    fun without(history: List<LoggedOperation>, id: String): List<LoggedOperation> =
        history.filterNot { it.id == id }
}
