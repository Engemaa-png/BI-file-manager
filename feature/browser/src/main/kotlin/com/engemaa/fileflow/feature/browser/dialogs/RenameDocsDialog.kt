package com.engemaa.fileflow.feature.browser.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.feature.browser.R

/**
 * Every command the rename pattern understands, on one page.
 *
 * He asked for the notes on the rename screen to go and for a way through to the page that
 * explains the commands, so this is that page: the syntax in the language itself, which is
 * the same in every language, and one line saying what it does.
 */
@Composable
fun RenameDocsDialog(onDismiss: () -> Unit) {
    val rows = listOf(
        "{}" to R.string.rename_doc_block,
        "{name}  {ext}  {fullname}" to R.string.rename_doc_names,
        "{n}   {Pad(n, 3)}" to R.string.rename_doc_counter,
        "{line[2]}   {line[2][1]}" to R.string.rename_doc_lines,
        "{nl}" to R.string.rename_doc_lines_count,
        "{Type}" to R.string.rename_doc_type,
        "{Upper(name)}  {Lower(name)}  {Capitalize(name)}  {Reverse(name)}" to
            R.string.rename_doc_letters,
        "{Num('l')}  {Num(\"hol\")}  {Num()}" to R.string.rename_doc_num,
        "{Len(name)}  {Trim(' a ')}  {Repeat('ab', 3)}  {Replace(name, 'a', 'o')}" to
            R.string.rename_doc_more,
        "{1 + 2}   {'a' + '-' + 'b'}" to R.string.rename_doc_maths,
        "\\{   \\}" to R.string.rename_doc_escape,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_docs_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.rename_docs_intro),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                rows.forEach { (syntax, description) ->
                    Column {
                        Text(
                            text = syntax,
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace,
                        )
                        Text(
                            text = stringResource(description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.rename_docs_close)) }
        },
    )
}
