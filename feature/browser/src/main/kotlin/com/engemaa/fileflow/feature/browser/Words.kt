package com.engemaa.fileflow.feature.browser

import android.content.Context
/**
 * A message in the language that is on.
 *
 * The view model has no Context, so it says which line and with what numbers; this is where
 * the line is written, with the plural form that language actually uses for that count. It is
 * one function for the whole module: the message bar, the preview's notes and the archive page
 * all say their lines the same way.
 */
fun written(context: Context, message: Message): String = when (message) {
    is Message.Words -> context.getString(message.id, *message.args.toTypedArray())
    is Message.Count -> context.resources.getQuantityString(
        message.id,
        message.count,
        message.count,
        *message.args.toTypedArray(),
    )
    is Message.Said -> message.text
    is Message.Run -> message.parts.joinToString(message.separator) { written(context, it) }
    is Message.Around -> context.getString(
        message.id,
        *message.parts.map { written(context, it) }.toTypedArray(),
    )
    is Message.Problem -> PatternWords.problem(context, message.problem)
    is Message.Archive -> ArchiveWords.problem(context, message.problem, message.limit)
}
