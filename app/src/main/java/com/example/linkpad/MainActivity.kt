package com.example.linkpad

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.linkpad.data.preferences.AppearanceConfig
import com.example.linkpad.data.preferences.ThemeMode
import com.example.linkpad.notification.LinkNotificationManager
import com.example.linkpad.ui.navigation.LinkPadNavHost
import com.example.linkpad.ui.theme.LinkPadTheme
import com.example.linkpad.update.UpdateCheckWorker

class MainActivity : FragmentActivity() {

    private var pendingNoteId by mutableStateOf<Long?>(null)
    private var pendingCreateNote by mutableStateOf(false)
    private var pendingOpenUpdateDialog by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        // Zero pre-draw blocking: render immediately with OLED dark default and adapt reactively in-place
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        readDeepLinkIntent(intent)

        val app = application as LinkPadApplication

        setContent {
            val appearanceConfig by app.appearancePreferences.configFlow.collectAsStateWithLifecycle(
                initialValue = AppearanceConfig()
            )
            val systemDark = isSystemInDarkTheme()
            val isDarkTheme = when (appearanceConfig.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK, ThemeMode.AMOLED -> true
            }

            // Update system bar icon contrast in-place without ever calling recreate() or setDefaultNightMode()
            LaunchedEffect(isDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                )
            }

            LinkPadTheme(appearanceConfig = appearanceConfig) {
                LinkPadNavHost(
                    app = app,
                    pendingDeepLinkNoteId = pendingNoteId,
                    pendingCreateNote = pendingCreateNote,
                    pendingOpenUpdateDialog = pendingOpenUpdateDialog,
                    onDeepLinkConsumed = { pendingNoteId = null },
                    onCreateNoteConsumed = { pendingCreateNote = false },
                    onOpenUpdateDialogConsumed = { pendingOpenUpdateDialog = false }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readDeepLinkIntent(intent)
    }

    private fun readDeepLinkIntent(intent: Intent?) {
        val noteId = intent?.getLongExtra(LinkNotificationManager.EXTRA_NOTE_ID, -1L) ?: -1L
        if (noteId > 0L) {
            pendingNoteId = noteId
            intent?.removeExtra(LinkNotificationManager.EXTRA_NOTE_ID)
        }
        if (intent?.getBooleanExtra(LinkNotificationManager.EXTRA_CREATE_NOTE, false) == true) {
            pendingCreateNote = true
            intent.removeExtra(LinkNotificationManager.EXTRA_CREATE_NOTE)
        }
        if (intent?.getBooleanExtra(UpdateCheckWorker.EXTRA_OPEN_UPDATE_DIALOG, false) == true) {
            pendingOpenUpdateDialog = true
            intent.removeExtra(UpdateCheckWorker.EXTRA_OPEN_UPDATE_DIALOG)
        }
    }
}
