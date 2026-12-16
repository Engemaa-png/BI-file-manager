package com.engemaa.fileflow.core.model

/**
 * Provider-neutral description of one file or folder.
 *
 * [id] is opaque and owned by the provider. Never parse it as a filesystem
 * path: the same app has to describe a Storage Access Framework document, a
 * ZIP entry and, later, a remote file with this one type.
 */
data class StorageFile(
    val id: String,
    val name: String,
    val parentId: String?,
    val isDirectory: Boolean,
    val size: Long?,
    val modifiedAt: Long?,
    val mimeType: String?,
    val providerId: String,
) {
    val extension: String
        get() = FileNames.extensionOf(name, isDirectory)

    val displaySize: String
        get() = if (isDirectory) "" else formatSize(size)
}

/** The same wording, reachable as an object, which is what other modules can call. */
object SizeFormat {
    fun of(bytes: Long?): String = formatSize(bytes)
}

/**
 * Human readable byte size, e.g. "1.4 MB". Kept here so every screen agrees.
 *
 * The number and its unit are wrapped so they keep their order in a right-to-left line: an
 * Arabic screen that drew "MB 1.4" would be saying something else.
 */
fun formatSize(bytes: Long?): String {
    val said = sizeText(bytes)
    // No size at all is not a size of zero: it stays empty so a caller can say "Unknown".
    return if (said.isEmpty()) "" else Numbers.withUnit(said)
}

/** The size in words, before the direction wrapping. */
private fun sizeText(bytes: Long?): String {
    if (bytes == null || bytes < 0) return ""
    if (bytes < 1024) return "$bytes B"
    val units = listOf("KB", "MB", "GB", "TB")
    var value = bytes.toDouble() / 1024.0
    var unitIndex = 0
    while (value >= 1024.0 && unitIndex < units.lastIndex) {
        value /= 1024.0
        unitIndex++
    }
    return if (value >= 100) {
        "${value.toInt()} ${units[unitIndex]}"
    } else {
        String.format(java.util.Locale.US, "%.1f %s", value, units[unitIndex])
    }
}
