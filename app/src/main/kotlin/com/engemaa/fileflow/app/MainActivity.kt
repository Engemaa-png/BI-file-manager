package com.engemaa.fileflow.app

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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
                )
            }
        }
    }
}
