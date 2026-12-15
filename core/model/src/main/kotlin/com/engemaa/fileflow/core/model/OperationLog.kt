package com.engemaa.fileflow.core.model

/** The operations worth remembering, in the order a person thinks of them. */
enum class LoggedOperationKind { CREATE, RENAME, COPY, MOVE, ZIP, DELETE }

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
    val summary: String,
    val atMillis: Long,
    val destinationParentId: String? = null,
    val entries: List<LoggedEntry> = emptyList(),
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
        get() = entries.isNotEmpty() && (kind != LoggedOperationKind.DELETE || fromBin)

    /** What undo will do, said plainly, or null when there is nothing to undo. */
    val undoHint: String?
        get() = when {
            !undoable -> null
            kind == LoggedOperationKind.RENAME -> "Puts the old name back"
            kind == LoggedOperationKind.MOVE -> "Moves it back where it was"
            kind == LoggedOperationKind.COPY -> "Deletes the copies this made"
            kind == LoggedOperationKind.CREATE -> "Deletes what was created"
            kind == LoggedOperationKind.ZIP -> "Deletes the archive this made"
            kind == LoggedOperationKind.DELETE -> "Puts it back from the bin"
            else -> null
        }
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
    ): List<LoggedOperation> =
        (listOf(operation) + history.filterNot { it.id == operation.id })
            .take(keep.coerceAtLeast(1))

    fun without(history: List<LoggedOperation>, id: String): List<LoggedOperation> =
        history.filterNot { it.id == id }
}
