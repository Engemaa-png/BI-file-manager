package com.engemaa.fileflow.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext

/**
 * Draws the chosen picture behind everything, then a scrim of the background
 * colour over it.
 *
 * Exactly one layer dims the picture: this scrim, at the amount chosen in the
 * theme editor. The screen drawn on top of it has to leave its own background
 * out, or the two dimmings multiply and the picture disappears; the browser
 * asks for a clear container whenever a picture is set. Panels, sheets and
 * dialogs stay slightly see-through so the picture reads through them too.
 *
 * Nothing here promises a transparent window; it is a picture inside the app.
 */
@Composable
internal fun BackgroundLayer(
    uriString: String,
    dim: Float,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    var image by remember(uriString) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(uriString) {
        image = BackgroundImage.load(context, uriString)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val bitmap = image
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(plainBackground().copy(alpha = scrimAlpha(dim))),
        )
        content()
    }
}

/** The theme background without the see-through alpha the panels use. */
@Composable
private fun plainBackground(): Color {
    val background = MaterialTheme.colorScheme.background
    return Color(background.red, background.green, background.blue)
}

/**
 * How far the picture is covered: 0 leaves it untouched, 1 hides it. The
 * slider in the theme editor is the same scale, so the number it shows is the
 * amount of the picture that is taken away.
 */
internal fun scrimAlpha(dim: Float): Float = dim.coerceIn(0f, 1f)

/** Panels stay slightly see-through so the picture reads through the interface. */
internal const val SURFACE_ALPHA = 0.78f
