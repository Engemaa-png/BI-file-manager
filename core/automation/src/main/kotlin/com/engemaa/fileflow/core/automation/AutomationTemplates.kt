package com.engemaa.fileflow.core.automation

/**
 * The three rules worth starting from, as the plan names them.
 *
 * A template is a rule he still has to save: it opens in the builder with its
 * conditions and actions already in place, and the builder refuses it until
 * anything missing is filled in. Nothing here runs on its own, and nothing here
 * reaches his files until he presses Run.
 *
 * A template carries no words. Its id is what the app looks up in
 * AutomationWords, which is where its name and its one-line summary are kept in
 * each language, so the rule it builds is named in the language he is reading.
 */
object AutomationTemplates {

    /** The folder a template writes into, given the folder he opened it from. */
    private const val DOWNLOADS = "/storage/emulated/0/Download"
    private const val PICTURES = "/storage/emulated/0/Pictures"

    /** What a template is for, which is how the list groups them. */
    enum class Category {
        STORAGE,
        ORGANIZATION,
    }

    data class Template(
        val id: String,
        val category: Category,
        /**
         * The rule it builds, watching [startFolder] when that is known and named
         * [name], which the app passes in his language.
         */
        val build: (startFolder: String, name: String) -> AutomationRule,
    )

    val all: List<Template> = listOf(
        Template(
            id = "old-apks",
            category = Category.STORAGE,
            build = { startFolder, name ->
                AutomationRule(
                    id = java.util.UUID.randomUUID().toString(),
                    name = name,
                    enabled = false,
                    needsDryRun = true,
                    folders = listOf(startFolder.ifBlank { DOWNLOADS }),
                    blocks = listOf(
                        ConditionBlock(
                            listOf(
                                Condition.Extension(TextComparison.IS, "apk"),
                                Condition.Modified(TimeComparison.OLDER_THAN, 7, AgeUnit.DAYS),
                            ),
                        ),
                    ),
                    actions = listOf(Actions.moveToBin(), Actions.notify()),
                )
            },
        ),
        Template(
            id = "screenshots",
            category = Category.ORGANIZATION,
            build = { startFolder, name ->
                AutomationRule(
                    id = java.util.UUID.randomUUID().toString(),
                    name = name,
                    enabled = false,
                    needsDryRun = true,
                    folders = listOf(startFolder.ifBlank { PICTURES }),
                    blocks = listOf(
                        ConditionBlock(
                            listOf(Condition.Name(TextComparison.CONTAINS, "screenshot")),
                        ),
                    ),
                    // The destination is his to pick: a template that guessed where his
                    // screenshots should go would be deciding something only he knows.
                    actions = listOf(Actions.moveTo("")),
                )
            },
        ),
        Template(
            id = "by-date",
            category = Category.ORGANIZATION,
            build = { startFolder, name ->
                AutomationRule(
                    id = java.util.UUID.randomUUID().toString(),
                    name = name,
                    enabled = false,
                    needsDryRun = true,
                    folders = listOf(startFolder.ifBlank { PICTURES }),
                    blocks = listOf(
                        ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "jpg"))),
                        ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "jpeg"))),
                        ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "png"))),
                    ),
                    actions = listOf(
                        Actions.moveTo(
                            (startFolder.ifBlank { PICTURES }) + "/By date/{year}/{month}",
                        ),
                    ),
                )
            },
        ),
    )

    fun byId(id: String): Template? = all.firstOrNull { it.id == id }
}
