package com.engemaa.fileflow.app.automation

import com.engemaa.fileflow.core.automation.ActionIds
import com.engemaa.fileflow.core.automation.AgeUnit
import com.engemaa.fileflow.core.automation.AutomationAction
import com.engemaa.fileflow.core.automation.AutomationRule
import com.engemaa.fileflow.core.automation.AutomationTrigger
import com.engemaa.fileflow.core.automation.Condition
import com.engemaa.fileflow.core.automation.ConditionBlock
import com.engemaa.fileflow.core.automation.DeletionKind
import com.engemaa.fileflow.core.automation.NumberComparison
import com.engemaa.fileflow.core.automation.OnNameTaken
import com.engemaa.fileflow.core.automation.TextComparison
import com.engemaa.fileflow.core.automation.TimeComparison

import org.json.JSONArray
import org.json.JSONObject

/**
 * Rules leaving and entering the app as a file.
 *
 * What leaves is the rules and nothing else: no run records, no copy memory, no
 * paths from this phone beyond the ones a rule already names.
 *
 * What comes in is treated as something from outside. A rule is imported switched
 * off, so nothing acts until he turns it on and saves it; a rule the app cannot
 * read is refused with the reason rather than guessed at; and a file made by a
 * newer version of the app is refused whole, because a rule whose shape this build
 * does not know could otherwise be read as something it is not.
 */
/**
 * Why a file, or one rule in it, did not come in.
 *
 * A reason rather than a sentence: this module has no language, and the import line is shown
 * in the language that is on. [AutomationWords.refusal] turns each of these into words, and
 * its `when` will not compile without an entry, so no language can quietly fall back.
 */
internal sealed interface ImportRefusal {
    /** The file is not JSON in the shape a rule file has. */
    data object NotARuleFile : ImportRefusal

    /** The file was written by a newer build, so its shape is not known here. */
    data object FromNewerBuild : ImportRefusal

    /** The file is a rule file but holds nothing to read. */
    data object NoRules : ImportRefusal

    /** One entry could not be read at all. */
    data class UnreadableRule(val number: Int) : ImportRefusal

    /** One rule's own schema is newer than this build knows. */
    data class RuleFromNewerBuild(val name: String) : ImportRefusal
}

internal object AutomationTransfer {

    /** The version of the file itself, separate from a rule's own schema. */
    const val FORMAT = 1

    data class Exported(val text: String, val rules: Int)

    data class Imported(
        val rules: List<AutomationRule>,
        /** One entry per rule that could not be read, saying why. */
        val refused: List<ImportRefusal>,
    )

    fun export(rules: List<AutomationRule>, appVersion: String): Exported {
        val array = JSONArray()
        rules.forEach { array.put(encode(it)) }
        val whole = JSONObject()
            .put("format", FORMAT)
            .put("appVersion", appVersion)
            .put("rules", array)
        return Exported(whole.toString(2), rules.size)
    }

    fun import(text: String): Imported {
        val whole = runCatching { JSONObject(text) }.getOrNull()
            ?: return Imported(emptyList(), listOf(ImportRefusal.NotARuleFile))
        val format = whole.optInt("format", 0)
        if (format > FORMAT) {
            return Imported(emptyList(), listOf(ImportRefusal.FromNewerBuild))
        }
        val rules = whole.optJSONArray("rules")
            ?: return Imported(emptyList(), listOf(ImportRefusal.NoRules))
        val accepted = mutableListOf<AutomationRule>()
        val refused = mutableListOf<ImportRefusal>()
        (0 until rules.length()).forEach { index ->
            val entry = rules.optJSONObject(index)
            if (entry == null) {
                refused += ImportRefusal.UnreadableRule(index + 1)
                return@forEach
            }
            val rule = runCatching { decode(entry) }.getOrNull()
            if (rule == null) {
                refused += ImportRefusal.UnreadableRule(index + 1)
                return@forEach
            }
            if (rule.schemaVersion > AutomationRule.SCHEMA_VERSION) {
                refused += ImportRefusal.RuleFromNewerBuild(
                    rule.name.ifBlank { "Rule " + (index + 1) },
                )
                return@forEach
            }
            // A rule that arrives switched on would start acting the moment it landed.
            accepted += rule.copy(enabled = false)
        }
        return Imported(accepted, refused)
    }

    /** One rule as the object a file holds, so a saved template uses the same shape. */
    fun ruleToJson(rule: AutomationRule): JSONObject = encode(rule)

    /** The rule an object holds, or null when it cannot be read. */
    fun ruleFromJson(json: JSONObject): AutomationRule? = decode(json)

    private fun encode(rule: AutomationRule): JSONObject = JSONObject().apply {
        put("id", rule.id)
        put("name", rule.name)
        put("enabled", rule.enabled)
        if (rule.needsDryRun) put("needsDryRun", true)
        put("folders", JSONArray(rule.folders))
        put("includeSubfolders", rule.includeSubfolders)
        put("warnBeforePermanentDelete", rule.warnBeforePermanentDelete)
        put("copyOnce", rule.copyOnce)
        put("onNameTaken", rule.onNameTaken.name)
        put("schemaVersion", rule.schemaVersion)
        put("trigger", trigger(rule.trigger))
        put("blocks", JSONArray().apply { rule.blocks.forEach { put(block(it)) } })
        put("actions", JSONArray().apply { rule.actions.forEach { put(action(it)) } })
    }

    private fun trigger(trigger: AutomationTrigger): JSONObject = JSONObject().apply {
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

    private fun block(block: ConditionBlock): JSONObject = JSONObject().apply {
        put("negate", block.negate)
        put("conditions", JSONArray().apply { block.conditions.forEach { put(condition(it)) } })
    }

    private fun condition(condition: Condition): JSONObject = JSONObject().apply {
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

    private fun action(action: AutomationAction): JSONObject = JSONObject().apply {
        put("id", action.id)
        put("values", JSONObject().apply { action.values.forEach { (key, value) -> put(key, value) } })
    }

    private fun decode(json: JSONObject): AutomationRule? {
        val id = json.optString("id").takeIf { it.isNotEmpty() } ?: return null
        val folders = json.optJSONArray("folders")?.let { array ->
            (0 until array.length()).mapNotNull { array.optString(it).takeIf { path -> path.isNotEmpty() } }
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
            id = id,
            name = json.optString("name"),
            enabled = json.optBoolean("enabled", false),
            needsDryRun = json.optBoolean("needsDryRun", false),
            folders = folders,
            includeSubfolders = json.optBoolean("includeSubfolders", true),
            blocks = blocks,
            actions = actions,
            trigger = decodeTrigger(json.optJSONObject("trigger")),
            warnBeforePermanentDelete = json.optBoolean("warnBeforePermanentDelete", true),
            copyOnce = json.optBoolean("copyOnce", true),
            onNameTaken = OnNameTaken.entries
                .firstOrNull { it.name == json.optString("onNameTaken") }
                ?: OnNameTaken.REFUSE,
            schemaVersion = json.optInt("schemaVersion", AutomationRule.SCHEMA_VERSION),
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
        "name" -> Condition.Name(text(json), json.optString("text"))
        "extension" -> Condition.Extension(text(json), json.optString("text"))
        "folderPath" -> Condition.FolderPath(text(json), json.optString("text"))
        "size" -> Condition.Size(number(json), json.optLong("bytes", 0L))
        "modified" -> Condition.Modified(time(json), json.optInt("amount", 0), unit(json))
        "hash" -> Condition.Hash(json.optString("value"))
        "deletion" -> Condition.Deletion(
            kind = if (json.optString("deletion") == DeletionKind.PERMANENT.name) {
                DeletionKind.PERMANENT
            } else {
                DeletionKind.IN_BIN
            },
            olderThan = json.optInt("amount", -1).takeIf { it >= 0 },
            unit = unit(json),
        )
        else -> null
    }

    private fun decodeAction(json: JSONObject): AutomationAction? {
        val id = json.optString("id").takeIf { it.isNotEmpty() } ?: return null
        val values = mutableMapOf<String, String>()
        json.optJSONObject("values")?.keys()?.forEach { key ->
            values[key] = json.optJSONObject("values")?.optString(key).orEmpty()
        }
        return AutomationAction(id = id, values = values)
    }

    private fun text(json: JSONObject) =
        TextComparison.entries.firstOrNull { it.name == json.optString("comparison") }
            ?: TextComparison.IS

    private fun number(json: JSONObject) =
        NumberComparison.entries.firstOrNull { it.name == json.optString("comparison") }
            ?: NumberComparison.GREATER

    private fun time(json: JSONObject) =
        TimeComparison.entries.firstOrNull { it.name == json.optString("comparison") }
            ?: TimeComparison.OLDER_THAN

    private fun unit(json: JSONObject) =
        AgeUnit.entries.firstOrNull { it.name == json.optString("unit") } ?: AgeUnit.DAYS
}
