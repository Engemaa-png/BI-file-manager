package com.engemaa.fileflow.core.automation

/**
 * Stops a copy rule from feeding itself.
 *
 * A copy that lands inside a folder the same rule watches is picked up on the
 * next run, copied again, and the run after that copies both copies. The guard
 * is checked twice: the builder refuses to save a rule that would do it, and the
 * run checks again before each copy, because a folder can be picked or renamed
 * between the two. When the run refuses, it says so in the result instead of
 * copying quietly.
 */
object AutomationCopyGuard {

    /** Why a copy would loop, or null when it is safe. */
    fun problem(rule: AutomationRule, destination: String): RuleProblem? {
        val target = AutomationMatcher.normalise(destination)
        if (target.isEmpty()) {
            return RuleProblem.BadAction(
                ActionIds.COPY_TO,
                ActionProblem.FieldEmpty(ActionIds.DESTINATION),
            )
        }
        if (!target.startsWith("/")) {
            return RuleProblem.BadAction(
                ActionIds.COPY_TO,
                ActionProblem.NotAFullPath(ActionIds.DESTINATION),
            )
        }
        val looping = rule.folders
            .map { AutomationMatcher.normalise(it) }
            .firstOrNull { watched ->
                watched.isNotEmpty() && (target == watched || target.startsWith(watched + "/"))
            }
        return if (looping == null) null else RuleProblem.CopyIntoWatchedFolder(looping)
    }

    /**
     * The copy-once check.
     *
     * When the rule says a file may be copied only once, a file whose hash this
     * rule has already copied is not copied again. It is a guard: the run skips
     * that file and says so in its result. Nothing is added to the rule's
     * actions, and no file is touched to make the memory work.
     */
    fun alreadyCopied(rule: AutomationRule, hash: String?, memory: CopyMemory): String? {
        if (!rule.copyOnce || hash == null) return null
        return if (memory.hasCopied(rule.id, hash)) {
            "This rule already copied this file, and it is set to copy each file once."
        } else {
            null
        }
    }

    /** The same check for a whole rule, so the builder can refuse to save it. */
    fun problems(rule: AutomationRule): List<RuleProblem> = rule.actions.mapNotNull { action ->
        if (action.id == ActionIds.COPY_TO) {
            problem(rule, action.value(ActionIds.DESTINATION))
        } else {
            null
        }
    }
}
