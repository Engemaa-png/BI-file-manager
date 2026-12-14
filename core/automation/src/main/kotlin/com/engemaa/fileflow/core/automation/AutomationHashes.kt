package com.engemaa.fileflow.core.automation

/**
 * Filling in the content hash only for the files a rule would otherwise act on.
 *
 * Hashing is the one condition that costs as much as reading the file, so doing it
 * for every file in a folder would turn a cheap rule into a slow one. Instead, each
 * file is hashed only when the rest of a block already holds without the hash: the
 * cheap conditions filter first, and the contents decide only for what is left.
 *
 * The matcher is unchanged and still pure. This runs before it, on the files the
 * walk produced, and hands back the same files with [AutomationFile.contentHash]
 * filled in where it was needed.
 */
object AutomationHashes {

    /** Whether this rule asks about contents at all. */
    fun needed(rule: AutomationRule): Boolean =
        rule.blocks.any { block -> block.conditions.any { it.needsContents } }

    /**
     * The files with hashes filled in where a block would otherwise hold.
     *
     * [hashOf] returns null for a file that cannot be read, which leaves the hash
     * condition unsatisfied rather than guessing.
     */
    fun fill(
        rule: AutomationRule,
        files: List<AutomationFile>,
        now: java.time.Instant = java.time.Instant.now(),
        hashOf: (AutomationFile) -> String?,
    ): List<AutomationFile> {
        if (!needed(rule)) return files
        val known = mutableMapOf<String, String?>()
        return files.map { file ->
            val worthHashing = rule.blocks.any { block ->
                // A block that is nothing but contents leaves nothing to filter on, so
                // every file is a candidate: there is no cheaper way to decide it.
                block.withoutHashes()?.holdsFor(file, now) ?: true
            }
            if (!worthHashing) {
                file
            } else {
                val hash = known.getOrPut(file.id) { hashOf(file) }
                file.copy(contentHash = hash)
            }
        }
    }

    /** The block with the contents conditions taken out, or null when nothing is left. */
    private fun ConditionBlock.withoutHashes(): ConditionBlock? {
        val rest = conditions.filterNot { it.needsContents }
        return if (rest.isEmpty()) null else copy(conditions = rest)
    }
}
