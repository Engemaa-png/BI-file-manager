package com.engemaa.fileflow.app.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.app.R
import com.engemaa.fileflow.app.data.TagStore
import com.engemaa.fileflow.core.model.Collection
import com.engemaa.fileflow.core.model.TagAssignment
import com.engemaa.fileflow.core.model.TagRules

/**
 * Every tag in the app, with the files carrying it and where each one is.
 *
 * He asked for a Tags button in the side menu: a page holding all of them, where each one
 * sits and which collection holds it, with everything else in the app left as it is. The
 * tag itself is stored against an item id, which cannot say where a file lives, so the name
 * and the place are written down at the moment he tags something - and an item tagged
 * before that was recorded says so plainly rather than showing an id.
 */
@Composable
fun TagsScreen(
    assignment: TagAssignment,
    places: Map<String, TagStore.TagPlace>,
    collections: List<Collection>,
    onClose: () -> Unit,
) {
    val tags = assignment.allTags
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.text_editor_back),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.shortcut_tags),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.tags_screen_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (tags.isEmpty()) {
                Text(
                    text = stringResource(R.string.tags_screen_none),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
                return@Column
            }
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                tags.forEach { tag ->
                    item(key = "tag-" + tag) {
                        val carrying = assignment.byItem.filter { (_, names) ->
                            names.any { it.equals(tag, ignoreCase = true) }
                        }.keys
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(text = tag, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = pluralStringResource(
                                    R.plurals.tags_screen_items,
                                    carrying.size,
                                    carrying.size,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    items(
                        items = assignment.byItem.entries
                            .filter { (_, names) -> names.any { it.equals(tag, ignoreCase = true) } }
                            .map { it.key },
                        key = { key -> tag + "|" + key },
                    ) { key ->
                        val noted = places[key]
                        val name = noted?.name ?: key.substringAfter('|')
                        val place = noted?.place
                        val held = collections.filter { collection ->
                            collection.entries.any { entry ->
                                TagRules.key(entry.providerId, entry.fileId) == key
                            }
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 32.dp, end = 16.dp, bottom = 6.dp),
                        ) {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (place.isNullOrEmpty()) {
                                    stringResource(R.string.tags_place_unknown)
                                } else {
                                    place
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            held.forEach { collection ->
                                Text(
                                    text = stringResource(
                                        R.string.tags_in_collection,
                                        collection.name,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    item(key = "divider-" + tag) { HorizontalDivider() }
                }
            }
        }
    }
}
