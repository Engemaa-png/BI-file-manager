package com.engemaa.fileflow.core.automation

/**
 * Walking the folders a rule watches, and what the walk refuses to do.
 *
 * A rule is written against readable folders, so the walk is a walk of real
 * folders. It is bounded on purpose: a depth limit and a file limit, so a rule
 * pointed at a folder with a hundred thousand files cannot make the app sit there
 * for a minute deciding what to do. When a limit is reached the result says so,
 * and the screen shows it, rather than pretending the folder was smaller than it
 * is.
 *
 * The listing is behind [FolderSource] so the walk can be tested without a
 * filesystem, and so a later source (a provider, a remote folder) can be walked
 * with the same rules.
 */
interface FolderSource {

    /**
     * The files and folders directly inside [folder].
     *
     * A folder that cannot be read throws rather than answering with an empty
     * list: "there is nothing in here" and "I was not allowed to look" are
     * different answers, and only one of them means the rule found nothing.
     */
    fun list(folder: String): List<AutomationFile>
}

data class ScanLimits(
    val maxDepth: Int = DEFAULT_MAX_DEPTH,
    val maxFiles: Int = DEFAULT_MAX_FILES,
) {
    companion object {
        /** Deep enough for any ordinary folder tree. */
        const val DEFAULT_MAX_DEPTH = 8
        const val DEFAULT_MAX_FILES = 5000
    }
}

data class ScanResult(
    val files: List<AutomationFile>,
    val truncated: Boolean,
    val foldersVisited: Int,
    /** Folders the walk was not allowed to look inside. */
    val unreadable: List<String> = emptyList(),
)

object AutomationScan {

    /**
     * Every file a rule could act on, before its conditions are asked.
     *
     * Folders themselves are not returned: a rule acts on files, and acting on a
     * folder would mean deciding what happens to everything inside it, which is a
     * different feature with a different confirmation.
     */
    fun collect(
        rule: AutomationRule,
        source: FolderSource,
        limits: ScanLimits = ScanLimits(),
    ): ScanResult {
        val files = mutableListOf<AutomationFile>()
        // A rule may watch a folder and one of its own subfolders, and the walk
        // would then reach the same file twice. Acting on a file twice is not a
        // smaller version of acting on it once: a rename would fail the second
        // time and a copy would be refused as a repeat. Each file is listed once.
        val seen = mutableSetOf<String>()
        val unreadable = mutableListOf<String>()
        var visited = 0
        var truncated = false

        fun walk(folder: String, depth: Int) {
            if (truncated) return
            visited++
            val entries = try {
                source.list(folder)
            } catch (error: Exception) {
                // A folder that cannot be read is skipped, and named: the run reports
                // what it could not look at instead of failing whole, and nothing
                // claims the folder was empty.
                unreadable += folder
                return
            }
            entries.forEach { entry ->
                if (truncated) return@forEach
                if (entry.isDirectory) {
                    if (rule.includeSubfolders && depth < limits.maxDepth) {
                        walk(entry.folderPath + "/" + entry.name, depth + 1)
                    }
                } else {
                    if (files.size >= limits.maxFiles) {
                        truncated = true
                        return@forEach
                    }
                    if (AutomationMatcher.isInScope(rule, entry) && seen.add(entry.id)) {
                        files += entry
                    }
                }
            }
        }

        rule.folders.map { AutomationMatcher.normalise(it) }
            .filter { it.isNotEmpty() }
            .distinct()
            .forEach { folder -> walk(folder, 0) }

        return ScanResult(
            files = files,
            truncated = truncated,
            foldersVisited = visited,
            unreadable = unreadable,
        )
    }

    /**
     * Whether the folders hold more than [threshold] files, stopping as soon as it knows.
     *
     * Counting every file in a folder of a hundred thousand to answer "is it over five
     * hundred" would be work for no answer, so the walk is given a limit one past the
     * threshold: the moment it passes it, the answer is yes.
     */
    fun moreThan(rule: AutomationRule, source: FolderSource, threshold: Int): Boolean {
        val wanted = threshold.coerceAtLeast(1)
        val scan = collect(rule, source, ScanLimits(maxFiles = wanted + 1))
        return scan.files.size > wanted
    }

    /** The files a rule would act on now: the walk, then its conditions. */
    fun matching(
        rule: AutomationRule,
        source: FolderSource,
        limits: ScanLimits = ScanLimits(),
        now: java.time.Instant = java.time.Instant.now(),
        hashOf: ((AutomationFile) -> String?)? = null,
    ): Pair<ScanResult, List<AutomationFile>> {
        val scan = collect(rule, source, limits)
        val files = if (hashOf == null) {
            scan.files
        } else {
            AutomationHashes.fill(rule, scan.files, now, hashOf)
        }
        return scan to files.filter { AutomationMatcher.matches(rule, it, now) }
    }
}
