package com.engemaa.fileflow.app.sftp

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.app.R

/**
 * The way out of a server, at the bottom of the server's files.
 *
 * Two different things, because they are: going back to his own storage, and cutting the
 * connection to a machine somewhere else. Both were missing, so a server was a room with no
 * door - and Settings, where the server list lives, was not reachable from it either.
 *
 * It sits where a collection's way out sits, and it wraps rather than squeezing: a row of two
 * buttons that fits in English collapses to a letter a line in Arabic.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun SftpExitBar(
    onInternalStorage: () -> Unit,
    onDisconnect: () -> Unit,
    modifier: Modifier = Modifier,
    // While a transfer runs, leaving would cut it: the way out waits.
    enabled: Boolean = true,
) {
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            // The floating button at the bottom corner keeps its room.
            .padding(start = 12.dp, end = 96.dp, top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        OutlinedButton(onClick = onInternalStorage, enabled = enabled) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = null,
                modifier = Modifier.padding(end = 8.dp),
            )
            Text(
                stringResource(R.string.sftp_exit_storage),
                style = MaterialTheme.typography.labelLarge,
            )
        }
        OutlinedButton(onClick = onDisconnect, enabled = enabled) {
            Icon(
                Icons.Default.LinkOff,
                contentDescription = null,
                modifier = Modifier.padding(end = 8.dp),
            )
            Text(
                stringResource(R.string.sftp_exit_disconnect),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}
