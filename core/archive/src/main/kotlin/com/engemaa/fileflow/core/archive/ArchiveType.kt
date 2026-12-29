package com.engemaa.fileflow.core.archive

/**
 * The archive formats the app can write.
 *
 * He asked for the type to be a question when he compresses, with the list of
 * types managed in Settings, and for extraction to keep choosing by the file's
 * extension without asking. So this is the list the question and the settings
 * both work from.
 */
enum class ArchiveType(
    val label: String,
    val extension: String,
    val mimeType: String,
) {
    ZIP("ZIP", "zip", "application/zip"),
    SEVEN_Z("7z", "7z", "application/x-7z-compressed"),

    /**
     * The one format of the three that is not compressed at all.
     *
     * It is here because it is what a great many tools read, and because a tar is what a
     * folder of files is usually handed over as on anything that is not Windows. It carries
     * no password and no compression level of its own, so the screen says that instead of
     * showing controls the format cannot honour.
     */
    TAR("tar", "tar", "application/x-tar"),
    ;

    /** The file name this type wants for [baseName]. */
    fun fileNameFor(baseName: String): String =
        if (baseName.endsWith("." + extension, ignoreCase = true)) {
            baseName
        } else {
            baseName + "." + extension
        }

    companion object {
        /** The type an existing file is, by its name, or null when it is not one. */
        fun ofFileName(name: String): ArchiveType? {
            val extension = name.substringAfterLast('.', "").lowercase()
            return entries.firstOrNull { it.extension == extension }
        }

        /** The default list: both, which means the question is asked. */
        val DEFAULT_ENABLED: List<ArchiveType> = listOf(ZIP, SEVEN_Z, TAR)
    }
}
