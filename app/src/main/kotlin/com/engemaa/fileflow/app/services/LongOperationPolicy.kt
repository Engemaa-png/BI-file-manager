package com.engemaa.fileflow.app.services

/**
 * When a long operation is worth a notification, and what it says.
 *
 * A copy of three files is over before a notification could be read, and one that appeared
 * and vanished for every small job would teach him to ignore the ones that matter. So the
 * app waits: an operation still running after [PROMOTE_AFTER_MILLIS] gets the foreground
 * service and the notification, and anything shorter leaves no trace.
 *
 * The notification says what is running and how far it has got, because the reason it exists
 * is that he has left the app: the screen is not there to tell him.
 */
object LongOperationPolicy {

    /** How long an operation runs before it is worth telling him about. */
    const val PROMOTE_AFTER_MILLIS = 4_000L

    /** Whether an operation that has run this long should be in the notification. */
    fun worthNotifying(elapsedMillis: Long): Boolean = elapsedMillis >= PROMOTE_AFTER_MILLIS

    /**
     * The notification's title: the operation, said the way the screen says it.
     *
     * [working] is what to say when nothing named it; it comes from the resources, because
     * this object is asked about the rule and not about the words.
     */
    fun title(label: String?, working: String): String {
        val said = label?.trim().orEmpty()
        return if (said.isEmpty()) working else said
    }

    /** The line under it: how far it has got, or that it cannot be measured. */
    fun detail(progress: String?, keepsWorking: String): String {
        val said = progress?.trim().orEmpty()
        return if (said.isEmpty()) keepsWorking else said
    }
}
