package com.engemaa.fileflow.feature.browser.search

/**
 * A question he asks often, kept so he does not type it again.
 *
 * The query is the whole text he typed, filters and all - "type:pdf in:Work" is as much a
 * saved search as "invoice" - because the field already reads both, and a saved search that
 * dropped half the question would answer something else.
 */
data class SavedSearch(
    val id: String,
    val name: String,
    val query: String,
)

/**
 * Saved searches as text, which is what the app stores.
 *
 * One search per line, its three fields separated by tabs, and the few characters that would
 * break that shape written as a backslash and a letter. A name he types can hold anything,
 * including a tab pasted from somewhere, and a store that broke on that would lose the rest
 * of his searches with it.
 */
object SavedSearches {

    /** Past this, a list of saved searches stops being a list he can read. */
    const val MOST = 40

    fun encode(searches: List<SavedSearch>): String = searches
        .take(MOST)
        .joinToString("\n") { search ->
            listOf(search.id, search.name, search.query).joinToString("\t") { escape(it) }
        }

    fun decode(text: String?): List<SavedSearch> {
        if (text.isNullOrBlank()) return emptyList()
        return text.lineSequence()
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val parts = line.split("\t")
                // A line that lost a field cannot be read back, and half a saved search would
                // run the wrong question, so it is dropped rather than guessed at.
                if (parts.size < 3) return@mapNotNull null
                val id = unescape(parts[0])
                val name = unescape(parts[1])
                val query = unescape(parts[2])
                if (id.isEmpty() || name.isEmpty() || query.isEmpty()) return@mapNotNull null
                SavedSearch(id = id, name = name, query = query)
            }
            .take(MOST)
            .toList()
    }

    /** Whether this question is already saved, so saving it twice does not make two rows. */
    fun holds(searches: List<SavedSearch>, query: String): Boolean =
        searches.any { it.query.trim() == query.trim() }

    private fun escape(value: String): String = buildString {
        value.forEach { character ->
            when (character) {
                '\\' -> append("\\\\")
                '\t' -> append("\\t")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                else -> append(character)
            }
        }
    }

    private fun unescape(value: String): String = buildString {
        var index = 0
        while (index < value.length) {
            val character = value[index]
            if (character == '\\' && index + 1 < value.length) {
                when (value[index + 1]) {
                    't' -> append('\t')
                    'n' -> append('\n')
                    'r' -> append('\r')
                    '\\' -> append('\\')
                    else -> append(value[index + 1])
                }
                index += 2
            } else {
                append(character)
                index++
            }
        }
    }
}
