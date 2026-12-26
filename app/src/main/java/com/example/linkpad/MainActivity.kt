package com.example.linkpad

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.linkpad.data.preferences.AppSettings
import com.example.linkpad.ui.navigation.LinkPadNavHost
import com.example.linkpad.ui.theme.LinkPadTheme
import com.example.linkpad.worker.NotificationHelper

class MainActivity : FragmentActivity() {

    private var pendingNoteId by mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        readDeepLinkIntent(intent)

        val app = application as LinkPadApplication

        setContent {
            val settings by app.vaultPreferences.settingsFlow.collectAsStateWithLifecycle(
                initialValue = AppSettings()
            )
            LinkPadTheme(dynamicColor = settings.dynamicColorEnabled) {
                LinkPadNavHost(
                    app = app,
                    pendingDeepLinkNoteId = pendingNoteId,
                    onDeepLinkConsumed = { pendingNoteId = null }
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
        val noteId = intent?.getLongExtra(NotificationHelper.EXTRA_NOTE_ID, -1L) ?: -1L
        if (noteId > 0L) {
            pendingNoteId = noteId
            intent?.removeExtra(NotificationHelper.EXTRA_NOTE_ID)
        }
    }
}
