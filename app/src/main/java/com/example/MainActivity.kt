package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.integration.AlarmIntegrationManager
import com.example.integration.AppThemeMode
import com.example.integration.IntegrationPrefsStore
import com.example.ui.AppTab
import com.example.ui.SakuHariApp
import com.example.ui.theme.SakuHariTheme

class MainActivity : ComponentActivity() {
    private val pendingTabState = mutableStateOf<AppTab?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AlarmIntegrationManager.ensureNotificationChannels(this)
        AlarmIntegrationManager.rescheduleAllStoredAlarms(this)
        handleIncomingTabIntent(intent)

        val prefsStore = IntegrationPrefsStore.getInstance(this)
        enableEdgeToEdge()
        setContent {
            val appearance by prefsStore.appearance.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val useDarkBars = when (appearance.themeMode) {
                AppThemeMode.SYSTEM -> systemDark
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }
            DisposableEffect(useDarkBars) {
                enableEdgeToEdge(
                    statusBarStyle = if (useDarkBars) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    },
                    navigationBarStyle = if (useDarkBars) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    }
                )
                onDispose {}
            }

            SakuHariTheme(
                themeMode = appearance.themeMode,
                dynamicColor = appearance.useDynamicColor
            ) {
                SakuHariApp(
                    requestedTab = pendingTabState.value,
                    onRequestedTabConsumed = { pendingTabState.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingTabIntent(intent)
    }

    private fun handleIncomingTabIntent(intent: Intent?) {
        val rawTab = intent?.getStringExtra(AlarmIntegrationManager.EXTRA_OPEN_TAB) ?: return
        pendingTabState.value = when (rawTab.uppercase()) {
            "AGENDA" -> AppTab.AGENDA
            "FINANCE" -> AppTab.FINANCE
            "REPORTS" -> AppTab.REPORTS
            "HOME" -> AppTab.HOME
            else -> null
        }
    }
}
