package com.engemaa.fileflow.app

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.View
import android.view.Window
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.luminance
import androidx.core.view.WindowInsetsControllerCompat

/**
 * The colour the system bar icons are drawn over.
 *
 * The app owns the whole window, so the status bar sits on whatever the app is painting
 * there: its background colour, a chosen Settings surface while Settings is open, or a
 * background picture under its scrim. The icons are the system's, not the app's, so the
 * only say the app has is whether they are light or dark, and that has to follow this
 * colour rather than the phone's light or dark setting.
 */
internal val LocalBarBackdrop = compositionLocalOf { Color.White }

/** Whether the icons have to be light to be seen on this colour. */
internal fun isDarkBehind(colour: Color): Boolean = colour.luminance() < 0.5f

/**
 * The picture's top strip averaged into one colour.
 *
 * The bars sit over the top of the screen, so the top of the picture is what matters: a
 * photo bright at the top gets dark icons even when its middle is dark. Sampled on a grid
 * rather than pixel by pixel, because the answer only has to be light or dark.
 */
internal fun topAverage(image: ImageBitmap): Color? {
    val bitmap = runCatching { image.asAndroidBitmap() }.getOrNull() ?: return null
    val width = bitmap.width
    val height = bitmap.height
    if (width <= 0 || height <= 0) return null
    val rows = (height / 10).coerceIn(1, 96)
    val stepX = (width / 64).coerceAtLeast(1)
    val stepY = (rows / 8).coerceAtLeast(1)
    var red = 0L
    var green = 0L
    var blue = 0L
    var counted = 0L
    var y = 0
    while (y < rows) {
        var x = 0
        while (x < width) {
            val pixel = bitmap.getPixel(x, y)
            red += (pixel shr 16) and 0xFF
            green += (pixel shr 8) and 0xFF
            blue += pixel and 0xFF
            counted++
            x += stepX
        }
        y += stepY
    }
    if (counted == 0L) return null
    return Color(
        red = red.toFloat() / counted / 255f,
        green = green.toFloat() / counted / 255f,
        blue = blue.toFloat() / counted / 255f,
    )
}

/**
 * The picture as the bars see it: the scrim of the background colour over it, at the
 * amount chosen in the theme editor. A heavy scrim means the background colour decides,
 * a light one means the picture does.
 */
internal fun scrimmedPicture(picture: Color, background: Color, dim: Float): Color {
    val cover = scrimAlpha(dim)
    val show = 1f - cover
    return Color(
        red = background.red * cover + picture.red * show,
        green = background.green * cover + picture.green * show,
        blue = background.blue * cover + picture.blue * show,
    )
}

/** Tells the window whether its bar icons are light or dark. */
internal fun applyBarIcons(window: Window?, view: View, lightIcons: Boolean) {
    if (window == null) return
    val controller = WindowInsetsControllerCompat(window, view)
    controller.isAppearanceLightStatusBars = !lightIcons
    controller.isAppearanceLightNavigationBars = !lightIcons
}

internal fun Context.activityBehind(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}
