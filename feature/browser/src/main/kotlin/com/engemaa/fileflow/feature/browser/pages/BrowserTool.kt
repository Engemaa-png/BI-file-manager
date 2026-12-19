package com.engemaa.fileflow.feature.browser.pages

import androidx.annotation.StringRes
import com.engemaa.fileflow.feature.browser.R

/**
 * The tools the browser offers, in the order they are shown.
 *
 * One list, used by the tools dialog and by the Settings page that decides which of them
 * appear, so a tool cannot be offered in one place and missing from the other.
 */
enum class BrowserTool(
    val id: String,
    @StringRes val title: Int,
    @StringRes val detail: Int,
) {
    COMPARE(
        id = "compare",
        title = R.string.tool_compare,
        detail = R.string.tool_compare_detail,
    ),
    CHECKSUMS(
        id = "checksums",
        title = R.string.tool_checksums,
        detail = R.string.tool_checksums_detail,
    ),
    EMPTY_FOLDERS(
        id = "emptyFolders",
        title = R.string.tool_empty_folders,
        detail = R.string.tool_empty_folders_detail,
    ),
    LARGEST(
        id = "largest",
        title = R.string.tool_largest,
        detail = R.string.tool_largest_detail,
    ),
    DUPLICATES(
        id = "duplicates",
        title = R.string.tool_duplicates,
        detail = R.string.tool_duplicates_detail,
    ),
    SPACE(
        id = "space",
        title = R.string.tool_space,
        detail = R.string.tool_space_detail,
    ),
    ;

    companion object {
        /** The tools whose ids are in [shown], in the list's own order. */
        fun shown(shown: Set<String>): List<BrowserTool> =
            if (shown.isEmpty()) entries else entries.filter { it.id in shown }
    }
}
