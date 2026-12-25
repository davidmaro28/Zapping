package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.configureAppCheck
import com.example.data.local.LocalUserDataStore
import com.example.ui.screens.MainShellScreen
import com.example.ui.theme.PulsoDiarioTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check for the optional AI Daily Digest (no login or personal data).
        configureAppCheck(this, intent)

        // Enable edge-to-edge editorial layout.
        enableEdgeToEdge()

        val localStore = LocalUserDataStore.getInstance(this)
        setContent {
            val prefs by localStore.preferences.collectAsStateWithLifecycle()
            val isDark = prefs.darkMode
            val view = LocalView.current
            SideEffect {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !isDark
                    isAppearanceLightNavigationBars = !isDark
                }
            }
            PulsoDiarioTheme(darkTheme = isDark) {
                MainShellScreen()
            }
        }
    }
}
