package com.engemaa.fileflow.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.feature.browser.HashSearch

/**
 * The line that says a fingerprint search is running, on the screen he is looking at.
 *
 * He asked for this bar by name: it says the search is running, the search keeps going in
 * the background while he browses, the bar is on the main screen rather than inside the tool
 * he started it from, and when it lands the result is still there to open instead of the
 * search disappearing with the page. A finished search stays until he opens it or closes it,
 * because a result he never saw is the same as no result.
 */
@Composable
fun HashSearchBar(
    search: HashSearch?,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (search == null) return
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        if (search.running) {
            // Hashing has no total to divide by, so the bar moves without a fraction.
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        val files = pluralStringResource(R.plurals.hash_bar_files, search.hashed, search.hashed)
        val line = when {
            search.running -> stringResource(R.string.hash_bar_running, files)
            search.found > 0 -> stringResource(
                R.string.hash_bar_found,
                pluralStringResource(R.plurals.hash_bar_files, search.found, search.found),
            )
            else -> stringResource(R.string.hash_bar_none)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = line,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .weight(1f)
                    .padding(top = if (search.running) 4.dp else 0.dp)
                    // Opening it is what the finished line is for: the matches are still in
                    // the panel it was started from, so tapping takes him back to them.
                    .then(
                        if (!search.running && search.found > 0) {
                            Modifier.clickable(onClick = onOpen)
                        } else {
                            Modifier
                        },
                    ),
            )
            if (!search.running) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.hash_bar_close)) }
            }
        }
    }
}
