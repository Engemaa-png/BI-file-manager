package com.engemaa.fileflow.app

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.model.SurfaceTint
import com.engemaa.fileflow.core.model.ThemeAccents
import kotlin.math.roundToInt

/**
 * The theme editor.
 *
 * Mode first, then a set of accent presets, then a colour of your own. Every
 * choice is applied at once, so the dialog shows the result while it is being
 * picked. Contrast is enforced underneath: a colour that would be unreadable is
 * nudged until it is not, rather than being refused.
 */
@Composable
internal fun ThemeDialog(
    settings: ThemeSettings,
    onChange: (ThemeSettings) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Theme") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(text = "Mode", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.mode == mode,
                            onClick = { onChange(settings.copy(mode = mode)) },
                            label = { Text(themeModeLabel(mode)) },
                        )
                    }
                }

                Text(text = "Accent", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ThemeAccents.presets.forEach { preset ->
                        AccentSwatch(
                            argb = preset.seed,
                            name = preset.name,
                            selected = settings.accentSeed == preset.seed,
                            onClick = { onChange(settings.copy(accentSeed = preset.seed)) },
                        )
                    }
                }

                Text(text = "Your own colour", style = MaterialTheme.typography.titleSmall)
                val red = (settings.accentSeed shr 16) and 0xFF
                val green = (settings.accentSeed shr 8) and 0xFF
                val blue = settings.accentSeed and 0xFF
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(settings.accentSeed)),
                    )
                    Column(modifier = Modifier.padding(start = 12.dp)) {
                        ColourSlider(
                            label = "Red",
                            value = red,
                            onChange = { onChange(settings.copy(accentSeed = seedOf(it, green, blue))) },
                        )
                        ColourSlider(
                            label = "Green",
                            value = green,
                            onChange = { onChange(settings.copy(accentSeed = seedOf(red, it, blue))) },
                        )
                        ColourSlider(
                            label = "Blue",
                            value = blue,
                            onChange = { onChange(settings.copy(accentSeed = seedOf(red, green, it))) },
                        )
                    }
                }

                Text(text = "Surface behind the list", style = MaterialTheme.typography.titleSmall)
                SurfaceTintSection(settings = settings, onChange = onChange)

                Text(text = "Background picture", style = MaterialTheme.typography.titleSmall)
                BackgroundSection(settings = settings, onChange = onChange)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        },
    )
}

/**
 * The colour of the surface the file list sits on, apart from the picture
 * behind the whole app.
 *
 * What is stored is the colour that was picked; what is painted is that colour
 * mixed into the theme background, so the list is a wash of it and the text on
 * the list keeps the contrast it has in the plain theme. None leaves the list on
 * the theme's own surface.
 */
@Composable
private fun SurfaceTintSection(
    settings: ThemeSettings,
    onChange: (ThemeSettings) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(
            selected = settings.surfaceTint == null,
            onClick = { onChange(settings.copy(surfaceTint = null)) },
            label = { Text("None") },
        )
        SurfaceTint.presets.forEach { preset ->
            AccentSwatch(
                argb = preset.colour,
                name = preset.name,
                selected = settings.surfaceTint == preset.colour,
                onClick = { onChange(settings.copy(surfaceTint = preset.colour)) },
            )
        }
    }

    val tint = settings.surfaceTint
    if (tint != null) {
        Text(
            text = "Mixed into the theme colour so the text on the list stays readable.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val red = (tint shr 16) and 0xFF
        val green = (tint shr 8) and 0xFF
        val blue = tint and 0xFF
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(tint)),
            )
            Column(modifier = Modifier.padding(start = 12.dp)) {
                ColourSlider(
                    label = "Red",
                    value = red,
                    onChange = { onChange(settings.copy(surfaceTint = seedOf(it, green, blue))) },
                )
                ColourSlider(
                    label = "Green",
                    value = green,
                    onChange = { onChange(settings.copy(surfaceTint = seedOf(red, it, blue))) },
                )
                ColourSlider(
                    label = "Blue",
                    value = blue,
                    onChange = { onChange(settings.copy(surfaceTint = seedOf(red, green, it))) },
                )
            }
        }
    }
}

/**
 * Chooses a picture to sit behind the interface, or removes it.
 *
 * The picker grants a lasting read permission, so the choice survives a restart
 * instead of turning into a broken link the next time the app opens.
 */
@Composable
private fun BackgroundSection(
    settings: ThemeSettings,
    onChange: (ThemeSettings) -> Unit,
) {
    val context = LocalContext.current
    val store = remember { BackgroundPictureStore(context) }
    var problem by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            // The picture is copied into the app's own storage, because the
            // address the picker returns is only readable while this screen is
            // alive, which is why a chosen picture used to vanish.
            val saved = store.save(uri)
            if (saved == null) {
                problem = "That picture could not be read. Try another one."
            } else {
                problem = null
                onChange(settings.copy(backgroundUri = saved))
            }
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        val current = settings.backgroundUri
        if (current != null) {
            BackgroundPreview(uriString = current)
        }
        TextButton(onClick = { picker.launch(arrayOf("image/*")) }) {
            Text(if (settings.backgroundUri == null) "Choose a picture" else "Change picture")
        }
        if (settings.backgroundUri != null) {
            TextButton(
                onClick = {
                    store.clear()
                    problem = null
                    onChange(settings.copy(backgroundUri = null))
                },
            ) {
                Text("Remove")
            }
        }
    }

    problem?.let { message ->
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }

    if (settings.backgroundUri != null) {
        Text(text = "Dimming", style = MaterialTheme.typography.bodySmall)
        Slider(
            value = settings.backgroundDim,
            onValueChange = { onChange(settings.copy(backgroundDim = it.coerceIn(0f, 1f))) },
            valueRange = 0f..1f,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = "More dimming keeps the text easy to read over a busy picture.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * A thumbnail of the picture that is in use.
 *
 * It is here so a picture that cannot be read shows up as a plain box with a
 * sentence, in the place where the choice is made, instead of as an app that
 * quietly looks exactly the same as before.
 */
@Composable
private fun BackgroundPreview(uriString: String) {
    val context = LocalContext.current
    var image by remember(uriString) { mutableStateOf<ImageBitmap?>(null) }
    var failed by remember(uriString) { mutableStateOf(false) }

    LaunchedEffect(uriString) {
        val loaded = BackgroundImage.load(
            context = context,
            uriString = uriString,
            targetWidth = BackgroundImage.THUMBNAIL_WIDTH,
        )
        image = loaded
        failed = loaded == null
    }

    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
        contentAlignment = Alignment.Center,
    ) {
        val bitmap = image
        when {
            bitmap != null -> Image(
                bitmap = bitmap,
                contentDescription = "The chosen background picture",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )

            failed -> Icon(
                imageVector = Icons.Default.BrokenImage,
                contentDescription = "This picture cannot be read",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun AccentSwatch(
    argb: Int,
    name: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color(argb))
            .border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                shape = CircleShape,
            )
            .clickable(onClick = onClick)
            .semantics { contentDescription = name },
    )
}

@Composable
private fun ColourSlider(label: String, value: Int, onChange: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.width(48.dp),
        )
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt().coerceIn(0, 255)) },
            valueRange = 0f..255f,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private fun seedOf(red: Int, green: Int, blue: Int): Int =
    0xFF000000.toInt() or (red shl 16) or (green shl 8) or blue

internal fun themeModeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.SYSTEM -> "Follow the device"
    ThemeMode.LIGHT -> "Light"
    ThemeMode.DARK -> "Dark"
}
