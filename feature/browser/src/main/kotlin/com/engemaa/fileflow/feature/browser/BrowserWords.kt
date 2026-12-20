package com.engemaa.fileflow.feature.browser

import com.engemaa.fileflow.feature.browser.ports.DeletePlan
import com.engemaa.fileflow.core.model.TextBytes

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
}
