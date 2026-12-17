package com.engemaa.fileflow.feature.browser.ports

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.feature.browser.R

/**
 * The way out of a collection, at the bottom of the collection.
 *
 * A collection is a place, not a filter: the list he is looking at is not his storage any
 * more, and the only way back was a row inside the side sheet, which is a way out only for
 * someone who already knows it is there. This is the same action, where he looked for it.
 */
@Composable
internal fun CollectionExitBar(
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            // The button the screen floats at the bottom right keeps its corner: a full-width
            // bar under it was covered by it, which is what the first version of this did.
            .padding(start = 12.dp, end = 96.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(onClick = onLeave, modifier = Modifier.fillMaxWidth()) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = null,
                modifier = Modifier.padding(end = 8.dp),
            )
            Text(stringResource(R.string.chrome_internal_storage), style = MaterialTheme.typography.labelLarge)
        }
    }
}
