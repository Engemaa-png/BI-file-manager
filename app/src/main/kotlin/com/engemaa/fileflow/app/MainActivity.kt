package com.engemaa.fileflow.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.activity.enableEdgeToEdge

/** The single activity. All screens are Compose. */
class MainActivity : ComponentActivity() {

    /**
     * The chosen language, applied to the activity itself.
     *
     * Every window the activity opens, a dialog included, is composed with this context, so
     * this is the one place that decides which language the whole app speaks.
     */
    override fun attachBaseContext(newBase: android.content.Context) {
        // Nothing may throw out of here: an exception in attachBaseContext is a process that
        // dies before it can show anything, which is what an unopenable app looks like.
        val base = runCatching { newBase.inChosenLanguage() }.getOrDefault(newBase)
        super.attachBaseContext(base)
    }

    /**
     * The chosen language reached a screen, so it is a choice that works.
     *
     * The mark that says "being applied" is cleared here, which is what tells the next launch
     * apart from one that died trying to apply the same choice.
     */
    override fun onResume() {
        super.onResume()
        runCatching { LanguageStore(this).started() }
    }

    private var incomingArchive by mutableStateOf<Uri?>(null)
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
        // An archive opened from another app arrives as a view intent.
        incomingArchive = archiveFrom(intent)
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
            FileFlowTheme(
                darkTheme = darkTheme,
                accentSeed = shown.accentSeed,
                backgroundUri = shown.backgroundUri,
                backgroundDim = shown.backgroundDim,
                textColour = shown.textColour,
                typeface = shown.typeface,
                panelAlpha = shown.panelAlpha,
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
                        languageStore.save(chosen)
                        language = chosen
                        // Rebuilding the activity is what makes the dialogs, the notification
                        // text and the layout direction follow the new language; the choice
                        // is already saved, so nothing is lost.
                        recreate()
                    },
                    theme = theme,
                    onThemeChange = { chosen ->
                        themeStore.save(chosen)
                        theme = chosen
                    },
                    onThemePreview = { shown -> preview = shown },
                    incomingArchive = incomingArchive,
                    onIncomingArchiveDismissed = { incomingArchive = null },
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
        openAutomationRun = intent?.getStringExtra(AutomationNotifications.EXTRA_RUN_ID)
        openPanel = ShortcutTarget.of(intent)
    }

    /** The uri, when the app was opened to view an archive from somewhere else. */
    private fun archiveFrom(intent: Intent?): Uri? =
        if (intent?.action == Intent.ACTION_VIEW) intent.data else null
}
