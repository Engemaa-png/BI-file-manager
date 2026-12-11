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
            var themeMode by remember { mutableStateOf(themeStore.mode()) }
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            FileFlowTheme(darkTheme = darkTheme) {
                FileFlowApp(
                    themeMode = themeMode,
                    onThemeModeChange = { chosen ->
                        themeStore.setMode(chosen)
                        themeMode = chosen
                    },
                )
            }
        }
    }
}
