package com.engemaa.fileflow.core.automation

/**
 * What a rule does, as data rather than as a closed list of classes.
 *
 * He wants automations to be able to grow, so an action is an id plus its values
 * and the shape of it lives in [ActionRegistry]. Adding an action is a new entry
 * there: the builder asks the registry what fields to draw and what to check, so
 * a new action needs no change to the screen. Nothing here knows what a
 * notification is or how a report is written; the run decides that.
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

data class ActionFieldChoice(val value: String, val label: String)

/** One field an action declares, so the builder can draw it without knowing it. */
data class ActionField(
    val key: String,
    val label: String,
    val kind: ActionFieldKind = ActionFieldKind.TEXT,
    val placeholder: String = "",
    val default: String = "",
    val choices: List<ActionFieldChoice> = emptyList(),
)

/** Everything the builder needs to offer one action and to check it. */
data class ActionSpec(
    val id: String,
    val title: String,
    val summary: String,
    val fields: List<ActionField> = emptyList(),
    /** Whether this action is one he should be warned about before a run. */
    val warns: Boolean = false,
    val validate: (AutomationAction) -> List<String> = { emptyList() },
)

/** The open list of actions. Adding one is an entry here and nothing else. */
object ActionRegistry {

    private val usablePattern: (String) -> Boolean = { AutomationRules.usablePattern(it) }

    val all: List<ActionSpec> = listOf(
        ActionSpec(
            id = ActionIds.MOVE_TO_BIN,
            title = "Move to the bin",
            summary = "The safe delete: the file can be given back from the bin.",
        ),
        ActionSpec(
            id = ActionIds.DELETE,
            title = "Delete permanently",
            summary = "Gone for good, with no bin to bring it back from.",
            warns = true,
        ),
        ActionSpec(
            id = ActionIds.RENAME,
            title = "Rename by pattern",
            summary = "The same pattern a rename in the browser takes: {name}, {ext}, {n}.",
            fields = listOf(
                ActionField(
                    key = ActionIds.PATTERN,
                    label = "New name",
                    kind = ActionFieldKind.PATTERN,
                    placeholder = "{name}-{n}",
                ),
            ),
            validate = { action ->
                if (usablePattern(action.value(ActionIds.PATTERN))) {
                    emptyList()
                } else {
                    listOf("The rename pattern is empty or holds a slash.")
                }
            },
        ),
        ActionSpec(
            id = ActionIds.COPY_TO,
            title = "Copy to a folder",
            summary = "A copy stays where it is; the rule's copy-once setting decides repeats.",
            fields = listOf(
                ActionField(
                    key = ActionIds.DESTINATION,
                    label = "Copy into",
                    kind = ActionFieldKind.FOLDER,
                    placeholder = "/storage/emulated/0/Documents",
                ),
            ),
            validate = { action ->
                val destination = action.value(ActionIds.DESTINATION)
                when {
                    destination.isBlank() -> listOf("Choose a folder to copy into.")
                    !AutomationMatcher.normalise(destination).startsWith("/") ->
                        listOf("The copy destination has to be a full folder path.")
                    else -> emptyList()
                }
            },
        ),
        ActionSpec(
            id = ActionIds.MOVE_TO,
            title = "Move to a folder",
            summary = "The file leaves where it is and lands in the folder you pick.",
            fields = listOf(
                ActionField(
                    key = ActionIds.DESTINATION,
                    label = "Move into",
                    kind = ActionFieldKind.FOLDER,
                    placeholder = "/storage/emulated/0/Pictures",
                ),
            ),
            validate = { action ->
                val destination = action.value(ActionIds.DESTINATION)
                when {
                    destination.isBlank() -> listOf("Choose a folder to move into.")
                    !AutomationMatcher.normalise(destination).startsWith("/") ->
                        listOf("The folder to move into has to be a full folder path.")
                    else -> emptyList()
                }
            },
        ),
        ActionSpec(
            id = ActionIds.ADD_TAG,
            title = "Add a tag",
            summary = "Marks the file with a tag. Nothing in the file is changed, and the " +
                "tag can be removed again from the file itself.",
            fields = listOf(
                ActionField(
                    key = ActionIds.TAG,
                    label = "Tag",
                    placeholder = "to-review",
                ),
            ),
            validate = { action ->
                if (action.value(ActionIds.TAG).isBlank()) {
                    listOf("Give the tag a name.")
                } else {
                    emptyList()
                }
            },
        ),
        ActionSpec(
            id = ActionIds.ADD_TO_FAVOURITES,
            title = "Add to favourites",
            summary = "Puts the file in the favourites list, where it can be removed again.",
        ),
        ActionSpec(
            id = ActionIds.ADD_TO_COLLECTION,
            title = "Add to a collection",
            summary = "Adds the file to a collection, making that collection if it is not " +
                "there yet. Nothing is copied or moved.",
            fields = listOf(
                ActionField(
                    key = ActionIds.COLLECTION,
                    label = "Collection",
                    placeholder = "Old invoices",
                ),
            ),
            validate = { action ->
                if (action.value(ActionIds.COLLECTION).isBlank()) {
                    listOf("Give the collection a name.")
                } else {
                    emptyList()
                }
            },
        ),
        ActionSpec(
            id = ActionIds.COMPRESS,
            title = "Compress into a ZIP",
            summary = "Each file becomes its own ZIP in the folder you pick. The file itself " +
                "stays where it is.",
            fields = listOf(
                ActionField(
                    key = ActionIds.FOLDER,
                    label = "Put the ZIPs in",
                    kind = ActionFieldKind.FOLDER,
                    placeholder = "/storage/emulated/0/Download/zips",
                ),
            ),
            validate = { action ->
                val folder = action.value(ActionIds.FOLDER)
                when {
                    folder.isBlank() -> listOf("Choose a folder for the ZIPs.")
                    !AutomationMatcher.normalise(folder).startsWith("/") ->
                        listOf("The ZIP folder has to be a full folder path.")
                    else -> emptyList()
                }
            },
        ),
        ActionSpec(
            id = ActionIds.EXTRACT,
            title = "Extract a ZIP",
            summary = "Each ZIP becomes a folder of what it holds, in the folder you pick. " +
                "The archive itself stays where it is.",
            fields = listOf(
                ActionField(
                    key = ActionIds.FOLDER,
                    label = "Unpack into",
                    kind = ActionFieldKind.FOLDER,
                    placeholder = "/storage/emulated/0/Download/unpacked",
                ),
            ),
            validate = { action ->
                val folder = action.value(ActionIds.FOLDER)
                when {
                    folder.isBlank() -> listOf("Choose a folder to unpack into.")
                    !AutomationMatcher.normalise(folder).startsWith("/") ->
                        listOf("The unpack folder has to be a full folder path.")
                    else -> listOf<String>()
                }
            },
        ),
        ActionSpec(
            id = ActionIds.NOTIFY,
            title = "Send a notification",
            summary = "Tells him what the run did, which is what makes a deleted file worth watching.",
            fields = listOf(
                ActionField(
                    key = ActionIds.TITLE,
                    label = "Title",
                    placeholder = "Catfe",
                    default = "Catfe",
                ),
                ActionField(
                    key = ActionIds.MESSAGE,
                    label = "Message",
                    placeholder = "Leave empty to use the run's own summary.",
                ),
            ),
        ),
        ActionSpec(
            id = ActionIds.REPORT,
            title = "Write a report",
            summary = "Saves a text file saying what the run did, file by file.",
            fields = listOf(
                ActionField(
                    key = ActionIds.FOLDER,
                    label = "Write it in",
                    kind = ActionFieldKind.FOLDER,
                    placeholder = "/storage/emulated/0/Documents",
                ),
                ActionField(
                    key = ActionIds.NAME,
                    label = "File name",
                    kind = ActionFieldKind.PATTERN,
                    placeholder = "automation-report-{date}.txt",
                    default = "automation-report-{date}.txt",
                ),
            ),
            validate = { action ->
                val folder = action.value(ActionIds.FOLDER)
                when {
                    folder.isBlank() -> listOf("Choose a folder for the report.")
                    !AutomationMatcher.normalise(folder).startsWith("/") ->
                        listOf("The report folder has to be a full folder path.")
                    action.value(ActionIds.NAME).isBlank() ->
                        listOf("Give the report a file name.")
                    else -> emptyList()
                }
            },
        ),
        ActionSpec(
            id = ActionIds.REINDEX_GROUP,
            title = "Rebuild an index group",
            summary = "Rebuilds one index group after the files are handled: the folders it " +
                "covers are walked again and the group is replaced with what is there now. " +
                "This is the opposite direction to the \"after a scan\" trigger, which runs a " +
                "rule when a scan finishes - a rebuild this action starts runs no rule, so a " +
                "rule cannot set itself off by rebuilding. It is not free: the whole group is " +
                "walked, which on a large folder is the slow part of the run.",
            fields = listOf(
                ActionField(
                    key = ActionIds.INDEX_GROUP,
                    label = "Group to rebuild",
                    kind = ActionFieldKind.INDEX_GROUP,
                ),
            ),
            validate = { action ->
                if (action.value(ActionIds.INDEX_GROUP).isBlank()) {
                    listOf("Choose the index group to rebuild.")
                } else {
                    emptyList()
                }
            },
        ),
    )

    fun specOf(id: String): ActionSpec? = all.firstOrNull { it.id == id }

    /** What is wrong with one action, in the words the builder shows. */
    fun problems(action: AutomationAction): List<String> {
        val spec = specOf(action.id)
            ?: return listOf("This rule holds an action this version of the app does not know.")
        // An action that says what is wrong with it is believed over the plain "this field
        // is empty" check, so the builder does not say the same thing twice in two ways.
        val own = spec.validate(action)
        if (own.isNotEmpty()) return own
        return spec.fields
            .filter { it.kind != ActionFieldKind.TEXT || it.default.isEmpty() }
            .filter { field -> field.kind != ActionFieldKind.TEXT && action.value(field.key).isBlank() }
            .map { field -> field.label + " is empty." }
    }

    /** One line describing the action with its values, for a list. */
    fun describe(action: AutomationAction): String {
        val spec = specOf(action.id) ?: return "An action this version does not know"
        val details = spec.fields.mapNotNull { field ->
            val value = action.value(field.key)
            if (value.isBlank()) null else value
        }
        return if (details.isEmpty()) spec.title else spec.title + ": " + details.joinToString(", ")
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
