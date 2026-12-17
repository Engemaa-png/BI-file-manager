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
import androidx.compose.ui.unit.dp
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
            Text("Automations", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "A rule runs when you press Run. Nothing else starts it yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider()

            if (rules.isEmpty()) {
                Text(
                    text = "No automations yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            rules.forEach { rule ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rule.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = lastRunLine(rule.id, lastRun(rule.id)),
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
                    Button(onClick = { onOpenRule(rule) }) { Text("Open") }
                }
                HorizontalDivider()
            }

            Button(onClick = onOpenSettings) { Text("Everything in Settings") }
        }
    }
}

/**
 * The last-run line: when it ran and what it did, or that it never has.
 *
 * It says "never run" rather than "0 changes", because those are different
 * things: one means the rule has not been tried, the other that it was tried and
 * found nothing.
 */
internal fun lastRunLine(ruleId: String, run: LastRun?, now: Long = System.currentTimeMillis()): String {
    if (run == null) return "Never run"
    val minutes = ((now - run.atMillis) / 60000L).coerceAtLeast(0L)
    val whenPart = when {
        minutes < 1 -> "Ran just now"
        minutes < 60 -> "Ran " + plural(minutes, "minute") + " ago"
        minutes < 60 * 24 -> "Ran " + plural(minutes / 60, "hour") + " ago"
        else -> "Ran " + plural(minutes / (60 * 24), "day") + " ago"
    }
    val what = plural(run.changed.toLong(), "change") +
        if (run.refused > 0) ", " + run.refused + " refused" else ""
    return whenPart + ": " + what
}

private fun plural(count: Long, word: String): String =
    count.toString() + " " + word + if (count == 1L) "" else "s"
