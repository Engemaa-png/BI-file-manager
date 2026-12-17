package com.engemaa.fileflow.feature.browser.search

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.model.SearchKind

/**
 * The filter chips above the search results.
 *
 * They narrow what the scan already found rather than searching again, and the
 * row scrolls sideways so no kind is hidden behind an edge.
 */
@Composable
internal fun SearchKindRow(
    active: SearchKind,
    onSelect: (SearchKind) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SearchKind.entries.forEach { kind ->
            FilterChip(
                selected = kind == active,
                onClick = { onSelect(kind) },
                label = { Text(stringResource(SearchWords.kind(kind))) },
            )
        }
    }
}
