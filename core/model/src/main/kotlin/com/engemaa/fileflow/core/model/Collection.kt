package com.engemaa.fileflow.core.model

/**
 * One entry in a collection: a reference to a file that stays where it is.
 *
 * The name and kind are kept alongside the ids so a collection can still show
 * what it points at after the file is gone, which is what makes a missing entry
 * explainable instead of an empty row.
 */
data class CollectionEntry(
    val providerId: String,
    val fileId: String,
    val name: String,
    val isDirectory: Boolean,
)

/** A named set of entries, gathered from any folder. */
data class Collection(
    val id: String,
    val name: String,
    val entries: List<CollectionEntry> = emptyList(),
)

/** What a collection may be called, and how entries are added and removed. */
object CollectionRules {

    const val MAX_NAME_LENGTH = 40

    fun normalize(name: String): String = name.trim().replace(Regex("\\s+"), " ")

    fun isValid(name: String): Boolean {
        val clean = normalize(name)
        if (clean.isEmpty() || clean.length > MAX_NAME_LENGTH) return false
        return clean.none { it.isISOControl() }
    }

    /** Adds the entry, or moves it to the end when it is already there. */
    fun withEntry(collection: Collection, entry: CollectionEntry): Collection {
        val without = collection.entries.filterNot {
            it.providerId == entry.providerId && it.fileId == entry.fileId
        }
        return collection.copy(entries = without + entry)
    }

    fun withoutEntry(collection: Collection, providerId: String, fileId: String): Collection =
        collection.copy(
            entries = collection.entries.filterNot {
                it.providerId == providerId && it.fileId == fileId
            },
        )

    /** True when the entry already points at that item. */
    fun contains(collection: Collection, providerId: String, fileId: String): Boolean =
        collection.entries.any { it.providerId == providerId && it.fileId == fileId }
}
