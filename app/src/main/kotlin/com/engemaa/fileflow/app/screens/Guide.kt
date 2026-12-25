package com.engemaa.fileflow.app.screens

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ManageSearch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.ui.graphics.vector.ImageVector
import com.engemaa.fileflow.app.R

/** One line of the guide: what a thing is called, and what it does. */
internal data class GuideEntry(
    @StringRes val title: Int,
    @StringRes val body: Int,
)

/**
 * One group of entries, in the order the guide reads.
 *
 * Each group is a tab, and the icon is the same picture the app uses for the thing the tab
 * is about: a folder for browsing, a bin for the bin. He asked for that, so a tab can be
 * recognised before its word is read.
 */
internal data class GuideGroup(
    @StringRes val title: Int,
    val icon: ImageVector,
    val entries: List<GuideEntry>,
)

/**
 * Every button and feature the app has, in the words its screens already use.
 *
 * It is one list of data rather than a wall of text in a screen, so the guide can be read as
 * data: a test walks it to make sure every entry has a title and a body in all three
 * languages, and a screen added later without its line here is a gap that shows.
 */
internal object Guide {

    val groups: List<GuideGroup> = listOf(
        GuideGroup(
            title = R.string.guide_group_browsing,
            icon = Icons.Default.Folder,
            entries = listOf(
                GuideEntry(
                    title = R.string.guide_open_title,
                    body = R.string.guide_open_body,
                ),
                GuideEntry(
                    title = R.string.guide_row_menu_title,
                    body = R.string.guide_row_menu_body,
                ),
                GuideEntry(
                    title = R.string.guide_views_title,
                    body = R.string.guide_views_body,
                ),
                GuideEntry(
                    title = R.string.guide_sort_title,
                    body = R.string.guide_sort_body,
                ),
                GuideEntry(
                    title = R.string.guide_hidden_files_title,
                    body = R.string.guide_hidden_files_body,
                ),
                GuideEntry(
                    title = R.string.guide_places_title,
                    body = R.string.guide_places_body,
                ),
                GuideEntry(
                    title = R.string.guide_manual_title,
                    body = R.string.guide_manual_body,
                ),
                GuideEntry(
                    title = R.string.guide_compare_title,
                    body = R.string.guide_compare_body,
                ),
            ),
        ),
        GuideGroup(
            title = R.string.guide_group_selecting,
            icon = Icons.Default.CheckCircle,
            entries = listOf(
                GuideEntry(
                    title = R.string.guide_select_title,
                    body = R.string.guide_select_body,
                ),
                GuideEntry(
                    title = R.string.guide_selection_actions_title,
                    body = R.string.guide_selection_actions_body,
                ),
                GuideEntry(
                    title = R.string.guide_tag_selection_title,
                    body = R.string.guide_tag_selection_body,
                ),
                GuideEntry(
                    title = R.string.guide_sheet_title,
                    body = R.string.guide_sheet_body,
                ),
            ),
        ),
        GuideGroup(
            title = R.string.guide_group_search,
            icon = Icons.Default.Search,
            entries = listOf(
                GuideEntry(
                    title = R.string.guide_search_field_title,
                    body = R.string.guide_search_field_body,
                ),
                GuideEntry(
                    title = R.string.guide_search_filters_title,
                    body = R.string.guide_search_filters_body,
                ),
                GuideEntry(
                    title = R.string.guide_search_words_title,
                    body = R.string.guide_search_words_body,
                ),
                GuideEntry(
                    title = R.string.guide_search_where_title,
                    body = R.string.guide_search_where_body,
                ),
                GuideEntry(
                    title = R.string.guide_search_why_title,
                    body = R.string.guide_search_why_body,
                ),
                GuideEntry(
                    title = R.string.guide_search_order_title,
                    body = R.string.guide_search_order_body,
                ),
                GuideEntry(
                    title = R.string.guide_search_saved_title,
                    body = R.string.guide_search_saved_body,
                ),
            ),
        ),
        GuideGroup(
            title = R.string.guide_group_index,
            icon = Icons.Default.ManageSearch,
            entries = listOf(
                GuideEntry(
                    title = R.string.guide_index_what_title,
                    body = R.string.guide_index_what_body,
                ),
                GuideEntry(
                    title = R.string.guide_index_scope_title,
                    body = R.string.guide_index_scope_body,
                ),
                GuideEntry(
                    title = R.string.guide_index_rebuild_title,
                    body = R.string.guide_index_rebuild_body,
                ),
            ),
        ),
        GuideGroup(
            title = R.string.guide_group_archives,
            icon = Icons.Default.FolderZip,
            entries = listOf(
                GuideEntry(
                    title = R.string.guide_archive_open_title,
                    body = R.string.guide_archive_open_body,
                ),
                GuideEntry(
                    title = R.string.guide_archive_make_title,
                    body = R.string.guide_archive_make_body,
                ),
            ),
        ),
        GuideGroup(
            title = R.string.guide_group_bin,
            icon = Icons.Default.Delete,
            entries = listOf(
                GuideEntry(
                    title = R.string.guide_bin_title,
                    body = R.string.guide_bin_body,
                ),
                GuideEntry(
                    title = R.string.guide_holding_title,
                    body = R.string.guide_holding_body,
                ),
                GuideEntry(
                    title = R.string.guide_undo_title,
                    body = R.string.guide_undo_body,
                ),
            ),
        ),
        GuideGroup(
            title = R.string.guide_group_tags,
            icon = Icons.Default.Sell,
            entries = listOf(
                GuideEntry(
                    title = R.string.guide_tag_one_title,
                    body = R.string.guide_tag_one_body,
                ),
                GuideEntry(
                    title = R.string.guide_tag_many_title,
                    body = R.string.guide_tag_many_body,
                ),
                GuideEntry(
                    title = R.string.guide_collections_title,
                    body = R.string.guide_collections_body,
                ),
            ),
        ),
        GuideGroup(
            title = R.string.guide_group_tracking,
            icon = Icons.Default.TrackChanges,
            entries = listOf(
                GuideEntry(
                    title = R.string.guide_track_what_title,
                    body = R.string.guide_track_what_body,
                ),
                GuideEntry(
                    title = R.string.guide_track_honest_title,
                    body = R.string.guide_track_honest_body,
                ),
                GuideEntry(
                    title = R.string.guide_track_hash_title,
                    body = R.string.guide_track_hash_body,
                ),
            ),
        ),
        GuideGroup(
            title = R.string.guide_group_automations,
            icon = Icons.Default.Bolt,
            entries = listOf(
                GuideEntry(
                    title = R.string.guide_auto_what_title,
                    body = R.string.guide_auto_what_body,
                ),
                GuideEntry(
                    title = R.string.guide_auto_when_title,
                    body = R.string.guide_auto_when_body,
                ),
                GuideEntry(
                    title = R.string.guide_auto_does_title,
                    body = R.string.guide_auto_does_body,
                ),
                GuideEntry(
                    title = R.string.guide_auto_runs_title,
                    body = R.string.guide_auto_runs_body,
                ),
                GuideEntry(
                    title = R.string.guide_auto_three_title,
                    body = R.string.guide_auto_three_body,
                ),
                GuideEntry(
                    title = R.string.guide_auto_count_title,
                    body = R.string.guide_auto_count_body,
                ),
                GuideEntry(
                    title = R.string.guide_auto_queue_title,
                    body = R.string.guide_auto_queue_body,
                ),
                GuideEntry(
                    title = R.string.guide_auto_group_title,
                    body = R.string.guide_auto_group_body,
                ),
                GuideEntry(
                    title = R.string.guide_auto_test_title,
                    body = R.string.guide_auto_test_body,
                ),
                GuideEntry(
                    title = R.string.guide_auto_script_title,
                    body = R.string.guide_auto_script_body,
                ),
                GuideEntry(
                    title = R.string.guide_auto_script_lines_title,
                    body = R.string.guide_auto_script_lines_body,
                ),
                GuideEntry(
                    title = R.string.guide_auto_script_errors_title,
                    body = R.string.guide_auto_script_errors_body,
                ),
            ),
        ),
        GuideGroup(
            title = R.string.guide_group_examples,
            icon = Icons.Default.Lightbulb,
            entries = listOf(
                GuideEntry(
                    title = R.string.guide_examples_photos_title,
                    body = R.string.guide_examples_photos_body,
                ),
                GuideEntry(
                    title = R.string.guide_examples_invoices_title,
                    body = R.string.guide_examples_invoices_body,
                ),
                GuideEntry(
                    title = R.string.guide_examples_copy_title,
                    body = R.string.guide_examples_copy_body,
                ),
            ),
        ),
        GuideGroup(
            title = R.string.guide_group_secrets,
            icon = Icons.Default.Lock,
            entries = listOf(
                GuideEntry(
                    title = R.string.guide_secrets_title,
                    body = R.string.guide_secrets_body,
                ),
                GuideEntry(
                    title = R.string.guide_secrets_ways_title,
                    body = R.string.guide_secrets_ways_body,
                ),
            ),
        ),
        GuideGroup(
            title = R.string.guide_group_settings,
            icon = Icons.Default.Settings,
            entries = listOf(
                GuideEntry(
                    title = R.string.guide_theme_title,
                    body = R.string.guide_theme_body,
                ),
                GuideEntry(
                    title = R.string.guide_themes_saved_title,
                    body = R.string.guide_themes_saved_body,
                ),
                GuideEntry(
                    title = R.string.guide_rename_title,
                    body = R.string.guide_rename_body,
                ),
                GuideEntry(
                    title = R.string.guide_language_title,
                    body = R.string.guide_language_body,
                ),
                GuideEntry(
                    title = R.string.guide_backup_title,
                    body = R.string.guide_backup_body,
                ),
                GuideEntry(
                    title = R.string.guide_tools_title,
                    body = R.string.guide_tools_body,
                ),
            ),
        ),
    )
}
