package com.engemaa.fileflow.feature.browser

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Arrangement
import com.engemaa.fileflow.core.model.FileIconChoice
import com.engemaa.fileflow.core.model.SearchKind
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.operations.SearchHit

/**
 * Search results, each with the folder it was found in, because a name alone
 * does not tell you which of three "notes.txt" files you are looking at.
 */
@Composable
internal fun SearchResults(
    hits: List<SearchHit>,
    summary: String,
    searching: Boolean,
    onOpen: (SearchHit) -> Unit,
    modifier: Modifier = Modifier,
    iconFor: (StorageFile) -> FileIconChoice? = { null },
    kind: SearchKind = SearchKind.ALL,
    onKindSelected: (SearchKind) -> Unit = {},
    scope: SearchScope = SearchScope.FOLDER,
    onScopeSelected: (SearchScope) -> Unit = {},
) {
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SearchScope.entries.forEach { option ->
                FilterChip(
                    selected = scope == option,
                    onClick = { onScopeSelected(option) },
                    label = { Text(option.label()) },
                )
            }
        }
        SearchKindRow(active = kind, onSelect = onKindSelected)
        Text(
            text = summary,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        if (searching) {
            Text(
                text = "Scanning this folder and what is inside it",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(hits, key = { it.file.id }) { hit ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpen(hit) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ItemIcon(file = hit.file, choice = iconFor(hit.file), size = 24.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = hit.file.name,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = hit.folderPath,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                HorizontalDivider()
            }
        }
    }
}
