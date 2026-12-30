package com.engemaa.fileflow.app.automation

import com.engemaa.fileflow.app.data.DeleteQueueStore
import com.engemaa.fileflow.core.automation.AutomationExplainer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.runtime.Composable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import com.engemaa.fileflow.core.automation.CopyMemory
import com.engemaa.fileflow.core.model.Numbers
import com.engemaa.fileflow.core.bin.BinKeeper
import com.engemaa.fileflow.core.model.LoggedOperation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.automation.ActionField
import com.engemaa.fileflow.core.automation.ActionFieldKind
import com.engemaa.fileflow.core.automation.ActionIds
import com.engemaa.fileflow.core.automation.CatScriptWriter
import com.engemaa.fileflow.core.automation.CatScriptWritten
import com.engemaa.fileflow.core.automation.ActionRegistry
import com.engemaa.fileflow.core.automation.ActionSpec
import com.engemaa.fileflow.core.automation.AgeUnit
import com.engemaa.fileflow.core.automation.AutomationAction
import com.engemaa.fileflow.core.automation.AutomationRule
import com.engemaa.fileflow.core.automation.AutomationHealth
import com.engemaa.fileflow.core.automation.AutomationReports
import com.engemaa.fileflow.core.automation.AutomationRun
import com.engemaa.fileflow.core.automation.AutomationTemplates
import com.engemaa.fileflow.core.automation.OnNameTaken
import com.engemaa.fileflow.core.automation.AutomationRules
import com.engemaa.fileflow.core.automation.AutomationTrigger
import com.engemaa.fileflow.core.automation.TemplateRepository
import com.engemaa.fileflow.core.automation.Condition
import com.engemaa.fileflow.core.automation.ConditionBlock
import com.engemaa.fileflow.core.automation.DeletionKind
import com.engemaa.fileflow.core.automation.NumberComparison
import com.engemaa.fileflow.core.automation.TextComparison
import com.engemaa.fileflow.core.automation.TimeComparison
import java.io.File
import java.util.UUID
import com.engemaa.fileflow.app.services.IndexGroupRebuild
import com.engemaa.fileflow.app.R
import com.engemaa.fileflow.app.data.SearchIndexStore
import com.engemaa.fileflow.app.screens.describe

/**
 * The automation rules: the list, and the builder for one rule.
 *
 * Everything the builder shows comes from the model, and every action's fields
 * come from the action registry, so a new action appears here without this file
 * changing. The rule cannot be saved while anything about it is wrong, and the
 * list of what is wrong is shown in full rather than one item per attempt.
 */
private const val TAB_RULES = 0
private const val TAB_TEMPLATES = 1
private const val TAB_SCRIPT = 2

@Composable
internal fun AutomationsSection(
    rules: List<AutomationRule>,
    onRulesChange: (List<AutomationRule>) -> Unit,
    startFolder: String,
    copyMemory: CopyMemoryStore? = null,
    binKeeper: () -> BinKeeper? = { null },
    onHistory: (List<LoggedOperation>) -> Unit = {},
    onRan: (String, Int, Int) -> Unit = { _, _, _ -> },
    /** A run to open straight away, from a notification. */
    openRunId: String? = null,
    onRunOpened: () -> Unit = {},
    /** Opens the guide's automations part, where the same rules are explained in words. */
    onOpenGuide: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var transferMessage by remember { mutableStateOf<String?>(null) }
    /** Which of the three ways in is on screen: the rules, the templates, or a script. */
    var tab by remember { mutableIntStateOf(0) }
    /**
     * A .cat file he tapped arrives before this screen exists, so it waits and is taken here:
     * the editor opens on the script tab with the file's text in the field and its errors
     * showing, which is what "the file opens as a rule" means.
     */
    var openedScript by remember { mutableStateOf<String?>(null) }
    var scriptUnreadable by remember { mutableStateOf(false) }
    // A .cat file has been taken and is being read. The script tab opens on this alone, so he
    // is looking at the editor the moment he taps, not at the rules page waiting for a file.
    var scriptLoading by remember { mutableStateOf(false) }
    // Watched, not read once: the file is read off the main thread and arrives after this screen
    // has composed, so looking once would find nothing and open an empty editor.
    val pendingScript by com.engemaa.fileflow.app.data.PendingScript.text.collectAsState()
    val scriptProblem by com.engemaa.fileflow.app.data.PendingScript.problem.collectAsState()
    val scriptReading by com.engemaa.fileflow.app.data.PendingScript.reading.collectAsState()
    // The claim arrives first, before a byte is read: the tab switches then, and the editor
    // says it is reading. A file that never arrives leaves that line rather than an editor
    // wearing the example script, which would look like the file's own content.
    LaunchedEffect(scriptReading) {
        if (scriptReading != null) {
            scriptLoading = true
            scriptUnreadable = false
            openedScript = null
            tab = TAB_SCRIPT
        }
    }
    LaunchedEffect(pendingScript, scriptProblem) {
        pendingScript?.let { text ->
            openedScript = text
            scriptUnreadable = false
            scriptLoading = false
            tab = TAB_SCRIPT
            com.engemaa.fileflow.app.data.PendingScript.clear()
        }
        if (scriptProblem) {
            scriptUnreadable = true
            scriptLoading = false
            tab = TAB_SCRIPT
            com.engemaa.fileflow.app.data.PendingScript.clear()
        }
    }
    val exportRules = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            // The version is read from the package rather than from a build constant, so
            // the file says which build made it even in a debug variant.
            val version = runCatching {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName
            }.getOrNull().orEmpty()
            val exported = AutomationTransfer.export(rules, version)
            val written = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(exported.text.toByteArray())
                }
            }.isSuccess
            transferMessage = if (written) {
                context.resources.getQuantityString(
                    R.plurals.automation_export_rules_written,
                    exported.rules,
                    exported.rules,
                )
            } else {
                context.getString(R.string.automation_export_failed)
            }
        }
    }
    var templateToExport by remember { mutableStateOf<SavedTemplate?>(null) }
    val exportTemplate = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val template = templateToExport
        templateToExport = null
        if (uri != null && template != null) {
            val version = runCatching {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName
            }.getOrNull().orEmpty()
            // The file is a rule file with one rule in it, so it can be brought in by
            // "Bring rules in" on any phone, and it arrives switched off like any other.
            val exported = AutomationTransfer.export(
                listOf(template.rule.copy(name = template.name)),
                version,
            )
            val written = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(exported.text.toByteArray())
                }
            }.isSuccess
            transferMessage = if (written) {
                context.getString(R.string.automation_export_template_written)
            } else {
                context.getString(R.string.automation_export_failed)
            }
        }
    }
    val importRules = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    stream.readBytes().decodeToString()
                }
            }.getOrNull()
            if (text == null) {
                transferMessage = context.getString(R.string.automation_import_unreadable)
            } else {
                val imported = AutomationTransfer.import(text)
                if (imported.rules.isNotEmpty()) {
                    onRulesChange(rules + imported.rules)
                }
                transferMessage = buildString {
                    if (imported.rules.isEmpty()) {
                        append(context.getString(R.string.automation_import_nothing))
                    } else {
                        append(
                            context.resources.getQuantityString(
                                R.plurals.automation_import_rules_brought_in,
                                imported.rules.size,
                                imported.rules.size,
                            ),
                        )
                    }
                    imported.refused.forEach { refusal ->
                        append(" " + AutomationWords.refusal(context, refusal))
                    }
                }
            }
        }
    }

    val notifications = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }
    val runStore = remember { AutomationRunStore(context) }
    val ruleStore = remember { AutomationRuleStore(context) }
    val pauseStore = remember { AutomationPauseStore(context) }
    var paused by remember { mutableStateOf(pauseStore.paused()) }
    var stopRequested by remember { mutableStateOf(false) }
    var running by remember { mutableStateOf<String?>(null) }
    var lastRun by remember { mutableStateOf<Pair<AutomationRule, RunResult>?>(null) }

    val runRule: (AutomationRule) -> Unit = { rule ->
        // The switch is the last word: nothing runs while it is on, however it asked.
        if (running == null && !paused) {
            if (rule.actions.any { it.id == ActionIds.NOTIFY } && !AutomationNotifications.allowed(context)) {
                notifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
            running = rule.id
            stopRequested = false
            scope.launch {
                val runner = AutomationRunner(
                    copyMemory = copyMemory ?: object : CopyMemoryStore {
                        override fun memory() = CopyMemory()
                        override fun saveMemory(memory: CopyMemory) = Unit
                    },
                    keeper = binKeeper(),
                    notify = { title, text, runId ->
                        AutomationNotifications.show(context, title, text, runId)
                    },
                    recorder = runStore,
                    catalog = AppCatalog(context),
                    shouldStop = { stopRequested },
                    reindex = IndexGroupRebuild.of(context),
                    outcomeWords = { outcome -> AutomationWords.runOutcome(context, outcome) },
                    summaryWords = { facts -> AutomationWords.summary(context, facts) },
                    queue = DeleteQueueStore(context),
                    deleteReason = { rule, file ->
                        AutomationWords.matchReason(context, AutomationExplainer.reason(rule, file))
                    },
                )
                val result = AutomationQueue.run(rule.name) {
                    runner.run(rule)
                }
                if (result.history.isNotEmpty()) onHistory(result.history)
                onRan(rule.id, result.changed, result.refused)
                lastRun = rule to result
                running = null
            }
        }
    }
    val templateStore = remember { AutomationTemplateStore(context) }
    var savedTemplates by remember { mutableStateOf(templateStore.read()) }
    var savingTemplate by remember { mutableStateOf(false) }
    val reportStore = remember { ReportScheduleStore(context) }
    var reportSchedule by remember { mutableStateOf(reportStore.read()) }
    var pickingReportFolder by remember { mutableStateOf(false) }
    fun saveReportSchedule(next: ReportSchedule) {
        reportSchedule = next
        reportStore.write(next)
        AutomationReportSync.sync(context, next)
    }
    var showingRepository by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<AutomationRule?>(null) }
    var deleting by remember { mutableStateOf<AutomationRule?>(null) }
    // The runs screen replaces the list in place, so Settings stays underneath it.
    var showingRuns by remember { mutableStateOf(false) }
    var openRun by remember { mutableStateOf<AutomationRun?>(null) }
    var runs by remember { mutableStateOf<List<AutomationRun>>(emptyList()) }
    // Read once when the section opens: a rule's health is about its recent runs.
    val recentRuns = remember(rules.size) { runStore.runs(AutomationHealth.RUNS_LOOKED_AT * 4) }

    LaunchedEffect(openRunId) {
        val wanted = openRunId
        if (wanted != null) {
            openRun = runStore.run(wanted)
            onRunOpened()
        }
    }

    val run = openRun
    if (run != null) {
        AutomationRunDetail(run = run, onBack = { openRun = null })
        return
    }
    if (showingRuns) {
        AutomationRunsSection(
            runs = runs,
            totals = AutomationReports.of(runs),
            onOpen = { chosen ->
                // Read the run again so its files are there: the list holds only headers.
                openRun = runStore.run(chosen.id) ?: chosen
            },
            onBack = { showingRuns = false },
        )
        return
    }

    val rule = editing
    if (rule != null) {
        RuleBuilder(
            rule = rule,
            versions = ruleStore.versions(rule.id),
            indexGroups = remember(context, rules) {
                SearchIndexStore(context).groups().map { it.id to it.name }
            },
            startFolder = startFolder,
            running = running == rule.id,
            onRun = { runRule(rule) },
            onSave = { saved ->
                val existing = rules.indexOfFirst { it.id == saved.id }
                onRulesChange(
                    if (existing >= 0) {
                        rules.toMutableList().also { it[existing] = saved }
                    } else {
                        rules + saved
                    },
                )
                editing = null
            },
            onCancel = { editing = null },
        )
        return
    }

    // No scroll of its own: Settings already puts this section inside a scrolling
    // column, and a scroll inside a scroll in the same direction is measured with
    // an unbounded height, which Compose refuses by throwing. That took the whole
    // app down when the section was opened.
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.automation_intro),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // Three ways into the same rule, each in its own place: the rules he has, the
        // templates to start from, and the language. One column holding all of it was a pile.
        TabRow(selectedTabIndex = tab) {
            Tab(
                selected = tab == TAB_RULES,
                onClick = { tab = TAB_RULES },
                text = { Text(stringResource(R.string.automation_tab_rules)) },
            )
            Tab(
                selected = tab == TAB_TEMPLATES,
                onClick = { tab = TAB_TEMPLATES },
                text = { Text(stringResource(R.string.automation_tab_templates)) },
            )
            Tab(
                selected = tab == TAB_SCRIPT,
                onClick = { tab = TAB_SCRIPT },
                text = { Text(stringResource(R.string.automation_tab_script)) },
            )
        }

        TextButton(onClick = onOpenGuide) {
            Text(stringResource(R.string.automation_open_guide))
        }

        val queue by AutomationQueue.state.collectAsState()
        if (queue.busy) {
            Text(
                text = buildString {
                    queue.running?.let {
                        append(context.getString(R.string.automation_running_now, it))
                    }
                    if (queue.waiting.isNotEmpty()) {
                        if (isNotEmpty()) append(". ")
                        append(
                            context.getString(
                                R.string.automation_waiting,
                                queue.waiting.joinToString(", "),
                            ),
                        )
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        if (tab == TAB_RULES) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.automation_stop_every),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = stringResource(
                        if (paused) R.string.automation_paused_body else R.string.automation_pause_body,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (paused) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            Switch(
                checked = paused,
                onCheckedChange = { on ->
                    paused = on
                    pauseStore.setPaused(on)
                },
            )
        }

        rules.forEach { entry ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RuleMark(
                            colour = entry.colour,
                            icon = entry.icon,
                            modifier = Modifier.padding(end = 10.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = AutomationWords.ruleSummary(context, entry),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            AutomationHealth.of(entry, recentRuns).forEach { note ->
                                Text(
                                    text = AutomationWords.health(context, note),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                        Switch(
                            checked = entry.enabled,
                            onCheckedChange = { on ->
                                onRulesChange(
                                    rules.map { if (it.id == entry.id) it.copy(enabled = on) else it },
                                )
                            },
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { if (running == entry.id) stopRequested = true else runRule(entry) },
                            enabled = if (running == entry.id) {
                                true
                            } else {
                                entry.enabled && running == null && !paused
                            },
                        ) {
                            Text(
                                stringResource(
                                    when {
                                        running == entry.id && stopRequested ->
                                            R.string.automation_stopping
                                        running == entry.id -> R.string.automation_stop
                                        else -> R.string.automation_run
                                    },
                                ),
                            )
                        }
                        OutlinedButton(onClick = { editing = entry }) {
                            Text(stringResource(R.string.automation_open))
                        }
                        TextButton(
                            onClick = { onRulesChange(rules + AutomationRules.duplicated(entry)) },
                        ) { Text(stringResource(R.string.automation_duplicate)) }
                        TextButton(onClick = { deleting = entry }) {
                            Text(stringResource(R.string.automation_delete))
                        }
                    }
                }
            }
        }

        if (rules.isEmpty()) {
            Text(
                text = stringResource(R.string.automation_none_yet),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    editing = AutomationRule(
                        id = UUID.randomUUID().toString(),
                        name = "",
                        folders = if (startFolder.isBlank()) emptyList() else listOf(startFolder),
                    )
                },
            ) { Text(stringResource(R.string.automation_new)) }
            OutlinedButton(
                onClick = {
                    runs = runStore.runs()
                    showingRuns = true
                },
            ) { Text(stringResource(R.string.automation_what_rules_did)) }
        }

        Text(
            stringResource(R.string.automation_summary_heading),
            style = MaterialTheme.typography.titleSmall,
        )
        Text(
            text = stringResource(R.string.automation_summary_body),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Switch(
                checked = reportSchedule.enabled,
                onCheckedChange = { on -> saveReportSchedule(reportSchedule.copy(enabled = on)) },
            )
            Text(
                stringResource(
                    if (reportSchedule.enabled) R.string.automation_on else R.string.automation_off,
                ),
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(onClick = { pickingReportFolder = true }) {
                Text(stringResource(R.string.automation_choose_folder))
            }
            Text(
                text = reportSchedule.folder.ifBlank {
                    stringResource(R.string.automation_no_folder)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
                selected = reportSchedule.everyDays == 1,
                onClick = { saveReportSchedule(reportSchedule.copy(everyDays = 1)) },
                label = { Text(stringResource(R.string.automation_every_day)) },
            )
            FilterChip(
                selected = reportSchedule.everyDays == 7,
                onClick = { saveReportSchedule(reportSchedule.copy(everyDays = 7)) },
                label = { Text(stringResource(R.string.automation_every_week)) },
            )
        }
        if (reportSchedule.lastWrittenAt > 0) {
            Text(
                text = stringResource(
                    R.string.automation_last_written,
                    whenItWas(reportSchedule.lastWrittenAt),
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (reportSchedule.enabled && !reportSchedule.ready) {
            Text(
                text = stringResource(R.string.automation_pick_folder_summary),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { exportRules.launch("catfe-rules.json") }) {
                Text(stringResource(R.string.automation_export))
            }
            OutlinedButton(onClick = { importRules.launch(arrayOf("application/json", "*/*")) }) {
                Text(stringResource(R.string.automation_import))
            }
        }
        transferMessage?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        }

        if (tab == TAB_TEMPLATES) {
        Text(
            stringResource(R.string.automation_templates_heading),
            style = MaterialTheme.typography.titleSmall,
        )
        Text(
            text = stringResource(R.string.automation_templates_body),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AutomationTemplates.all.forEach { template ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        stringResource(AutomationWords.templateName(template.id)),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = stringResource(AutomationWords.templateSummary(template.id)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(
                            R.string.automation_built_in,
                            stringResource(AutomationWords.categoryTitle(template.category)),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = {
                            editing = template.build(
                                startFolder,
                                context.getString(AutomationWords.templateName(template.id)),
                            )
                        },
                    ) {
                        Text(stringResource(R.string.automation_use_this))
                    }
                }
            }
        }
        if (savedTemplates.isNotEmpty()) {
            Text(
                stringResource(R.string.automation_your_templates),
                style = MaterialTheme.typography.titleSmall,
            )
            savedTemplates.forEach { template ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(template.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = template.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(
                                R.string.automation_yours_saved,
                                whenItWas(template.savedAtMillis),
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { editing = template.toRule() }) {
                                Text(stringResource(R.string.automation_use_this))
                            }
                            TextButton(
                                onClick = {
                                    templateToExport = template
                                    exportTemplate.launch(
                                        template.name.replace(Regex("[^A-Za-z0-9._-]+"), "-") +
                                            ".json",
                                    )
                                },
                            ) { Text(stringResource(R.string.automation_share_file)) }
                            TextButton(
                                onClick = {
                                    templateStore.delete(template.id)
                                    savedTemplates = templateStore.read()
                                },
                            ) { Text(stringResource(R.string.automation_delete)) }
                        }
                    }
                }
            }
        }
        OutlinedButton(
            onClick = { savingTemplate = true },
            enabled = rules.isNotEmpty(),
        ) { Text(stringResource(R.string.automation_save_template)) }
        OutlinedButton(onClick = { showingRepository = true }) {
            Text(stringResource(R.string.automation_connect_repo))
        }
        Text(
            text = stringResource(R.string.automation_repo_body),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (rules.isEmpty()) {
            Text(
                text = stringResource(R.string.automation_write_first),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        }

        if (tab == TAB_SCRIPT && scriptLoading) {
            Text(
                text = stringResource(R.string.catscript_reading),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else if (tab == TAB_SCRIPT) {
            if (scriptUnreadable) {
                Text(
                    text = stringResource(R.string.catscript_unreadable),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            CatScriptScreen(
                startFolder = startFolder,
                initial = openedScript,
                onClose = {
                    openedScript = null
                    scriptLoading = false
                    tab = TAB_RULES
                },
                onSave = { scripted ->
                    openedScript = null
                    tab = TAB_RULES
                    // A script arrives switched off and needing a dry run: a rule he has not
                    // seen work on his own folders is a rule he has not seen.
                    onRulesChange(rules + scripted)
                },
            )
        }
    }

    lastRun?.let { (rule, result) ->
        RunResultDialog(rule = rule, result = result, onDismiss = { lastRun = null })
    }

    if (showingRepository) {
        RepositoryDialog(
            store = templateStore,
            onImport = { rule, entry, repository ->
                storeImport(templateStore, repository, entry)
                showingRepository = false
                editing = rule
            },
            onDismiss = { showingRepository = false },
        )
    }

    if (pickingReportFolder) {
        FolderPickerDialog(
            startFolder = reportSchedule.folder,
            onDismiss = { pickingReportFolder = false },
            onPick = { path ->
                saveReportSchedule(reportSchedule.copy(folder = path))
                pickingReportFolder = false
            },
        )
    }

    if (savingTemplate) {
        SaveTemplateDialog(
            rules = rules,
            onSave = { template ->
                templateStore.save(template)
                savedTemplates = templateStore.read()
                savingTemplate = false
            },
            onDismiss = { savingTemplate = false },
        )
    }

    deleting?.let { entry ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.automation_delete_title)) },
            text = {
                Text(stringResource(R.string.automation_delete_body))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRulesChange(rules.filterNot { it.id == entry.id })
                        deleting = null
                    },
                ) { Text(stringResource(R.string.automation_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) {
                    Text(stringResource(R.string.automation_keep))
                }
            },
        )
    }
}

/**
 * Reading a templates repository.
 *
 * The list comes from the repository's manifest and nothing else happens until he picks
 * one: the file is fetched, read as a rule file, and shown with what it would do. Only
 * "Import as a draft" hands it to the builder, switched off, where it is still his to
 * read, change and save.
 */
@Composable
private fun RepositoryDialog(
    store: AutomationTemplateStore,
    onImport: (AutomationRule, TemplateManifest.Entry, String) -> Unit,
    onDismiss: () -> Unit,
) {
    // What he already has from this repository, so a list he has been through says so.
    var imported by remember { mutableStateOf(store.imported()) }
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf(store.repositoryUrl()) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var entries by remember { mutableStateOf<List<TemplateManifest.Entry>>(emptyList()) }
    var refused by remember { mutableStateOf<List<TemplateProblem>>(emptyList()) }
    var chosen by remember { mutableStateOf<Pair<TemplateManifest.Entry, AutomationRule>?>(null) }
    var looked by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val where = TemplateRepository.parse(url)

    fun look() {
        val target = where ?: return
        busy = true
        message = null
        chosen = null
        looked = false
        scope.launch {
            val fetched = TemplateRepositoryClient.fetch(target.raw(TemplateRepository.MANIFEST))
            if (fetched.text == null) {
                message = fetched.problem?.let { AutomationWords.templateProblem(context, it) }
                entries = emptyList()
                refused = emptyList()
            } else {
                val manifest = TemplateManifest.read(fetched.text)
                entries = manifest.entries
                refused = manifest.refused
                message = manifest.whole?.let { AutomationWords.templateProblem(context, it) }
                looked = manifest.whole == null
                store.rememberRepository(url.trim())
            }
            busy = false
        }
    }

    fun lookAt(entry: TemplateManifest.Entry) {
        val target = where ?: return
        busy = true
        message = null
        scope.launch {
            val fetched = TemplateRepositoryClient.fetch(target.raw(entry.file))
            if (fetched.text == null) {
                message = fetched.problem?.let { AutomationWords.templateProblem(context, it) }
            } else {
                val imported = AutomationTransfer.import(fetched.text)
                val rule = imported.rules.firstOrNull()
                if (rule == null) {
                    message = imported.refused.firstOrNull()
                        ?.let { refusal -> AutomationWords.refusal(context, refusal) }
                        ?: context.getString(R.string.automation_template_no_rule)
                } else {
                    chosen = entry to rule
                    message = imported.refused.firstOrNull()
                        ?.let { refusal -> AutomationWords.refusal(context, refusal) }
                }
            }
            busy = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.automation_repo_title)) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.automation_repo_intro),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text(stringResource(R.string.automation_repo_address)) },
                    singleLine = true,
                    isError = url.isNotBlank() && where == null,
                )
                if (url.isNotBlank() && where == null) {
                    Text(
                        text = stringResource(R.string.automation_repo_address_refused),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { look() }, enabled = where != null && !busy) {
                        Text(
                            stringResource(
                                if (busy) R.string.automation_looking else R.string.automation_repo_look,
                            ),
                        )
                    }
                    if (looked) {
                        TextButton(onClick = { look() }, enabled = !busy) {
                            Text(stringResource(R.string.automation_repo_look_again))
                        }
                    }
                }
                message?.let { line ->
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                entries.forEach { entry ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(entry.name, style = MaterialTheme.typography.titleSmall)
                            if (entry.summary.isNotEmpty()) {
                                Text(
                                    text = entry.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = stringResource(
                                    R.string.template_entry_line,
                                    entry.category.ifBlank {
                                        stringResource(R.string.template_category_other)
                                    },
                                    entry.version,
                                    entry.file,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            val already = imported.firstOrNull {
                                it.templateId == entry.id &&
                                    it.repository.equals(url.trim(), ignoreCase = true)
                            }
                            if (already != null) {
                                Text(
                                    text = if (entry.version > already.version) {
                                        stringResource(
                                            R.string.automation_repo_imported_newer,
                                            already.version,
                                            whenItWas(already.importedAtMillis),
                                            entry.version,
                                        )
                                    } else {
                                        stringResource(
                                            R.string.automation_repo_imported,
                                            already.version,
                                            whenItWas(already.importedAtMillis),
                                        )
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            OutlinedButton(onClick = { lookAt(entry) }, enabled = !busy) {
                                Text(stringResource(R.string.automation_repo_look_at))
                            }
                        }
                    }
                }
                refused.forEach { line ->
                    Text(
                        text = AutomationWords.templateProblem(context, line),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                chosen?.let { (entry, rule) ->
                    HorizontalDivider()
                    Text(entry.name, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = AutomationWords.ruleSummary(context, rule),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    AutomationWords.problems(context, rule).forEach { problem ->
                        Text(
                            text = problem,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = stringResource(R.string.automation_repo_import_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            val ready = chosen
            TextButton(
                onClick = {
                    ready?.let { (entry, rule) ->
                        onImport(
                            rule.copy(
                                id = UUID.randomUUID().toString(),
                                enabled = false,
                                needsDryRun = true,
                            ),
                            entry,
                            url.trim(),
                        )
                    }
                },
                enabled = ready != null,
            ) { Text(stringResource(R.string.automation_repo_import)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.automation_close)) }
        },
    )
}

/**
 * Keeping one of his rules as a starting point.
 *
 * The name and the one-line description are his to change, because a template is
 * what he will read in the list later, and the rule's own name may be shorter than
 * what the template needs to say.
 */
@Composable
private fun SaveTemplateDialog(
    rules: List<AutomationRule>,
    onSave: (SavedTemplate) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var chosen by remember { mutableStateOf(rules.first()) }
    var name by remember { mutableStateOf(chosen.name) }
    var summary by remember { mutableStateOf(AutomationWords.ruleSummary(context, chosen)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.automation_save_template)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.automation_template_pick_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                rules.forEach { rule ->
                    TextButton(
                        onClick = {
                            chosen = rule
                            name = rule.name
                            summary = AutomationWords.ruleSummary(context, rule)
                        },
                    ) {
                        Text((if (rule.id == chosen.id) "• " else "") + rule.name)
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.automation_template_name)) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = summary,
                    onValueChange = { summary = it },
                    label = { Text(stringResource(R.string.automation_template_summary)) },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        SavedTemplate(
                            id = UUID.randomUUID().toString(),
                            name = name.trim(),
                            summary = summary.trim(),
                            savedAtMillis = System.currentTimeMillis(),
                            rule = chosen,
                        ),
                    )
                },
                enabled = name.isNotBlank(),
            ) { Text(stringResource(R.string.automation_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.automation_cancel)) }
        },
    )
}


@Composable
private fun RuleBuilder(
    rule: AutomationRule,
    versions: List<AutomationRuleStore.Version> = emptyList(),
    startFolder: String,
    running: Boolean,
    onRun: () -> Unit,
    onSave: (AutomationRule) -> Unit,
    onCancel: () -> Unit,
    /** The index groups that exist now, as id to name, for the rebuild action. */
    indexGroups: List<Pair<String, String>> = emptyList(),
) {
    var draft by remember { mutableStateOf(rule) }
    var picking by remember { mutableStateOf<FolderTarget?>(null) }
    var addingAction by remember { mutableStateOf(false) }
    /** The contents condition waiting for a file to be picked and hashed. */
    var hashing by remember { mutableStateOf<Condition.Hash?>(null) }
    var hashProblem by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val pickFile = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val target = hashing
        hashing = null
        if (uri != null && target != null) {
            scope.launch {
                val hash = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { sha256Of(it) }
                    }.getOrNull()
                }
                if (hash == null) {
                    hashProblem = context.getString(R.string.automation_hash_unreadable)
                } else {
                    hashProblem = null
                    draft = draft.withCondition(target) { changed ->
                        (changed as Condition.Hash).copy(value = hash)
                    }
                }
            }
        }
    }
    var preview by remember { mutableStateOf<PreviewResult?>(null) }
    /**
     * What the rule would catch now, kept up to date while he edits.
     *
     * Debounced, because a scan per keystroke would walk his folders while he is still
     * typing, and skipped while the rule does not make sense yet: a count for a rule that
     * cannot run would be a number about nothing.
     */
    var liveCount by remember { mutableStateOf<LiveCount?>(null) }
    var liveLooked by remember { mutableStateOf(false) }
    /** The folder the preview was tried against, when it was not the rule's own. */
    var triedAgainst by remember { mutableStateOf<String?>(null) }
    var previewing by remember { mutableStateOf(false) }
    val problems = remember(draft) { AutomationRules.problems(draft) }
    var showingVersions by remember { mutableStateOf(false) }

    LaunchedEffect(draft, problems.isEmpty()) {
        if (problems.isNotEmpty()) {
            liveCount = null
            liveLooked = false
            return@LaunchedEffect
        }
        kotlinx.coroutines.delay(500)
        liveCount = LiveCount.of(previewRule(draft))
        liveLooked = true
    }

    LaunchedEffect(previewing, draft) {
        if (!previewing) return@LaunchedEffect
        preview = previewRule(draft)
        // Looking at what it would match is the dry run the template asked for.
        if (preview?.problem == null) draft = draft.copy(needsDryRun = false)
        triedAgainst = null
        previewing = false
    }
    var testingAgainst by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(testingAgainst, draft) {
        val folder = testingAgainst ?: return@LaunchedEffect
        preview = previewRule(draft.copy(folders = listOf(folder)))
        triedAgainst = folder
        testingAgainst = null
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            IconButton(onClick = onCancel) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.automation_builder_back),
                )
            }
            Text(
                text = if (rule.name.isBlank()) {
                    stringResource(R.string.automation_new)
                } else {
                    rule.name
                },
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = { onSave(draft) },
                enabled = problems.isEmpty(),
            ) { Text(stringResource(R.string.automation_save)) }
        }
        LiveCountLine(count = liveCount, looked = liveLooked, valid = problems.isEmpty())
        RuleMarkChooser(
            colour = draft.colour,
            icon = draft.icon,
            onColour = { chosen -> draft = draft.copy(colour = chosen) },
            onIcon = { chosen -> draft = draft.copy(icon = chosen) },
            modifier = Modifier.padding(horizontal = 12.dp),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = draft.name,
                onValueChange = { draft = draft.copy(name = it) },
                label = { Text(stringResource(R.string.automation_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            if (versions.isNotEmpty()) {
                OutlinedButton(onClick = { showingVersions = !showingVersions }) {
                    Text(
                        if (showingVersions) {
                            stringResource(R.string.automation_hide_versions)
                        } else {
                            stringResource(R.string.automation_earlier_versions, versions.size)
                        },
                    )
                }
                if (showingVersions) {
                    Text(
                        text = stringResource(R.string.automation_versions_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    versions.forEach { version ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = whenItWas(version.atMillis) + " · " +
                                    AutomationWords.ruleSummary(context, version.rule),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { draft = version.rule.copy(id = draft.id) }) {
                                Text(stringResource(R.string.automation_restore))
                            }
                        }
                    }
                }
            }

            Text(
                stringResource(R.string.automation_when_it_runs),
                style = MaterialTheme.typography.titleSmall,
            )
            TriggerEditor(trigger = draft.trigger) { draft = draft.copy(trigger = it) }

            Text(
                stringResource(R.string.automation_name_taken_heading),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = stringResource(R.string.automation_name_taken_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OnNameTaken.entries.forEach { choice ->
                    FilterChip(
                        selected = draft.onNameTaken == choice,
                        onClick = { draft = draft.copy(onNameTaken = choice) },
                        label = {
                            Text(
                                when (choice) {
                                    OnNameTaken.REFUSE -> stringResource(
                                        R.string.automation_name_taken_refuse,
                                    )

                                    OnNameTaken.RENAME_INCOMING -> stringResource(
                                        R.string.automation_name_taken_rename,
                                    )
                                },
                            )
                        },
                    )
                }
            }

            Text(
                stringResource(R.string.automation_folders_heading),
                style = MaterialTheme.typography.titleSmall,
            )
            draft.folders.forEach { folder ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(folder, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    IconButton(
                        onClick = { draft = draft.copy(folders = draft.folders - folder) },
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = stringResource(R.string.automation_remove_folder),
                        )
                    }
                }
            }
            OutlinedButton(onClick = { picking = FolderTarget.RuleFolder }) {
                Text(stringResource(R.string.automation_add_folder))
            }
            OutlinedButton(onClick = { picking = FolderTarget.Sandbox }) {
                Text(stringResource(R.string.automation_try_folder))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.automation_include_subfolders),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = draft.includeSubfolders,
                    onCheckedChange = { draft = draft.copy(includeSubfolders = it) },
                )
            }

            HorizontalDivider()
            hashProblem?.let { problem ->
                Text(
                    text = problem,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Text(
                stringResource(R.string.automation_what_it_matches),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = stringResource(R.string.automation_what_it_matches_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            draft.blocks.forEachIndexed { blockIndex, block ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                stringResource(R.string.automation_block, blockIndex + 1),
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                stringResource(R.string.automation_not),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Switch(
                                checked = block.negate,
                                onCheckedChange = { on ->
                                    draft = draft.copy(
                                        blocks = draft.blocks.toMutableList().also {
                                            it[blockIndex] = block.copy(negate = on)
                                        },
                                    )
                                },
                            )
                            IconButton(
                                onClick = {
                                    draft = draft.copy(blocks = draft.blocks - block)
                                },
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = stringResource(
                                        R.string.automation_remove_block,
                                    ),
                                )
                            }
                        }
                        block.conditions.forEachIndexed { conditionIndex, condition ->
                            ConditionEditor(
                                condition = condition,
                                onChange = { updated ->
                                    draft = draft.copy(
                                        blocks = draft.blocks.toMutableList().also {
                                            it[blockIndex] = block.copy(
                                                conditions = block.conditions.toMutableList()
                                                    .also { list -> list[conditionIndex] = updated },
                                            )
                                        },
                                    )
                                },
                                onRemove = {
                                    draft = draft.copy(
                                        blocks = draft.blocks.toMutableList().also {
                                            it[blockIndex] = block.copy(
                                                conditions = block.conditions - condition,
                                            )
                                        },
                                    )
                                },
                                onPickFolder = { picking = FolderTarget.ForCondition(it) },
                                onPickFile = { condition ->
                                    hashing = condition
                                    pickFile.launch(arrayOf("*/*"))
                                },
                            )
                        }
                        TextButton(
                            onClick = {
                                draft = draft.copy(
                                    blocks = draft.blocks.toMutableList().also {
                                        it[blockIndex] = block.copy(
                                            conditions = block.conditions + defaultCondition(),
                                        )
                                    },
                                )
                            },
                        ) { Text(stringResource(R.string.automation_add_condition)) }
                    }
                }
            }
            OutlinedButton(
                onClick = { draft = draft.copy(blocks = draft.blocks + ConditionBlock()) },
            ) { Text(stringResource(R.string.automation_add_block)) }

            HorizontalDivider()
            Text(
                stringResource(R.string.automation_what_it_does),
                style = MaterialTheme.typography.titleSmall,
            )
            draft.actions.forEachIndexed { index, action ->
                ActionEditor(
                    action = action,
                    onChange = { updated ->
                        draft = draft.copy(
                            actions = draft.actions.toMutableList().also { it[index] = updated },
                        )
                    },
                    onRemove = { draft = draft.copy(actions = draft.actions - action) },
                    onPickFolder = { picking = FolderTarget.ForAction(action, it) },
                    indexGroups = indexGroups,
                )
            }
            OutlinedButton(onClick = { addingAction = true }) {
                Text(stringResource(R.string.automation_add_action))
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.automation_warn_delete),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = draft.warnBeforePermanentDelete,
                    onCheckedChange = { draft = draft.copy(warnBeforePermanentDelete = it) },
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.automation_copy_once),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = draft.copyOnce,
                    onCheckedChange = { draft = draft.copy(copyOnce = it) },
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.automation_stop_above),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = if (draft.stopAbove == 0) "" else draft.stopAbove.toString(),
                    onValueChange = { typed ->
                        draft = draft.copy(
                            stopAbove = typed.filter { it.isDigit() }.take(6).toIntOrNull() ?: 0,
                        )
                    },
                    singleLine = true,
                    placeholder = { Text("0") },
                    modifier = Modifier.width(88.dp),
                )
            }

            OutlinedButton(onClick = onRun, enabled = !running && draft.enabled) {
                Text(
                    stringResource(
                        if (running) R.string.automation_running else R.string.automation_run_now,
                    ),
                )
            }

            OutlinedButton(
                onClick = { previewing = true },
                enabled = draft.folders.isNotEmpty() && draft.blocks.isNotEmpty() && !previewing,
            ) {
                Text(
                    stringResource(
                        if (previewing) R.string.automation_looking else R.string.automation_show_match,
                    ),
                )
            }

            OutlinedButton(
                onClick = {
                    // The fake set, not his folders: the cases that decide the answer are in
                    // it, so a rule that looks right here is not right by accident.
                    preview = previewOver(
                        draft.copy(
                            folders = com.engemaa.fileflow.core.automation.AutomationTestData.folders(),
                        ),
                        com.engemaa.fileflow.core.automation.AutomationTestData.files(),
                    )
                    triedAgainst = null
                },
            ) {
                Text(stringResource(R.string.automation_test_data))
            }

            // Anything made by tapping is shown as code, and a rule the language cannot say
            // yet is told so rather than shown as a script that would read back differently.
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        stringResource(R.string.automation_as_script),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    when (val written = remember(draft) { CatScriptWriter.write(draft) }) {
                        is CatScriptWritten.Cannot -> Text(
                            text = stringResource(R.string.automation_script_cannot) + " " +
                                written.reason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        is CatScriptWritten.Text -> {
                            Text(
                                text = written.script,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                ),
                                modifier = Modifier.padding(vertical = 4.dp),
                            )
                            TextButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(written.script))
                                },
                            ) { Text(stringResource(R.string.automation_copy_script)) }
                        }
                    }
                }
            }

            if (problems.isNotEmpty()) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            stringResource(R.string.automation_before_save),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        problems.forEach { problem ->
                            Text(
                                text = "· " + AutomationWords.problem(context, problem),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }
    }

    preview?.let { result ->
        PreviewDialog(
            result = result,
            rule = draft,
            triedAgainst = triedAgainst,
            onDismiss = { preview = null; triedAgainst = null },
        )
    }

    picking?.let { target ->
        FolderPickerDialog(
            startFolder = startFolder,
            onDismiss = { picking = null },
            onPick = { folder ->
                draft = when (target) {
                    FolderTarget.Sandbox -> {
                        // A sandbox run looks at a folder without adding it to the rule.
                        testingAgainst = folder
                        draft
                    }
                    FolderTarget.RuleFolder -> draft.copy(folders = (draft.folders + folder).distinct())
                    is FolderTarget.ForCondition -> draft.withCondition(target.condition) {
                        (it as Condition.FolderPath).copy(text = folder)
                    }
                    is FolderTarget.ForAction -> {
                        val index = draft.actions.indexOf(target.action)
                        if (index < 0) {
                            draft
                        } else {
                            draft.copy(
                                actions = draft.actions.toMutableList().also { list ->
                                    val action = list[index]
                                    list[index] = action.copy(
                                        values = action.values + (target.field.key to folder),
                                    )
                                },
                            )
                        }
                    }
                }
                picking = null
            },
        )
    }

    if (addingAction) {
        AlertDialog(
            onDismissRequest = { addingAction = false },
            title = { Text(stringResource(R.string.automation_add_action)) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 400.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    ActionRegistry.all.forEach { spec ->
                        TextButton(
                            onClick = {
                                draft = draft.copy(
                                    actions = draft.actions + AutomationAction(spec.id, defaultsOf(spec)),
                                )
                                addingAction = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    stringResource(AutomationWords.titleOrUnknown(spec.id)),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Text(
                                    stringResource(AutomationWords.summaryOrUnknown(spec.id)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { addingAction = false }) {
                    Text(stringResource(R.string.automation_close))
                }
            },
        )
    }
}

/** The folder a pick is for: the rule's own list, or one action's field. */
private sealed interface FolderTarget {
    data object RuleFolder : FolderTarget

    /** A folder to try the rule against, without adding it to the rule. */
    data object Sandbox : FolderTarget
    data class ForAction(val action: AutomationAction, val field: ActionField) : FolderTarget

    /** A folder a "folder" condition compares a file's place against. */
    data class ForCondition(val condition: Condition.FolderPath) : FolderTarget
}

/**
 * Replaces one condition where it sits in the rule, leaving every other condition alone.
 *
 * The builder passes the condition it is showing, so a picked folder or a picked file's hash
 * lands on that condition and not on a lookalike in another block.
 */
private fun AutomationRule.withCondition(
    target: Condition,
    change: (Condition) -> Condition,
): AutomationRule {
    var done = false
    return copy(
        blocks = blocks.map { block ->
            block.copy(
                conditions = block.conditions.map { condition ->
                    if (!done && condition == target) {
                        done = true
                        change(condition)
                    } else {
                        condition
                    }
                },
            )
        },
    )
}

/** What an index group is called in the rebuild action, or why it cannot be named. */
private fun indexGroupLabel(
    context: android.content.Context,
    id: String,
    groups: List<Pair<String, String>>,
): String {
    val known = groups.firstOrNull { it.first == id }
    return when {
        known != null -> known.second
        id.isBlank() -> context.getString(R.string.automation_choose_group)
        else -> context.getString(R.string.automation_group_gone)
    }
}

private fun defaultsOf(spec: ActionSpec): Map<String, String> =
    spec.fields.filter { it.default.isNotEmpty() }.associate { it.key to it.default }

@Composable
private fun TriggerEditor(trigger: AutomationTrigger, onChange: (AutomationTrigger) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(
            selected = trigger == AutomationTrigger.OnDemand,
            onClick = { onChange(AutomationTrigger.OnDemand) },
            label = { Text(stringResource(R.string.automation_run)) },
        )
        FilterChip(
            selected = trigger is AutomationTrigger.AtTime,
            onClick = { onChange(AutomationTrigger.AtTime(7, 0)) },
            label = { Text(stringResource(R.string.automation_trigger_time)) },
        )
        FilterChip(
            selected = trigger is AutomationTrigger.EveryHours,
            onClick = { onChange(AutomationTrigger.EveryHours(24)) },
            label = { Text(stringResource(R.string.automation_trigger_every)) },
        )
        FilterChip(
            selected = trigger == AutomationTrigger.OnFolderChange,
            onClick = { onChange(AutomationTrigger.OnFolderChange) },
            label = { Text(stringResource(R.string.automation_trigger_on_change_chip)) },
        )
        FilterChip(
            selected = trigger == AutomationTrigger.OnCharge,
            onClick = { onChange(AutomationTrigger.OnCharge) },
            label = { Text(stringResource(R.string.automation_trigger_charging_chip)) },
        )
        FilterChip(
            selected = trigger is AutomationTrigger.OnLowStorage,
            onClick = { onChange(AutomationTrigger.OnLowStorage(2)) },
            label = { Text(stringResource(R.string.automation_trigger_low_chip)) },
        )
        FilterChip(
            selected = trigger is AutomationTrigger.OnFileCount,
            onClick = { onChange(AutomationTrigger.OnFileCount(500)) },
            label = { Text(stringResource(R.string.automation_trigger_files_chip)) },
        )
        FilterChip(
            selected = trigger == AutomationTrigger.AfterIndexScan,
            onClick = { onChange(AutomationTrigger.AfterIndexScan) },
            label = { Text(stringResource(R.string.automation_trigger_scan_chip)) },
        )
    }
    when (trigger) {
        is AutomationTrigger.AtTime -> {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NumberField(stringResource(R.string.automation_trigger_hour), trigger.hour.toString()) { value ->
                    onChange(trigger.copy(hour = value))
                }
                NumberField(stringResource(R.string.automation_trigger_minute), trigger.minute.toString()) { value ->
                    onChange(trigger.copy(minute = value))
                }
                Text(
                    stringResource(R.string.automation_trigger_once_at),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Text(
                text = stringResource(R.string.automation_trigger_at_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        is AutomationTrigger.EveryHours -> {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NumberField(stringResource(R.string.automation_trigger_hours), trigger.hours.toString()) { value ->
                    onChange(trigger.copy(hours = value))
                }
                Text(
                    stringResource(R.string.automation_trigger_hours_apart),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Text(
                text = stringResource(R.string.automation_trigger_interval_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AutomationTrigger.AfterIndexScan -> {
            Text(
                text = stringResource(R.string.automation_trigger_scan_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        is AutomationTrigger.OnFileCount -> {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NumberField(stringResource(R.string.automation_trigger_files), trigger.files.toString()) { value ->
                    onChange(trigger.copy(files = value))
                }
                Text(
                    stringResource(R.string.automation_trigger_or_more),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Text(
                text = stringResource(R.string.automation_trigger_files_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        is AutomationTrigger.OnLowStorage -> {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NumberField(stringResource(R.string.automation_trigger_gb), trigger.freeGigabytes.toString()) { value ->
                    onChange(trigger.copy(freeGigabytes = value))
                }
                Text(
                    stringResource(R.string.automation_trigger_or_less),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Text(
                text = stringResource(R.string.automation_trigger_space_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AutomationTrigger.OnCharge -> {
            Text(
                text = stringResource(R.string.automation_trigger_charge_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        else -> Unit
    }
}

@Composable
private fun NumberField(label: String, value: String, onChange: (Int) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { text -> onChange(text.filter { it.isDigit() }.take(4).toIntOrNull() ?: 0) },
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(0.4f),
    )
}

@Composable
private fun ConditionEditor(
    condition: Condition,
    onChange: (Condition) -> Unit,
    onRemove: () -> Unit,
    onPickFolder: (Condition.FolderPath) -> Unit = {},
    onPickFile: (Condition.Hash) -> Unit = {},
) {
    val context = LocalContext.current
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Picker(
                    label = stringResource(R.string.automation_condition_field),
                    selected = fieldOf(condition),
                    options = ConditionField.entries,
                    labelOf = { context.getString(it.title) },
                    onPick = { field -> onChange(defaultCondition(field)) },
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onRemove) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = stringResource(R.string.automation_remove_condition),
                    )
                }
            }
            when (condition) {
                is Condition.Hash -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            TextValue(
                                label = stringResource(R.string.automation_condition_hash),
                                value = condition.value,
                                onChange = { onChange(condition.copy(value = it)) },
                            )
                        }
                        OutlinedButton(
                            onClick = { onPickFile(condition) },
                            modifier = Modifier.padding(start = 8.dp),
                        ) { Text(stringResource(R.string.automation_pick_file)) }
                    }
                    Text(
                        text = stringResource(R.string.automation_condition_hash_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                is Condition.Name -> TextValue(
                    label = stringResource(R.string.automation_condition_name),
                    value = condition.text,
                    onChange = { onChange(condition.copy(text = it)) },
                )
                is Condition.Extension -> TextValue(
                    label = stringResource(R.string.automation_condition_type),
                    value = condition.text,
                    onChange = { onChange(condition.copy(text = it)) },
                )
                is Condition.FolderPath -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        TextValue(
                            label = stringResource(R.string.automation_condition_folder),
                            value = condition.text,
                            onChange = { onChange(condition.copy(text = it)) },
                        )
                    }
                    OutlinedButton(
                        onClick = { onPickFolder(condition) },
                        modifier = Modifier.padding(start = 8.dp),
                    ) { Text(stringResource(R.string.automation_pick)) }
                }
                is Condition.Size -> {
                    Picker(
                        label = stringResource(R.string.automation_condition_comparison),
                        selected = condition.comparison,
                        options = NumberComparison.entries,
                        labelOf = { context.getString(numberLabel(it)) },
                        onPick = { onChange(condition.copy(comparison = it)) },
                    )
                    NumberField(
                        stringResource(R.string.automation_condition_size_mb),
                        (condition.bytes / (1024 * 1024)).toString(),
                    ) { value ->
                        onChange(condition.copy(bytes = value.toLong() * 1024 * 1024))
                    }
                }
                is Condition.Modified -> {
                    Picker(
                        label = stringResource(R.string.automation_condition_comparison),
                        selected = condition.comparison,
                        options = TimeComparison.entries,
                        labelOf = { context.getString(timeLabel(it)) },
                        onPick = { onChange(condition.copy(comparison = it)) },
                    )
                    NumberField(
                        stringResource(R.string.automation_condition_amount),
                        condition.amount.toString(),
                    ) { value ->
                        onChange(condition.copy(amount = value))
                    }
                    Picker(
                        label = stringResource(R.string.automation_condition_unit),
                        selected = condition.unit,
                        options = AgeUnit.entries,
                        labelOf = {
                            context.getString(
                                if (it == AgeUnit.DAYS) {
                                    R.string.automation_condition_days
                                } else {
                                    R.string.automation_condition_months
                                },
                            )
                        },
                        onPick = { onChange(condition.copy(unit = it)) },
                    )
                }
                is Condition.Deletion -> {
                    Picker(
                        label = stringResource(R.string.automation_condition_where),
                        selected = condition.kind,
                        options = DeletionKind.entries,
                        labelOf = {
                            context.getString(
                                if (it == DeletionKind.IN_BIN) {
                                    R.string.automation_condition_in_bin
                                } else {
                                    R.string.automation_condition_deleted
                                },
                            )
                        },
                        onPick = { onChange(condition.copy(kind = it)) },
                    )
                    if (condition.kind == DeletionKind.PERMANENT) {
                        Text(
                            text = stringResource(R.string.automation_condition_permanent_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
            if (condition !is Condition.Deletion) {
                Picker(
                    label = stringResource(R.string.automation_condition_comparison),
                    selected = textComparisonOf(condition),
                    options = TextComparison.entries,
                    labelOf = { context.getString(textLabel(it)) },
                    onPick = { comparison ->
                        onChange(withComparison(condition, comparison))
                    },
                )
            }
        }
    }
}

/** Which field a condition is about, for the picker. */
private enum class ConditionField(@StringRes val title: Int) {
    NAME(R.string.automation_condition_name),
    EXTENSION(R.string.automation_condition_type),
    FOLDER(R.string.automation_condition_folder),
    SIZE(R.string.automation_condition_size),
    MODIFIED(R.string.automation_condition_modified),
    IN_BIN(R.string.automation_condition_in_bin),
    PERMANENT(R.string.automation_condition_deleted),
    HASH(R.string.automation_condition_contents),
}

private fun fieldOf(condition: Condition): ConditionField = when (condition) {
    is Condition.Name -> ConditionField.NAME
    is Condition.Extension -> ConditionField.EXTENSION
    is Condition.FolderPath -> ConditionField.FOLDER
    is Condition.Size -> ConditionField.SIZE
    is Condition.Modified -> ConditionField.MODIFIED
    is Condition.Hash -> ConditionField.HASH
    is Condition.Deletion ->
        if (condition.kind == DeletionKind.IN_BIN) ConditionField.IN_BIN else ConditionField.PERMANENT
}

private fun defaultCondition(field: ConditionField = ConditionField.EXTENSION): Condition =
    when (field) {
        ConditionField.NAME -> Condition.Name(TextComparison.CONTAINS, "")
        ConditionField.EXTENSION -> Condition.Extension(TextComparison.IS, "")
        ConditionField.FOLDER -> Condition.FolderPath(TextComparison.CONTAINS, "")
        ConditionField.SIZE -> Condition.Size(NumberComparison.GREATER, 0L)
        ConditionField.MODIFIED -> Condition.Modified(TimeComparison.OLDER_THAN, 30, AgeUnit.DAYS)
        ConditionField.IN_BIN -> Condition.Deletion(DeletionKind.IN_BIN)
        ConditionField.PERMANENT -> Condition.Deletion(DeletionKind.PERMANENT)
        ConditionField.HASH -> Condition.Hash("")
    }

private fun textComparisonOf(condition: Condition): TextComparison = when (condition) {
    is Condition.Name -> condition.comparison
    is Condition.Extension -> condition.comparison
    is Condition.FolderPath -> condition.comparison
    else -> TextComparison.IS
}

private fun withComparison(condition: Condition, comparison: TextComparison): Condition =
    when (condition) {
        is Condition.Name -> condition.copy(comparison = comparison)
        is Condition.Extension -> condition.copy(comparison = comparison)
        is Condition.FolderPath -> condition.copy(comparison = comparison)
        else -> condition
    }

@StringRes
private fun textLabel(comparison: TextComparison): Int = when (comparison) {
    TextComparison.IS -> R.string.automation_cmp_is
    TextComparison.IS_NOT -> R.string.automation_cmp_is_not
    TextComparison.CONTAINS -> R.string.automation_cmp_contains
    TextComparison.DOES_NOT_CONTAIN -> R.string.automation_cmp_does_not_contain
    TextComparison.STARTS_WITH -> R.string.automation_cmp_starts_with
    TextComparison.ENDS_WITH -> R.string.automation_cmp_ends_with
    TextComparison.MATCHES -> R.string.automation_cmp_matches
}

@StringRes
private fun numberLabel(comparison: NumberComparison): Int = when (comparison) {
    NumberComparison.GREATER -> R.string.automation_cmp_bigger
    NumberComparison.LESS -> R.string.automation_cmp_smaller
    NumberComparison.EQUALS -> R.string.automation_cmp_exactly
}

@StringRes
private fun timeLabel(comparison: TimeComparison): Int = when (comparison) {
    TimeComparison.OLDER_THAN -> R.string.automation_cmp_older
    TimeComparison.NEWER_THAN -> R.string.automation_cmp_newer
}

@Composable
private fun TextValue(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** One action's card: its title, its own fields, and the way out. */
@Composable
private fun ActionEditor(
    action: AutomationAction,
    onChange: (AutomationAction) -> Unit,
    onRemove: () -> Unit,
    onPickFolder: (ActionField) -> Unit,
    indexGroups: List<Pair<String, String>> = emptyList(),
) {
    val spec = ActionRegistry.specOf(action.id)
    val context = LocalContext.current
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(AutomationWords.titleOrUnknown(action.id)),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onRemove) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = stringResource(R.string.automation_remove_action),
                    )
                }
            }
            if (spec != null) {
                Text(
                    stringResource(AutomationWords.summaryOrUnknown(action.id)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                spec.fields.forEach { field ->
                    when (field.kind) {
                        ActionFieldKind.FOLDER -> Row(verticalAlignment = Alignment.CenterVertically) {
                            val placeholder = AutomationWords
                                .placeholder(action.id, field.key)
                                ?.let { stringResource(it) }
                                .orEmpty()
                            Text(
                                text = action.value(field.key).ifBlank { placeholder },
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedButton(onClick = { onPickFolder(field) }) {
                                Text(stringResource(R.string.automation_pick))
                            }
                        }
                        ActionFieldKind.INDEX_GROUP -> {
                            // Chosen from the groups that exist, not typed: a group's id is
                            // not something he should have to know or spell.
                            Picker(
                                label = AutomationWords.label(context, action.id, field.key),
                                selected = action.value(field.key),
                                options = indexGroups.map { it.first },
                                labelOf = { id -> indexGroupLabel(context, id, indexGroups) },
                                onPick = { id ->
                                    onChange(
                                        action.copy(values = action.values + (field.key to id)),
                                    )
                                },
                            )
                            if (indexGroups.isEmpty()) {
                                Text(
                                    stringResource(R.string.automation_no_index_groups),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                        ActionFieldKind.NUMBER -> NumberField(
                            label = AutomationWords.label(context, action.id, field.key),
                            value = action.value(field.key).ifBlank { field.default },
                        ) { number ->
                            onChange(action.copy(values = action.values + (field.key to number.toString())))
                        }
                        else -> {
                            val placeholderText = AutomationWords
                                .placeholder(action.id, field.key)
                                ?.let { stringResource(it) }
                            OutlinedTextField(
                                value = action.value(field.key),
                                onValueChange = { text ->
                                    onChange(
                                        action.copy(values = action.values + (field.key to text)),
                                    )
                                },
                                label = {
                                    Text(AutomationWords.label(context, action.id, field.key))
                                },
                                placeholder = placeholderText?.let { text -> { Text(text) } },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                if (spec.warns && action.id == ActionIds.DELETE) {
                    Text(
                        stringResource(R.string.automation_delete_for_good_warning),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

/** A labelled list of choices, drawn as a button and a menu. */
@Composable
private fun <T> Picker(
    label: String,
    selected: T,
    options: List<T>,
    labelOf: (T) -> String,
    onPick: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    Column(modifier = modifier) {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
            Text(label + ": " + labelOf(selected), style = MaterialTheme.typography.bodySmall)
        }
        androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { option ->
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(labelOf(option)) },
                    onClick = {
                        open = false
                        onPick(option)
                    },
                )
            }
        }
    }
}

/**
 * A folder, chosen by walking the storage.
 *
 * The app works on readable paths, so this walks real folders. Without All files
 * access there is nothing to walk, and the dialog says so instead of showing an
 * empty list.
 */
@Composable
private fun FolderPickerDialog(
    startFolder: String,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    val start = startFolder.takeIf { it.startsWith("/") && File(it).isDirectory }
        ?: "/storage/emulated/0"
    var current by remember { mutableStateOf(start) }
    val folders = remember(current) {
        File(current).listFiles()
            ?.filter { it.isDirectory && it.canRead() }
            ?.sortedBy { it.name.lowercase() }
            ?.map { it.absolutePath }
            .orEmpty()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(current) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                if (folders.isEmpty()) {
                    Text(
                        stringResource(R.string.automation_no_subfolder),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                folders.forEach { path ->
                    TextButton(
                        onClick = { current = path },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(File(path).name) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onPick(current) }) {
                Text(stringResource(R.string.automation_use_folder))
            }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = {
                        val parent = File(current).parent
                        if (parent != null) current = parent
                    },
                ) { Text(stringResource(R.string.automation_up)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.automation_cancel)) }
            }
        },
    )
}

/**
 * What the rule would match, before anything is touched.
 *
 * The list is the point: a rule with a delete in it should be read once as a list
 * of files before it is allowed to run. The actions are named under it, in the
 * order they would happen, so the last look before a run is the whole rule.
 */
@Composable
internal fun PreviewDialog(
    result: PreviewResult,
    rule: AutomationRule,
    /** Set when the preview looked at a folder the rule does not watch. */
    triedAgainst: String? = null,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.automation_preview_title)) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                if (triedAgainst != null) {
                    Text(
                        text = stringResource(R.string.automation_preview_tried, triedAgainst),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                when {
                    result.problem != null -> Text(
                        stringResource(R.string.automation_preview_problem, result.problem.detail),
                    )
                    result.matched.isEmpty() -> Text(
                        stringResource(R.string.automation_preview_nothing, result.looked),
                    )
                    else -> {
                        Text(
                            text = stringResource(
                                if (result.matched.size == 1) {
                                    R.string.automation_preview_count_one
                                } else {
                                    R.string.automation_preview_count
                                },
                                result.matched.size,
                                result.looked,
                            ) + if (result.truncated) {
                                stringResource(R.string.automation_preview_truncated)
                            } else {
                                ""
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        result.matched.take(200).forEachIndexed { index, file ->
                            Text(
                                text = file.folderPath + "/" + file.name,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                            // Why this file and not another, from the same evaluator the
                            // run uses, so the reason shown is the reason it acts on.
                            result.reasons.getOrNull(index)?.let { reason ->
                                Text(
                                    text = "    " + AutomationWords.matchReason(context, reason),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (result.bytes > 0) {
                            Text(
                                text = stringResource(
                                    R.string.automation_preview_together,
                                    humanBytes(context, result.bytes),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (result.conflicts.isNotEmpty()) {
                            Text(
                                text = stringResource(
                                    if (result.conflicts.size == 1) {
                                        R.string.automation_preview_conflict_one
                                    } else {
                                        R.string.automation_preview_conflict_many
                                    },
                                    if (result.conflicts.size == 1) {
                                        result.conflicts.take(5).joinToString(", ")
                                    } else {
                                        result.conflicts.size
                                    },
                                    result.conflicts.take(5).joinToString(", "),
                                ) + if (result.conflicts.size > 5) "…" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        if (result.matched.size > 200) {
                            Text(
                                stringResource(
                                    R.string.automation_preview_and_more,
                                    result.matched.size - 200,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
                if (result.unreadable.isNotEmpty()) {
                    Text(
                        text = stringResource(
                            R.string.automation_preview_unreadable,
                            result.unreadable.joinToString(", "),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                Text(
                    stringResource(R.string.automation_preview_actions),
                    style = MaterialTheme.typography.titleSmall,
                )
                rule.actions.forEach { action ->
                    Text(
                        text = "· " + AutomationWords.describe(context, action),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (rule.actions.any { it.id == ActionIds.DELETE } && rule.warnBeforePermanentDelete) {
                    Text(
                        stringResource(R.string.automation_permanent_asks),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.automation_close)) }
        },
    )
}

/** Bytes in the words a person reads: 1.2 GB rather than 1288490188. */
internal fun humanBytes(context: android.content.Context, bytes: Long): String {
    if (bytes < 1024) {
        return context.getString(R.string.automation_condition_bytes, Numbers.withUnit(bytes.toString()))
    }
    val units = listOf("KB", "MB", "GB", "TB")
    var value = bytes.toDouble() / 1024
    var unit = 0
    while (value >= 1024 && unit < units.size - 1) {
        value /= 1024
        unit++
    }
    return Numbers.withUnit(String.format(java.util.Locale.US, "%.1f %s", value, units[unit]))
}

/** What a run did, file by file, including what it refused and why. */
@Composable
private fun RunResultDialog(rule: AutomationRule, result: RunResult, onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(rule.name) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                if (result.problem != null) {
                    Text(
                        when (result.problem.kind) {
                            RunProblem.Kind.FOLDERS_UNREADABLE -> stringResource(
                                R.string.automation_preview_problem,
                                result.problem.detail,
                            )
                            RunProblem.Kind.STOPPED_ABOVE -> result.problem.detail
                        },
                    )
                } else {
                    Text(
                        text = stringResource(
                            if (result.truncated) {
                                R.string.automation_run_result_stopped
                            } else {
                                R.string.automation_run_result
                            },
                            result.changed,
                            result.refused,
                            result.looked,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                result.changes.forEach { change ->
                    Text(
                        text = (if (change.ok) "✓ " else "✕ ") + change.path,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                    Text(
                        text = AutomationWords.titleOrNull(context, change.action)
                            ?.let { title ->
                                title + ": " + AutomationWords.runOutcome(context, change.outcome)
                            }
                            ?: AutomationWords.runOutcome(context, change.outcome),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (change.ok) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.automation_close)) }
        },
    )
}
