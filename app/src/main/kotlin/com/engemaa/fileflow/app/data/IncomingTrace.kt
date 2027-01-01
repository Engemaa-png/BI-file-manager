package com.engemaa.fileflow.app.data

import android.content.Context
import android.content.Intent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * What the last hand-over from another app looked like.
 *
 * He reported that opening a file from another app lands him on the ordinary screen as if
 * nothing had been handed over. That can be four different faults and they look identical
 * from the outside: the intent never carries a file, the provider gives a name with no
 * ending, the type is not one the app recognises, or a route claims it and the screen never
 * hears about it. So the intent leaves a trace before any decision is taken, and Settings
 * shows it: what came in, the name that was resolved, and which route claimed it. It is a
 * diagnostic, not a fix - it changes nothing about the routing.
 *
 * Only the last one is kept. A list would grow without limit and the useful question is
 * always about the hand-over he has just tried.
 */
object IncomingTrace {

    private const val STORE = "incoming-trace"

    /** One hand-over, in the words the Settings page shows. */
    data class Trace(
        /** The intent action, such as android.intent.action.VIEW. */
        val action: String,
        /** The type the intent carried, or "(none)" when it carried none. */
        val type: String,
        /** Whether the intent carried a file at all. */
        val hasData: Boolean,
        /** The name that was resolved for it, or "(none)". */
        val name: String,
        /** Which route took it: script (.cat), archive, text, or none. */
        val route: String,
        /** What the first bytes said it was: archive, script, text or unknown. */
        val kind: String,
        /** What happened after: the read's size, its failure, or that nothing was read. */
        val outcome: String,
        /** When it arrived, in the phone's own clock. */
        val at: String,
    )

    /**
     * Writes down the hand-over, replacing the one before it.
     *
     * [name] is the name the app resolved, which is the one the ending was read from, and
     * [route] is the route that claimed the file, or "none" when nothing did.
     */
    fun record(
        context: Context,
        intent: Intent?,
        name: String?,
        route: String,
        kind: String = "(not looked at)",
        outcome: String = "(nothing to read)",
    ) {
        val when_ = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE).edit()
            .putString("action", intent?.action ?: "(none)")
            .putString("type", intent?.type ?: "(none)")
            .putBoolean("hasData", intent?.data != null)
            .putString("name", name ?: "(none)")
            .putString("route", route)
            .putString("kind", kind)
            .putString("outcome", outcome)
            .putString("at", when_)
            .apply()
    }

    /**
     * Writes down how the read after the arrival went.
     *
     * The arrival alone could not answer his report: the route was claimed and the editor
     * still came up with nothing. What is missing from the arrival is the read itself - did
     * it run, how many bytes came back, or did it fail - so it is written here when the read
     * finishes, over the same record.
     */
    fun outcome(context: Context, text: String) {
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE).edit()
            .putString("outcome", text)
            .apply()
    }

    /** The last hand-over, or null when nothing has been handed over yet. */
    fun read(context: Context): Trace? {
        val store = context.getSharedPreferences(STORE, Context.MODE_PRIVATE)
        val at = store.getString("at", null) ?: return null
        return Trace(
            action = store.getString("action", null) ?: "(none)",
            type = store.getString("type", null) ?: "(none)",
            hasData = store.getBoolean("hasData", false),
            name = store.getString("name", null) ?: "(none)",
            route = store.getString("route", null) ?: "none",
            kind = store.getString("kind", null) ?: "(not looked at)",
            outcome = store.getString("outcome", null) ?: "(nothing to read)",
            at = at,
        )
    }
}
