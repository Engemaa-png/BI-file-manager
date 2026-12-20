package com.engemaa.fileflow.core.model

/**
 * Why a rename pattern could not be used, or why one file's new name could not be worked out.
 *
 * It is a kind rather than a sentence because the sentence is said in the language that is on,
 * and a sentence written here could never be anything but English. The kinds that come from
 * reading the pattern carry the place in it where the reading stopped, so the screen can point
 * at it.
 */
sealed interface PatternProblem {

    /** Where in the pattern the reading stopped. Only the kinds that come from reading have one. */
    val position: Int

    // ---------------------------------------------------------------- reading the pattern

    /** A block was opened and never closed. */
    data class BraceNotClosed(override val position: Int) : PatternProblem

    /** A bracket was opened and never closed. */
    data class ParenNotClosed(override val position: Int) : PatternProblem

    /** A `}` with nothing open. */
    data class StrayCloseBrace(override val position: Int) : PatternProblem

    /** A block holds more than one expression, and a name has room for one. */
    data class BraceHoldsMoreThanOne(override val position: Int) : PatternProblem

    /** There is no command by that name. */
    data class UnknownCommand(override val position: Int, val word: String) : PatternProblem

    /** A character where a value should start. */
    data class BadValueStart(override val position: Int) : PatternProblem

    /** `line` was written without its number. */
    data class LineNeedsNumber(override val position: Int) : PatternProblem

    /** `line[` is missing its `]`. */
    data class LineBracketNotClosed(override val position: Int) : PatternProblem

    /** The word number is missing its `]`. */
    data class WordNumberBracketNotClosed(override val position: Int) : PatternProblem

    /** A call was opened and never closed. */
    data class CallNotClosed(override val position: Int, val word: String) : PatternProblem

    /** A call holds something that is not a value. */
    data class CallHoldsJunk(override val position: Int, val word: String) : PatternProblem

    /** There is no function by that name. */
    data class NoSuchFunction(override val position: Int, val word: String) : PatternProblem

    /** A function was given the wrong number of values. */
    data class WrongValueCount(
        override val position: Int,
        val word: String,
        val expected: Int,
        val given: Int,
    ) : PatternProblem

    /** `Num` takes one value or none. */
    data class NumTooManyValues(override val position: Int) : PatternProblem

    /** A quote was opened and never closed. */
    data class QuoteNotClosed(override val position: Int) : PatternProblem

    // ---------------------------------------------------------------- working out one name

    /** The file's text could not be read, so a line of it cannot be found. */
    data object TextUnreadable : PatternProblem {
        override val position: Int get() = NO_PLACE
    }

    /** A line number that is not a number. */
    data object LineNumberNotANumber : PatternProblem {
        override val position: Int get() = NO_PLACE
    }

    /** The file does not have that many lines. */
    data class LineOutOfRange(val wanted: Long, val lines: Int) : PatternProblem {
        override val position: Int get() = NO_PLACE
    }

    /** A word number that is not a number. */
    data object WordNumberNotANumber : PatternProblem {
        override val position: Int get() = NO_PLACE
    }

    /** That line does not have that many words. */
    data class WordOutOfRange(val line: Long, val word: Long, val words: Int) : PatternProblem {
        override val position: Int get() = NO_PLACE
    }

    /** Only numbers can be subtracted. */
    data object SubtractNeedsNumbers : PatternProblem {
        override val position: Int get() = NO_PLACE
    }

    /** Only numbers can be multiplied or divided. */
    data object MultiplyNeedsNumbers : PatternProblem {
        override val position: Int get() = NO_PLACE
    }

    /** A number cannot be divided by zero. */
    data object DivideByZero : PatternProblem {
        override val position: Int get() = NO_PLACE
    }

    /** `Repeat` needs a number of times. */
    data object RepeatNeedsTimes : PatternProblem {
        override val position: Int get() = NO_PLACE
    }

    /** `Repeat` counts between 0 and 200. */
    data object RepeatOutOfRange : PatternProblem {
        override val position: Int get() = NO_PLACE
    }

    /** `Pad` needs a width. */
    data object PadNeedsWidth : PatternProblem {
        override val position: Int get() = NO_PLACE
    }

    /** `Pad` fills between 1 and 12 places. */
    data object PadOutOfRange : PatternProblem {
        override val position: Int get() = NO_PLACE
    }

    /** `Pad` fills a number, not text. */
    data object PadNeedsNumber : PatternProblem {
        override val position: Int get() = NO_PLACE
    }

    /** There is no function by that name, found while working a name out. */
    data class NoSuchFunctionNamed(val word: String) : PatternProblem {
        override val position: Int get() = NO_PLACE
    }

    // ---------------------------------------------------------------- the name it works out

    /** The pattern leaves the name empty. */
    data object NameWouldBeEmpty : PatternProblem {
        override val position: Int get() = NO_PLACE
    }

    /** What came out is not a name a file can have. */
    data object NameNotUsable : PatternProblem {
        override val position: Int get() = NO_PLACE
    }

    /** The name is longer than a name can be. */
    data object NameTooLong : PatternProblem {
        override val position: Int get() = NO_PLACE
    }

    /** Another file would get the same name, so they would overwrite each other. */
    data object NameWouldRepeat : PatternProblem {
        override val position: Int get() = NO_PLACE
    }

    companion object {
        /** The place a problem has when it is about a file rather than about the pattern. */
        const val NO_PLACE = -1
    }
}
