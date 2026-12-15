package com.engemaa.fileflow.app

import android.content.Context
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
            .apply()
    }

    private companion object {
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
    }
}
