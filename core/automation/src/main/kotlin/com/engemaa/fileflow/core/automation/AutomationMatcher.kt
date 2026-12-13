package com.engemaa.fileflow.core.automation

import java.time.Instant

/**
 * Whether a file is something a rule acts on.
 *
 * Three questions, in order, and a file has to pass all of them: it is inside
 * one of the rule's folders (and in a subfolder only when the rule says so), at
 * least one block holds, and the rule has something to do. A rule with no blocks
 * matches nothing rather than everything: an empty rule that deleted a folder's
 * contents would be the worst possible reading of a half-written rule.
 */
object AutomationMatcher {

    fun matches(rule: AutomationRule, file: AutomationFile, now: Instant = Instant.now()): Boolean {
        if (!isInScope(rule, file)) return false
        if (rule.blocks.isEmpty()) return false
        if (rule.actions.isEmpty()) return false
        return rule.blocks.any { block -> block.holdsFor(file, now) }
    }

    /** The files a rule would act on, in the order they were given. */
    fun matching(
        rule: AutomationRule,
        files: List<AutomationFile>,
        now: Instant = Instant.now(),
    ): List<AutomationFile> = files.filter { matches(rule, it, now) }

    /** Inside a watched folder, and in a subfolder only when the rule allows it. */
    fun isInScope(rule: AutomationRule, file: AutomationFile): Boolean {
        val folder = normalise(file.folderPath)
        return rule.folders.any { watched ->
            val root = normalise(watched)
            when {
                root.isEmpty() -> false
                folder == root -> true
                rule.includeSubfolders -> folder.startsWith(root + "/")
                else -> false
            }
        }
    }

    /** One path shape for every comparison: no trailing slash, no doubled slash. */
    fun normalise(path: String): String {
        var trimmed = path.trim().replace('\\', '/')
        while (trimmed.contains("//")) trimmed = trimmed.replace("//", "/")
        while (trimmed.length > 1 && trimmed.endsWith("/")) trimmed = trimmed.dropLast(1)
        return trimmed
    }
}

/** Conditions joined by AND, then the block's own NOT. */
internal fun ConditionBlock.holdsFor(file: AutomationFile, now: Instant): Boolean {
    if (conditions.isEmpty()) return false
    val allHold = conditions.all { it.holdsFor(file, now) }
    return if (negate) !allHold else allHold
}
