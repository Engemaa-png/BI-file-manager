package com.engemaa.fileflow.app

import android.content.Context
import com.engemaa.fileflow.core.model.AppTextWeight
import com.engemaa.fileflow.core.model.AppTypeface
import com.engemaa.fileflow.core.model.CatPalette
import com.engemaa.fileflow.core.model.ThemeAccents

/** Which theme the app uses. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Everything the theme needs: the mode and the accent colour. */
data class ThemeSettings(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val accentSeed: Int = ThemeAccents.DEFAULT_SEED,
    /** A picture to sit behind the interface, as a content URI, or null. */
    val backgroundUri: String? = null,
    /** How far the picture is dimmed behind the text, 0 clear to 1 hidden. */
    val backgroundDim: Float = 0.65f,
    /** A colour for the surface the file list sits on, or null for the theme's own. */
    val surfaceTint: Int? = CatPalette.PEACH,
    /** The colour of the text, or null to keep the theme's own. */
    val textColour: Int? = null,
    /** The shape of the letters. */
    val typeface: AppTypeface = AppTypeface.DEFAULT,
    /** How see-through the panels are over a picture, 0.5 solid enough to read to 1 clear. */
    val panelAlpha: Float = 0.78f,
    /** The file menu's own surface colour, or null for the theme's. */
    val menuSurface: Int? = null,
    /** The file menu's own text colour, or null for the theme's. */
    val menuText: Int? = null,
    /** The Settings screen's own surface colour, or null for the theme's. */
    val settingsSurface: Int? = null,
    /** The Settings screen's own text colour, or null for the theme's. */
    val settingsText: Int? = null,
    /**
     * The app's own background, which is what shows around the list and behind every screen,
     * or null for the theme's.
     */
    val backgroundColour: Int? = null,
    /**
     * The band at the top of the list and the one at the bottom, or null for the theme's.
     *
     * It is the frame the list sits in: the controls and the path above, the way out and the
     * bottom of the screen below.
     */
    val frameSurface: Int? = null,
    /** The lines between one part of Settings and the next, or null for the theme's. */
    val separatorColour: Int? = null,
    /** How heavy the letters are drawn. */
    val textWeight: AppTextWeight = AppTextWeight.NORMAL,
    /** The colour of a folder's icon, or null to follow the accent. */
    val folderColour: Int? = null,
    /** The surface of the Tools sheet, or null for the theme's. */
    val toolsSurface: Int? = null,
    /**
     * The colours history tags its rows with, or null for the app's own.
     *
     * His colours, and his to change: they are part of the theme, so a saved theme carries
     * them and a backup brings them back.
     */
    val historyCopy: Int? = null,
    val historyDelete: Int? = null,
    val historyMove: Int? = null,
    val historyRename: Int? = null,
    val historyUnpacked: Int? = null,
    val historyPacked: Int? = null,
    val historyOther: Int? = null,
)

/**
 * Remembers the theme choice. System means follow the device setting, which is
 * the default until the user says otherwise.
 */
class ThemeStore(context: Context) {

    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun settings(): ThemeSettings = ThemeSettings(
        mode = mode(),
        accentSeed = accentSeed(),
        backgroundUri = preferences.getString(KEY_BACKGROUND, null),
        backgroundDim = preferences.getFloat(KEY_BACKGROUND_DIM, 0.65f),
        surfaceTint = surfaceTint(),
        textColour = textColour(),
        typeface = AppTypeface.fromName(preferences.getString(KEY_TYPEFACE, null)),
        panelAlpha = preferences.getFloat(KEY_PANEL_ALPHA, 0.78f).coerceIn(0.5f, 1f),
        menuSurface = storedColour(KEY_MENU_SURFACE),
        menuText = storedColour(KEY_MENU_TEXT),
        settingsSurface = storedColour(KEY_SETTINGS_SURFACE),
        settingsText = storedColour(KEY_SETTINGS_TEXT),
        backgroundColour = storedColour(KEY_BACKGROUND_COLOUR),
        frameSurface = storedColour(KEY_FRAME_SURFACE),
        separatorColour = storedColour(KEY_SEPARATOR_COLOUR),
        textWeight = AppTextWeight.fromName(preferences.getString(KEY_TEXT_WEIGHT, null)),
        folderColour = storedColour(KEY_FOLDER_COLOUR),
        toolsSurface = storedColour(KEY_TOOLS_SURFACE),
        historyCopy = storedColour(KEY_HISTORY_COPY),
        historyDelete = storedColour(KEY_HISTORY_DELETE),
        historyMove = storedColour(KEY_HISTORY_MOVE),
        historyRename = storedColour(KEY_HISTORY_RENAME),
        historyUnpacked = storedColour(KEY_HISTORY_UNPACKED),
        historyPacked = storedColour(KEY_HISTORY_PACKED),
        historyOther = storedColour(KEY_HISTORY_OTHER),
    )

    private fun storedColour(key: String): Int? {
        val stored = preferences.getInt(key, 0)
        return if (stored == 0) null else stored or 0xFF000000.toInt()
    }

    private fun textColour(): Int? {
        val stored = preferences.getInt(KEY_TEXT_COLOUR, 0)
        return if (stored == 0) null else stored or 0xFF000000.toInt()
    }

    /**
     * Zero is the stored form of "no tint": a real colour always has its alpha
     * set. A fresh install starts on the folder's peach, which is what makes the
     * app look like its icon before anything is chosen.
     */
    private fun surfaceTint(): Int? {
        if (!preferences.contains(KEY_SURFACE_TINT)) return CatPalette.PEACH
        val stored = preferences.getInt(KEY_SURFACE_TINT, 0)
        return if (stored == 0) null else stored or 0xFF000000.toInt()
    }

    fun mode(): ThemeMode {
        val stored = preferences.getString(KEY_MODE, null) ?: return ThemeMode.SYSTEM
        return ThemeMode.entries.firstOrNull { it.name == stored } ?: ThemeMode.SYSTEM
    }

    fun accentSeed(): Int {
        val stored = preferences.getInt(KEY_ACCENT, ThemeAccents.DEFAULT_SEED)
        // A stored colour without full alpha would draw as transparent.
        return stored or 0xFF000000.toInt()
    }

    fun save(settings: ThemeSettings) {
        preferences.edit()
            .putString(KEY_MODE, settings.mode.name)
            .putInt(KEY_ACCENT, settings.accentSeed)
            .putString(KEY_BACKGROUND, settings.backgroundUri)
            .putFloat(KEY_BACKGROUND_DIM, settings.backgroundDim)
            .putInt(KEY_SURFACE_TINT, settings.surfaceTint ?: 0)
            .putInt(KEY_TEXT_COLOUR, settings.textColour ?: 0)
            .putString(KEY_TYPEFACE, settings.typeface.name)
            .putFloat(KEY_PANEL_ALPHA, settings.panelAlpha)
            .putInt(KEY_MENU_SURFACE, settings.menuSurface ?: 0)
            .putInt(KEY_MENU_TEXT, settings.menuText ?: 0)
            .putInt(KEY_SETTINGS_SURFACE, settings.settingsSurface ?: 0)
            .putInt(KEY_SETTINGS_TEXT, settings.settingsText ?: 0)
            .putInt(KEY_BACKGROUND_COLOUR, settings.backgroundColour ?: 0)
            .putInt(KEY_FRAME_SURFACE, settings.frameSurface ?: 0)
            .putInt(KEY_SEPARATOR_COLOUR, settings.separatorColour ?: 0)
            .putString(KEY_TEXT_WEIGHT, settings.textWeight.name)
            .putInt(KEY_FOLDER_COLOUR, settings.folderColour ?: 0)
            .putInt(KEY_TOOLS_SURFACE, settings.toolsSurface ?: 0)
            .putInt(KEY_HISTORY_COPY, settings.historyCopy ?: 0)
            .putInt(KEY_HISTORY_DELETE, settings.historyDelete ?: 0)
            .putInt(KEY_HISTORY_MOVE, settings.historyMove ?: 0)
            .putInt(KEY_HISTORY_RENAME, settings.historyRename ?: 0)
            .putInt(KEY_HISTORY_UNPACKED, settings.historyUnpacked ?: 0)
            .putInt(KEY_HISTORY_PACKED, settings.historyPacked ?: 0)
            .putInt(KEY_HISTORY_OTHER, settings.historyOther ?: 0)
            .apply()
    }

    companion object {
        const val PREFERENCES_NAME = "catfe_theme"
        const val KEY_MODE = "mode"
        const val KEY_ACCENT = "accent"
        const val KEY_BACKGROUND = "background"
        const val KEY_BACKGROUND_DIM = "background_dim"
        const val KEY_SURFACE_TINT = "surface_tint"
        const val KEY_TEXT_COLOUR = "text_colour"
        const val KEY_TYPEFACE = "typeface"
        const val KEY_PANEL_ALPHA = "panel_alpha"
        const val KEY_MENU_SURFACE = "menu_surface"
        const val KEY_MENU_TEXT = "menu_text"
        const val KEY_SETTINGS_SURFACE = "settings_surface"
        const val KEY_SETTINGS_TEXT = "settings_text"
        const val KEY_BACKGROUND_COLOUR = "background_colour"
        const val KEY_FRAME_SURFACE = "frame_surface"
        const val KEY_SEPARATOR_COLOUR = "separator_colour"
        const val KEY_TEXT_WEIGHT = "text_weight"
        const val KEY_FOLDER_COLOUR = "folder_colour"
        const val KEY_TOOLS_SURFACE = "tools_surface"
        const val KEY_HISTORY_COPY = "history_copy"
        const val KEY_HISTORY_DELETE = "history_delete"
        const val KEY_HISTORY_MOVE = "history_move"
        const val KEY_HISTORY_RENAME = "history_rename"
        const val KEY_HISTORY_UNPACKED = "history_unpacked"
        const val KEY_HISTORY_PACKED = "history_packed"
        const val KEY_HISTORY_OTHER = "history_other"
    }
}
