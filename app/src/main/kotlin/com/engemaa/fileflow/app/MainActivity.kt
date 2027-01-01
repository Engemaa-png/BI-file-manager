package com.engemaa.fileflow.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.activity.enableEdgeToEdge
import com.engemaa.fileflow.app.data.IncomingFile
import com.engemaa.fileflow.app.data.IncomingTrace
import com.engemaa.fileflow.app.data.PendingScript
import com.engemaa.fileflow.app.automation.AutomationNotifications
import com.engemaa.fileflow.app.automation.AutomationRunStore
import com.engemaa.fileflow.app.screens.CrashLog
import com.engemaa.fileflow.app.screens.CrashScreen
import com.engemaa.fileflow.app.services.IndexRebuildSchedule

/** The single activity. All screens are Compose. */
private const val SCRIPT_TYPE = "application/x-catfe-rule"

class MainActivity : ComponentActivity() {

    // The language is not applied here.
    //
    // It used to be, by wrapping this activity's base context, and that is the one place an
    // app cannot recover from a mistake: it runs before anything is on screen, so a throw
    // there means the app never opens, and it repeats on every launch because the choice is
    // still saved. On Android 13 and up the phone keeps the app's own language and applies it
    // before this class is even loaded; below that the screens apply it themselves (see
    // [InLanguage]). Either way the platform's own attach path is left untouched.

    private var incomingArchive by mutableStateOf<Uri?>(null)
    /** A text file the app was opened to read, when it came from another app. */
    private var incomingText by mutableStateOf<Uri?>(null)
    /** A file that arrived and that the app has no way to show, so it says so by name. */
    private var incomingUnknown by mutableStateOf<String?>(null)
    /** The run a notification was about, so its page opens rather than the top of a list. */
    private var openAutomationRun by mutableStateOf<String?>(null)
    /** The place a launcher shortcut asked for, until the app has opened it once. */
    private var openPanel by mutableStateOf<ShortcutTarget?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app draws its own background under the bars and insets each screen's content,
        // so it owns the whole window on every Android version, not only on 15 and up where
        // the system does this whether the app asks or not.
        enableEdgeToEdge()
        // A launch that ended in a crash left its trace behind. It is shown before the app,
        // in the phone's own language, so it can be copied and sent: a crash that happens
        // before anything is on screen is otherwise impossible to describe.
        val crash = runCatching { CrashLog.read(this) }.getOrNull()
        if (crash != null) {
            setContent {
                FileFlowTheme(
                    darkTheme = isSystemInDarkTheme(),
                    accentSeed = com.engemaa.fileflow.core.model.ThemeAccents.DEFAULT_SEED,
                ) {
                    CrashScreen(
                        trace = crash,
                        onDismiss = {
                            CrashLog.clear(this)
                            recreate()
                        },
                    )
                }
            }
            return
        }
        // An archive or a text file opened from another app arrives as a view intent. Each
        // one is told apart by its type and its name, so a note does not land in the
        // archive viewer and a zip does not land in the text editor.
        // A .cat file opened from another app is a rule, not a note and not an archive: it goes
        // to the script editor with its text in the field, and the automations place is what
        // opens. The other two routes are told it is not theirs, so a provider that guesses the
        // wrong type cannot send the same file down two paths at once.
        // What arrived is worked out from its own bytes rather than from the label another
        // app put on it, and routed from that. One place, because every way in - open,
        // share, a notification - hands over the same thing.
        routeIncoming(intent)
        openAutomationRun = intent?.getStringExtra(AutomationNotifications.EXTRA_RUN_ID)
        openPanel = ShortcutTarget.of(intent) ?: openPanel
        // A run the app was killed in the middle of is closed here, once, rather than
        // left saying it is still going.
        AutomationRunStore(this).closeOpenRuns()
        // The clock that keeps an automatic index group up to date while the app is closed.
        // Registered on every launch and kept if it is already there, so it is one piece of
        // work, not one per launch.
        IndexRebuildSchedule.sync(this)
        setContent {
            val themeStore = remember { ThemeStore(this) }
            val languageStore = remember { LanguageStore(this) }
            var language by remember { mutableStateOf(languageStore.chosen()) }
            var theme by remember { mutableStateOf(themeStore.settings()) }
            // A theme the editor is holding open but has not saved: it is what the app
            // draws with until he saves or leaves.
            var preview by remember { mutableStateOf<ThemeSettings?>(null) }
            val shown = preview ?: theme
            val darkTheme = when (shown.mode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            // A drawn screen is what proves the choice: the mark that says "being applied" is
            // cleared only after a frame has been laid out and drawn, so a launch that dies
            // anywhere before that leaves the mark for the next one to drop.
            LaunchedEffect(Unit) {
                withFrameNanos { }
                withFrameNanos { }
                runCatching { languageStore.started() }
            }
            FileFlowTheme(
                darkTheme = darkTheme,
                accentSeed = shown.accentSeed,
                backgroundUri = shown.backgroundUri,
                backgroundDim = shown.backgroundDim,
                textColour = shown.textColour,
                typeface = shown.typeface,
                panelAlpha = shown.panelAlpha,
                backgroundColour = shown.backgroundColour,
                textWeight = shown.textWeight,
            ) {
                InLanguage(language) {
                // What the status bar sits on: his background colour, or his picture
                // under its scrim, so the icons can follow it rather than the phone.
                val context = androidx.compose.ui.platform.LocalContext.current
                val plain = androidx.compose.material3.MaterialTheme.colorScheme.background
                val background = androidx.compose.ui.graphics.Color(plain.red, plain.green, plain.blue)
                var pictureTop by androidx.compose.runtime.remember(shown.backgroundUri) {
                    androidx.compose.runtime.mutableStateOf<androidx.compose.ui.graphics.Color?>(null)
                }
                androidx.compose.runtime.LaunchedEffect(shown.backgroundUri) {
                    val uri = shown.backgroundUri
                    pictureTop = uri?.let { BackgroundImage.load(context, it) }?.let { topAverage(it) }
                }
                val backdrop = pictureTop?.let { scrimmedPicture(it, background, shown.backgroundDim) }
                    ?: background
                val barView = androidx.compose.ui.platform.LocalView.current
                val barWindow = androidx.compose.runtime.remember(barView) {
                    barView.context.activityBehind()?.window
                }
                androidx.compose.runtime.SideEffect {
                    applyBarIcons(barWindow, barView, lightIcons = isDarkBehind(backdrop))
                }
                androidx.compose.runtime.CompositionLocalProvider(LocalBarBackdrop provides backdrop) {
                FileFlowApp(
                    language = language,
                    onLanguageChange = { chosen ->
                        // Everything the app needs is written first, and the screens are told
                        // next; the phone is handed the choice last, because applying it may
                        // recreate this activity or finish it underneath us.
                        languageStore.remember(chosen)
                        language = chosen
                        languageStore.tellThePhone(chosen)
                    },
                    theme = theme,
                    onThemeChange = { chosen ->
                        themeStore.save(chosen)
                        theme = chosen
                    },
                    onThemePreview = { shown -> preview = shown },
                    previewTheme = preview,
                    incomingArchive = incomingArchive,
                    onIncomingArchiveDismissed = { incomingArchive = null },
                    incomingText = incomingText,
                    onIncomingTextDismissed = { incomingText = null },
                    incomingUnknown = incomingUnknown,
                    onIncomingUnknownDismissed = { incomingUnknown = null },
                    openAutomationRun = openAutomationRun,
                    onAutomationRunOpened = { openAutomationRun = null },
                    openPanel = openPanel,
                    onPanelOpened = { openPanel = null },
                )
                }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // A .cat file opened from another app is a rule, not a note and not an archive: it goes
        // to the script editor with its text in the field, and the automations place is what
        // opens. The other two routes are told it is not theirs, so a provider that guesses the
        // wrong type cannot send the same file down two paths at once.
        // What arrived is worked out from its own bytes rather than from the label another
        // app put on it, and routed from that. One place, because every way in - open,
        // share, a notification - hands over the same thing.
        routeIncoming(intent)
        openAutomationRun = intent?.getStringExtra(AutomationNotifications.EXTRA_RUN_ID)
        openPanel = ShortcutTarget.of(intent) ?: openPanel
    }

    /**
     * Works out what another app handed over, and sends it where it belongs.
     *
     * He asked for the app to take any file and decide by what it is, not by what the other
     * app called it: a file manager labels everything application/octet-stream, and a
     * download can arrive as text/plain. So the first bytes are read here, the kind is
     * decided from them with the name and type as hints, and the route follows the kind.
     *
     * Everything is written to the trace before anything acts, including the read's own
     * outcome afterwards, because a hand-over that lands on the ordinary screen cannot
     * otherwise be described from his side.
     */
    private fun routeIncoming(intent: Intent?) {
        val uri = incomingUri(intent)
        if (uri == null) {
            runCatching { IncomingTrace.record(this, intent, null, "none") }
            return
        }
        val name = runCatching { displayNameOf(uri) ?: uri.lastPathSegment }.getOrNull()
        // The first bytes of the file decide what it is, and reading them opens the file:
        // that belongs off the main thread, where it cannot hold up the screen. What he
        // tapped is claimed straight away so a slow read never looks like a dead tap.
        lifecycleScope.launch {
            val head = withContext(Dispatchers.IO) { readHead(uri) }
            val kind = IncomingFile.kindOf(intent?.type, name, head)
            routeIncoming(uri = uri, intent = intent, name = name, kind = kind)
        }
    }

    /** Sends the file down the one route it belongs to, once its first bytes are read. */
    private fun routeIncoming(uri: Uri, intent: Intent?, name: String?, kind: IncomingFile.Kind) {
        // One route at a time: a file is never two of these.
        incomingArchive = null
        incomingText = null
        incomingUnknown = null
        val route = when (kind) {
            IncomingFile.Kind.ARCHIVE -> {
                incomingArchive = uri
                "archive"
            }
            IncomingFile.Kind.SCRIPT -> {
                // Claimed before it is read: the editor opens on this alone, so the file's
                // text arriving late fills an editor that is already on screen instead of
                // making him wait on the ordinary screen wondering whether the tap did
                // anything.
                PendingScript.claim(name)
                openPanel = ShortcutTarget.AUTOMATIONS
                readScript(uri)
                "script (.cat)"
            }
            IncomingFile.Kind.TEXT -> {
                incomingText = uri
                "text"
            }
            IncomingFile.Kind.UNKNOWN -> {
                incomingUnknown = name ?: uri.toString()
                "none"
            }
        }
        runCatching {
            IncomingTrace.record(
                context = this,
                intent = intent,
                name = name,
                route = route,
                kind = kind.name.lowercase(),
                outcome = when (kind) {
                    IncomingFile.Kind.SCRIPT -> "reading"
                    IncomingFile.Kind.UNKNOWN -> "nothing read: the app cannot show this kind"
                    else -> "handed to " + route
                },
            )
        }
    }

    /** The uri another app handed over, from an open or a share. */
    private fun incomingUri(intent: Intent?): Uri? = when (intent?.action) {
        Intent.ACTION_VIEW -> intent.data
        Intent.ACTION_SEND -> @Suppress("DEPRECATION")
        intent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
        else -> null
    }

    /**
     * The first bytes of the file, or null when they cannot be read.
     *
     * A provider that withholds the grant fails here; that is not fatal, because the name
     * and the type are still there to go on, and the trace says which happened.
     */
    private fun readHead(uri: Uri): ByteArray? = runCatching {
        contentResolver.openInputStream(uri)?.use { input ->
            val buffer = ByteArray(1024)
            val read = input.read(buffer)
            if (read > 0) buffer.copyOf(read) else ByteArray(0)
        }
    }.getOrNull()


    /** The name the provider gives a file, which a content uri does not carry in its path. */
    private fun displayNameOf(uri: Uri): String? = runCatching {
        contentResolver.query(
            uri,
            arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    }.getOrNull()

    /**
     * Reads a .cat file into the editor's hands.
     *
     * A file that cannot be read is not put anywhere: an empty script in the editor would look
     * like the file was empty rather than like the app was not allowed to open it.
     */
    private fun readScript(uri: Uri) {
        // The grant that comes with a view intent lasts while this activity does, which is long
        // enough for one read; a provider that withholds it fails here and says so.
        lifecycleScope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
            }
            // A read that failed or came back empty says so: an editor that opens with nothing
            // in it looks like the file was empty rather than like the app could not open it.
            if (text.isNullOrBlank()) {
                runCatching { IncomingTrace.outcome(this@MainActivity, "read failed or empty") }
                PendingScript.failed()
            } else {
                runCatching { IncomingTrace.outcome(this@MainActivity, "read " + text.length + " characters") }
                PendingScript.offer(text)
            }
        }
    }
}
