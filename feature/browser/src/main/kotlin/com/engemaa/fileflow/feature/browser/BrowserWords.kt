package com.engemaa.fileflow.feature.browser

import androidx.annotation.StringRes
import com.engemaa.fileflow.core.archive.ZipExtractReport
import com.engemaa.fileflow.core.model.ItemProblem
import com.engemaa.fileflow.core.model.ItemResult
import com.engemaa.fileflow.core.model.OperationKind
import com.engemaa.fileflow.core.model.OperationReport
import com.engemaa.fileflow.core.model.TextBytes
import com.engemaa.fileflow.feature.browser.ports.DeletePlan
import com.engemaa.fileflow.feature.browser.ports.StorageWords

/**
 * The lines the browser says when something finishes, put together out of the pieces the
 * language needs.
 *
 * Nothing here is English. A line with a number in it is a [Message.Count], so the plural is
 * the one that language uses for that count; a sentence with other lines inside it is a
 * [Message.Around], so a language can put the number and the name where its own grammar wants
 * them; several lines said one after another are a [Message.Run]. The screen writes it.
 */
object BrowserWords {

    /**
     * Says what went to the bin and what was left alone.
     *
     * [removed] is a report that already worded itself, kept because a delete that removed the
     * files for good has its own summary to say; it is only used when there is nothing else.
     */
    fun deleteSummary(plan: DeletePlan, removed: Message?, goneAlready: Int): Message {
        val parts = mutableListOf<Message>()
        if (plan.held.isNotEmpty()) {
            parts += Message.Count(R.plurals.msg_delete_in_bin, plan.held.size)
        }
        if (plan.gone.isNotEmpty()) {
            parts += Message.Count(R.plurals.msg_delete_done, plan.gone.size)
        }
        if (plan.leftAlone.isNotEmpty()) {
            parts += Message.Count(R.plurals.msg_delete_left_alone, plan.leftAlone.size)
        }
        if (goneAlready > 0) {
            parts += Message.Count(R.plurals.msg_delete_already_gone, goneAlready)
        }
        if (parts.isEmpty()) return removed ?: Message.Words(R.string.msg_nothing_to_delete)
        return if (parts.size == 1) parts.first() else Message.Run(parts)
    }

    /** How many items a collection took, and how many of them it already had. */
    fun addedToCollection(added: Int, name: Message, skipped: Int): Message {
        val took = Message.Around(
            R.string.msg_added_to_named,
            listOf(Message.Count(R.plurals.msg_item_count, added), name),
        )
        if (skipped <= 0) return took
        return Message.Run(listOf(took, Message.Count(R.plurals.msg_already_there, skipped)))
    }

    /** What a replace inside the comparison changed, and in how many files. */
    fun replacedIn(places: Int, files: Int): Message = Message.Around(
        R.string.msg_replaced_in,
        listOf(
            Message.Count(R.plurals.msg_replaced_places, places),
            Message.Count(R.plurals.msg_replaced_files, files),
        ),
    )

    /** Why a file could not be compared, in words that name it. */
    fun compareRefusal(name: String, reason: TextBytes.Refusal): Message = when (reason) {
        TextBytes.Refusal.UTF16 -> Message.Words(R.string.msg_compare_utf16, listOf(name))
        TextBytes.Refusal.NOT_UTF8 -> Message.Words(R.string.msg_compare_not_utf8, listOf(name))
        TextBytes.Refusal.BINARY -> Message.Words(R.string.msg_compare_binary, listOf(name))
    }

    /** The line that sums a finished operation up: what it was, and what became of each item. */
    fun reportSummary(report: OperationReport): Message {
        val label = Message.Words(kindLine(report.kind))
        if (report.items.isEmpty()) {
            return Message.Around(R.string.msg_report_nothing, listOf(label))
        }
        val parts = mutableListOf<Message>()
        if (report.succeeded > 0) parts += Message.Count(R.plurals.msg_report_done, report.succeeded)
        if (report.skipped > 0) parts += Message.Count(R.plurals.msg_report_skipped, report.skipped)
        if (report.failed > 0) parts += Message.Count(R.plurals.msg_report_failed, report.failed)
        if (parts.isEmpty()) parts += Message.Count(R.plurals.msg_report_done, 0)
        return Message.Around(R.string.msg_report_line, listOf(label, Message.Run(parts)))
    }

    /** What came out of an archive, and what did not. */
    fun extractSummary(report: ZipExtractReport): Message {
        if (report.isEmpty) return Message.Words(R.string.msg_nothing_to_extract)
        val parts = mutableListOf<Message>()
        if (report.extracted.isNotEmpty()) {
            parts += Message.Count(R.plurals.msg_extracted, report.extracted.size)
        }
        if (report.failed.isNotEmpty()) {
            parts += Message.Count(R.plurals.msg_extract_failed, report.failed.size)
        }
        return if (parts.size == 1) parts.first() else Message.Run(parts)
    }

    /** The name of an operation, as the line that names it. */
    @StringRes
    fun kindLine(kind: OperationKind): Int = when (kind) {
        OperationKind.COPY -> R.string.kind_copy
        OperationKind.MOVE -> R.string.kind_move
        OperationKind.DELETE -> R.string.kind_delete
        OperationKind.RENAME -> R.string.kind_rename
        OperationKind.RENAME_BY_PATTERN -> R.string.kind_rename_pattern
        OperationKind.REPLACE_IN_COMPARISON -> R.string.kind_replace_compare
        OperationKind.EDIT_LINE -> R.string.kind_edit_line
        OperationKind.EXTRACT -> R.string.kind_extract
    }

    /**
     * Why one item of a batch did not happen, in the language that is on.
     *
     * A problem that has a kind says it from resources; the words a server or the system
     * wrote travel with the item and are said as they came, because they cannot be translated.
     */
    fun itemProblem(item: ItemResult): Message? {
        val kind = when (item.problem) {
            ItemProblem.ALREADY_IN_THIS_FOLDER -> Message.Words(
                R.string.item_already_in_folder,
                listOf(item.name),
            )
            ItemProblem.NAME_TAKEN -> Message.Words(R.string.item_name_taken, listOf(item.name))
            ItemProblem.DID_NOT_ARRIVE -> Message.Words(
                R.string.item_did_not_arrive,
                listOf(item.name),
            )
            ItemProblem.STORAGE -> item.errorKind?.let { kind ->
                StorageWords.nameFor(kind)?.let { line -> Message.Words(line) }
            }
            null -> null
        }
        val said = item.message?.takeIf { it.isNotBlank() }?.let { Message.Said(it) }
        return when {
            kind != null && said != null -> Message.Run(listOf(kind, said), separator = " ")
            else -> kind ?: said
        }
    }
}
