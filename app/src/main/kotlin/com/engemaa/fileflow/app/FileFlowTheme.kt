package com.engemaa.fileflow.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.engemaa.fileflow.core.model.ThemeAccents

/**
 * The base surfaces. Only the accent family comes from the user's choice; the
 * neutrals stay fixed so a picked colour cannot make the app unreadable.
 */
private val LightBase = lightColorScheme(
    background = Color(0xFFFBFDF8),
    onBackground = Color(0xFF191C1A),
    surface = Color(0xFFFBFDF8),
    onSurface = Color(0xFF191C1A),
    surfaceVariant = Color(0xFFDCE5DC),
    onSurfaceVariant = Color(0xFF404943),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
)

private val DarkBase = darkColorScheme(
    background = Color(0xFF191C1A),
    onBackground = Color(0xFFE1E3DF),
    surface = Color(0xFF191C1A),
    onSurface = Color(0xFFE1E3DF),
    surfaceVariant = Color(0xFF404943),
    onSurfaceVariant = Color(0xFFC0C9C1),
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
    content: @Composable () -> Unit,
) {
    val base = if (darkTheme) DarkBase else LightBase
    val accent = ThemeAccents.colors(accentSeed, darkTheme)
    val background = if (darkTheme) {
        ThemeAccents.DARK_BACKGROUND
    } else {
        ThemeAccents.LIGHT_BACKGROUND
    }
    val secondary = ThemeAccents.mix(accent.primary, background, 0.45)
    // With a picture behind the interface the surfaces have to let it through a
    // little, or the first screen drawn on top would hide the picture entirely.
    val seeThrough = backgroundUri != null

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
            Color(background).copy(alpha = SURFACE_ALPHA)
        } else {
            Color(background)
        },
        surface = if (seeThrough) {
            Color(background).copy(alpha = SURFACE_ALPHA)
        } else {
            Color(background)
        },
    )

    MaterialTheme(colorScheme = scheme) {
        if (backgroundUri == null) {
            content()
        } else {
            BackgroundLayer(uriString = backgroundUri, dim = backgroundDim, content = content)
        }
    }
}
