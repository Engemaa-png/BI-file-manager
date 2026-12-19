package com.engemaa.fileflow.feature.browser.search

import com.engemaa.fileflow.core.model.SearchSummary
import com.engemaa.fileflow.core.model.SearchNote
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.InputChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.foundation.layout.Box
import com.engemaa.fileflow.core.index.IndexGroup
import com.engemaa.fileflow.core.index.SearchMode
import com.engemaa.fileflow.core.model.FileIconChoice
import com.engemaa.fileflow.core.model.SearchKind
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.operations.SearchHit
import com.engemaa.fileflow.feature.browser.R
import com.engemaa.fileflow.feature.browser.list.ItemIcon

/**
 * Search results, each with the folder it was found in, because a name alone
 * does not tell you which of three "notes.txt" files you are looking at.
 */
@Composable
fun SearchResults(
    hits: List<SearchHit>,
    summary: SearchSummary?,
    searching: Boolean,
    onOpen: (SearchHit) -> Unit,
    modifier: Modifier = Modifier,
    iconFor: (StorageFile) -> FileIconChoice? = { null },
    kind: SearchKind = SearchKind.ALL,
    onKindSelected: (SearchKind) -> Unit = {},
    scope: SearchScope = SearchScope.FOLDER,
    onScopeSelected: (SearchScope) -> Unit = {},
    mode: SearchMode = SearchMode.SMART,
    groups: List<IndexGroup> = emptyList(),
    groupId: String? = null,
    onModeSelected: (SearchMode) -> Unit = {},
    onGroupSelected: (String) -> Unit = {},
    note: SearchNote? = null,
    /** The words he typed, so each row can say where they were found. */
    queryText: String = "",
    /** The tags an item carries, for the rows that matched on one. */
    tagsFor: (StorageFile) -> Set<String> = { emptySet() },
    /** The questions he asked to keep, offered above the results. */
    saved: List<SavedSearch> = emptyList(),
    onRunSaved: (String) -> Unit = {},
    onForgetSaved: (String) -> Unit = {},
    onSaveCurrent: (String) -> Unit = {},
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    // The name he gives a search he is keeping, while the small dialog is open.
    var naming by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    val indexesAvailable = groups.any { it.state.exists }
    Column(modifier = modifier.fillMaxSize()) {
        // The questions he asks often, one tap each, with the offer to keep this one beside
        // them. It sits above everything else because running a kept search is the thing he
        // most often came here to do, and it costs one row.
        if (saved.isNotEmpty() || queryText.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                saved.forEach { search ->
                    InputChip(
                        selected = false,
                        onClick = { onRunSaved(search.id) },
                        label = {
                            Text(search.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        trailingIcon = {
                            // A cross this small is the only way to remove a saved search, so
                            // it gets a target he can actually hit rather than the icon's own
                            // 18dp: the box around it is what the finger lands on.
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clickable { onForgetSaved(search.id) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.search_saved_forget),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        },
                    )
                }
                if (queryText.isNotBlank()) {
                    AssistChip(
                        onClick = {
                            name = queryText
                            naming = true
                        },
                        label = { Text(stringResource(R.string.search_saved_save)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                    )
                }
            }
        }
        // Two ways to ask, side by side under the field. Smart scan is what runs
        // when nobody touches them.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SearchMode.entries.forEach { option ->
                FilterChip(
                    selected = mode == option,
                    onClick = { onModeSelected(option) },
                    label = { Text(stringResource(SearchWords.mode(option))) },
                )
            }
        }
        // Which index "Scan in" means. It only appears when there is one to point
        // at, because a row of nothing is a row that explains nothing.
        if (mode == SearchMode.IN_GROUP && indexesAvailable) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                groups.filter { it.state.exists }.forEach { group ->
                    FilterChip(
                        selected = groupId == group.id,
                        onClick = { onGroupSelected(group.id) },
                        label = { Text(group.name) },
                    )
                }
            }
        }
        // How far the search reaches only means something while it is walking the
        // folders: an index answers for what it was built to cover, and says so
        // in the line below the count.
        if (mode == SearchMode.SMART) {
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
                        label = { Text(stringResource(SearchWords.scope(option))) },
                    )
                }
            }
        }
        SearchKindRow(active = kind, onSelect = onKindSelected)
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(
                text = SearchWords.summary(context, summary),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (note != null) {
                Text(
                    text = SearchWords.note(context, note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (searching) {
            Text(
                text = stringResource(
                    if (mode == SearchMode.IN_GROUP) {
                        R.string.search_reading_index
                    } else {
                        R.string.search_scanning_folder
                    },
                ),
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
                        // Why this row is in the answer, said in a word: a result he cannot
                        // explain is one he does not trust, and a folder path alone does not
                        // say whether the name or the tag matched.
                        SearchQuery.why(hit.file, hit.folderPath, tagsFor(hit.file), queryText)
                            ?.let { why ->
                                Text(
                                    text = stringResource(
                                        when (why) {
                                            SearchQuery.Why.NAME_START,
                                            SearchQuery.Why.NAME,
                                            -> R.string.search_why_name
                                            SearchQuery.Why.PATH -> R.string.search_why_path
                                            SearchQuery.Why.TAG -> R.string.search_why_tag
                                            SearchQuery.Why.KIND -> R.string.search_why_kind
                                        },
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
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
    if (naming) {
        // A name he chose, because "type:pdf in:Work" is what the search is, not what he calls
        // it. It starts as the words themselves so accepting it is one tap.
        AlertDialog(
            onDismissRequest = { naming = false },
            title = { Text(stringResource(R.string.search_saved_title)) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.search_saved_name)) },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        naming = false
                        onSaveCurrent(name)
                    },
                    enabled = name.isNotBlank(),
                ) { Text(stringResource(R.string.search_saved_keep)) }
            },
            dismissButton = {
                TextButton(onClick = { naming = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}
