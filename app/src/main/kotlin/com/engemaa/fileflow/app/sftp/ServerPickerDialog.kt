package com.engemaa.fileflow.app.sftp

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.app.sftp.SftpConnection

/**
 * Which server to carry the picked files to.
 *
 * The list is the servers he saved, by the name he gave them, with the address under it:
 * a name alone is not enough to tell two servers apart when both are called "work". A
 * phone with no server saved says so and says where to add one, rather than showing an
 * empty box with nothing to press.
 */
@Composable
internal fun ServerPickerDialog(
    connections: List<SftpConnection>,
    onPick: (SftpConnection) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(com.engemaa.fileflow.app.R.string.sftp_copy_to_server)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (connections.isEmpty()) {
                    Text(
                        "No server is saved yet. Add one in Settings, under Servers, and it " +
                            "will be here.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    Text(
                        "The files go to the top folder on the server. You can move them from " +
                            "there.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    connections.forEachIndexed { index, connection ->
                        if (index > 0) HorizontalDivider()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPick(connection) }
                                .padding(vertical = 10.dp),
                        ) {
                            Text(connection.name, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                connection.user + "@" + connection.host + ":" + connection.port,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(com.engemaa.fileflow.app.R.string.settings_close))
            }
        },
    )
}
