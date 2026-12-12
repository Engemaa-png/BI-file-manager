package com.engemaa.fileflow.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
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
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        },
    )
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
