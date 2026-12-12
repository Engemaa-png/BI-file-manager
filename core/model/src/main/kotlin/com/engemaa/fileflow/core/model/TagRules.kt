package com.engemaa.fileflow.core.model

/**
 * Tags a person put on files and folders.
 *
 * A tag is a note the app keeps, not something written into the file, so the
 * assignment lives here keyed by provider and item id and is stored by the app.
 */
data class TagAssignment(
    val byItem: Map<String, Set<String>> = emptyMap(),
) {
    val isEmpty: Boolean get() = byItem.isEmpty()

    /** Every tag in use, in one sorted list. */
    val allTags: List<String>
        get() = byItem.values.flatten().distinct().sortedBy { it.lowercase() }

    fun tagsFor(providerId: String, fileId: String): Set<String> =
        byItem[TagRules.key(providerId, fileId)] ?: emptySet()
}

/** The rules for tags: what a tag may be called and which items carry it. */
object TagRules {

    const val MAX_LENGTH = 24

    /** The key one item's tags are stored under. */
    fun key(providerId: String, fileId: String): String = providerId + "|" + fileId

    /** Trims and squeezes the spaces people type without meaning them. */
    fun normalize(name: String): String = name.trim().replace(Regex("\\s+"), " ")

    /** A tag with no slashes or line breaks, and short enough to read as a chip. */
    fun isValid(name: String): Boolean {
        val clean = normalize(name)
        if (clean.isEmpty() || clean.length > MAX_LENGTH) return false
        return clean.none { it == '/' || it == '\\' || it.isISOControl() }
    }

    /** The items carrying [tag], keeping the order they were given in. */
    fun withTag(
        items: List<StorageFile>,
        assignment: TagAssignment,
        tag: String,
    ): List<StorageFile> {
        val wanted = normalize(tag).lowercase()
        return items.filter { file ->
            assignment.tagsFor(file.providerId, file.id).any { it.lowercase() == wanted }
        }
    }
}
