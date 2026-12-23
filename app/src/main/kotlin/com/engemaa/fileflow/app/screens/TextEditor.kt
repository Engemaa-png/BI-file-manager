package com.engemaa.fileflow.app.screens

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.app.R
import kotlinx.coroutines.launch

/**
 * A text file, open in a page of its own, to be read and written.
 *
 * It is the whole screen and nothing else: a name, a way back, one field the height of the
 * page, and Save. Markdown is not rendered here - it is text, and editing it is what was
 * asked for. The field takes the direction of what is in it, so an Arabic line reads right to
 * left and an English line in the same file reads left to right.
 */
@Composable
fun TextEditor(
    document: TextDocument,
    onClose: () -> Unit,
) {
    var text by remember(document) { mutableStateOf(document.text) }
    var saved by remember(document) { mutableStateOf(document.text) }
    var asking by remember { mutableStateOf(false) }
    var problem by remember(document) { mutableStateOf(document.problem) }
    var saving by remember { mutableStateOf(false) }
    // Find and replace, which he asked for and the editor did not have: a word he changes
    // once is changed everywhere in the file, not line by line.
    var finding by remember { mutableStateOf(false) }
    var find by remember { mutableStateOf("") }
    var replaceWith by remember { mutableStateOf("") }
    var matchCase by remember { mutableStateOf(true) }
    val matches = com.engemaa.fileflow.app.data.TextReplace.count(text, find, matchCase)
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    val dirty = text != saved

    // The field is ready to type in the moment the page opens: a file he asked to edit that
    // needs a tap before the keyboard arrives is a page that looks broken.
    LaunchedEffect(document) {
        runCatching { focus.requestFocus() }
    }

    BackHandler { if (dirty) asking = true else onClose() }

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
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IconButton(onClick = { if (dirty) asking = true else onClose() }) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.text_editor_back),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = document.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = when {
                            problem != null -> stringResource(problem!!)
                            document.readOnly -> stringResource(R.string.text_editor_read_only)
                            dirty -> stringResource(R.string.text_editor_unsaved)
                            else -> stringResource(R.string.text_editor_saved)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (problem != null) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = { finding = !finding },
                    enabled = !document.readOnly,
                ) {
                    Icon(
                        Icons.Default.FindReplace,
                        contentDescription = stringResource(R.string.text_editor_replace),
                    )
                }
                TextButton(
                    enabled = dirty && !saving && !document.readOnly,
                    onClick = {
                        saving = true
                        problem = null
                        scope.launch {
                            val failure = runCatching { document.write(text) }.exceptionOrNull()
                            saving = false
                            if (failure == null) {
                                saved = text
                            } else {
                                problem = document.writeProblem
                            }
                        }
                    },
                ) {
                    Text(stringResource(R.string.text_editor_save))
                }
            }
            if (finding) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = find,
                            onValueChange = { find = it },
                            singleLine = true,
                            label = { Text(stringResource(R.string.text_editor_find)) },
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = replaceWith,
                            onValueChange = { replaceWith = it },
                            singleLine = true,
                            label = { Text(stringResource(R.string.text_editor_replace_with)) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (find.isEmpty()) {
                                stringResource(R.string.text_editor_replace_hint)
                            } else {
                                pluralStringResource(
                                    R.plurals.text_editor_matches,
                                    matches,
                                    matches,
                                )
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { matchCase = !matchCase }) {
                            Text(
                                text = stringResource(
                                    if (matchCase) {
                                        R.string.text_editor_match_case
                                    } else {
                                        R.string.text_editor_ignore_case
                                    },
                                ),
                            )
                        }
                        Button(
                            enabled = matches > 0,
                            onClick = {
                                text = com.engemaa.fileflow.app.data.TextReplace.all(
                                    text = text,
                                    find = find,
                                    replacement = replaceWith,
                                    matchCase = matchCase,
                                )
                            },
                        ) { Text(stringResource(R.string.text_editor_replace_all)) }
                        IconButton(onClick = { finding = false }) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = stringResource(R.string.settings_close),
                            )
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                if (saving) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.TopEnd))
                }
                BasicTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        if (problem != null) problem = null
                    },
                    readOnly = document.readOnly,
                    textStyle = LocalTextStyle.current.merge(
                        TextStyle(
                            color = MaterialTheme.colorScheme.onBackground,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            // Each line takes the direction of its own first letter, so a
                            // file written in Arabic can hold an English line without that
                            // line being pushed to the right and its full stop moving.
                            textDirection = TextDirection.Content,
                        ),
                    ),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(
                        MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .focusRequester(focus),
                )
            }
        }
    }

    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(stringResource(R.string.text_editor_leave_title)) },
            text = { Text(stringResource(R.string.text_editor_leave_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        asking = false
                        onClose()
                    },
                ) { Text(stringResource(R.string.text_editor_leave)) }
            },
            dismissButton = {
                TextButton(onClick = { asking = false }) {
                    Text(stringResource(R.string.text_editor_stay))
                }
            },
        )
    }
}

/**
 * One file, ready to edit.
 *
 * The writing is a function rather than a provider, because the file can come from two
 * places: the storage Catfe browses, or an app that handed it over with a permission for
 * that one document. The page does not need to know which.
 */
data class TextDocument(
    val name: String,
    val text: String,
    /** Writes the text back. Throws when it could not. */
    val write: suspend (String) -> Unit,
    val readOnly: Boolean = false,
    /** What to say when [write] throws. */
    @StringRes val writeProblem: Int = R.string.text_editor_cannot_write,
    /** Something to say as the page opens, such as why it is read only. */
    @StringRes val problem: Int? = null,
)

/** Which files are text, and how much of one is worth opening. */
object TextFiles {

    /** A file bigger than this is not opened in the editor: it is not a note. */
    const val MAX_BYTES = 2_000_000

    /** The endings Catfe opens as text, in the editor and from another app. */
    val extensions: Set<String> = setOf(
        "txt", "text", "md", "markdown", "log", "json", "csv", "tsv",
        "xml", "yml", "yaml", "ini", "cfg", "conf", "properties", "srt",
    )

    /** The ending of [name], lower case, without the dot. */
    fun extensionOf(name: String?): String =
        name?.substringAfterLast('.', "")?.lowercase().orEmpty()

    /** Whether this is a file the editor should open rather than hand to another app. */
    fun wants(name: String?, mimeType: String? = null): Boolean {
        val extension = extensionOf(name)
        if (extension in extensions) return true
        // A provider that knows the type is worth believing even when the name says nothing.
        return mimeType == "text/plain" || mimeType == "text/markdown"
    }

    /**
     * Whether a document another app handed over is one to read here.
     *
     * Not the same question as [wants]. There, the app is choosing what to do with a file it
     * already has, so a name it does not know is handed to whatever else can open it. Here
     * another app has already offered Catfe for this document and he picked it, so the answer
     * has to be yes for anything that is text: a note sent as text/csv or text/html, or a
     * document whose uri says nothing at all, is still a file he asked to read. Refusing it
     * opened the browser instead, which is the fault he reported.
     */
    fun wantsIncoming(name: String?, mimeType: String?): Boolean {
        if (wants(name, mimeType)) return true
        val type = mimeType?.lowercase().orEmpty()
        return type.startsWith("text/") ||
            type == "application/json" ||
            type == "application/xml" ||
            type == "text/x-markdown"
    }

    /** What to call this file's type when it is written back. */
    fun mimeFor(name: String?): String = when (extensionOf(name)) {
        "md", "markdown" -> "text/markdown"
        else -> "text/plain"
    }
}
