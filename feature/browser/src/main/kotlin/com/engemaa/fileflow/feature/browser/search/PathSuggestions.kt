package com.engemaa.fileflow.feature.browser.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.feature.browser.PathSuggestion
import com.engemaa.fileflow.feature.browser.R

/**
 * The folders a typed path could mean, where a search's results would be.
 *
 * A path leads to a folder, so only folders are offered, with the trail under each name so two
 * folders called the same thing in different places can be told apart.
 */
@Composable
fun PathSuggestions(
    suggestions: List<PathSuggestion>,
    onOpen: (PathSuggestion) -> Unit,
    modifier: Modifier = Modifier,
    /** What this phone calls the top of the place, and which folder that is. */
    storageRootWord: String = "",
    deviceStorageRootId: String? = null,
) {
    if (suggestions.isEmpty()) {
        Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
            Text(
                text = stringResource(R.string.path_no_folder),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    LazyColumn(modifier = modifier.fillMaxSize()) {
        items(suggestions, key = { it.id }) { suggestion ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpen(suggestion) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(suggestion.name, style = MaterialTheme.typography.bodyLarge)
                if (suggestion.trail.isNotEmpty()) {
                    val trail = suggestion.trail.joinToString(" / ") { crumb ->
                        if (crumb.id == deviceStorageRootId) storageRootWord else crumb.name
                    }
                    Text(
                        text = trail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            HorizontalDivider()
        }
    }
}
