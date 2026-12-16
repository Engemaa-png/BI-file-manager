package com.engemaa.fileflow.core.model

/**
 * Where an operation stands.
 *
 * This is the journal's own vocabulary, not the screen's: it records what the
 * app set out to do and how far it got, so that an operation that stopped
 * halfway can be explained afterwards instead of guessed at.
 */
enum class JournalState {
    /** Written down before anything was touched. */
    QUEUED,

    /** Work is under way. */
    RUNNING,

    /** Every item was attempted and none failed. */
    SUCCEEDED,

    /** Some items finished and some failed. */
    PARTIALLY_SUCCEEDED,

    /** Nothing finished. */
    FAILED,

    /** The user stopped it. */
    CANCELLED,

    /**
     * The app cannot prove what happened: the work stopped without saying
     * whether the last step landed. This is never reported as success.
     */
    NEEDS_RECOVERY,
    ;

    /** True while the outcome is not yet known, which is what a startup scan looks for. */
    val isOpen: Boolean
        get() = this == QUEUED || this == RUNNING || this == NEEDS_RECOVERY

    companion object {
        fun fromName(name: String?): JournalState =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: NEEDS_RECOVERY
    }
}

/**
 * One operation as it was written down.
 *
 * [operation] is the word the app uses for it, [source] and [destination] are
 * the names a person would recognise, and the counts are what the journal knew
 * at the last checkpoint. No file contents, no credentials, and no long lists:
 * the journal explains an operation, it does not reproduce the disk.
 */
data class JournalEntry(
    val id: String,
    val operation: String,
    val source: String,
    val destination: String?,
    val startedAt: Long,
    val updatedAt: Long,
    val total: Int,
    val completed: Int,
    val failed: Int,
    val state: JournalState,
    val lastMessage: String? = null,
    /**
     * Enough of the request to run it again when that is safe, or null when it
     * is not. Only operations that can be repeated without losing anything
     * carry one, and the request is what the notice runs when he asks it to
     * finish the job.
     */
    val repeat: RepeatRequest? = null,
) {
    /** Whether the app can offer to finish this one. */
    val repeatable: Boolean get() = repeat != null

    val isOpen: Boolean get() = state.isOpen

    /** Items the journal never saw finish or fail. */
    val unaccounted: Int get() = (total - completed - failed).coerceAtLeast(0)
}

/**
 * Where journal entries live.
 *
 * Kept as an interface so the rules below can be tested against an in-memory
 * list, and the app can keep its entries in SQLite without the rules knowing.
 */
interface OperationJournal {
    fun begin(entry: JournalEntry)

    fun checkpoint(id: String, completed: Int, failed: Int, lastMessage: String? = null)

    fun finish(
        id: String,
        state: JournalState,
        completed: Int,
        failed: Int,
        lastMessage: String? = null,
    )

    fun entry(id: String): JournalEntry?

    /** Entries whose outcome is not known yet, newest first. */
    fun open(): List<JournalEntry>

    /** Every entry, newest first, for the history screen. */
    fun recent(limit: Int = 20): List<JournalEntry>

    /** Drops old finished entries, and never touches an open one. */
    fun prune(keep: Int = 50)
}

/** A journal that keeps everything in memory, for tests and as a safe default. */
class InMemoryJournal : OperationJournal {

    private val entries = LinkedHashMap<String, JournalEntry>()

    override fun begin(entry: JournalEntry) {
        entries[entry.id] = entry
    }

    override fun checkpoint(id: String, completed: Int, failed: Int, lastMessage: String?) {
        val current = entries[id] ?: return
        entries[id] = current.copy(
            completed = completed,
            failed = failed,
            lastMessage = lastMessage ?: current.lastMessage,
            updatedAt = maxOf(current.updatedAt, System.currentTimeMillis()),
            state = if (current.state == JournalState.QUEUED) JournalState.RUNNING else current.state,
        )
    }

    override fun finish(
        id: String,
        state: JournalState,
        completed: Int,
        failed: Int,
        lastMessage: String?,
    ) {
        val current = entries[id] ?: return
        entries[id] = current.copy(
            completed = completed,
            failed = failed,
            state = state,
            lastMessage = lastMessage ?: current.lastMessage,
            updatedAt = maxOf(current.updatedAt, System.currentTimeMillis()),
        )
    }

    override fun entry(id: String): JournalEntry? = entries[id]

    override fun open(): List<JournalEntry> =
        entries.values.filter { it.isOpen }.sortedByDescending { it.startedAt }

    override fun recent(limit: Int): List<JournalEntry> =
        entries.values.sortedByDescending { it.startedAt }.take(limit)

    override fun prune(keep: Int) {
        val finished = entries.values
            .filterNot { it.isOpen }
            .sortedByDescending { it.startedAt }
        finished.drop(keep).forEach { entries.remove(it.id) }
    }
}
