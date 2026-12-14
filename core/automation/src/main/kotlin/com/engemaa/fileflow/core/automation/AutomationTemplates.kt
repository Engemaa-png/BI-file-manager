package com.engemaa.fileflow.core.automation

/**
 * The three rules worth starting from, as the plan names them.
 *
 * A template is a rule he still has to save: it opens in the builder with its
 * conditions and actions already in place, and the builder refuses it until
 * anything missing is filled in. Nothing here runs on its own, and nothing here
 * reaches his files until he presses Run.
 */
object AutomationTemplates {

    /** The folder a template writes into, given the folder he opened it from. */
    private const val DOWNLOADS = "/storage/emulated/0/Download"
    private const val PICTURES = "/storage/emulated/0/Pictures"

    /** What a template is for, in the words the list groups them under. */
    enum class Category(val title: String) {
        STORAGE("Storage"),
        ORGANIZATION("Organization"),
    }

    data class Template(
        val id: String,
        val name: String,
        val summary: String,
        val category: Category,
        /** The rule it builds, watching [startFolder] when that is known. */
        val build: (startFolder: String) -> AutomationRule,
    )

    val all: List<Template> = listOf(
        Template(
            id = "old-apks",
            name = "Old APKs",
            summary = "APKs in the folder that have not changed for a week, into the bin, " +
                "where they can be given back",
            category = Category.STORAGE,
            build = { startFolder ->
                AutomationRule(
                    id = java.util.UUID.randomUUID().toString(),
                    name = "Old APKs",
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
            name = "Screenshots",
            summary = "Screenshots in the folder, moved into one place you choose",
            category = Category.ORGANIZATION,
            build = { startFolder ->
                AutomationRule(
                    id = java.util.UUID.randomUUID().toString(),
                    name = "Screenshots",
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
            name = "Organize by date",
            summary = "Pictures into a folder for the year and the month each one was last changed",
            category = Category.ORGANIZATION,
            build = { startFolder ->
                AutomationRule(
                    id = java.util.UUID.randomUUID().toString(),
                    name = "Organize by date",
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
