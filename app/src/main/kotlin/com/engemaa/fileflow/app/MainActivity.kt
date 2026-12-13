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

/** The single activity. All screens are Compose. */
class MainActivity : ComponentActivity() {

    private var incomingArchive by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // An archive opened from another app arrives as a view intent.
        incomingArchive = archiveFrom(intent)
        setContent {
            val themeStore = remember { ThemeStore(this) }
            var theme by remember { mutableStateOf(themeStore.settings()) }
            val darkTheme = when (theme.mode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            FileFlowTheme(
                darkTheme = darkTheme,
                accentSeed = theme.accentSeed,
                backgroundUri = theme.backgroundUri,
                backgroundDim = theme.backgroundDim,
                textColour = theme.textColour,
                typeface = theme.typeface,
                panelAlpha = theme.panelAlpha,
            ) {
                FileFlowApp(
                    theme = theme,
                    onThemeChange = { chosen ->
                        themeStore.save(chosen)
                        theme = chosen
                    },
                    incomingArchive = incomingArchive,
                    onIncomingArchiveDismissed = { incomingArchive = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingArchive = archiveFrom(intent)
    }

    /** The uri, when the app was opened to view an archive from somewhere else. */
    private fun archiveFrom(intent: Intent?): Uri? =
        if (intent?.action == Intent.ACTION_VIEW) intent.data else null
}
