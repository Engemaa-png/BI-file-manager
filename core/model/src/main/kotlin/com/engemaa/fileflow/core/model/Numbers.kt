package com.engemaa.fileflow.core.model

/**
 * A number and its unit, kept together in a right-to-left line.
 *
 * Arabic reads right to left, and a unit such as "MB" is Latin text that reads left to right.
 * Put the two next to each other in an Arabic line and the bidirectional algorithm moves the
 * unit in front of the number: "39.1 MB" is drawn as "MB 39.1", which says the wrong thing.
 * Wrapping the pair in a left-to-right isolate tells the algorithm to treat it as one piece of
 * Latin text, so it reads "39.1 MB" in Arabic exactly as it does in English.
 *
 * It is one function so that every size, percentage and rate in the app goes through it, rather
 * than each screen remembering.
 */
object Numbers {

    /** U+2066 LEFT-TO-RIGHT ISOLATE: starts a stretch that reads left to right. */
    private const val LRI = "\u2066"

    /** U+2069 POP DIRECTIONAL ISOLATE: ends it. */
    private const val PDI = "\u2069"

    /**
     * [value] as a number-with-unit that keeps its order in any language.
     *
     * The isolate characters are invisible; they are markup for the text engine, not text.
     */
    fun withUnit(value: String): String = LRI + value + PDI
}
