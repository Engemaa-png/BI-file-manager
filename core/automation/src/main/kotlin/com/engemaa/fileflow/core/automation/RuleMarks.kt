package com.engemaa.fileflow.core.automation

/**
 * The colours and icons a rule can be marked with.
 *
 * A fixed set rather than a picker with a colour wheel: a short row of colours he recognises is
 * easier to choose from than a spectrum, and the same eight everywhere means a rule's mark looks
 * the same in the list, in a notification and in the log. The icon names are the app's business;
 * the core only stores which one he chose, so the model does not depend on a drawing library.
 */
object RuleMarks {

    /** The colours, in the order they are shown. Plain ARGB, opaque. */
    val COLOURS: List<Int> = listOf(
        0xFFE53935.toInt(), // red
        0xFFFB8C00.toInt(), // orange
        0xFFFDD835.toInt(), // yellow
        0xFF43A047.toInt(), // green
        0xFF1E88E5.toInt(), // blue
        0xFF8E24AA.toInt(), // purple
        0xFF6D4C41.toInt(), // brown
        0xFF546E7A.toInt(), // grey blue
    )

    /** The icon names, in the order they are shown. */
    val ICONS: List<String> = listOf(
        "bolt",
        "star",
        "archive",
        "photo",
        "folder",
        "music",
        "video",
        "broom",
    )

    /** A colour that is in the set, or null. Anything else is not his choice. */
    fun colourOrNull(value: Int?): Int? = value?.takeIf { it in COLOURS }

    /** An icon that is in the set, or null. */
    fun iconOrNull(value: String?): String? = value?.takeIf { it in ICONS }
}
