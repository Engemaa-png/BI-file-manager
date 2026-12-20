package com.engemaa.fileflow.app

import com.engemaa.fileflow.feature.browser.Message

/**
 * The numbers a message carries, wherever in the sentence its language put them.
 *
 * The lines the browser says are written by the screen, from the resources, in the language
 * that is on, so a test asks what a line says by its numbers and by which line it is, not by
 * matching English.
 */
fun Message.numbers(): List<Int> = when (this) {
    is Message.Count -> listOf(count) + args.filterIsInstance<Int>()
    is Message.Run -> parts.flatMap { it.numbers() }
    is Message.Around -> parts.flatMap { it.numbers() }
    is Message.Words -> args.filterIsInstance<Int>()
    is Message.Said -> emptyList()
    is Message.Problem -> emptyList()
}

/** True when the message says a counted line, with that count. */
fun Message.saysCount(pluralId: Int, count: Int): Boolean = when (this) {
    is Message.Count -> id == pluralId && this.count == count
    is Message.Run -> parts.any { it.saysCount(pluralId, count) }
    is Message.Around -> parts.any { it.saysCount(pluralId, count) }
    is Message.Said -> false
    is Message.Problem -> false
}

/** The line a one-line message names, or null when it is several or already worded. */
fun Message.lineId(): Int? = (this as? Message.Words)?.id

/** True when the message says that line anywhere inside it. */
fun Message.saysLine(stringId: Int): Boolean = when (this) {
    is Message.Words -> id == stringId
    is Message.Run -> parts.any { it.saysLine(stringId) }
    is Message.Around -> id == stringId || parts.any { it.saysLine(stringId) }
    is Message.Said -> false
    is Message.Problem -> false
}
