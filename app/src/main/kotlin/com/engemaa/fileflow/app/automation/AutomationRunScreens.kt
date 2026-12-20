package com.engemaa.fileflow.app.automation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.app.R
import com.engemaa.fileflow.core.automation.AutomationRun
import com.engemaa.fileflow.core.automation.AutomationReports
import com.engemaa.fileflow.core.automation.AutomationRuns
import com.engemaa.fileflow.core.automation.RunItem
import com.engemaa.fileflow.core.automation.RunState
import com.engemaa.fileflow.core.automation.summaryText
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * What the rules have done, and what happened to each file.
 *
 * A run that says it partly succeeded is only useful if the file it refused and
 * the reason are one tap away, so the list opens a run's own page rather than
 * showing a count and leaving the rest to be guessed at.
 *
 * Neither screen scrolls its whole self: Settings scrolls the section, and a
 * scroll inside a scroll in the same direction is measured with an unbounded
 * height, which Compose refuses by throwing. The list of files has a bounded
 * height of its own, which is allowed.
 */
@Composable
internal fun AutomationRunsSection(
    runs: List<AutomationRun>,
    onOpen: (AutomationRun) -> Unit,
    onBack: () -> Unit,
    totals: List<AutomationReports.Totals> = emptyList(),
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.run_back_to_rules),
                )
            }
            Text(
                stringResource(R.string.run_screen_title),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        Text(
            text = stringResource(R.string.run_screen_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (totals.isNotEmpty()) {
            Text(
                stringResource(R.string.run_totals_title),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = stringResource(R.string.run_totals_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            totals.forEach { rule ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(rule.ruleName, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = AutomationReports.summary(rule),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            OutlinedButton(
                onClick = { shareSummary(context, totals) },
            ) { Text(stringResource(R.string.run_share_totals)) }
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        }
        if (runs.isEmpty()) {
            Text(
                text = stringResource(R.string.run_screen_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        runs.forEach { run ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(run.ruleName, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = whenItWas(run.startedAt) + " · " + AutomationRuns.summary(run),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (run.failed > 0) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                        OutlinedButton(onClick = { onOpen(run) }) {
                            Text(stringResource(R.string.automation_open))
                        }
                    }
                }
            }
        }
    }
}

/** One run, file by file, in the order it happened. */
@Composable
internal fun AutomationRunDetail(run: AutomationRun, onBack: () -> Unit) {
    val context = LocalContext.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.run_back_to_runs),
                )
            }
            Text(run.ruleName, style = MaterialTheme.typography.titleMedium)
        }
        Text(
            text = whenItWas(run.startedAt) + " · " + AutomationRuns.summary(run) + " · " +
                pluralStringResource(R.plurals.run_files_looked, run.looked, run.looked),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (run.unreadable.isNotEmpty()) {
            Text(
                text = stringResource(
                    R.string.run_folders_unreadable,
                    run.unreadable.joinToString(", "),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (run.finishedAt == null) {
            Text(
                text = stringResource(R.string.run_never_finished),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        OutlinedButton(onClick = { shareRun(context, run) }) {
            Text(stringResource(R.string.run_share_this))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            run.items.forEach { item -> RunItemRow(item) }
        }
    }
}

@Composable
private fun RunItemRow(item: RunItem) {
    val context = LocalContext.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = item.path.substringAfterLast('/'),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = stringResource(
                if (item.ok) R.string.run_item_done else R.string.run_item_refused,
                AutomationWords.runOutcome(context, item.outcome),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = if (item.ok) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.error
            },
        )
        Text(
            text = item.path,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}

/**
 * The run as text, to send to someone.
 *
 * It is the same record the screen shows, in a form that survives leaving the app:
 * the rule, the time, the state, and one line per file. Nothing is added that the
 * screen does not say, so a shared run cannot claim more than the record holds.
 */
internal fun runAsText(context: android.content.Context, run: AutomationRun): String = buildString {
    appendLine(run.ruleName)
    appendLine(whenItWas(run.startedAt) + " · " + AutomationRuns.summary(run))
    appendLine(
        context.resources.getQuantityString(
            R.plurals.run_files_looked,
            run.looked,
            run.looked,
        ),
    )
    if (run.unreadable.isNotEmpty()) {
        appendLine(
            context.getString(
                R.string.run_text_could_not_read,
                run.unreadable.joinToString(", "),
            ),
        )
    }
    appendLine()
    run.items.forEach { item ->
        appendLine(
            context.getString(
                if (item.ok) R.string.run_text_line_done else R.string.run_text_line_refused,
                AutomationWords.runOutcome(context, item.outcome),
            ),
        )
        appendLine("        " + item.path)
    }
}

/** Hands the run's text to whatever he picks: a message, a note, a mail. */
internal fun shareRun(context: android.content.Context, run: AutomationRun) {
    val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(
            android.content.Intent.EXTRA_SUBJECT,
            context.getString(R.string.run_share_subject, run.ruleName, whenItWas(run.startedAt)),
        )
        putExtra(android.content.Intent.EXTRA_TEXT, runAsText(context, run))
    }
    val chooser = android.content.Intent.createChooser(send, context.getString(R.string.run_share_this))
        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(chooser)
}

/** Hands the totals to whatever he picks, as the same text a scheduled report writes. */
internal fun shareSummary(
    context: android.content.Context,
    totals: List<AutomationReports.Totals>,
) {
    val text = AutomationReports.summaryText(totals, System.currentTimeMillis())
    val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(
            android.content.Intent.EXTRA_SUBJECT,
            context.getString(R.string.run_share_summary_subject),
        )
        putExtra(android.content.Intent.EXTRA_TEXT, text)
    }
    val chooser = android.content.Intent.createChooser(send, context.getString(R.string.run_share_totals))
        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(chooser)
}

/** A run's start time in the phone's own clock, short enough for one line. */
internal fun whenItWas(atMillis: Long): String = DateTimeFormatter
    .ofPattern("d MMM, HH:mm")
    .format(Instant.ofEpochMilli(atMillis).atZone(ZoneId.systemDefault()))
