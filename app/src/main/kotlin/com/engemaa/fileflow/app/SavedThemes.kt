package com.engemaa.fileflow.app

import android.content.Context
import com.engemaa.fileflow.core.model.AppTextWeight
import com.engemaa.fileflow.core.model.AppTypeface
import org.json.JSONArray
import org.json.JSONObject

/** A theme he named and kept. */
data class SavedTheme(
    val name: String,
    val settings: ThemeSettings,
)

/**
 * The themes he keeps by name.
 *
 * They live in the theme's own preferences file, under one key, so a backup that already
 * carries the theme carries these too: the file is saved whole, and nothing new has to be
 * remembered about it. A theme kept here is a draft he liked, not the theme in use; the
 * editor loads one back into the draft so he sees it before anything is saved.
 */
class SavedThemesStore(context: Context) {

    private val preferences = context.applicationContext
        .getSharedPreferences(ThemeStore.PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun all(): List<SavedTheme> = decode(preferences.getString(KEY, null))

    /** Keeps [settings] under [name], replacing a theme of that name. */
    fun keep(name: String, settings: ThemeSettings): List<SavedTheme> {
        val kept = all().filterNot { it.name.equals(name, ignoreCase = true) } +
            SavedTheme(name, settings)
        write(kept)
        return kept
    }

    fun forget(name: String): List<SavedTheme> {
        val kept = all().filterNot { it.name.equals(name, ignoreCase = true) }
        write(kept)
        return kept
    }

    private fun write(themes: List<SavedTheme>) {
        preferences.edit().putString(KEY, encode(themes)).apply()
    }

    companion object {
        /** The one key this class owns. */
        const val KEY = "saved_themes"

        fun encode(themes: List<SavedTheme>): String {
            val array = JSONArray()
            themes.forEach { theme ->
                val settings = theme.settings
                array.put(
                    JSONObject().apply {
                        put("name", theme.name)
                        put("mode", settings.mode.name)
                        put("accentSeed", settings.accentSeed)
                        settings.backgroundUri?.let { put("backgroundUri", it) }
                        put("backgroundDim", settings.backgroundDim.toDouble())
                        settings.surfaceTint?.let { put("surfaceTint", it) }
                        settings.textColour?.let { put("textColour", it) }
                        put("typeface", settings.typeface.name)
                        put("panelAlpha", settings.panelAlpha.toDouble())
                        settings.menuSurface?.let { put("menuSurface", it) }
                        settings.menuText?.let { put("menuText", it) }
                        settings.settingsSurface?.let { put("settingsSurface", it) }
                        settings.settingsText?.let { put("settingsText", it) }
                        settings.backgroundColour?.let { put("backgroundColour", it) }
                        settings.frameSurface?.let { put("frameSurface", it) }
                        settings.separatorColour?.let { put("separatorColour", it) }
                        put("textWeight", settings.textWeight.name)
                        settings.folderColour?.let { put("folderColour", it) }
                        settings.toolsSurface?.let { put("toolsSurface", it) }
                        settings.historyCopy?.let { put("historyCopy", it) }
                        settings.historyDelete?.let { put("historyDelete", it) }
                        settings.historyMove?.let { put("historyMove", it) }
                        settings.historyRename?.let { put("historyRename", it) }
                        settings.historyUnpacked?.let { put("historyUnpacked", it) }
                        settings.historyPacked?.let { put("historyPacked", it) }
                        settings.historyOther?.let { put("historyOther", it) }
                    },
                )
            }
            return array.toString()
        }

        fun decode(raw: String?): List<SavedTheme> {
            if (raw.isNullOrBlank()) return emptyList()
            val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
            val themes = mutableListOf<SavedTheme>()
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val name = item.optString("name", "").trim()
                if (name.isEmpty()) continue
                themes += SavedTheme(name, settingsOf(item))
            }
            return themes
        }

        private fun settingsOf(item: JSONObject): ThemeSettings {
            val fallback = ThemeSettings()
            return ThemeSettings(
                mode = ThemeMode.entries.firstOrNull { it.name == item.optString("mode") }
                    ?: fallback.mode,
                accentSeed = if (item.has("accentSeed")) {
                    item.optInt("accentSeed") or 0xFF000000.toInt()
                } else {
                    fallback.accentSeed
                },
                backgroundUri = item.optString("backgroundUri", "").ifEmpty { null },
                backgroundDim = item.optDouble("backgroundDim", fallback.backgroundDim.toDouble())
                    .toFloat(),
                surfaceTint = colour(item, "surfaceTint"),
                textColour = colour(item, "textColour"),
                typeface = AppTypeface.fromName(item.optString("typeface", null)),
                panelAlpha = item.optDouble("panelAlpha", fallback.panelAlpha.toDouble()).toFloat(),
                menuSurface = colour(item, "menuSurface"),
                menuText = colour(item, "menuText"),
                settingsSurface = colour(item, "settingsSurface"),
                settingsText = colour(item, "settingsText"),
                backgroundColour = colour(item, "backgroundColour"),
                frameSurface = colour(item, "frameSurface"),
                separatorColour = colour(item, "separatorColour"),
                textWeight = AppTextWeight.fromName(item.optString("textWeight", null)),
                folderColour = colour(item, "folderColour"),
                toolsSurface = colour(item, "toolsSurface"),
                historyCopy = colour(item, "historyCopy"),
                historyDelete = colour(item, "historyDelete"),
                historyMove = colour(item, "historyMove"),
                historyRename = colour(item, "historyRename"),
                historyUnpacked = colour(item, "historyUnpacked"),
                historyPacked = colour(item, "historyPacked"),
                historyOther = colour(item, "historyOther"),
            )
        }

        private fun colour(item: JSONObject, key: String): Int? =
            if (item.has(key)) item.optInt(key) or 0xFF000000.toInt() else null

        /**
         * The themes in a backup and the ones already here, with nothing lost.
         *
         * A name that is already here keeps the theme he has: the backup fills in what is
         * missing and never overwrites a theme he named after taking it.
         */
        fun merge(here: List<SavedTheme>, fromBackup: List<SavedTheme>): List<SavedTheme> {
            val names = here.map { it.name.lowercase() }.toSet()
            return here + fromBackup.filterNot { it.name.lowercase() in names }
        }
    }
}
