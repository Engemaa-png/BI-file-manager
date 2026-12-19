package com.engemaa.fileflow.app

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.engemaa.fileflow.core.model.AppTextWeight
import com.engemaa.fileflow.core.model.AppTypeface
import com.engemaa.fileflow.core.model.CatPalette
import com.engemaa.fileflow.core.model.ThemeAccents
import com.engemaa.fileflow.core.model.ThemeText

/**
 * The base surfaces, which are the cat's own colours.
 *
 * Only the accent family comes from the user's choice; the neutrals stay as the
 * artwork has them so the app looks like its icon out of the box, and so a picked
 * colour cannot make it unreadable. Every pair here is held to the contrast rule
 * by CatPaletteTest.
 */
private val LightBase = lightColorScheme(
    background = Color(CatPalette.CREAM),
    onBackground = Color(CatPalette.INK),
    surface = Color(CatPalette.CREAM),
    onSurface = Color(CatPalette.INK),
    surfaceVariant = Color(CatPalette.SAND),
    onSurfaceVariant = Color(0xFF5C4433),
    // The containers are set too, or every dialog and sheet keeps Material's own
    // grey-violet and the app stops looking like one thing.
    surfaceDim = Color(CatPalette.SAND),
    surfaceBright = Color(CatPalette.CREAM_LOW),
    surfaceContainerLowest = Color(CatPalette.CREAM_LOW),
    surfaceContainerLow = Color(CatPalette.SAND_LIGHT),
    surfaceContainer = Color(CatPalette.SAND_LIGHT),
    surfaceContainerHigh = Color(CatPalette.SAND),
    surfaceContainerHighest = Color(CatPalette.SAND_DEEP),
    outline = Color(CatPalette.OUTLINE),
    outlineVariant = Color(CatPalette.OUTLINE_VARIANT),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
)

private val DarkBase = darkColorScheme(
    background = Color(CatPalette.DEEP_BROWN),
    onBackground = Color(CatPalette.CREAM),
    surface = Color(CatPalette.DEEP_BROWN),
    onSurface = Color(CatPalette.CREAM),
    surfaceVariant = Color(CatPalette.DARK_SAND),
    onSurfaceVariant = Color(0xFFD8C6B6),
    surfaceDim = Color(CatPalette.DEEP_BROWN),
    surfaceBright = Color(CatPalette.DARK_SAND),
    surfaceContainerLowest = Color(0xFF1B100A),
    surfaceContainerLow = Color(0xFF24160E),
    surfaceContainer = Color(CatPalette.DEEP_BROWN_HIGH),
    surfaceContainerHigh = Color(CatPalette.DARK_SAND),
    surfaceContainerHighest = Color(0xFF57443A),
    outline = Color(CatPalette.OUTLINE_DARK),
    outlineVariant = Color(CatPalette.OUTLINE_VARIANT_DARK),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
)

/**
 * Applies the chosen accent on top of the base surfaces.
 *
 * The accent colours are checked for contrast in ThemeAccents, so a pale or
 * very dark pick still leaves readable text on the accent and the accent
 * visible against the background.
 */
@Composable
fun FileFlowTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentSeed: Int = ThemeAccents.DEFAULT_SEED,
    backgroundUri: String? = null,
    backgroundDim: Float = 0.65f,
    textColour: Int? = null,
    typeface: AppTypeface = AppTypeface.DEFAULT,
    panelAlpha: Float = SURFACE_ALPHA,
    /** The background he painted, or null for the theme's own. */
    backgroundColour: Int? = null,
    /** How heavy the letters are. */
    textWeight: AppTextWeight = AppTextWeight.NORMAL,
    content: @Composable () -> Unit,
) {
    val base = if (darkTheme) DarkBase else LightBase
    val background = backgroundColour ?: if (darkTheme) {
        ThemeAccents.DARK_BACKGROUND
    } else {
        ThemeAccents.LIGHT_BACKGROUND
    }
    // The accent is checked against the background it will actually be seen on, so a colour
    // he painted cannot swallow the accent that was readable on the theme's own.
    val accent = ThemeAccents.colors(accentSeed, darkTheme, on = background)
    val secondary = ThemeAccents.mix(accent.primary, background, 0.45)
    // With a picture behind the interface the surfaces have to let it through a
    // little, or the first screen drawn on top would hide the picture entirely.
    val seeThrough = backgroundUri != null
    // A text colour the user picked is checked against the background it will sit
    // on, so it can be any colour without ever being unreadable.
    val text = textColour?.let { Color(ThemeText.readable(it, background)) }
        ?: if (backgroundColour != null) {
            // Nothing was chosen for the text, but the background is no longer the theme's, so
            // the theme's ink may no longer be readable on it.
            Color(ThemeText.readable(base.onBackground.toArgb(), background))
        } else {
            null
        }

    val scheme = base.copy(
        primary = Color(accent.primary),
        onPrimary = Color(accent.onPrimary),
        primaryContainer = Color(accent.primaryContainer),
        onPrimaryContainer = Color(accent.onPrimaryContainer),
        secondary = Color(secondary),
        onSecondary = Color(ThemeAccents.readableOn(secondary)),
        secondaryContainer = Color(accent.primaryContainer),
        onSecondaryContainer = Color(accent.onPrimaryContainer),
        background = if (seeThrough) {
            Color(background).copy(alpha = panelAlpha)
        } else {
            Color(background)
        },
        surface = if (seeThrough) {
            Color(background).copy(alpha = panelAlpha)
        } else {
            Color(background)
        },
        onBackground = text ?: base.onBackground,
        onSurface = text ?: base.onSurface,
        // The quieter tone is mixed from the text he chose towards the background, so a
        // description stays quieter than the line above it instead of keeping the brown the
        // theme shipped with.
        onSurfaceVariant = text?.let { Color(ThemeAccents.mix(it.toArgb(), background, 0.30)) }
            ?: base.onSurfaceVariant,
    )

    MaterialTheme(colorScheme = scheme, typography = typographyFor(typeface, textWeight)) {
        // The theme's background is painted here, picture or not. Without a picture nothing
        // else painted it, so the window's own near-white showed through every screen that
        // did not paint one itself - which is what "the colour is too white" was.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(background)),
        ) {
            if (backgroundUri == null) {
                content()
            } else {
                BackgroundLayer(uriString = backgroundUri, dim = backgroundDim, content = content)
            }
        }
    }
}

/**
 * The typography for one typeface choice.
 *
 * Only the family changes; every size and weight stays as the theme has it, so
 * a different face cannot make a screen stop fitting.
 */
private fun typographyFor(face: AppTypeface, weight: AppTextWeight): Typography {
    val family = when (face) {
        AppTypeface.DEFAULT -> null
        AppTypeface.SANS -> FontFamily.SansSerif
        AppTypeface.SERIF -> FontFamily.Serif
        AppTypeface.MONO -> FontFamily.Monospace
    }
    // The default face keeps the theme's own weights when nothing was chosen, which is what
    // every screen was measured against; a chosen weight applies to the whole app either way.
    if (family == null && weight == AppTextWeight.NORMAL) return Typography()
    val base = Typography()
    val heavy = weight.fontWeight
    return Typography(
        displayLarge = base.displayLarge.copy(fontFamily = family, fontWeight = heavy),
        displayMedium = base.displayMedium.copy(fontFamily = family, fontWeight = heavy),
        displaySmall = base.displaySmall.copy(fontFamily = family, fontWeight = heavy),
        headlineLarge = base.headlineLarge.copy(fontFamily = family, fontWeight = heavy),
        headlineMedium = base.headlineMedium.copy(fontFamily = family, fontWeight = heavy),
        headlineSmall = base.headlineSmall.copy(fontFamily = family, fontWeight = heavy),
        titleLarge = base.titleLarge.copy(fontFamily = family, fontWeight = heavy),
        titleMedium = base.titleMedium.copy(fontFamily = family, fontWeight = heavy),
        titleSmall = base.titleSmall.copy(fontFamily = family, fontWeight = heavy),
        bodyLarge = base.bodyLarge.copy(fontFamily = family, fontWeight = heavy),
        bodyMedium = base.bodyMedium.copy(fontFamily = family, fontWeight = heavy),
        bodySmall = base.bodySmall.copy(fontFamily = family, fontWeight = heavy),
        labelLarge = base.labelLarge.copy(fontFamily = family, fontWeight = heavy),
        labelMedium = base.labelMedium.copy(fontFamily = family, fontWeight = heavy),
        labelSmall = base.labelSmall.copy(fontFamily = family, fontWeight = heavy),
    )
}

/** The Compose weight for a chosen heaviness. */
private val AppTextWeight.fontWeight: FontWeight
    get() = when (this) {
        AppTextWeight.LIGHT -> FontWeight.Light
        AppTextWeight.NORMAL -> FontWeight.Normal
        AppTextWeight.MEDIUM -> FontWeight.Medium
        AppTextWeight.BOLD -> FontWeight.Bold
    }
