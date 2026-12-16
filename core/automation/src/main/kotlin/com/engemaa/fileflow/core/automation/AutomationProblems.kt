package com.engemaa.fileflow.core.automation

/**
 * What is wrong with a rule, as a reason rather than a sentence.
 *
 * core has no Android resources and does not know what language the phone is in, so a
 * validator here answers what is wrong and the screen says it. Each case carries only the
 * values the sentence needs (a field's key, a block's number, a folder), so none of the
 * wording is decided here: AutomationWords in the app turns each case into English, Arabic
 * or German. A new case is a new line there, and the compiler names every one that is
 * missing, so no language can quietly fall back to English.
 */
sealed interface RuleProblem {

    /** The rule has no name yet. */
    data object NameBlank : RuleProblem

    /** A rule that came from a template cannot be switched on until it has been tried. */
    data object NeedsDryRun : RuleProblem

    /** The rule watches no folder, so it would look nowhere. */
    data object NoFolders : RuleProblem

    /** One of the folders it watches is empty. */
    data object BlankFolder : RuleProblem

    /** There is no block of conditions, so nothing could ever match. */
    data object NoBlocks : RuleProblem

    /** One block holds no conditions. [number] counts from one, as the builder shows it. */
    data class EmptyBlock(val number: Int) : RuleProblem

    /** A condition needs a value in it. */
    data class ConditionNeedsValue(val subject: ConditionSubject) : RuleProblem

    /** A condition says it is a regular expression and is not one this app can read. */
    data object ConditionNotARegex : RuleProblem

    /** A size condition asks for a negative size. */
    data object NegativeSize : RuleProblem

    /** A date condition counts back a negative amount. */
    data object NegativeDate : RuleProblem

    /** A content condition has no hash to compare with. */
    data object HashMissing : RuleProblem

    /** A content condition's hash is not a SHA-256. */
    data object HashNotSha256 : RuleProblem

    /** A time of day that does not exist. */
    data object TriggerTimeImpossible : RuleProblem

    /** An "every so many hours" trigger that would run more often than hourly. */
    data object TriggerTooFewHours : RuleProblem

    /** A low-storage trigger asking for less than a gigabyte. */
    data class TriggerTooLittleFreeSpace(val gigabytes: Int) : RuleProblem

    /** A file-count trigger asking for fewer than one file. */
    data class TriggerTooFewFiles(val files: Int) : RuleProblem

    /** No action, so the rule would do nothing with what it matched. */
    data object NoActions : RuleProblem

    /** One of the actions cannot be saved as it stands. */
    data class BadAction(val actionId: String, val problem: ActionProblem) : RuleProblem

    /** A copy that lands inside a folder the same rule watches would copy itself again. */
    data class CopyIntoWatchedFolder(val folder: String) : RuleProblem
}

/** The part of a file a condition looks at, for the sentence about a missing value. */
enum class ConditionSubject {
    NAME,
    TYPE,
    FOLDER,
}

/**
 * What is wrong with one action.
 *
 * The field cases name the field by its key, not by its label: the label is a word, and
 * words live in the app. AutomationWords knows which action a key belongs to, so "Copy into
 * is empty" and "Put the ZIPs in is empty" come from one case here.
 */
sealed interface ActionProblem {

    /** The rule holds an action this version of the app does not know. */
    data class UnknownAction(val actionId: String) : ActionProblem

    /** A field the action needs is empty. */
    data class FieldEmpty(val fieldKey: String) : ActionProblem

    /** A folder that has to be a full path is not one. */
    data class NotAFullPath(val fieldKey: String) : ActionProblem

    /** A rename pattern that holds a slash, which would name a folder rather than a file. */
    data object PatternHasSlash : ActionProblem
}
