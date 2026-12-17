package com.engemaa.fileflow.app.automation

import com.engemaa.fileflow.core.automation.AutomationCapabilities
import com.engemaa.fileflow.core.automation.AutomationRule
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject
import com.engemaa.fileflow.app.read

/**
 * Reading a templates repository over the network.
 *
 * What comes back is treated as something from outside: it is only ever text, it is
 * capped in size, and it is read by [TemplateManifest] and [AutomationTransfer] before
 * anything is offered to him. Nothing here runs, and nothing here touches his files.
 */
internal object TemplateRepositoryClient {

    /** A template file is a few kilobytes; anything near this is not one. */
    const val MAX_BYTES = 512 * 1024

    /** Plain words for what went wrong, because a stack trace is not an answer. */
    data class Fetched(val text: String? = null, val problem: String? = null)

    suspend fun fetch(url: String): Fetched = kotlinx.coroutines.withContext(
        kotlinx.coroutines.Dispatchers.IO,
    ) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("Accept", "application/json, text/plain")
                setRequestProperty("User-Agent", "Catfe")
            }
            val code = connection.responseCode
            if (code == 404) {
                return@withContext Fetched(
                    problem = "Nothing is at that address. Check the repository name, and that " +
                        "the repository is public.",
                )
            }
            if (code != 200) {
                return@withContext Fetched(problem = "The repository answered " + code + ".")
            }
            val text = connection.inputStream.use { input ->
                val buffer = ByteArray(16 * 1024)
                val whole = java.io.ByteArrayOutputStream()
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    whole.write(buffer, 0, read)
                    if (whole.size() > MAX_BYTES) {
                        return@use null
                    }
                }
                whole.toString("UTF-8")
            }
            if (text == null) {
                Fetched(problem = "That file is larger than " + (MAX_BYTES / 1024) + " KB, so it is not a template file.")
            } else {
                Fetched(text = text)
            }
        } catch (error: Exception) {
            Fetched(
                problem = "The repository could not be reached: " +
                    (error.message ?: error.javaClass.simpleName),
            )
        } finally {
            connection?.disconnect()
        }
    }
}

/**
 * The manifest a templates repository holds at its root.
 *
 * The manifest is a list, and a bad entry in it costs that entry and nothing else: one
 * template written for a newer Catfe does not hide the rest. A manifest the app cannot
 * read at all is refused whole, with the reason.
 */
internal object TemplateManifest {

    /** The version of the manifest itself, separate from a rule's own schema. */
    const val FORMAT = 1

    data class Entry(
        val id: String,
        val name: String,
        val summary: String,
        val category: String,
        val version: Int,
        /** The file in the repository that holds the rule. */
        val file: String,
        val schemaVersion: Int,
        val minAppVersion: String,
        /** The capabilities the template says it needs, if it says. */
        val requires: List<String> = emptyList(),
    )

    data class Read(
        val entries: List<Entry> = emptyList(),
        /** One line per entry that could not be used. */
        val refused: List<String> = emptyList(),
        /** Set when the whole manifest is unusable. */
        val whole: String? = null,
    )

    fun read(text: String): Read {
        val whole = runCatching { JSONObject(text) }.getOrNull()
            ?: return Read(whole = "That is not a Catfe template manifest.")
        val format = whole.optInt("format", 0)
        if (format <= 0) {
            return Read(whole = "That manifest does not say which format it is, so it cannot be read.")
        }
        if (format > FORMAT) {
            return Read(
                whole = "That repository was made for a newer Catfe. Update the app first; " +
                    "nothing was read.",
            )
        }
        val list = whole.optJSONArray("templates")
            ?: return Read(whole = "That manifest lists no templates.")
        val entries = mutableListOf<Entry>()
        val refused = mutableListOf<String>()
        (0 until list.length()).forEach { index ->
            val entry = list.optJSONObject(index)
            if (entry == null) {
                refused += "Template " + (index + 1) + " is not readable."
                return@forEach
            }
            val name = entry.optString("name").trim()
            val label = if (name.isEmpty()) "Template " + (index + 1) else name
            val file = entry.optString("file").trim()
            if (entry.optString("id").isBlank() || name.isEmpty() || file.isEmpty()) {
                refused += label + " has no id, name or file."
                return@forEach
            }
            // A file path that leaves the repository is not a template file.
            if (file.startsWith("/") || file.split('/').any { it == ".." || it == "." || it.isEmpty() }) {
                refused += label + " points at a file outside the repository."
                return@forEach
            }
            val schema = entry.optInt("schemaVersion", 0)
            if (schema <= 0) {
                refused += label + " does not say which rule shape it uses, so it cannot be read."
                return@forEach
            }
            if (schema > AutomationRule.SCHEMA_VERSION) {
                refused += label + " was made for a newer Catfe. Update the app first."
                return@forEach
            }
            if (schema < AutomationRule.SCHEMA_VERSION) {
                refused += label + " uses an older rule shape (version " + schema + "), which this " +
                    "build cannot read as it stands."
                return@forEach
            }
            // A template may say which capabilities it needs. One this build does not have
            // would import as a rule that quietly does less than the template says.
            val requires = entry.optJSONArray("requires")?.let { list ->
                (0 until list.length()).mapNotNull { index ->
                    list.optString(index).takeIf { id -> id.isNotBlank() }
                }
            }.orEmpty()
            val lacking = AutomationCapabilities.missing(requires)
            if (lacking.isNotEmpty()) {
                refused += label + " needs " + lacking.joinToString(", ") +
                    ", which this build does not have. Update the app first."
                return@forEach
            }
            entries += Entry(
                id = entry.optString("id").trim(),
                name = name,
                summary = entry.optString("summary").trim(),
                category = entry.optString("category").trim().ifEmpty { "Other" },
                version = entry.optInt("version", 1),
                file = file,
                schemaVersion = schema,
                minAppVersion = entry.optString("minAppVersion").trim(),
                requires = requires,
            )
        }
        return Read(entries = entries, refused = refused)
    }
}
