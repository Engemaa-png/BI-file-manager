package com.engemaa.fileflow.core.model

/** The accent colours a theme needs, as ARGB ints. */
data class AccentColors(
    val primary: Int,
    val onPrimary: Int,
    val primaryContainer: Int,
    val onPrimaryContainer: Int,
)

/**
 * Accent colours derived from one seed colour.
 *
 * The app ships a set of presets and also lets a person pick any colour. Either
 * way the accent has to stay readable: text on top of it, and the accent itself
 * against the background. That is what this file guarantees, and it is plain
 * arithmetic so it can be tested without Android.
 */
object ThemeAccents {

    /** A named starting colour. */
    data class Preset(val name: String, val seed: Int)

    /** The cat's own brown, so a fresh install looks like its icon. */
    const val DEFAULT_SEED = CatPalette.BROWN

    val presets: List<Preset> = listOf(
        Preset("Catfe", DEFAULT_SEED),
        Preset("Forest", 0xFF2F6B4F.toInt()),
        Preset("Ocean", 0xFF00629E.toInt()),
        Preset("Violet", 0xFF6A4BB5.toInt()),
        Preset("Amber", 0xFF8A5300.toInt()),
        Preset("Rose", 0xFF9C4146.toInt()),
        Preset("Slate", 0xFF41576B.toInt()),
    )

    /** Backgrounds the two modes sit on. Kept here so the maths and the theme agree. */
    const val LIGHT_BACKGROUND = CatPalette.CREAM
    const val DARK_BACKGROUND = CatPalette.DEEP_BROWN

    /** WCAG AA for normal text. */
    const val MIN_CONTRAST = 4.5

    /**
     * Every accent the app can draw, from a seed, for one mode.
     *
     * [on] is the background the accent will be seen against. It is the theme's own unless
     * the user has painted one, and it matters: an accent that reads on the cream may vanish
     * on a colour he chose, so the same contrast rule is applied to whatever he picked.
     */
    fun colors(seed: Int, dark: Boolean, on: Int? = null): AccentColors {
        val background = on ?: if (dark) DARK_BACKGROUND else LIGHT_BACKGROUND
        // Which way a colour that cannot be read is moved is decided by the background it
        // will sit on, not by the mode: a light background painted while the app is dark is
        // still a light background, and pushing the accent towards white there would leave
        // it invisible.
        val towardLight = relativeLuminance(background) < 0.5
        val primary = pushUntilReadable(seed, background, towardLight)
        val container = if (dark) mix(seed, background, 0.70) else mix(seed, background, 0.82)
        return AccentColors(
            primary = primary,
            onPrimary = readableOn(primary),
            primaryContainer = container,
            onPrimaryContainer = readableOn(container),
        )
    }

    /** Black or white, whichever is readable on [background]. */
    fun readableOn(background: Int): Int {
        val onBlack = contrastRatio(background, 0xFF000000.toInt())
        val onWhite = contrastRatio(background, 0xFFFFFFFF.toInt())
        return if (onBlack >= onWhite) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
    }

    /**
     * Blends [a] towards [b] by [fraction], 0 keeping [a] and 1 giving [b].
     * Alpha is dropped: every colour here is opaque.
     */
    fun mix(a: Int, b: Int, fraction: Double): Int {
        val f = fraction.coerceIn(0.0, 1.0)
        fun channel(shift: Int): Int {
            val from = (a shr shift) and 0xFF
            val to = (b shr shift) and 0xFF
            return Math.round(from + (to - from) * f).toInt().coerceIn(0, 255)
        }
        return (0xFF shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
    }

    /** WCAG relative luminance of an opaque ARGB colour. */
    fun relativeLuminance(argb: Int): Double {
        fun channel(shift: Int): Double {
            val value = ((argb shr shift) and 0xFF) / 255.0
            return if (value <= 0.03928) value / 12.92 else Math.pow((value + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    }

    /** WCAG contrast ratio between two opaque colours, 1.0 to 21.0. */
    fun contrastRatio(a: Int, b: Int): Double {
        val first = relativeLuminance(a)
        val second = relativeLuminance(b)
        val lighter = maxOf(first, second)
        val darker = minOf(first, second)
        return (lighter + 0.05) / (darker + 0.05)
    }

    /**
     * Moves [seed] towards white (dark mode) or black (light mode) until it is
     * readable on [background]. A colour that already passes is returned as it
     * is, so a picked colour is not silently repainted when it does not need to
     * be.
     */
    fun pushUntilReadable(seed: Int, background: Int, towardLight: Boolean): Int {
        if (contrastRatio(seed, background) >= MIN_CONTRAST) return seed
        val target = if (towardLight) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
        var step = 1
        while (step <= 20) {
            val candidate = mix(seed, target, step * 0.05)
            if (contrastRatio(candidate, background) >= MIN_CONTRAST) return candidate
            step++
        }
        return target
    }
}
