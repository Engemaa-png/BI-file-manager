package com.engemaa.fileflow.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * Shown when Android no longer lets the app into a folder it was given before.
 *
 * A grant can be taken away outside the app: revoked in the system settings, or
 * dropped by the device. The honest answer is to say which folder is out of
 * reach and offer the two things that help, picking it again or letting it go,
 * rather than showing a permission error from inside a listing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RevokedAccessScreen(
    folderName: String,
    onChooseAgain: () -> Unit,
    onForget: () -> Unit,
    onUseAllFiles: (() -> Unit)?,
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text("Catfe") }) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(48.dp),
            )
            Text(
                text = "Android no longer lets Catfe into this folder",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "The permission for \"" + folderName + "\" was taken away, either in " +
                    "the system settings or when the device restarted. Nothing was deleted.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Button(onClick = onChooseAgain, modifier = Modifier.fillMaxWidth()) {
                Text("Pick the folder again")
            }
            if (onUseAllFiles != null) {
                OutlinedButton(onClick = onUseAllFiles, modifier = Modifier.fillMaxWidth()) {
                    Text("Use all files access instead")
                }
            }
            TextButton(onClick = onForget) { Text("Forget this folder") }
        }
    }
}
