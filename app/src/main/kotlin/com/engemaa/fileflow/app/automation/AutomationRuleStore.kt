package com.engemaa.fileflow.app.automation

import android.content.Context
import com.engemaa.fileflow.core.automation.AgeUnit
import com.engemaa.fileflow.core.automation.AutomationAction
import com.engemaa.fileflow.core.automation.AutomationRule
import com.engemaa.fileflow.core.automation.AutomationTrigger
import com.engemaa.fileflow.core.automation.Condition
import com.engemaa.fileflow.core.automation.ConditionBlock
import com.engemaa.fileflow.core.automation.CopyMemory
import com.engemaa.fileflow.core.automation.GroupRule
import com.engemaa.fileflow.core.automation.Grouping
import com.engemaa.fileflow.core.automation.Keep
import com.engemaa.fileflow.core.automation.DeletionKind
import com.engemaa.fileflow.core.automation.NumberComparison
import com.engemaa.fileflow.core.automation.OnNameTaken
import com.engemaa.fileflow.core.automation.TextComparison
import com.engemaa.fileflow.core.automation.TimeComparison
import org.json.JSONArray
import org.json.JSONObject

/**
 * Where the automation rules live, and what each rule has already copied.
 *
 * One JSON array of rules in the app's own preferences, written whole on every
 * change, because a rule list is small and a half-written rule is worse than a
 * slow save. A rule that cannot be read back is dropped rather than guessed at:
 * a rule the app only half understands is one that could act on the wrong files.
 */
/** What the last run of one rule did. */
data class LastRun(val atMillis: Long, val changed: Int, val refused: Int)

class AutomationRuleStore(context: Context) : CopyMemoryStore {

    private val preferences =
        context.applicationContext.getSharedPreferences("automation-rules", Context.MODE_PRIVATE)

    /**
     * The rules as stored.
     *
     * Two shapes are read: the current one, an object holding a format number and
     * the rules, and the older one, a bare array. Reading the older shape is what
     * lets a phone that has been through earlier builds keep its rules instead of
     * finding an empty list.
     */
    fun read(): List<AutomationRule> {
        val stored = preferences.getString(KEY_RULES, null) ?: return emptyList()
        val rules = runCatching {
            val whole = JSONObject(stored)
            whole.optJSONArray(KEY_RULES)
        }.getOrNull() ?: runCatching { JSONArray(stored) }.getOrNull() ?: return emptyList()
        return (0 until rules.length()).mapNotNull { index ->
            rules.optJSONObject(index)?.let { runCatching { decodeRule(it) }.getOrNull() }
        }
    }

    /**
     * Writes the list, keeping the version of any rule that changed.
     *
     * A rule is edited, not versioned, so the previous shape of it exists nowhere
     * unless it is kept here: a change that turns out wrong can then be looked at
     * and put back instead of being rewritten from memory.
     */
    fun write(rules: List<AutomationRule>) {
        val previous = read().associateBy { it.id }
        rules.forEach { rule ->
            val old = previous[rule.id] ?: return@forEach
            if (old != rule) remember(old)
        }
        val array = JSONArray()
        rules.forEach { array.put(encodeRule(it)) }
        val whole = JSONObject()
            .put(KEY_FORMAT, FORMAT)
            .put(KEY_RULES, array)
        preferences.edit().putString(KEY_RULES, whole.toString()).apply()
    }

    /** One earlier shape of a rule, and when it was replaced. */
    data class Version(val atMillis: Long, val rule: AutomationRule)

    /** The earlier shapes of one rule, newest first. */
    fun versions(ruleId: String): List<Version> {
        val stored = preferences.getString(KEY_VERSIONS, null) ?: return emptyList()
        val all = runCatching { JSONObject(stored) }.getOrNull() ?: return emptyList()
        val list = all.optJSONArray(ruleId) ?: return emptyList()
        return (0 until list.length()).mapNotNull { index ->
            val entry = list.optJSONObject(index) ?: return@mapNotNull null
            val rule = entry.optJSONObject("rule")?.let { runCatching { decodeRule(it) }.getOrNull() }
                ?: return@mapNotNull null
            Version(atMillis = entry.optLong("at", 0L), rule = rule)
        }
    }

    private fun remember(rule: AutomationRule) {
        val stored = preferences.getString(KEY_VERSIONS, null)
        val all = runCatching { JSONObject(stored.orEmpty()) }.getOrElse { JSONObject() }
        val existing = all.optJSONArray(rule.id)
        val kept = mutableListOf<JSONObject>()
        kept += JSONObject().put("at", System.currentTimeMillis()).put("rule", encodeRule(rule))
        if (existing != null) {
            (0 until minOf(existing.length(), MAX_VERSIONS - 1)).forEach { index ->
                existing.optJSONObject(index)?.let { kept += it }
            }
        }
        all.put(rule.id, JSONArray(kept))
        preferences.edit().putString(KEY_VERSIONS, all.toString()).apply()
    }

    /** The format the stored list is written in, for the record and for a later migration. */
    fun format(): Int {
        val stored = preferences.getString(KEY_RULES, null) ?: return 0
        return runCatching { JSONObject(stored).optInt(KEY_FORMAT, 1) }.getOrDefault(1)
    }

    override fun memory(): CopyMemory {
        val stored = preferences.getString(KEY_COPY_MEMORY, null) ?: return CopyMemory()
        val object0 = runCatching { JSONObject(stored) }.getOrNull() ?: return CopyMemory()
        val entries = mutableMapOf<String, List<String>>()
        object0.keys().forEach { ruleId ->
            val hashes = object0.optJSONArray(ruleId) ?: return@forEach
            entries[ruleId] = (0 until hashes.length()).mapNotNull { hashes.optString(it) }
                .filter { it.isNotEmpty() }
        }
        return CopyMemory(entries)
    }

    override fun saveMemory(memory: CopyMemory) {
        val object0 = JSONObject()
        memory.entries.forEach { (ruleId, hashes) ->
            object0.put(ruleId, JSONArray(hashes))
        }
        preferences.edit().putString(KEY_COPY_MEMORY, object0.toString()).apply()
    }

    private fun encodeRule(rule: AutomationRule): JSONObject = JSONObject().apply {
        put("id", rule.id)
        put("name", rule.name)
        put("enabled", rule.enabled)
        if (rule.needsDryRun) put("needsDryRun", true)
        put("folders", JSONArray(rule.folders))
        put("includeSubfolders", rule.includeSubfolders)
        put("warnBeforePermanentDelete", rule.warnBeforePermanentDelete)
        put("copyOnce", rule.copyOnce)
        if (rule.stopAbove > 0) put("stopAbove", rule.stopAbove)
        put(KEY_SCHEMA, rule.schemaVersion)
        put("onNameTaken", rule.onNameTaken.name)
        put("trigger", encodeTrigger(rule.trigger))
        rule.colour?.let { put("colour", it) }
        rule.icon?.let { put("icon", it) }
        rule.grouping?.let { grouping ->
            put(
                "grouping",
                JSONObject()
                    .put(
                        "by",
                        when (val how = grouping.grouping) {
                            Grouping.ByHash -> "hash"
                            is Grouping.ByNameBefore -> "nameBefore:" + how.separator
                        },
                    )
                    .put("keep", grouping.keep.name)
                    .put("howMany", grouping.howMany),
            )
        }
        put("blocks", JSONArray().apply { rule.blocks.forEach { put(encodeBlock(it)) } })
        put("actions", JSONArray().apply { rule.actions.forEach { put(encodeAction(it)) } })
    }

    private fun encodeTrigger(trigger: AutomationTrigger): JSONObject = JSONObject().apply {
        when (trigger) {
            AutomationTrigger.OnDemand -> put("kind", "onDemand")
            AutomationTrigger.OnFolderChange -> put("kind", "onFolderChange")
            AutomationTrigger.OnCharge -> put("kind", "onCharge")
            is AutomationTrigger.OnLowStorage -> {
                put("kind", "lowStorage")
                put("freeGigabytes", trigger.freeGigabytes)
            }
            is AutomationTrigger.OnFileCount -> {
                put("kind", "fileCount")
                put("files", trigger.files)
            }
            AutomationTrigger.AfterIndexScan -> put("kind", "afterIndexScan")
            is AutomationTrigger.AtTime -> {
                put("kind", "atTime")
                put("hour", trigger.hour)
                put("minute", trigger.minute)
            }
            is AutomationTrigger.EveryHours -> {
                put("kind", "everyHours")
                put("hours", trigger.hours)
            }
        }
    }

    private fun encodeBlock(block: ConditionBlock): JSONObject = JSONObject().apply {
        put("negate", block.negate)
        put("conditions", JSONArray().apply { block.conditions.forEach { put(encodeCondition(it)) } })
    }

    private fun encodeCondition(condition: Condition): JSONObject = JSONObject().apply {
        when (condition) {
            is Condition.Name -> {
                put("kind", "name")
                put("comparison", condition.comparison.name)
                put("text", condition.text)
            }
            is Condition.Extension -> {
                put("kind", "extension")
                put("comparison", condition.comparison.name)
                put("text", condition.text)
            }
            is Condition.FolderPath -> {
                put("kind", "folderPath")
                put("comparison", condition.comparison.name)
                put("text", condition.text)
            }
            is Condition.Size -> {
                put("kind", "size")
                put("comparison", condition.comparison.name)
                put("bytes", condition.bytes)
            }
            is Condition.Modified -> {
                put("kind", "modified")
                put("comparison", condition.comparison.name)
                put("amount", condition.amount)
                put("unit", condition.unit.name)
            }
            is Condition.Hash -> {
                put("kind", "hash")
                put("value", condition.value)
            }
            is Condition.Deletion -> {
                put("kind", "deletion")
                put("deletion", condition.kind.name)
                put("amount", condition.olderThan ?: -1)
                put("unit", condition.unit.name)
            }
        }
    }

    private fun encodeAction(action: AutomationAction): JSONObject = JSONObject().apply {
        put("id", action.id)
        val values = JSONObject()
        action.values.forEach { (key, value) -> values.put(key, value) }
        put("values", values)
    }

    private fun decodeRule(json: JSONObject): AutomationRule {
        val folders = json.optJSONArray("folders")?.let { array ->
            (0 until array.length()).mapNotNull { array.optString(it).takeIf { it.isNotEmpty() } }
        }.orEmpty()
        val blocks = json.optJSONArray("blocks")?.let { array ->
            (0 until array.length()).mapNotNull { index ->
                array.optJSONObject(index)?.let { decodeBlock(it) }
            }
        }.orEmpty()
        val actions = json.optJSONArray("actions")?.let { array ->
            (0 until array.length()).mapNotNull { index ->
                array.optJSONObject(index)?.let { decodeAction(it) }
            }
        }.orEmpty()
        return AutomationRule(
            id = json.optString("id"),
            name = json.optString("name"),
            enabled = json.optBoolean("enabled", true),
            needsDryRun = json.optBoolean("needsDryRun", false),
            folders = folders,
            includeSubfolders = json.optBoolean("includeSubfolders", true),
            blocks = blocks,
            actions = actions,
            trigger = decodeTrigger(json.optJSONObject("trigger")),
            warnBeforePermanentDelete = json.optBoolean("warnBeforePermanentDelete", true),
            copyOnce = json.optBoolean("copyOnce", true),
            stopAbove = json.optInt("stopAbove", 0).coerceAtLeast(0),
            colour = if (json.has("colour")) json.optInt("colour") else null,
            icon = json.optString("icon").takeIf { it.isNotBlank() },
            grouping = json.optJSONObject("grouping")?.let { stored ->
                val by = stored.optString("by")
                val how = when {
                    by == "hash" -> Grouping.ByHash
                    by.startsWith("nameBefore:") ->
                        Grouping.ByNameBefore(by.removePrefix("nameBefore:"))
                    else -> null
                }
                how?.let {
                    GroupRule(
                        grouping = it,
                        keep = if (stored.optString("keep") == "NEWEST") Keep.NEWEST else Keep.OLDEST,
                        howMany = stored.optInt("howMany", 1).coerceAtLeast(1),
                    )
                }
            },
            // A rule written before there was a version is version 1: that is the
            // only shape those builds wrote.
            schemaVersion = json.optInt(KEY_SCHEMA, AutomationRule.SCHEMA_VERSION)
                .coerceAtLeast(1),
            onNameTaken = OnNameTaken.entries
                .firstOrNull { it.name == json.optString("onNameTaken") }
                ?: OnNameTaken.REFUSE,
        )
    }

    private fun decodeTrigger(json: JSONObject?): AutomationTrigger = when (json?.optString("kind")) {
        "atTime" -> AutomationTrigger.AtTime(json.optInt("hour", 9), json.optInt("minute", 0))
        "everyHours" -> AutomationTrigger.EveryHours(json.optInt("hours", 24))
        "onFolderChange" -> AutomationTrigger.OnFolderChange
        "onCharge" -> AutomationTrigger.OnCharge
        "lowStorage" -> AutomationTrigger.OnLowStorage(json.optInt("freeGigabytes", 2))
        "fileCount" -> AutomationTrigger.OnFileCount(json.optInt("files", 500))
        "afterIndexScan" -> AutomationTrigger.AfterIndexScan
        else -> AutomationTrigger.OnDemand
    }

    private fun decodeBlock(json: JSONObject): ConditionBlock {
        val conditions = json.optJSONArray("conditions")?.let { array ->
            (0 until array.length()).mapNotNull { index ->
                array.optJSONObject(index)?.let { decodeCondition(it) }
            }
        }.orEmpty()
        return ConditionBlock(conditions = conditions, negate = json.optBoolean("negate", false))
    }

    private fun decodeCondition(json: JSONObject): Condition? = when (json.optString("kind")) {
        "name" -> Condition.Name(
            comparison = textComparisonOf(json.optString("comparison")),
            text = json.optString("text"),
        )
        "extension" -> Condition.Extension(
            comparison = textComparisonOf(json.optString("comparison")),
            text = json.optString("text"),
        )
        "folderPath" -> Condition.FolderPath(
            comparison = textComparisonOf(json.optString("comparison")),
            text = json.optString("text"),
        )
        "size" -> Condition.Size(
            comparison = numberComparisonOf(json.optString("comparison")),
            bytes = json.optLong("bytes", 0L),
        )
        "modified" -> Condition.Modified(
            comparison = timeComparisonOf(json.optString("comparison")),
            amount = json.optInt("amount", 0),
            unit = ageUnitOf(json.optString("unit")),
        )
        "hash" -> Condition.Hash(json.optString("value"))
        "deletion" -> Condition.Deletion(
            kind = if (json.optString("deletion") == DeletionKind.PERMANENT.name) {
                DeletionKind.PERMANENT
            } else {
                DeletionKind.IN_BIN
            },
            olderThan = json.optInt("amount", -1).takeIf { it >= 0 },
            unit = ageUnitOf(json.optString("unit")),
        )
        else -> null
    }

    /**
     * An action is an id and its values, so an action this version does not know
     * is still read back whole: the rule keeps it, and the run reports that it
     * cannot carry it out instead of the rule quietly losing a step.
     */
    private fun decodeAction(json: JSONObject): AutomationAction? {
        val id = json.optString("id").takeIf { it.isNotEmpty() } ?: return null
        val values = mutableMapOf<String, String>()
        json.optJSONObject("values")?.keys()?.forEach { key ->
            values[key] = json.optJSONObject("values")?.optString(key).orEmpty()
        }
        return AutomationAction(id = id, values = values)
    }

    private fun textComparisonOf(name: String): TextComparison =
        TextComparison.entries.firstOrNull { it.name == name } ?: TextComparison.IS

    private fun numberComparisonOf(name: String): NumberComparison =
        NumberComparison.entries.firstOrNull { it.name == name } ?: NumberComparison.GREATER

    private fun timeComparisonOf(name: String): TimeComparison =
        TimeComparison.entries.firstOrNull { it.name == name } ?: TimeComparison.OLDER_THAN

    private fun ageUnitOf(name: String): AgeUnit =
        AgeUnit.entries.firstOrNull { it.name == name } ?: AgeUnit.DAYS

    /** When a rule last ran and how much it changed, for the side sheet's line. */
    fun lastRun(ruleId: String): LastRun? {
        val stored = preferences.getString(KEY_LAST_RUNS, null) ?: return null
        val all = runCatching { JSONObject(stored) }.getOrNull() ?: return null
        val entry = all.optJSONObject(ruleId) ?: return null
        return LastRun(
            atMillis = entry.optLong("at", 0L),
            changed = entry.optInt("changed", 0),
            refused = entry.optInt("refused", 0),
        )
    }

    fun saveLastRun(ruleId: String, run: LastRun) {
        val stored = preferences.getString(KEY_LAST_RUNS, null)
        val all = runCatching { JSONObject(stored.orEmpty()) }.getOrElse { JSONObject() }
        all.put(
            ruleId,
            JSONObject().put("at", run.atMillis).put("changed", run.changed)
                .put("refused", run.refused),
        )
        preferences.edit().putString(KEY_LAST_RUNS, all.toString()).apply()
    }

    private companion object {
        const val KEY_LAST_RUNS = "last-runs"

        /** The shape of the stored list itself, separate from a rule's own version. */
        const val FORMAT = 2
        const val KEY_FORMAT = "format"
        const val KEY_SCHEMA = "schemaVersion"
        const val KEY_VERSIONS = "rule-versions"

        /** Enough to undo a few changes, not a filing system. */
        const val MAX_VERSIONS = 10

        const val KEY_RULES = "rules"
        const val KEY_COPY_MEMORY = "copy-memory"
    }
}
