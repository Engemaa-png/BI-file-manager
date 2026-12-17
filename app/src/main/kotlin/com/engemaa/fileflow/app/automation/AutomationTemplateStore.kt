package com.engemaa.fileflow.app.automation

import android.content.Context
import com.engemaa.fileflow.core.automation.AutomationRule
import org.json.JSONArray
import org.json.JSONObject
import com.engemaa.fileflow.app.read

/**
 * A template he saved himself: one of his rules kept as a starting point.
 *
 * It is a template and not a rule, so it lives beside the rules rather than among
 * them: using one opens the builder with a copy that is switched off, and nothing
 * he saved as an example can act on his files by itself.
 */
data class SavedTemplate(
    val id: String,
    val name: String,
    val summary: String,
    val savedAtMillis: Long,
    val rule: AutomationRule,
)

/**
 * One template that came from a repository, as it was when it was imported.
 *
 * Kept so the next look at that repository can say what he already has, and whether the
 * repository has moved on since: a template that changes without a word is a rule that
 * changes without a word.
 */
data class ImportedTemplate(
    val repository: String,
    val templateId: String,
    val version: Int,
    val name: String,
    val importedAtMillis: Long,
)

/** The rule a saved template opens: a fresh one, switched off, named after the template. */
fun SavedTemplate.toRule(): AutomationRule = rule.copy(
    id = java.util.UUID.randomUUID().toString(),
    name = name,
    enabled = false,
)

/**
 * Where the saved templates live.
 *
 * The same shape as the rule store: one JSON array in the app's own preferences,
 * written whole on every change, and a template that cannot be read back is dropped
 * rather than guessed at. A template holds the rule encoded by [AutomationTransfer],
 * so a template and an exported rule are read by the same code.
 */
class AutomationTemplateStore(context: Context) {

    private val preferences = context.applicationContext
        .getSharedPreferences("automation-templates", Context.MODE_PRIVATE)

    fun read(): List<SavedTemplate> {
        val stored = preferences.getString(KEY_TEMPLATES, null) ?: return emptyList()
        val whole = runCatching { JSONObject(stored) }.getOrNull() ?: return emptyList()
        val list = whole.optJSONArray(KEY_TEMPLATES) ?: return emptyList()
        return (0 until list.length()).mapNotNull { index ->
            val entry = list.optJSONObject(index) ?: return@mapNotNull null
            val rule = entry.optJSONObject("rule")
                ?.let { runCatching { AutomationTransfer.ruleFromJson(it) }.getOrNull() }
                ?: return@mapNotNull null
            SavedTemplate(
                id = entry.optString("id"),
                name = entry.optString("name"),
                summary = entry.optString("summary"),
                savedAtMillis = entry.optLong("savedAt", 0L),
                rule = rule,
            )
        }
    }

    /** Adds a template, or replaces the one that holds the same id. */
    fun save(template: SavedTemplate) {
        write(read().filterNot { it.id == template.id } + template)
    }

    fun delete(id: String) {
        write(read().filterNot { it.id == id })
    }

    /** The repository templates he has imported, newest first. */
    fun imported(): List<ImportedTemplate> {
        val stored = preferences.getString(KEY_IMPORTED, null) ?: return emptyList()
        val array = runCatching { org.json.JSONArray(stored) }.getOrNull() ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            val entry = array.optJSONObject(index) ?: return@mapNotNull null
            val repository = entry.optString("repository")
            val id = entry.optString("templateId")
            if (repository.isEmpty() || id.isEmpty()) return@mapNotNull null
            ImportedTemplate(
                repository = repository,
                templateId = id,
                version = entry.optInt("version", 0),
                name = entry.optString("name"),
                importedAtMillis = entry.optLong("at", 0L),
            )
        }
    }

    /** Remembers that a template came from [repository], replacing what was known of it. */
    fun rememberImport(record: ImportedTemplate) {
        val kept = imported().filterNot {
            it.repository.equals(record.repository, ignoreCase = true) && it.templateId == record.templateId
        }
        val array = org.json.JSONArray()
        (listOf(record) + kept).forEach { entry ->
            array.put(
                JSONObject()
                    .put("repository", entry.repository)
                    .put("templateId", entry.templateId)
                    .put("version", entry.version)
                    .put("name", entry.name)
                    .put("at", entry.importedAtMillis),
            )
        }
        preferences.edit().putString(KEY_IMPORTED, array.toString()).apply()
    }

    /** The templates repository he last read, so the field is not empty next time. */
    fun repositoryUrl(): String = preferences.getString(KEY_REPOSITORY, "").orEmpty()

    fun rememberRepository(url: String) {
        preferences.edit().putString(KEY_REPOSITORY, url).apply()
    }

    private fun write(templates: List<SavedTemplate>) {
        val array = JSONArray()
        templates.forEach { template ->
            array.put(
                JSONObject()
                    .put("id", template.id)
                    .put("name", template.name)
                    .put("summary", template.summary)
                    .put("savedAt", template.savedAtMillis)
                    .put("rule", AutomationTransfer.ruleToJson(template.rule)),
            )
        }
        val whole = JSONObject().put(KEY_FORMAT, FORMAT).put(KEY_TEMPLATES, array)
        preferences.edit().putString(KEY_TEMPLATES, whole.toString()).apply()
    }

    private companion object {
        const val KEY_TEMPLATES = "templates"
        const val KEY_REPOSITORY = "repository"
        const val KEY_IMPORTED = "imported"
        const val KEY_FORMAT = "format"
        const val FORMAT = 1
    }
}

/** Records that a template came from a repository, so the next look can compare versions. */
internal fun storeImport(
    store: AutomationTemplateStore,
    repository: String,
    entry: TemplateManifest.Entry,
) {
    store.rememberImport(
        ImportedTemplate(
            repository = repository,
            templateId = entry.id,
            version = entry.version,
            name = entry.name,
            importedAtMillis = System.currentTimeMillis(),
        ),
    )
}
