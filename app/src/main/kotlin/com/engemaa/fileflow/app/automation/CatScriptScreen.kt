package com.engemaa.fileflow.app.automation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.app.R
import com.engemaa.fileflow.core.automation.ActionIds
import com.engemaa.fileflow.core.automation.AutomationRule
import com.engemaa.fileflow.core.automation.CatScript
import com.engemaa.fileflow.core.automation.CatScriptResult
import java.util.UUID

/**
 * The script editor: the third way in, as its own place.
 *
 * The script is read as he types, and what the reader says is what he sees - the errors at the
 * line and column they belong to, with the words for what to type instead, or the rule it read.
 * A script that reads is not a rule that runs: saving it leaves it switched off and waiting for
 * a dry run, because a rule he has not seen work on his own folders is a rule he has not seen.
 */
@Composable
fun CatScriptScreen(
    startFolder: String,
    onSave: (AutomationRule) -> Unit,
    onClose: () -> Unit,
    /** A script to open with, from a .cat file he tapped; null starts from the example. */
    initial: String? = null,
    modifier: Modifier = Modifier,
) {
    var field by remember(initial) {
        mutableStateOf(
            TextFieldValue(initial ?: 
                buildString {
                    appendLine("rule \"\" {")
                    if (startFolder.isNotBlank()) appendLine("  from \"$startFolder\" recursive")
                    appendLine("  where ext == \"apk\" and age > 7d")
                    appendLine("  do quarantine")
                    append("}")
                },
            ),
        )
    }
    val script = field.text
    val result = remember(script) { CatScript.read(script, id = UUID.randomUUID().toString()) }
    // The key strip: the words a script is made of, so they do not have to be typed.
    val strip = listOf("where", "and", "do", "group", "limit", "{", "}", "\"")
    // Folder names, read from the folder the from line points into: what is offered is a path
    // that exists, and an unreadable folder offers nothing rather than an invented one.
    var folders by remember { mutableStateOf<List<String>>(emptyList()) }
    val typed = CatScriptFolders.typedPath(script)
    LaunchedEffect(typed) {
        folders = if (typed == null) {
            emptyList()
        } else {
            withContext(Dispatchers.IO) {
                CatScriptFolders.suggest(typed, startFolder)
            }
        }
    }
    val read = result as? CatScriptResult.Read

    // No scroll of its own, and no fillMaxSize: this screen is drawn inside the settings column,
    // which already scrolls. A scroll container inside a scroll container is measured with an
    // infinite height and throws, which is what took the app down on his phone.
    Surface(modifier = modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.catscript_close),
                    )
                }
                Text(
                    text = stringResource(R.string.catscript_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        read?.let { onSave(it.rule.copy(enabled = false, needsDryRun = true)) }
                    },
                    enabled = read != null,
                ) { Text(stringResource(R.string.catscript_save)) }
            }
            Text(
                text = stringResource(R.string.catscript_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            OutlinedTextField(
                value = field,
                onValueChange = { field = it },
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                visualTransformation = CatScriptHighlight,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 240.dp),
            )
            if (folders.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    folders.forEach { folder ->
                        TextButton(
                            onClick = {
                                // The whole path replaces what he was typing, so the line reads
                                // as a path rather than as a path glued to a half word.
                                val text = field.text
                                val at = text.lastIndexOf("from \"")
                                if (at >= 0) {
                                    val start = at + "from \"".length
                                    val end = text.indexOf('"', start).let {
                                        if (it < 0) text.length else it
                                    }
                                    val updated = text.substring(0, start) + folder + text.substring(end)
                                    field = TextFieldValue(
                                        text = updated,
                                        selection = TextRange(start + folder.length),
                                    )
                                }
                            },
                        ) { Text(folder.substringAfterLast('/'), fontFamily = FontFamily.Monospace) }
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                strip.forEach { word ->
                    TextButton(
                        onClick = {
                            // Inserted where the cursor is, and the cursor moves past it.
                            val at = field.selection.start.coerceIn(0, field.text.length)
                            val before = field.text.substring(0, at)
                            val after = field.text.substring(at)
                            field = TextFieldValue(
                                text = before + word + after,
                                selection = TextRange(at + word.length),
                            )
                        },
                    ) { Text(word, fontFamily = FontFamily.Monospace) }
                }
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
            when (result) {
                is CatScriptResult.Wrong -> Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.catscript_problems),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    result.errors.forEach { error ->
                        Text(
                            text = stringResource(
                                R.string.catscript_problem_line,
                                error.line,
                                error.column,
                                error.message,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                is CatScriptResult.Read -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.catscript_reads, result.rule.name),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = stringResource(
                            R.string.catscript_reads_body,
                            result.rule.folders.size,
                            result.rule.blocks.sumOf { it.conditions.size },
                            result.rule.actions.count { it.id != ActionIds.NOTIFY },
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.catscript_dry_run_first),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    result.notes.forEach { note ->
                        TextButton(onClick = {}) { Text(note) }
                    }
                }
            }
        }
    }
}
