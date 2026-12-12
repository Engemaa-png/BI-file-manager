package com.engemaa.fileflow.core.model

/**
 * The colour of the text in the app, when the user picks one instead of keeping
 * the theme's own.
 *
 * A text colour is the one choice that can make the app unreadable, so it is
 * never used as it is. It is checked against the background it will sit on and
 * moved towards black or white until it passes the contrast rule, which means a
 * pale pick on a pale background still reads instead of being refused.
 */
object ThemeText {

    /** A named text colour to start from. */
    data class Preset(val name: String, val colour: Int)

    val presets: List<Preset> = listOf(
        Preset("Ink", 0xFF1A1A1A.toInt()),
        Preset("Navy", 0xFF17263F.toInt()),
        Preset("Forest", 0xFF17331F.toInt()),
        Preset("Plum", 0xFF3A1730.toInt()),
        Preset("Espresso", 0xFF33231A.toInt()),
        Preset("Steel", 0xFF2E3944.toInt()),
    )

    /** [chosen], pushed until it can be read on [background]. */
    fun readable(chosen: Int, background: Int): Int {
        val darkBackground = ThemeAccents.relativeLuminance(background) < 0.5
        return ThemeAccents.pushUntilReadable(chosen, background, towardLight = darkBackground)
    }
}
