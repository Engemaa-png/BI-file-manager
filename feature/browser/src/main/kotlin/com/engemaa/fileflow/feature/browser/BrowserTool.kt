package com.engemaa.fileflow.feature.browser

/**
 * The tools the browser offers, in the order they are shown.
 *
 * One list, used by the tools dialog and by the Settings page that decides which of them
 * appear, so a tool cannot be offered in one place and missing from the other.
 */
enum class BrowserTool(val id: String, val title: String, val detail: String) {
    CHECKSUMS(
        id = "checksums",
        title = "SHA-256",
        detail = "A fingerprint for every file here, to compare with one you were given",
    ),
    EMPTY_FOLDERS(
        id = "emptyFolders",
        title = "Empty folders",
        detail = "Folders with nothing inside them, and a way to delete them",
    ),
    LARGEST(
        id = "largest",
        title = "Largest files",
        detail = "The biggest files under this folder, biggest first",
    ),
    DUPLICATES(
        id = "duplicates",
        title = "Duplicates",
        detail = "Files that hold the same bytes, found by size first",
    ),
    SPACE(
        id = "space",
        title = "Space",
        detail = "What the folders here take up, as a map and a list",
    ),
    ;

    companion object {
        /** The tools whose ids are in [shown], in the list's own order. */
        fun shown(shown: Set<String>): List<BrowserTool> =
            if (shown.isEmpty()) entries else entries.filter { it.id in shown }
    }
}
