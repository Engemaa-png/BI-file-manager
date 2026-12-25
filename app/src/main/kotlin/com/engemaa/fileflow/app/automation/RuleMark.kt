package com.engemaa.fileflow.app.automation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.automation.RuleMarks

/** The drawing behind an icon name. An unknown name draws nothing rather than guessing. */
internal fun markIcon(name: String?): ImageVector? = when (name) {
    "bolt" -> Icons.Default.Bolt
    "star" -> Icons.Default.Star
    "archive" -> Icons.Default.Archive
    "photo" -> Icons.Default.Photo
    "folder" -> Icons.Default.Folder
    "music" -> Icons.Default.MusicNote
    "video" -> Icons.Default.Videocam
    "broom" -> Icons.Default.CleaningServices
    else -> null
}

/**
 * A rule's mark: its colour behind its icon.
 *
 * A rule with no colour or no icon still gets the circle, in the surface's own colours, so a
 * list of rules does not have holes in it where he has not chosen yet.
 */
@Composable
fun RuleMark(
    colour: Int?,
    icon: String?,
    modifier: Modifier = Modifier,
    size: Int = 32,
) {
    val background = RuleMarks.colourOrNull(colour)?.let { Color(it) }
        ?: MaterialTheme.colorScheme.surfaceVariant
    val onBackground = if (RuleMarks.colourOrNull(colour) != null) {
        Color.White
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        markIcon(RuleMarks.iconOrNull(icon))?.let { vector ->
            Icon(
                imageVector = vector,
                contentDescription = null,
                tint = onBackground,
                modifier = Modifier.size((size * 0.6).dp),
            )
        }
    }
}

/**
 * The row he chooses a mark from: the eight colours and the eight icons.
 *
 * A short fixed set rather than a colour wheel: the same eight everywhere means a rule's mark
 * looks the same in the list, in a notification and in the log.
 */
@Composable
fun RuleMarkChooser(
    colour: Int?,
    icon: String?,
    onColour: (Int?) -> Unit,
    onIcon: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        RuleMarks.COLOURS.forEach { candidate ->
            Box(
                modifier = Modifier
                    .padding(2.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color(candidate))
                    .then(
                        if (candidate == colour) {
                            Modifier.padding(2.dp)
                        } else {
                            Modifier
                        },
                    ),
            ) {
                IconButton(onClick = { onColour(if (colour == candidate) null else candidate) }) {}
            }
        }
    }
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        RuleMarks.ICONS.forEach { name ->
            val vector = markIcon(name) ?: return@forEach
            IconButton(onClick = { onIcon(if (icon == name) null else name) }) {
                Icon(
                    imageVector = vector,
                    contentDescription = null,
                    tint = if (icon == name) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}
