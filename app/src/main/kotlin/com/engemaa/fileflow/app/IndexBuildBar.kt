package com.engemaa.fileflow.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.app.services.IndexBuildProgress

/**
 * The line that says an index is being built, on the screen he is looking at.
 *
 * He asked for a build he does not have to sit and watch: it runs on its own, and
 * this says it is running, how far it has got, and when it is done. Nothing here
 * blocks the list underneath it.
 */
@Composable
fun IndexBuildBar(progress: IndexBuildProgress?, modifier: Modifier = Modifier) {
    if (progress == null) return
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        if (progress.running) {
            // The walk has no total to divide by, so the bar moves without a fraction.
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        val items = pluralStringResource(R.plurals.index_items, progress.scanned, progress.scanned)
        val line = when {
            progress.failed -> stringResource(R.string.index_build_failed, progress.groupName)
            progress.running -> stringResource(R.string.index_build_running, progress.groupName, items)
            else -> stringResource(R.string.index_build_done, progress.groupName, items)
        }
        Text(
            text = line,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = if (progress.running) 4.dp else 0.dp),
        )
    }
}
