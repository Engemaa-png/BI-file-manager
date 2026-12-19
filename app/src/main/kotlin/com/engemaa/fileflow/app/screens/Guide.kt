package com.engemaa.fileflow.app.screens

import androidx.annotation.StringRes
import com.engemaa.fileflow.app.R

/** One line of the guide: what a thing is called, and what it does. */
internal data class GuideEntry(
    @StringRes val title: Int,
    @StringRes val body: Int,
)

/** One group of entries, in the order the guide reads. */
internal data class GuideGroup(
    @StringRes val title: Int,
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
            ),
        ),
        GuideGroup(
            title = R.string.guide_group_selecting,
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
            title = R.string.guide_group_secrets,
            entries = listOf(
                GuideEntry(
                    title = R.string.guide_secrets_title,
                    body = R.string.guide_secrets_body,
                ),
            ),
        ),
        GuideGroup(
            title = R.string.guide_group_settings,
            entries = listOf(
                GuideEntry(
                    title = R.string.guide_theme_title,
                    body = R.string.guide_theme_body,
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
