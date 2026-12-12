package com.engemaa.fileflow.core.model

/**
 * An extension-to-MIME table for the file types a person types by hand when
 * creating a file.
 *
 * Android ships MimeTypeMap, but that lives in the framework and this module
 * stays plain Kotlin. A provider that gets null falls back to its own default.
 */
object MimeTypes {

    const val TEXT = "text/plain"

    private val byExtension = mapOf(
        "txt" to TEXT,
        "text" to TEXT,
        "log" to TEXT,
        "ini" to TEXT,
        "md" to "text/markdown",
        "markdown" to "text/markdown",
        "csv" to "text/csv",
        "json" to "application/json",
        "xml" to "text/xml",
        "html" to "text/html",
        "htm" to "text/html",
        "css" to "text/css",
        "js" to "text/javascript",
        "yaml" to "text/yaml",
        "yml" to "text/yaml",
        "sh" to "text/x-shellscript",
        "pdf" to "application/pdf",
        "zip" to "application/zip",
        "png" to "image/png",
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "gif" to "image/gif",
        "webp" to "image/webp",
    )

    /**
     * The MIME type to create [name] with, or null when the extension is not
     * one this table knows.
     *
     * A name with no extension gets the text type: an empty file somebody just
     * made is nearly always meant to hold text, and text keeps it openable.
     */
    fun forFileName(name: String): String? {
        val extension = FileNames.extensionOf(name).lowercase()
        if (extension.isEmpty()) return TEXT
        return byExtension[extension]
    }
}
