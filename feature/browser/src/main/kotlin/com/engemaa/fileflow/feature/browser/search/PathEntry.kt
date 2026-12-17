package com.engemaa.fileflow.feature.browser.search

/**
 * A path typed into the search field, read the way a Linux shell reads one.
 *
 * "/" starts at the top of the place, "~" is the same top said another way, "./" is the folder
 * he is looking at and "../" the one above it. Nothing else is a path: a word is a search, so
 * the field does not have to be told which of the two he means by a switch.
 */
data class PathQuery(
    val base: Base,
    /** The folders below the base, in order. The last one may be a prefix he is still typing. */
    val parts: List<String>,
) {
    enum class Base {
        /** The top of this place: internal storage, or a server's home. */
        TOP,

        /** The folder he is looking at. */
        CURRENT,

        /** The folder above the one he is looking at. */
        PARENT,
    }
}

object PathEntry {

    fun looksLikeAPath(text: String): Boolean {
        val trimmed = text.trim()
        return trimmed.startsWith("/") ||
            trimmed.startsWith("~") ||
            trimmed.startsWith("./") ||
            trimmed.startsWith("../")
    }

    fun parse(text: String): PathQuery? {
        val trimmed = text.trim()
        if (!looksLikeAPath(trimmed)) return null
        val base = when {
            trimmed.startsWith("../") || trimmed == ".." -> PathQuery.Base.PARENT
            trimmed.startsWith("./") || trimmed == "." -> PathQuery.Base.CURRENT
            else -> PathQuery.Base.TOP
        }
        val rest = when (base) {
            PathQuery.Base.PARENT -> trimmed.removePrefix("../").removePrefix("..")
            PathQuery.Base.CURRENT -> trimmed.removePrefix("./").removePrefix(".")
            PathQuery.Base.TOP -> trimmed.removePrefix("~").removePrefix("/")
        }
        val parts = rest.split("/").filter { it.isNotEmpty() && it != "." }
        return PathQuery(base = base, parts = parts)
    }

    /** The name a part has to match: the last part may be half typed. */
    fun prefixOf(query: PathQuery): String = query.parts.lastOrNull().orEmpty()

    /** The folders to walk through before the half-typed name, in order. */
    fun settledParts(query: PathQuery): List<String> = query.parts.dropLast(1)
}
