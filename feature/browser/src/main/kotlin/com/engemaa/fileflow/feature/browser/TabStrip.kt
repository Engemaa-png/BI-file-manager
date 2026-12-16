package com.engemaa.fileflow.feature.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/**
 * The folders he has open, above the list.
 *
 * Shown only when there is more than one: a strip with a single tab on it is a row of the
 * screen spent saying what the path underneath already says. The whole tab switches to it,
 * and the cross closes it, because a tab that cannot be closed is a folder he is stuck with.
 */
/**
 * What a tab says on it.
 *
 * Two folders can share a name: "Photos" in DCIM and "Photos" in Pictures would be two tabs
 * reading the same word, and the tab is the only thing telling him which folder he is
 * switching to. When the name is shared and the folders differ, the folder above it is added
 * as well, so the pair reads "Photos (DCIM)" and "Photos (Pictures)". A tab whose name is the
 * only one keeps the plain name it had.
 */
internal fun tabLabel(tab: BrowserTab, tabs: List<BrowserTab>): String {
    val name = tab.title.ifBlank { "Folder" }
    val shared = tabs.any {
        it.id != tab.id && it.title == tab.title && it.folderId != tab.folderId
    }
    if (!shared) return name
    val above = tab.crumbs.dropLast(1).lastOrNull()?.name.orEmpty()
    return if (above.isBlank()) name else name + " (" + above + ")"
}

@Composable
internal fun TabStrip(
    tabs: List<BrowserTab>,
    activeId: String?,
    onSwitch: (String) -> Unit,
    onClose: (String) -> Unit,
    onOpen: () -> Unit,
    /** The root folder, when the app says its own word for it instead of the given name. */
    deviceStorageRootId: String? = null,
) {
    val rootWord = stringResource(R.string.chrome_internal_storage)
    if (tabs.size < 2) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        tabs.forEach { tab ->
            val active = tab.id == activeId
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (active) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                    )
                    .clickable { onSwitch(tab.id) }
                    .padding(start = 12.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val label = if (tab.folderId == deviceStorageRootId) rootWord else tabLabel(tab, tabs)
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                IconButton(onClick = { onClose(tab.id) }, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.tab_close, label),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
        IconButton(onClick = onOpen, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.Add, contentDescription = stringResource(R.string.tab_open_another))
        }
    }
}
