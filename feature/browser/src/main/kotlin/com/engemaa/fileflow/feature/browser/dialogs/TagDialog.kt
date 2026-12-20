package com.engemaa.fileflow.feature.browser.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.model.TagAssignment
import com.engemaa.fileflow.core.model.TagRules
import com.engemaa.fileflow.feature.browser.R
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Surface
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size

/**
 * The tags on one item: the ones it already has, the ones used elsewhere that
 * can be added with one tap, and a field for a new one.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TagDialog(
    file: StorageFile,
    assignment: TagAssignment,
    onToggleTag: (String, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val onThisItem = assignment.tagsFor(file.providerId, file.id)
    val usedElsewhere = assignment.allTags.filterNot { it in onThisItem }
    var newTag by remember { mutableStateOf("") }
    val valid = TagRules.isValid(newTag)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tag_dialog_title, file.name)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (onThisItem.isEmpty()) {
                    Text(
                        text = stringResource(R.string.tag_dialog_none),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.tag_dialog_on_item),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        onThisItem.sortedBy { it.lowercase() }.forEach { tag ->
                            FilterChip(
                                selected = true,
                                onClick = { onToggleTag(tag, false) },
                                label = { Text(tag) },
                            )
                        }
                    }
                }

                if (usedElsewhere.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.tag_dialog_elsewhere),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        usedElsewhere.forEach { tag ->
                            AssistChip(
                                onClick = { onToggleTag(tag, true) },
                                label = { Text(tag) },
                            )
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.tag_dialog_new),
                    style = MaterialTheme.typography.titleSmall,
                )
                OutlinedTextField(
                    value = newTag,
                    onValueChange = { newTag = it },
                    singleLine = true,
                    isError = newTag.isNotEmpty() && !valid,
                    label = { Text(stringResource(R.string.tag_dialog_field)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        enabled = valid,
                        onClick = {
                            onToggleTag(TagRules.normalize(newTag), true)
                            newTag = ""
                        },
                    ) {
                        Text(stringResource(R.string.tag_dialog_add))
                    }
                    Text(
                        text = stringResource(R.string.tag_dialog_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.tag_dialog_close))
            }
        },
    )
}

/** The row of tags above the list, with an All chip to drop the filter. */
@OptIn(ExperimentalLayoutApi::class)
/**
 * What one tag holds, dropped open under the row of tags.
 *
 * He asked for this: the row says the tag's name and nothing else, and tapping it opens the
 * list of what is inside it, the way a toggle list does, instead of only narrowing the screen.
 * The names are the ones in the place he is looking at, because that is what he can open.
 */
@Composable
internal fun TagContentsPanel(
    tag: String,
    names: List<String>,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = tag,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = pluralStringResource(R.plurals.tag_panel_count, names.size, names.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.tag_panel_close),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            if (names.isEmpty()) {
                Text(
                    text = stringResource(R.string.tag_panel_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            names.take(PANEL_NAMES).forEach { name ->
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 4.dp, top = 2.dp),
                )
            }
            if (names.size > PANEL_NAMES) {
                Text(
                    text = stringResource(R.string.tag_panel_more, names.size - PANEL_NAMES),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, top = 2.dp),
                )
            }
        }
    }
}

/** How many names the dropped list shows before it says how many more there are. */
private const val PANEL_NAMES = 6

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TagFilterRow(
    tags: List<String>,
    active: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = active == null,
            onClick = { onSelect(null) },
            label = { Text(stringResource(R.string.tag_filter_all)) },
        )
        tags.forEach { tag ->
            FilterChip(
                selected = active.equals(tag, ignoreCase = true),
                onClick = { onSelect(tag) },
                label = { Text(tag) },
            )
        }
    }
}
