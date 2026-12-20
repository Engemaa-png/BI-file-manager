package com.engemaa.fileflow.feature.browser

import android.content.Context
import com.engemaa.fileflow.core.model.PatternProblem

/**
 * Why a rename pattern cannot be used, or why one name could not be worked out, in the
 * language that is on.
 *
 * The pattern keeps its own place, so the line can say where the reading stopped rather than
 * only that it did.
 */
object PatternWords {

    fun problem(context: Context, problem: PatternProblem): String = when (problem) {
        is PatternProblem.BraceNotClosed ->
            context.getString(R.string.pattern_brace_not_closed, problem.position)
        is PatternProblem.ParenNotClosed ->
            context.getString(R.string.pattern_paren_not_closed, problem.position)
        is PatternProblem.StrayCloseBrace ->
            context.getString(R.string.pattern_stray_close, problem.position)
        is PatternProblem.BraceHoldsMoreThanOne ->
            context.getString(R.string.pattern_brace_many, problem.position)
        is PatternProblem.UnknownCommand ->
            context.getString(R.string.pattern_unknown_command, problem.word, problem.position)
        is PatternProblem.BadValueStart ->
            context.getString(R.string.pattern_bad_start, problem.position)
        is PatternProblem.LineNeedsNumber ->
            context.getString(R.string.pattern_line_needs_number, problem.position)
        is PatternProblem.LineBracketNotClosed ->
            context.getString(R.string.pattern_line_bracket, problem.position)
        is PatternProblem.WordNumberBracketNotClosed ->
            context.getString(R.string.pattern_word_bracket, problem.position)
        is PatternProblem.CallNotClosed ->
            context.getString(R.string.pattern_call_not_closed, problem.word, problem.position)
        is PatternProblem.CallHoldsJunk ->
            context.getString(R.string.pattern_call_junk, problem.word, problem.position)
        is PatternProblem.NoSuchFunction ->
            context.getString(R.string.pattern_no_function, problem.word, problem.position)
        is PatternProblem.WrongValueCount -> context.getString(
            R.string.pattern_wrong_count,
            problem.word,
            context.resources.getQuantityString(
                R.plurals.pattern_values,
                problem.expected,
                problem.expected,
            ),
            problem.given,
            problem.position,
        )
        is PatternProblem.NumTooManyValues ->
            context.getString(R.string.pattern_num_many, problem.position)
        is PatternProblem.QuoteNotClosed ->
            context.getString(R.string.pattern_quote, problem.position)
        PatternProblem.TextUnreadable -> context.getString(R.string.pattern_text_unreadable)
        PatternProblem.LineNumberNotANumber -> context.getString(R.string.pattern_line_not_number)
        is PatternProblem.LineOutOfRange -> context.getString(
            R.string.pattern_line_out_of_range,
            problem.wanted,
            context.resources.getQuantityString(
                R.plurals.pattern_lines,
                problem.lines,
                problem.lines,
            ),
        )
        PatternProblem.WordNumberNotANumber -> context.getString(R.string.pattern_word_not_number)
        is PatternProblem.WordOutOfRange -> context.getString(
            R.string.pattern_word_out_of_range,
            problem.line,
            problem.word,
            context.resources.getQuantityString(
                R.plurals.pattern_words,
                problem.words,
                problem.words,
            ),
        )
        PatternProblem.SubtractNeedsNumbers -> context.getString(R.string.pattern_subtract)
        PatternProblem.MultiplyNeedsNumbers -> context.getString(R.string.pattern_multiply)
        PatternProblem.DivideByZero -> context.getString(R.string.pattern_divide_zero)
        PatternProblem.RepeatNeedsTimes -> context.getString(R.string.pattern_repeat_needs)
        PatternProblem.RepeatOutOfRange -> context.getString(R.string.pattern_repeat_range)
        PatternProblem.PadNeedsWidth -> context.getString(R.string.pattern_pad_needs)
        PatternProblem.PadOutOfRange -> context.getString(R.string.pattern_pad_range)
        PatternProblem.PadNeedsNumber -> context.getString(R.string.pattern_pad_number)
        is PatternProblem.NoSuchFunctionNamed ->
            context.getString(R.string.pattern_no_function_named, problem.word)
        PatternProblem.NameWouldBeEmpty -> context.getString(R.string.pattern_name_empty)
        PatternProblem.NameNotUsable -> context.getString(R.string.pattern_name_unusable)
        PatternProblem.NameTooLong -> context.getString(R.string.pattern_name_too_long)
        PatternProblem.NameWouldRepeat -> context.getString(R.string.pattern_name_repeat)
    }
}
