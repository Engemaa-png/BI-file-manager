package com.engemaa.fileflow.core.model

/**
 * The icons a person can put on a file, a folder, or everything with one
 * extension.
 *
 * These are names, not pictures: the drawing lives in the UI layer, so this
 * module stays plain Kotlin and the choice can be stored as a short string.
 */
enum class FileIconKey {
    FOLDER,
    DOCUMENT,
    IMAGE,
    MUSIC,
    VIDEO,
    ARCHIVE,
    PDF,
    CODE,
    STAR,
    HEART,
    BOOK,
    LOCK,
    ;

    companion object {
        fun fromName(name: String?): FileIconKey? =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }
}

/**
 * The icons a person has chosen, kept separately from the files themselves.
 *
 * [byItem] is keyed by provider and file id, because ids from two providers can
 * look alike. [byExtension] is keyed by a lowercase extension, and the empty
 * string stands for "everything with no extension", which is how a folder-wide
 * icon is stored.
 */
data class IconOverrides(
    val byItem: Map<String, FileIconKey> = emptyMap(),
    val byExtension: Map<String, FileIconKey> = emptyMap(),
) {
    val isEmpty: Boolean get() = byItem.isEmpty() && byExtension.isEmpty()
}

/** Which icon applies to a file, if any was chosen for it. */
object IconRules {

    /** The key one file's own icon is stored under. */
    fun itemKey(providerId: String, fileId: String): String = providerId + "|" + fileId

    /** The key an extension's icon is stored under. */
    fun extensionKey(name: String, isDirectory: Boolean): String =
        FileNames.extensionOf(name, isDirectory).lowercase()

    /**
     * The chosen icon for [file], or null when the built-in one should be used.
     *
     * Precedence is the one the product asks for: the item's own icon first,
     * then the one set for its extension, then nothing, which leaves the
     * default for that kind of file.
     */
    fun resolve(file: StorageFile, overrides: IconOverrides): FileIconKey? {
        overrides.byItem[itemKey(file.providerId, file.id)]?.let { return it }
        return overrides.byExtension[extensionKey(file.name, file.isDirectory)]
    }
}
