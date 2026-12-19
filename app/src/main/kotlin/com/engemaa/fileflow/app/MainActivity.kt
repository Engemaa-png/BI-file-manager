package com.engemaa.fileflow.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.activity.enableEdgeToEdge
import com.engemaa.fileflow.app.automation.AutomationNotifications
import com.engemaa.fileflow.app.automation.AutomationRunStore
import com.engemaa.fileflow.app.screens.CrashLog
import com.engemaa.fileflow.app.screens.TextFiles
import com.engemaa.fileflow.app.screens.CrashScreen
import com.engemaa.fileflow.app.services.IndexRebuildSchedule

/** The single activity. All screens are Compose. */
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
        incomingArchive = archiveFrom(intent)
        incomingText = textFrom(intent)
        openAutomationRun = intent?.getStringExtra(AutomationNotifications.EXTRA_RUN_ID)
        openPanel = ShortcutTarget.of(intent)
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
        incomingArchive = archiveFrom(intent)
        incomingText = textFrom(intent)
        openAutomationRun = intent?.getStringExtra(AutomationNotifications.EXTRA_RUN_ID)
        openPanel = ShortcutTarget.of(intent)
    }

    /** The uri, when the app was opened to view an archive from somewhere else. */
    private fun archiveFrom(intent: Intent?): Uri? =
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.takeIf { uri -> isArchive(uri, intent.type) }
        } else {
            null
        }

    /** The uri, when the app was opened to read a text file from somewhere else. */
    private fun textFrom(intent: Intent?): Uri? =
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.takeIf { uri ->
                !isArchive(uri, intent.type) &&
                    TextFiles.wants(uri.lastPathSegment, intent.type)
            }
        } else {
            null
        }

    /**
     * Whether a viewed file is an archive.
     *
     * A file manager often hands a zip over as application/octet-stream with the ending as
     * the only clue, which is why the ending is checked as well as the type.
     */
    private fun isArchive(uri: Uri, type: String?): Boolean {
        if (type in ARCHIVE_TYPES) return true
        val ending = TextFiles.extensionOf(uri.lastPathSegment)
        return ending == "zip" || ending == "7z"
    }

    private companion object {
        val ARCHIVE_TYPES = setOf(
            "application/zip",
            "application/x-zip-compressed",
            "application/x-7z-compressed",
        )
    }
}
