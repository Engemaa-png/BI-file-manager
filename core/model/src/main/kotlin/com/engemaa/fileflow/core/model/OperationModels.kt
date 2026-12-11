package com.engemaa.fileflow.core.model

/**
 * What to do when the destination already holds an item with that name.
 *
 * There is no ASK value on purpose: asking is a UI job. The screen asks, then
 * calls the engine with SKIP, REPLACE or RENAME, so the engine stays free of
 * dialogs and stays testable.
 */
enum class ConflictPolicy { SKIP, REPLACE, RENAME }

enum class ItemStatus { SUCCEEDED, SKIPPED, REPLACED, RENAMED, FAILED }

data class ItemResult(
    val name: String,
    val destinationName: String? = null,
    val status: ItemStatus,
    val message: String? = null,
)

/**
 * Per-item outcome of a batch operation. A batch is never atomic, so this
 * keeps partial failure visible instead of reporting a misleading success.
 */
data class OperationReport(
    val operation: String,
    val items: List<ItemResult>,
) {
    val total: Int get() = items.size

    val succeeded: Int
        get() = items.count {
            it.status == ItemStatus.SUCCEEDED ||
                it.status == ItemStatus.REPLACED ||
                it.status == ItemStatus.RENAMED
        }

    val failed: Int get() = items.count { it.status == ItemStatus.FAILED }

    val skipped: Int get() = items.count { it.status == ItemStatus.SKIPPED }

    val isFullSuccess: Boolean get() = items.isNotEmpty() && failed == 0 && skipped == 0

    val hasPartialFailure: Boolean get() = failed > 0 && succeeded > 0

    /** One line the UI can show without re-deriving anything. */
    fun summary(): String {
        if (items.isEmpty()) return "$operation: nothing to do"
        if (isFullSuccess) return "$operation: ${items.size} done"
        val parts = mutableListOf<String>()
        if (succeeded > 0) parts += "$succeeded done"
        if (skipped > 0) parts += "$skipped skipped"
        if (failed > 0) parts += "$failed failed"
        return "$operation: " + parts.joinToString(", ")
    }

    val firstFailureMessage: String?
        get() = items.firstOrNull { it.status == ItemStatus.FAILED }?.message
}

data class TransferProgress(
    val itemName: String,
    val itemIndex: Int,
    val itemCount: Int,
    val bytesCopied: Long,
    val totalBytes: Long? = null,
)
