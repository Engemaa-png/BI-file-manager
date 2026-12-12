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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext

/**
 * Draws the chosen picture behind everything, then a scrim of the background
 * colour over it.
 *
 * The scrim is what keeps the interface readable: the picture is dimmed by the
 * amount chosen in the theme editor, and the surfaces above it are translucent
 * rather than clear, so text always sits on something close to the plain theme
 * colour. Nothing here promises a transparent window; it is a picture inside
 * the app.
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
                .background(MaterialTheme.colorScheme.background.copy(alpha = scrimAlpha(dim))),
        )
        content()
    }
}

/** 0.5 with no dimming at all, up to 0.95 when the picture is nearly hidden. */
internal fun scrimAlpha(dim: Float): Float =
    (0.5f + 0.45f * dim.coerceIn(0f, 1f)).coerceIn(0.5f, 0.95f)

/** Surfaces stay slightly see-through so the picture reads through the interface. */
internal const val SURFACE_ALPHA = 0.78f
