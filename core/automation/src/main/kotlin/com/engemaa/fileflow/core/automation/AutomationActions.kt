package com.engemaa.fileflow.core.automation

/**
 * What a rule does, as data rather than as a closed list of classes.
 *
 * He wants automations to be able to grow, so an action is an id plus its values
 * and the shape of it lives in [ActionRegistry]. Adding an action is a new entry
 * there: the builder asks the registry what fields to draw and what to check, so
 * a new action needs no change to the screen. Nothing here knows what a
 * notification is or how a report is written; the run decides that.
 *
 * None of it carries words. A spec says which fields it has and what is wrong with
 * a value; the app says what those are called and puts a problem into the phone's
 * language, because core has no resources and one language would be a guess.
 */
data class AutomationAction(
    val id: String,
    val values: Map<String, String> = emptyMap(),
) {
    fun value(key: String): String = values[key].orEmpty()
}

/** The action ids the app ships with. */
object ActionIds {
    const val MOVE_TO_BIN = "moveToBin"
    const val DELETE = "delete"
    const val RENAME = "rename"
    const val COPY_TO = "copyTo"
    const val MOVE_TO = "moveTo"
    const val ADD_TAG = "addTag"
    const val ADD_TO_FAVOURITES = "addToFavourites"
    const val ADD_TO_COLLECTION = "addToCollection"
    const val COMPRESS = "compress"
    const val EXTRACT = "extract"
    const val NOTIFY = "notify"
    const val REPORT = "report"
    const val REINDEX_GROUP = "reindexGroup"

    const val DESTINATION = "destination"
    const val PATTERN = "pattern"
    const val FOLDER = "folder"
    const val NAME = "name"
    const val TITLE = "title"
    const val MESSAGE = "message"
    const val TAG = "tag"
    const val COLLECTION = "collection"
    const val INDEX_GROUP = "indexGroup"
}

/** What kind of control a field gets in the builder. */
enum class ActionFieldKind {
    TEXT,
    NUMBER,
    FOLDER,
    PATTERN,
    CHOICE,
    /** A pick from the index groups that exist on this phone. */
    INDEX_GROUP,
}

/**
 * One choice of a [ActionFieldKind.CHOICE] field.
 *
 * The label is an id rather than a word for the same reason the field's own label is:
 * the app maps it to the phone's language. No action ships choices yet.
 */
data class ActionFieldChoice(val value: String, val labelId: String)

/** One field an action declares, so the builder can draw it without knowing it. */
data class ActionField(
    val key: String,
    val kind: ActionFieldKind = ActionFieldKind.TEXT,
    val default: String = "",
    val choices: List<ActionFieldChoice> = emptyList(),
)

/** Everything the builder needs to offer one action and to check it. */
data class ActionSpec(
    val id: String,
    val fields: List<ActionField> = emptyList(),
    /** Whether this action is one he should be warned about before a run. */
    val warns: Boolean = false,
    val validate: (AutomationAction) -> List<ActionProblem> = { emptyList() },
)

/** The open list of actions. Adding one is an entry here and nothing else. */
object ActionRegistry {

    private val usablePattern: (String) -> Boolean = { AutomationRules.usablePattern(it) }

    val all: List<ActionSpec> = listOf(
        /** The safe delete: the file can be given back from the bin. */
        ActionSpec(id = ActionIds.MOVE_TO_BIN),
        /** Gone for good, with no bin to bring it back from, so a run warns first. */
        ActionSpec(
            id = ActionIds.DELETE,
            warns = true,
        ),
        /**
         * The same pattern a rename in the browser takes: {name}, {ext}, {n}.
         *
         * A pattern that would name a folder instead of a file is refused, because a
         * rename that quietly made a folder would look like it had worked.
         */
        ActionSpec(
            id = ActionIds.RENAME,
            fields = listOf(
                ActionField(
                    key = ActionIds.PATTERN,
                    kind = ActionFieldKind.PATTERN,
                ),
            ),
            validate = { action ->
                val pattern = action.value(ActionIds.PATTERN)
                when {
                    pattern.isBlank() ->
                        listOf(ActionProblem.FieldEmpty(ActionIds.PATTERN))
                    !usablePattern(pattern) -> listOf(ActionProblem.PatternHasSlash)
                    else -> emptyList()
                }
            },
        ),
        /** A copy stays where it is; the rule's copy-once setting decides repeats. */
        ActionSpec(
            id = ActionIds.COPY_TO,
            fields = listOf(
                ActionField(
                    key = ActionIds.DESTINATION,
                    kind = ActionFieldKind.FOLDER,
                ),
            ),
            validate = { action ->
                val destination = action.value(ActionIds.DESTINATION)
                when {
                    destination.isBlank() ->
                        listOf(ActionProblem.FieldEmpty(ActionIds.DESTINATION))
                    !AutomationMatcher.normalise(destination).startsWith("/") ->
                        listOf(ActionProblem.NotAFullPath(ActionIds.DESTINATION))
                    else -> emptyList()
                }
            },
        ),
        /** The file leaves where it is and lands in the folder he picks. */
        ActionSpec(
            id = ActionIds.MOVE_TO,
            fields = listOf(
                ActionField(
                    key = ActionIds.DESTINATION,
                    kind = ActionFieldKind.FOLDER,
                ),
            ),
            validate = { action ->
                val destination = action.value(ActionIds.DESTINATION)
                when {
                    destination.isBlank() ->
                        listOf(ActionProblem.FieldEmpty(ActionIds.DESTINATION))
                    !AutomationMatcher.normalise(destination).startsWith("/") ->
                        listOf(ActionProblem.NotAFullPath(ActionIds.DESTINATION))
                    else -> emptyList()
                }
            },
        ),
        /**
         * Marks the file with a tag. Nothing in the file is changed, and the tag can be
         * removed again from the file itself.
         */
        ActionSpec(
            id = ActionIds.ADD_TAG,
            fields = listOf(
                ActionField(
                    key = ActionIds.TAG,
                ),
            ),
            validate = { action ->
                if (action.value(ActionIds.TAG).isBlank()) {
                    listOf(ActionProblem.FieldEmpty(ActionIds.TAG))
                } else {
                    emptyList()
                }
            },
        ),
        /** Puts the file in the favourites list, where it can be removed again. */
        ActionSpec(id = ActionIds.ADD_TO_FAVOURITES),
        /**
         * Adds the file to a collection, making that collection if it is not there yet.
         * Nothing is copied or moved.
         */
        ActionSpec(
            id = ActionIds.ADD_TO_COLLECTION,
            fields = listOf(
                ActionField(
                    key = ActionIds.COLLECTION,
                ),
            ),
            validate = { action ->
                if (action.value(ActionIds.COLLECTION).isBlank()) {
                    listOf(ActionProblem.FieldEmpty(ActionIds.COLLECTION))
                } else {
                    emptyList()
                }
            },
        ),
        /**
         * Each file becomes its own ZIP in the folder he picks. The file itself stays
         * where it is.
         */
        ActionSpec(
            id = ActionIds.COMPRESS,
            fields = listOf(
                ActionField(
                    key = ActionIds.FOLDER,
                    kind = ActionFieldKind.FOLDER,
                ),
            ),
            validate = { action ->
                val folder = action.value(ActionIds.FOLDER)
                when {
                    folder.isBlank() -> listOf(ActionProblem.FieldEmpty(ActionIds.FOLDER))
                    !AutomationMatcher.normalise(folder).startsWith("/") ->
                        listOf(ActionProblem.NotAFullPath(ActionIds.FOLDER))
                    else -> emptyList()
                }
            },
        ),
        /**
         * Each ZIP becomes a folder of what it holds, in the folder he picks. The archive
         * itself stays where it is.
         */
        ActionSpec(
            id = ActionIds.EXTRACT,
            fields = listOf(
                ActionField(
                    key = ActionIds.FOLDER,
                    kind = ActionFieldKind.FOLDER,
                ),
            ),
            validate = { action ->
                val folder = action.value(ActionIds.FOLDER)
                when {
                    folder.isBlank() -> listOf(ActionProblem.FieldEmpty(ActionIds.FOLDER))
                    !AutomationMatcher.normalise(folder).startsWith("/") ->
                        listOf(ActionProblem.NotAFullPath(ActionIds.FOLDER))
                    else -> emptyList()
                }
            },
        ),
        /**
         * Tells him what the run did, which is what makes a deleted file worth watching.
         */
        ActionSpec(
            id = ActionIds.NOTIFY,
            fields = listOf(
                ActionField(
                    key = ActionIds.TITLE,
                    default = "Catfe",
                ),
                ActionField(
                    key = ActionIds.MESSAGE,
                ),
            ),
        ),
        /** Saves a text file saying what the run did, file by file. */
        ActionSpec(
            id = ActionIds.REPORT,
            fields = listOf(
                ActionField(
                    key = ActionIds.FOLDER,
                    kind = ActionFieldKind.FOLDER,
                ),
                ActionField(
                    key = ActionIds.NAME,
                    kind = ActionFieldKind.PATTERN,
                    default = "automation-report-{date}.txt",
                ),
            ),
            validate = { action ->
                val folder = action.value(ActionIds.FOLDER)
                when {
                    folder.isBlank() -> listOf(ActionProblem.FieldEmpty(ActionIds.FOLDER))
                    !AutomationMatcher.normalise(folder).startsWith("/") ->
                        listOf(ActionProblem.NotAFullPath(ActionIds.FOLDER))
                    action.value(ActionIds.NAME).isBlank() ->
                        listOf(ActionProblem.FieldEmpty(ActionIds.NAME))
                    else -> emptyList()
                }
            },
        ),
        /**
         * Rebuilds one index group after the files are handled: the folders it covers are
         * walked again and the group is replaced with what is there now.
         *
         * This is the opposite direction to the "after a scan" trigger, which runs a rule
         * when a scan finishes: a rebuild this action starts runs no rule, so a rule cannot
         * set itself off by rebuilding. It is not free either: the whole group is walked,
         * which on a large folder is the slow part of the run.
         */
        ActionSpec(
            id = ActionIds.REINDEX_GROUP,
            fields = listOf(
                ActionField(
                    key = ActionIds.INDEX_GROUP,
                    kind = ActionFieldKind.INDEX_GROUP,
                ),
            ),
            validate = { action ->
                if (action.value(ActionIds.INDEX_GROUP).isBlank()) {
                    listOf(ActionProblem.FieldEmpty(ActionIds.INDEX_GROUP))
                } else {
                    emptyList()
                }
            },
        ),
    )

    fun specOf(id: String): ActionSpec? = all.firstOrNull { it.id == id }

    /** What is wrong with one action, as the reasons the builder puts into words. */
    fun problems(action: AutomationAction): List<ActionProblem> {
        val spec = specOf(action.id)
            ?: return listOf(ActionProblem.UnknownAction(action.id))
        // An action that says what is wrong with it is believed over the plain "this field
        // is empty" check, so the builder does not say the same thing twice in two ways.
        val own = spec.validate(action)
        if (own.isNotEmpty()) return own
        return spec.fields
            .filter { it.kind != ActionFieldKind.TEXT || it.default.isEmpty() }
            .filter { field -> field.kind != ActionFieldKind.TEXT && action.value(field.key).isBlank() }
            .map { field -> ActionProblem.FieldEmpty(field.key) }
    }
}

/** Short ways to build the actions the app ships with. */
object Actions {

    fun moveToBin() = AutomationAction(ActionIds.MOVE_TO_BIN)

    /** The action that rebuilds one index group, by the id of the group. */
    fun reindexGroup(groupId: String) = AutomationAction(
        ActionIds.REINDEX_GROUP,
        mapOf(ActionIds.INDEX_GROUP to groupId),
    )

    fun delete() = AutomationAction(ActionIds.DELETE)

    fun rename(pattern: String) =
        AutomationAction(ActionIds.RENAME, mapOf(ActionIds.PATTERN to pattern))

    fun copyTo(destination: String) =
        AutomationAction(ActionIds.COPY_TO, mapOf(ActionIds.DESTINATION to destination))

    fun moveTo(destination: String) =
        AutomationAction(ActionIds.MOVE_TO, mapOf(ActionIds.DESTINATION to destination))

    fun addTag(tag: String) = AutomationAction(ActionIds.ADD_TAG, mapOf(ActionIds.TAG to tag))

    fun addToFavourites() = AutomationAction(ActionIds.ADD_TO_FAVOURITES)

    fun addToCollection(name: String) =
        AutomationAction(ActionIds.ADD_TO_COLLECTION, mapOf(ActionIds.COLLECTION to name))

    fun extract(folder: String) =
        AutomationAction(ActionIds.EXTRACT, mapOf(ActionIds.FOLDER to folder))

    fun compress(folder: String) =
        AutomationAction(ActionIds.COMPRESS, mapOf(ActionIds.FOLDER to folder))

    fun notify(title: String = "Catfe", message: String = "") =
        AutomationAction(ActionIds.NOTIFY, mapOf(ActionIds.TITLE to title, ActionIds.MESSAGE to message))

    fun report(folder: String, name: String = "automation-report-{date}.txt") =
        AutomationAction(
            ActionIds.REPORT,
            mapOf(ActionIds.FOLDER to folder, ActionIds.NAME to name),
        )
}
