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
 * The icon a person chose for something: one of the built-in drawings, or a
 * picture from the device.
 *
 * A picture is kept as the address the system gave us, not as a copy, because
 * the icon is a note about the file rather than part of it. The address is
 * stored as text, so a choice made today still reads after a restart.
 */
sealed interface FileIconChoice {

    data class Builtin(val key: FileIconKey) : FileIconChoice

    data class Picture(val uri: String) : FileIconChoice

    /** The short text this choice is stored as. */
    fun encode(): String = when (this) {
        is Builtin -> BUILTIN_PREFIX + key.name
        is Picture -> PICTURE_PREFIX + uri
    }

    companion object {
        private const val BUILTIN_PREFIX = "builtin:"
        private const val PICTURE_PREFIX = "picture:"

        /**
         * Reads a stored choice. A bare icon name is what older versions wrote,
         * so it is read as a built-in icon instead of being thrown away.
         */
        fun decode(raw: String?): FileIconChoice? {
            if (raw.isNullOrBlank()) return null
            return when {
                raw.startsWith(PICTURE_PREFIX) ->
                    raw.removePrefix(PICTURE_PREFIX).takeIf { it.isNotBlank() }?.let { Picture(it) }

                raw.startsWith(BUILTIN_PREFIX) ->
                    FileIconKey.fromName(raw.removePrefix(BUILTIN_PREFIX))?.let { Builtin(it) }

                else -> FileIconKey.fromName(raw)?.let { Builtin(it) }
            }
        }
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
    val byItem: Map<String, FileIconChoice> = emptyMap(),
    val byExtension: Map<String, FileIconChoice> = emptyMap(),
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
    fun resolve(file: StorageFile, overrides: IconOverrides): FileIconChoice? {
        overrides.byItem[itemKey(file.providerId, file.id)]?.let { return it }
        return overrides.byExtension[extensionKey(file.name, file.isDirectory)]
    }
}
