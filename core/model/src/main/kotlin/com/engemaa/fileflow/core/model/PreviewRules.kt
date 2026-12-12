package com.engemaa.fileflow.core.model

/** What the app can show of a file without leaving itself. */
enum class PreviewKind { IMAGE, TEXT, NONE }

/**
 * Which files can be previewed inside the app, and how much of them is read.
 *
 * Both limits exist for the same reason: a preview is a convenience, and it must
 * never turn into an out-of-memory crash on a file that happens to be huge.
 */
object PreviewRules {

    /** Text is shown from the start of the file, up to this many bytes. */
    const val MAX_TEXT_BYTES = 64 * 1024

    /** Larger pictures are not decoded; the app offers to open them instead. */
    const val MAX_IMAGE_BYTES = 12L * 1024 * 1024

    private val images = setOf("png", "jpg", "jpeg", "gif", "webp", "bmp")
    private val texts = setOf(
        "txt", "md", "markdown", "log", "csv", "json", "xml", "html", "htm",
        "css", "js", "kt", "kts", "java", "py", "sh", "yml", "yaml", "ini", "cfg", "conf",
    )

    fun kindFor(name: String, isDirectory: Boolean = false): PreviewKind {
        if (isDirectory) return PreviewKind.NONE
        val extension = FileNames.extensionOf(name).lowercase()
        return when (extension) {
            in images -> PreviewKind.IMAGE
            in texts -> PreviewKind.TEXT
            else -> PreviewKind.NONE
        }
    }

    /** True when a picture of [size] bytes is small enough to decode. */
    fun fitsImageLimit(size: Long?): Boolean = size == null || size <= MAX_IMAGE_BYTES
}
