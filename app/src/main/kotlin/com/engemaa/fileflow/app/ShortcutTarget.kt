package com.engemaa.fileflow.app

import android.content.Intent

/**
 * A place the launcher can open the app straight into.
 *
 * Each one has an id, written in res/xml/shortcuts.xml and carried in the intent, and an
 * action of its own, so the intent a shortcut holds can be resolved back to a place
 * without guessing: a shortcut that only opened the browser's front door would be a
 * shortcut to nothing.
 */
internal enum class ShortcutTarget(
    /** The id the shortcut declares, and the value it puts in [EXTRA]. */
    val id: String,
    /** The action its intent carries. */
    val action: String,
) {
    SEARCH("search", "com.engemaa.catfe.shortcut.SEARCH"),
    INDEX_GROUPS("indexGroups", "com.engemaa.catfe.shortcut.INDEX_GROUPS"),
    AUTOMATIONS("automations", "com.engemaa.catfe.shortcut.AUTOMATIONS"),
    COLLECTIONS("collections", "com.engemaa.catfe.shortcut.COLLECTIONS"),
    BIN("bin", "com.engemaa.catfe.shortcut.BIN"),
    SETTINGS("settings", "com.engemaa.catfe.shortcut.SETTINGS"),
    ;

    companion object {
        /** The extra a shortcut's intent carries its [id] in. */
        const val EXTRA = "catfe.shortcut"

        fun of(id: String?): ShortcutTarget? = entries.firstOrNull { it.id == id }

        fun ofAction(action: String?): ShortcutTarget? =
            entries.firstOrNull { it.action == action }

        /** What a launched intent asks for: the extra first, then the action. */
        fun of(intent: Intent?): ShortcutTarget? =
            of(intent?.getStringExtra(EXTRA)) ?: ofAction(intent?.action)
    }
}
