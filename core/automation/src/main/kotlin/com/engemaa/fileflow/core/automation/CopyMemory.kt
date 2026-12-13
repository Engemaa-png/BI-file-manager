package com.engemaa.fileflow.core.automation

/**
 * What a rule has already copied, so a copy-once rule does not copy it twice.
 *
 * Only hashes are kept, one line per file, and only for rules that ask for it.
 * The list is capped: past the cap the oldest entries go, so the memory cannot
 * grow without end on a phone. Losing an entry costs one repeated copy, which is
 * the harmless direction to fail in; the other direction would be a file that is
 * never copied again because a hash was kept forever.
 */
data class CopyMemory(
    val entries: Map<String, List<String>> = emptyMap(),
) {

    fun hasCopied(ruleId: String, hash: String): Boolean =
        entries[ruleId]?.contains(hash) == true

    fun record(ruleId: String, hash: String): CopyMemory {
        val existing = entries[ruleId].orEmpty()
        if (existing.contains(hash)) return this
        val updated = (existing + hash).takeLast(MAX_PER_RULE)
        return copy(entries = entries + (ruleId to updated))
    }

    fun forget(ruleId: String): CopyMemory = copy(entries = entries - ruleId)

    companion object {
        /** Enough for a year of ordinary copying, and small on disk. */
        const val MAX_PER_RULE = 5000
    }
}
