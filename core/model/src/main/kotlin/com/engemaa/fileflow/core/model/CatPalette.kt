package com.engemaa.fileflow.core.model

/**
 * The colours the app starts with, taken from its own artwork.
 *
 * These are not picked by eye: each one is read off the launcher icon, so the
 * app on a fresh install is the same brown, cream and peach as the cat sitting
 * on the home screen. The values below are the ones sampled from that picture,
 * with the ink and the dark background mixed down from the same brown so the
 * whole palette comes from one place.
 *
 * To re-derive them: the icon's edge is the brown, the folder face is the peach,
 * the cat's fur is the cream, and the ink is that brown mixed most of the way to
 * black. The tests hold every pair to the contrast rule, so a change here cannot
 * quietly produce an unreadable app.
 */
object CatPalette {

    /** The icon's own edge brown: the accent. */
    const val BROWN = 0xFF8F5839.toInt()

    /** The folder face: the surface behind the list. */
    const val PEACH = 0xFFE8B27D.toInt()

    /** The cat's fur: the page in light mode, and the text in dark mode. */
    const val CREAM = 0xFFF8E9DE.toInt()

    /** The brown mixed most of the way to black: text in light mode. */
    const val INK = 0xFF392316.toInt()

    /** The same brown, darker still: the page in dark mode. */
    const val DEEP_BROWN = 0xFF24160E.toInt()

    /** A warm grey-brown for the panels that sit on the cream. */
    const val SAND = 0xFFEADBC9.toInt()

    /** The darker panel tone for dark mode. */
    const val DARK_SAND = 0xFF4A362A.toInt()

    /** The palest step, for the sheets that sit on top of the page. */
    const val CREAM_LOW = 0xFFFDF5EC.toInt()

    /** One step down from the page, for raised panels. */
    const val SAND_LIGHT = 0xFFF2E4D4.toInt()

    /** The deepest light panel, for the sheet that carries the most weight. */
    const val SAND_DEEP = 0xFFE3D0BB.toInt()

    /** The highest dark panel. */
    const val DEEP_BROWN_HIGH = 0xFF33231A.toInt()

    /** Lines and borders on the cream. */
    const val OUTLINE = 0xFF8A7263.toInt()
    const val OUTLINE_VARIANT = 0xFFD9C6B2.toInt()

    /** Lines and borders on the dark page. */
    const val OUTLINE_DARK = 0xFFA08A78.toInt()
    const val OUTLINE_VARIANT_DARK = 0xFF57443A.toInt()
}
