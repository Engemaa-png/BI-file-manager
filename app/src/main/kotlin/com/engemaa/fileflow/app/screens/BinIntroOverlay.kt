package com.engemaa.fileflow.app.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * The bin introducing itself, the way an app introduces a feature.
 *
 * The first time he opens the bin and it is off, the screen dims and a light with
 * an arrow comes up under the bin's own title, saying what the bin would do for
 * him. It is shown once: taking the offer or leaving it both count as having met
 * it, and it never comes back as a nag. After that the bin still says plainly that
 * it is off, because that is the truth, but it says it as a line rather than as an
 * introduction.
 */
@Composable
internal fun BinIntroOverlay(
    onTurnOn: () -> Unit,
    onDismiss: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            // The scrim takes the taps, so nothing behind the introduction moves
            // while it is up.
            .background(Color.Black.copy(alpha = 0.62f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // The light: a bright ring, and an arrow coming out of it pointing at
            // the bin's title, which sits above the introduction.
            Canvas(modifier = Modifier.size(width = 120.dp, height = 96.dp)) {
                val radius = size.minDimension * 0.28f
                val centre = Offset(size.width / 2f, size.height * 0.42f)
                drawCircle(
                    color = Color.White.copy(alpha = 0.16f),
                    radius = radius * 1.5f,
                    center = centre,
                )
                drawCircle(
                    color = Color.White,
                    radius = radius,
                    center = centre,
                    style = Stroke(width = 4f),
                )
                val arrow = Path().apply {
                    moveTo(centre.x, 4f)
                    lineTo(centre.x - radius * 0.55f, centre.y - radius * 0.75f)
                    lineTo(centre.x + radius * 0.55f, centre.y - radius * 0.75f)
                    close()
                }
                drawPath(arrow, color = Color.White)
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 420.dp),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "This is the bin",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "It holds what you delete for a few days, so a file deleted by " +
                            "mistake can come back. It is off now. Turning it on is a switch in " +
                            "Settings, under Bin, and you can turn it off again whenever you like.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = onDismiss) { Text("Later") }
                        Button(onClick = onTurnOn) { Text("Turn it on") }
                    }
                }
            }
        }
    }
}
