package com.engemaa.fileflow.core.model

/**
 * The colour of the surface the file list sits on.
 *
 * A chosen colour is not painted as it is. It is mixed into the theme's own
 * background first, so the list stays a wash of the colour the user picked
 * rather than a wall of it: the text on the list keeps the contrast it has in
 * the plain theme, in light and dark alike, and a bright pick cannot turn the
 * list into something unreadable. The same idea as the accent containers, which
 * are mixes for the same reason.
 */
object SurfaceTint {

    /** A named surface colour to start from. */
    data class Preset(val name: String, val colour: Int)

    /**
     * How much of the chosen colour survives the mix. A quarter of it is enough
     * to see, and little enough that nothing about the list's readability moves.
     */
    const val SHARE = 0.25

    val presets: List<Preset> = listOf(
        Preset("Paper", 0xFFE8D9BE.toInt()),
        Preset("Sand", 0xFFE3CDB4.toInt()),
        Preset("Mint", 0xFFC9E3D2.toInt()),
        Preset("Sky", 0xFFC9DCF0.toInt()),
        Preset("Rose", 0xFFEFCFD4.toInt()),
        Preset("Slate", 0xFFC9D2D8.toInt()),
    )

    /** The colour actually painted for [chosen] over [background]. */
    fun painted(chosen: Int, background: Int): Int =
        ThemeAccents.mix(chosen, background, 1.0 - SHARE)
}
