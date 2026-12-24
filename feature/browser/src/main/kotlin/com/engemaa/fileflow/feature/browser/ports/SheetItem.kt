package com.engemaa.fileflow.feature.browser.ports

import androidx.annotation.StringRes
import com.engemaa.fileflow.feature.browser.R

/**
 * A line the side sheet can offer, and whether he wants it there.
 *
 * The sheet had grown to eleven lines, most of them things he uses once a month or never. Each
 * one can be switched off in Settings, the same way a tool can, and comes back the same way.
 * What is not in this list is never hidden: the way to settings, the storage roots and the
 * permission prompts stay, because losing them is losing the way out.
 */
enum class SheetItem(
    val id: String,
    @StringRes val title: Int,
    @StringRes val detail: Int,
) {
    BIN("bin", R.string.sheet_item_bin, R.string.sheet_item_bin_detail),
    INDEX_GROUPS("index-groups", R.string.sheet_item_index_groups, R.string.sheet_item_index_groups_detail),
    UPLOAD_FROM_PHONE("upload", R.string.sheet_item_upload, R.string.sheet_item_upload_detail),
    SAVE_TO_DOWNLOADS("save-downloads", R.string.sheet_item_save_downloads, R.string.sheet_item_save_downloads_detail),
    SAVE_TO_PHONE_FOLDER("save-phone", R.string.sheet_item_save_phone, R.string.sheet_item_save_phone_detail),
    HIDDEN_FILES("hidden", R.string.sheet_item_hidden, R.string.sheet_item_hidden_detail),
    HIDE_FOLDER("hide-folder", R.string.sheet_item_hide_folder, R.string.sheet_item_hide_folder_detail),
    COPY_TO_SERVER("copy-server", R.string.sheet_item_copy_server, R.string.sheet_item_copy_server_detail),
    AUTOMATIONS("automations", R.string.sheet_item_automations, R.string.sheet_item_automations_detail),

    /**
     * The page holding every tag, and the button above the list that opens it.
     *
     * One switch for both, because they are the same page reached two ways: he asked to be
     * able to take both of them off, and two switches for one page would be a puzzle.
     */
    TAGS("tags", R.string.sheet_item_tags, R.string.sheet_item_tags_detail),

    /** The page holding everything followed, and what changed about each thing. */
    TRACKING("tracking", R.string.sheet_item_tracking, R.string.sheet_item_tracking_detail),
    ;

    companion object {
        /** The items to show, in the sheet's own order. */
        fun shown(shown: Set<String>): List<SheetItem> = entries.filter { it.id in shown }
    }
}
