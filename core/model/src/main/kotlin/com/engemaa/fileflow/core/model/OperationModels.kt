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
 * What a batch operation was.
 *
 * It is a kind rather than a word because the line that sums the operation up is said in the
 * language that is on, and a word written here could never be anything but English.
 */
enum class OperationKind { COPY, MOVE, DELETE, RENAME, RENAME_BY_PATTERN, REPLACE_IN_COMPARISON, EDIT_LINE, EXTRACT }

/**
 * Per-item outcome of a batch operation. A batch is never atomic, so this
 * keeps partial failure visible instead of reporting a misleading success.
 */
data class OperationReport(
    val kind: OperationKind,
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
