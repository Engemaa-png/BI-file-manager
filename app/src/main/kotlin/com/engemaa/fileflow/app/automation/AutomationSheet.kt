package com.engemaa.fileflow.app.automation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.app.R
import com.engemaa.fileflow.core.automation.AutomationRule

/**
 * The automations, from the side sheet.
 *
 * The same rules Settings holds, in the same store: a glance here, the builder
 * there. Each row is the switch and the last run, so the question "is it on, and
 * did it do anything" is answered without opening anything.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun AutomationSheet(
    rules: List<AutomationRule>,
    lastRun: (String) -> LastRun?,
    onEnabled: (AutomationRule, Boolean) -> Unit,
    onOpenRule: (AutomationRule) -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    // The sheet opens fully expanded on its own. Asking it to expand from the
    // composable body ran before the sheet had been laid out, and a sheet state with
    // no anchors throws: that closed the app the moment this row was tapped.
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val configuration = LocalConfiguration.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = configuration.screenHeightDp.dp / 8),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.section_automations), style = MaterialTheme.typography.titleLarge)
            Text(
                text = stringResource(R.string.automation_sheet_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider()

            if (rules.isEmpty()) {
                Text(
                    text = stringResource(R.string.automation_sheet_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            rules.forEach { rule ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rule.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = lastRunText(lastRunFacts(lastRun(rule.id))),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = rule.enabled,
                        onCheckedChange = { on -> onEnabled(rule, on) },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onOpenRule(rule) }) {
                        Text(stringResource(R.string.automation_open))
                    }
                }
                HorizontalDivider()
            }

            Button(onClick = onOpenSettings) {
                Text(stringResource(R.string.automation_sheet_all_settings))
            }
        }
    }
}

/**
 * The last-run line: when it ran and what it did, or that it never has.
 *
 * It says "never run" rather than "0 changes", because those are different
 * things: one means the rule has not been tried, the other that it was tried and
 * found nothing.
 *
 * What this holds is the facts - how long ago, how many changed, how many were refused - and
 * the sheet writes the sentence in the language that is on. Building the English sentence
 * here is what kept this row English in an Arabic app.
 */
internal data class LastRunLine(
    val age: Age,
    val count: Long = 0,
    val changed: Long = 0,
    val refused: Int = 0,
) {
    enum class Age { NEVER, JUST_NOW, MINUTES, HOURS, DAYS }
}

internal fun lastRunFacts(run: LastRun?, now: Long = System.currentTimeMillis()): LastRunLine {
    if (run == null) return LastRunLine(LastRunLine.Age.NEVER)
    // A clock that went backwards must not read as a run in the future.
    val minutes = ((now - run.atMillis) / 60_000L).coerceAtLeast(0L)
    val age = when {
        minutes < 1 -> LastRunLine.Age.JUST_NOW
        minutes < 60 -> LastRunLine.Age.MINUTES
        minutes < 60 * 24 -> LastRunLine.Age.HOURS
        else -> LastRunLine.Age.DAYS
    }
    val count = when (age) {
        LastRunLine.Age.MINUTES -> minutes
        LastRunLine.Age.HOURS -> minutes / 60
        LastRunLine.Age.DAYS -> minutes / (60 * 24)
        else -> 0L
    }
    return LastRunLine(age = age, count = count, changed = run.changed, refused = run.refused)
}

@Composable
private fun lastRunText(line: LastRunLine): String {
    if (line.age == LastRunLine.Age.NEVER) return stringResource(R.string.automation_never_run)
    val whenPart = when (line.age) {
        LastRunLine.Age.JUST_NOW -> stringResource(R.string.automation_ran_just_now)
        LastRunLine.Age.MINUTES -> pluralStringResource(
            R.plurals.automation_ran_minutes_ago, line.count.toInt(), line.count.toInt(),
        )
        LastRunLine.Age.HOURS -> pluralStringResource(
            R.plurals.automation_ran_hours_ago, line.count.toInt(), line.count.toInt(),
        )
        else -> pluralStringResource(
            R.plurals.automation_ran_days_ago, line.count.toInt(), line.count.toInt(),
        )
    }
    val changes = pluralStringResource(
        R.plurals.automation_changes, line.changed.toInt(), line.changed.toInt(),
    )
    return if (line.refused > 0) {
        stringResource(
            R.string.automation_last_run_refused,
            whenPart,
            changes,
            pluralStringResource(R.plurals.automation_refused, line.refused, line.refused),
        )
    } else {
        stringResource(R.string.automation_last_run, whenPart, changes)
    }
}
