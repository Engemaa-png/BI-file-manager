package com.engemaa.fileflow.feature.browser.ports

import androidx.annotation.StringRes
import com.engemaa.fileflow.feature.browser.R

/**
 * One thing the row above a selection can do.
 *
 * He picks what he uses and the rest come off the row: a dozen icons over a list is a row he
 * has to read every time. Copy, cut and delete are not on the list of choices, because a
 * selection without a way to move it or to delete it is not a selection.
 */
enum class SelectionAction(
    val id: String,
    @StringRes val title: Int,
    @StringRes val detail: Int,
) {
    COPY("copy", R.string.menu_copy, R.string.selection_action_copy_detail),
    CUT("cut", R.string.menu_cut, R.string.selection_action_cut_detail),
    COMPARE("compare", R.string.chrome_compare_text_files, R.string.selection_action_compare_detail),
    RENAME_PATTERN("rename-pattern", R.string.chrome_rename_by_pattern, R.string.selection_action_rename_detail),
    ADD_TO_COLLECTION("collection", R.string.chrome_add_to_collection, R.string.selection_action_collection_detail),
    TAG("tag", R.string.selection_tag_title, R.string.selection_action_tag_detail),
    ARCHIVE("archive", R.string.chrome_create_archive, R.string.selection_action_archive_detail),
    SHARE("share", R.string.menu_share, R.string.selection_action_share_detail),
    DELETE("delete", R.string.menu_delete, R.string.selection_action_delete_detail),
    SELECT_ALL("select-all", R.string.chrome_select_all, R.string.selection_action_select_all_detail),
    ;

    companion object {
        /** The three the row always keeps, whatever he turns off. */
        val ALWAYS: List<SelectionAction> = listOf(COPY, CUT, DELETE)

        val ALWAYS_IDS: Set<String> = ALWAYS.map { it.id }.toSet()

        fun shown(ids: Set<String>): List<SelectionAction> =
            entries.filter { it.id in ids || it.id in ALWAYS_IDS }
    }
}
