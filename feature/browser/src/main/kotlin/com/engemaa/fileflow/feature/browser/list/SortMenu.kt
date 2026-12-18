package com.engemaa.fileflow.feature.browser.list

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.engemaa.fileflow.feature.browser.R
import com.engemaa.fileflow.core.model.SortDirection
import com.engemaa.fileflow.core.model.SortField
import com.engemaa.fileflow.core.model.SortSpec

/** Sort field and direction, in one menu. */
@Composable
internal fun SortMenu(
    sort: SortSpec,
    onFieldSelected: (SortField) -> Unit,
    onToggleDirection: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(imageVector = Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            SortField.entries.forEach { field ->
                // A tick, not the word "(current)": he asked for the mark, and a word in
                // brackets is English on an Arabic screen.
                val label = sortFieldLabel(field) + if (sort.field == field) "  ✓" else ""
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        onFieldSelected(field)
                        expanded = false
                    },
                )
            }
            HorizontalDivider()
            val directionLabel = if (sort.direction == SortDirection.ASCENDING) {
                "Ascending"
            } else {
                "Descending"
            }
            DropdownMenuItem(
                text = { Text(directionLabel) },
                onClick = {
                    onToggleDirection()
                    expanded = false
                },
            )
        }
    }
}

/**
 * The word for one sort, in the language that is on.
 *
 * These were English in the code, and Manual carried a note in brackets: "Manual (drag to
 * arrange)". He asked for the note gone, and a label is a label whatever the language.
 */
@Composable
internal fun sortFieldLabel(field: SortField): String = stringResource(
    when (field) {
        SortField.NAME -> R.string.sort_name
        SortField.SIZE -> R.string.sort_size
        SortField.TYPE -> R.string.sort_type
        SortField.MODIFIED -> R.string.sort_modified
        SortField.MANUAL -> R.string.sort_manual
    },
)
