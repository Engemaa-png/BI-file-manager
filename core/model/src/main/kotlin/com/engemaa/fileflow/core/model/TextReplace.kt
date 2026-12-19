package com.engemaa.fileflow.core.model

/**
 * Replacing one piece of text with another, and saying how many places it touches.
 *
 * He asked for the count before anything happens, which is the whole point: a replace that
 * says "12 places" is one he can refuse, and a replace that says nothing is one he has to
 * undo. Literal by default, and case-insensitive when he has chosen to ignore case.
 */
object TextReplace {

    /** How many places [find] appears in [text]. */
    fun count(text: String, find: String, ignoreCase: Boolean = false): Int {
        if (find.isEmpty()) return 0
        val haystack = if (ignoreCase) text.lowercase() else text
        val needle = if (ignoreCase) find.lowercase() else find
        var count = 0
        var index = haystack.indexOf(needle)
        while (index >= 0) {
            count++
            index = haystack.indexOf(needle, index + needle.length)
        }
        return count
    }

    /** [text] with every place [find] appears replaced by [replace]. */
    fun replace(
        text: String,
        find: String,
        replace: String,
        ignoreCase: Boolean = false,
    ): String {
        if (find.isEmpty()) return text
        if (!ignoreCase) return text.replace(find, replace)
        val out = StringBuilder(text.length)
        val haystack = text.lowercase()
        val needle = find.lowercase()
        var index = 0
        while (true) {
            val at = haystack.indexOf(needle, index)
            if (at < 0) break
            out.append(text, index, at)
            out.append(replace)
            index = at + needle.length
        }
        out.append(text, index, text.length)
        return out.toString()
    }
}
