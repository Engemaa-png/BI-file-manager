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
 * the app created can be deleted again. A delete cannot be undone: there is no
 * recycle bin, so saying otherwise would be a lie about where the files went.
 */
data class LoggedOperation(
    val id: String,
    val kind: LoggedOperationKind,
    val summary: String,
    val atMillis: Long,
    val destinationParentId: String? = null,
    val entries: List<LoggedEntry> = emptyList(),
) {
    val undoable: Boolean
        get() = kind != LoggedOperationKind.DELETE && entries.isNotEmpty()

    /** What undo will do, said plainly, or null when there is nothing to undo. */
    val undoHint: String?
        get() = when {
            !undoable -> null
            kind == LoggedOperationKind.RENAME -> "Puts the old name back"
            kind == LoggedOperationKind.MOVE -> "Moves it back where it was"
            kind == LoggedOperationKind.COPY -> "Deletes the copies this made"
            kind == LoggedOperationKind.CREATE -> "Deletes what was created"
            kind == LoggedOperationKind.ZIP -> "Deletes the archive this made"
            else -> null
        }
}

/** How many operations the history keeps. */
object OperationLogRules {

    const val MAX_ENTRIES = 50

    /** Adds [operation] at the front and drops the oldest past the limit. */
    fun withOperation(history: List<LoggedOperation>, operation: LoggedOperation): List<LoggedOperation> =
        (listOf(operation) + history.filterNot { it.id == operation.id }).take(MAX_ENTRIES)

    fun without(history: List<LoggedOperation>, id: String): List<LoggedOperation> =
        history.filterNot { it.id == id }
}
