package com.engemaa.fileflow.core.model

/** What the app can show of a file without leaving itself. */
enum class PreviewKind { IMAGE, TEXT, ARCHIVE, NONE }

/**
 * Which files can be previewed inside the app, and how much of them is read.
 *
 * Both limits exist for the same reason: a preview is a convenience, and it must
 * never turn into an out-of-memory crash on a file that happens to be huge.
 */
object PreviewRules {

    /** Text is shown from the start of the file, up to this many bytes. */
    const val MAX_TEXT_BYTES = 64 * 1024

    /**
     * How much of a file a comparison reads.
     *
     * Larger than a preview's read on purpose: comparing two halves of a file and saying
     * nothing about the rest is the one thing a comparison must not do, so the read is big
     * enough for ordinary text files. Whatever is still beyond it is said on the screen.
     */
    const val MAX_COMPARE_BYTES = 512 * 1024

    /** Larger pictures are not decoded; the app offers to open them instead. */
    const val MAX_IMAGE_BYTES = 12L * 1024 * 1024

    private val images = setOf("png", "jpg", "jpeg", "gif", "webp", "bmp")

    /**
     * Archives are listed rather than unpacked: looking inside should cost nothing
     * on the device, so only the entry names and sizes are read.
     */
    private val archives = setOf("zip", "7z")

    /** How many entries a preview lists before it says there are more. */
    const val MAX_ARCHIVE_ENTRIES = 500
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
            in archives -> PreviewKind.ARCHIVE
            else -> PreviewKind.NONE
        }
    }

    /** True when a picture of [size] bytes is small enough to decode. */
    fun fitsImageLimit(size: Long?): Boolean = size == null || size <= MAX_IMAGE_BYTES
}
