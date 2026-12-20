package com.engemaa.fileflow.feature.browser

import android.content.Context
import androidx.annotation.StringRes
import com.engemaa.fileflow.core.model.Numbers
import com.engemaa.fileflow.core.model.TransferProgress
import com.engemaa.fileflow.core.model.formatSize

/**
 * What is running, and how far it has got, in the language that is on.
 *
 * The screen says it under the progress bar and the notification says it while he is
 * somewhere else, so the words are built in one place and both of them use it.
 */
object ProgressWords {

    /** The name of the operation alone, for when there is nothing measured to add to it. */
    fun label(context: Context, @StringRes labelRes: Int?, arg: String?): String = when {
        labelRes == null -> context.getString(R.string.op_working)
        arg == null -> context.getString(labelRes)
        else -> context.getString(labelRes, arg)
    }

    /** The line: the operation, how much of it is done, and which item it is on. */
    fun line(
        context: Context,
        @StringRes labelRes: Int?,
        arg: String?,
        progress: TransferProgress?,
        fraction: Float?,
    ): String {
        val label = label(context, labelRes, arg)
        val current = progress ?: return label
        // The number and the sign are one piece of text, or Arabic draws them apart.
        val percent = if (fraction != null) {
            " " + Numbers.withUnit((fraction * 100).toInt().toString() + "%")
        } else {
            ""
        }
        val total = current.totalBytes
        val bytes = when {
            total != null && total > 0 ->
                context.getString(R.string.op_progress_of, formatSize(current.bytesCopied), formatSize(total))
            current.bytesCopied > 0 -> context.getString(R.string.op_progress_size, formatSize(current.bytesCopied))
            else -> ""
        }
        return context.getString(
            R.string.op_progress,
            label + percent + bytes,
            current.itemName,
            current.itemIndex,
            current.itemCount,
        )
    }
}
