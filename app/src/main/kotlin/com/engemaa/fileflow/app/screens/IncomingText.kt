package com.engemaa.fileflow.app.screens

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.engemaa.fileflow.app.data.TextDocuments
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A text file another app handed over.
 *
 * The app is registered for text, so opening a note from a file manager or a mail attachment
 * lands here. It is read through the permission Android granted for that one document and
 * written back the same way; nothing is copied into the app's own storage, so the file he
 * edits is the file he opened.
 */
@Composable
fun IncomingText(uri: Uri, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var document by remember(uri) { mutableStateOf<TextDocument?>(null) }

    LaunchedEffect(uri) {
        document = withContext(Dispatchers.IO) {
            runCatching {
                val name = TextDocuments.displayName(context, uri)
                // Asked before the page opens: a document another app shared read only is
                // shown read only, rather than letting him type and find out at Save.
                val canWrite = runCatching {
                    context.contentResolver.openFileDescriptor(uri, "rw")?.close()
                }.isSuccess
                TextDocuments.fromUri(context, uri, name, canWrite)
            }.getOrNull() ?: TextDocuments.unreadable(context, uri)
        }
    }

    val ready = document
    if (ready != null) {
        TextEditor(document = ready, onClose = onDismiss)
    } else {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
    }
}
