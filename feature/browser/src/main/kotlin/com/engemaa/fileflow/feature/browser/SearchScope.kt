package com.engemaa.fileflow.feature.browser

/**
 * How far a search reaches.
 *
 * Folder is the default, because it is what "search in this folder" means and
 * what the field says. Storage widens the same scan to the whole place the user
 * opened, which is the question behind "where did that file go?".
 */
enum class SearchScope {
    FOLDER,
    STORAGE,
    ;

    fun label(): String = when (this) {
        FOLDER -> "This folder"
        STORAGE -> "This storage"
    }
}
