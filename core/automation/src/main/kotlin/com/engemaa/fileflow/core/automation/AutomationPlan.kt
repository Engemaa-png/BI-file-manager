package com.engemaa.fileflow.core.automation

import java.time.Instant

/**
 * What a rule would do, decided without doing any of it.
 *
 * The document's shape: a rule becomes a plan, the plan is what he approves, and the executor
 * runs the plan and nothing else. That is the only way the promise of a preview can be true -
 * if the runner could decide something of its own on the way, the preview would be a different
 * program from the one that runs.
 *
 * The plan is made from a list of files rather than from the device, so a test, the "test
 * data" button and a real run all go through this one path and cannot disagree.
 */
data class PlannedStep(
    /** What would happen, by its action id. */
    val action: String,
    /** To which file. */
    val file: AutomationFile,
    /** Where it would land, for a move, a copy or a rename. Null when it stays where it is. */
    val to: String? = null,
    /** Why it was picked, in the words the screen shows on the row. */
    val reason: String = "",
)

/**
 * Which files of a set a rule keeps, and which it leaves alone.
 *
 * This is the "keep the newest APK" and "one of each duplicate" the design asks for, and it is
 * a planning concern rather than a condition: the conditions decide what the rule is about, and
 * the group decides how many of each thing it acts on.
 */
sealed interface Grouping {

    /** By content, which is what makes a duplicate finder. Files with no hash are kept. */
    data object ByHash : Grouping

    /** By the name before a separator: photo-1.jpg and photo-2.jpg are one set. */
    data class ByNameBefore(val separator: String) : Grouping
}

/** Which member of a set is kept. */
enum class Keep { OLDEST, NEWEST }

/** A set's worth of files, and how many of them survive. */
data class GroupRule(
    val grouping: Grouping,
    val keep: Keep = Keep.OLDEST,
    /** How many of each set to keep. One, unless he says otherwise. */
    val howMany: Int = 1,
)

/** A file a group rule left alone, with the words for why. */
data class SetAside(val file: AutomationFile, val reason: String)

data class AutomationPlan(
    val ruleId: String,
    val steps: List<PlannedStep> = emptyList(),
    /** Files the rule looked at and left alone, so a preview can say how many it did not take. */
    val leftAlone: Int = 0,
    /**
     * Files a group rule set aside, each with its reason.
     *
     * They are listed rather than only counted: a plan that quietly drops files is a plan that
     * cannot be approved honestly, and "kept the newest, set these two aside as older copies"
     * is the sentence he needs to see.
     */
    val setAside: List<SetAside> = emptyList(),
    /** Whether a limit cut the list short, which the screen has to say rather than hide. */
    val truncated: Boolean = false,
    /**
     * Places two steps would land on at once.
     *
     * A name collision is not a reason to refuse the whole rule: it is a line he has to see
     * before approving, because the second file would otherwise take the first one's name.
     */
    val collisions: List<String> = emptyList(),
) {
    /** How many files the plan touches. */
    val files: Int get() = steps.map { it.file.id }.distinct().size

    /** How much it would move or remove, which is the number a preview leads with. */
    val bytes: Long get() = steps.map { it.file }.distinctBy { it.id }.sumOf { it.size }

    val isEmpty: Boolean get() = steps.isEmpty()
}

object AutomationPlanner {

    /** The most files one plan may touch. A rule that would take more asks first. */
    const val DEFAULT_LIMIT = 500

    /**
     * The plan for [rule] over [files].
     *
     * The conditions are the matcher's, unchanged: a preview that decided differently from the
     * run would be worse than no preview. What is added here is the destination - where a move,
     * a copy or a rename would put the file - and the collisions that would come of it.
     */
    fun plan(
        rule: AutomationRule,
        files: List<AutomationFile>,
        now: Instant = Instant.now(),
        limit: Int = DEFAULT_LIMIT,
    ): AutomationPlan {
        val matched = AutomationMatcher.matching(rule, files, now)
        val grouped = rule.grouping?.let { grouped(it, matched) }
        val kept = grouped?.first ?: matched
        val setAside = grouped?.second.orEmpty()
        val taken = kept.take(limit.coerceAtLeast(1))
        val steps = mutableListOf<PlannedStep>()
        val landings = mutableMapOf<String, Int>()
        taken.forEach { file ->
            rule.actions.forEach { action ->
                val to = destination(rule, action, file)
                if (to != null) landings[to] = (landings[to] ?: 0) + 1
                steps += PlannedStep(action = action.id, file = file, to = to)
            }
        }
        return AutomationPlan(
            ruleId = rule.id,
            steps = steps,
            leftAlone = files.size - kept.size,
            setAside = setAside,
            truncated = matched.size > taken.size,
            collisions = landings.filterValues { count -> count > 1 }.keys.sorted(),
        )
    }

    /**
     * The files a group rule keeps, and the ones it sets aside with their reasons.
     *
     * A file that cannot be grouped - no hash, or no separator in its name - is kept: the rule
     * cannot show that it is one of a set, and setting aside a file on a guess is exactly what
     * this must not do. A set no bigger than what is kept is left entirely alone.
     */
    fun grouped(
        rule: GroupRule,
        matched: List<AutomationFile>,
    ): Pair<List<AutomationFile>, List<SetAside>> {
        val keep = rule.howMany.coerceAtLeast(1)
        val keyed = matched.groupBy { file -> keyOf(rule.grouping, file) }
        val kept = mutableListOf<AutomationFile>()
        val setAside = mutableListOf<SetAside>()
        keyed.forEach { (key, set) ->
            if (key == null || set.size <= keep) {
                kept += set
                return@forEach
            }
            val ordered = set.sortedBy { it.modifiedAt ?: Long.MIN_VALUE }
            val survivors = if (rule.keep == Keep.OLDEST) {
                ordered.take(keep)
            } else {
                ordered.takeLast(keep)
            }
            kept += survivors
            set.filterNot { it.id in survivors.map { kept -> kept.id } }.forEach { file ->
                setAside += SetAside(
                    file = file,
                    reason = when (rule.keep) {
                        Keep.OLDEST -> "set aside: another file in its group is older"
                        Keep.NEWEST -> "set aside: another file in its group is newer"
                    },
                )
            }
        }
        // The plan walks files in the order the matcher gave them, so a preview's rows do not
        // jump around because of the grouping.
        val order = matched.map { it.id }
        return kept.sortedBy { order.indexOf(it.id) } to setAside
    }

    /** What a file is grouped by, or null when it cannot be grouped at all. */
    private fun keyOf(grouping: Grouping, file: AutomationFile): String? = when (grouping) {
        Grouping.ByHash -> file.contentHash?.takeIf { it.isNotBlank() }
        is Grouping.ByNameBefore -> {
            val at = file.name.indexOf(grouping.separator)
            if (at <= 0) null else file.name.substring(0, at)
        }
    }

    /**
     * Where an action would put a file, or null when the file stays where it is.
     *
     * Only the three actions that name a place are answered here. A tag, a favourite or a
     * notification does not move anything, and saying where it "would land" would be noise on
     * every row of a preview.
     */
    private fun destination(
        rule: AutomationRule,
        action: AutomationAction,
        file: AutomationFile,
    ): String? = when (action.id) {
        ActionIds.MOVE_TO, ActionIds.COPY_TO -> {
            val folder = action.value(ActionIds.DESTINATION).trimEnd('/')
            if (folder.isEmpty()) null else folder + "/" + file.name
        }
        // A rename's new name comes from the pattern engine, which needs the file's own text
        // for some of its blocks. That is a read per file, so the preview of a rename shows
        // the count now and the names when the rename preview is built - rather than a plan
        // that reads every file to draw a row.
        ActionIds.RENAME -> null
        else -> null
    }
}
