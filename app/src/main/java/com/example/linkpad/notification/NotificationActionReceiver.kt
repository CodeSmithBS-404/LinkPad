package com.example.linkpad.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import com.example.linkpad.LinkPadApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? LinkPadApplication ?: return
        val noteId = intent.getLongExtra(LinkNotificationManager.EXTRA_NOTE_ID, -1L)
        val notificationId = intent.getIntExtra(LinkNotificationManager.EXTRA_NOTIFICATION_ID, -1)
        if (noteId <= 0L) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = app.vaultPreferences.currentSettings()
                when (intent.action) {
                    LinkNotificationManager.ACTION_ADD_NOTE -> {
                        val replyBundle = RemoteInput.getResultsFromIntent(intent)
                        val replyText = replyBundle?.getCharSequence(LinkNotificationManager.KEY_REMOTE_NOTE_TEXT)?.toString()
                        if (!replyText.isNullOrBlank()) {
                            val updated = app.repository.appendNoteText(noteId, replyText)
                            app.saveSoundPlayer.play(settings.soundPreset)
                            if (updated != null) {
                                val isReminder = intent.getBooleanExtra(LinkNotificationManager.EXTRA_IS_REMINDER, false)
                                if (isReminder) {
                                    app.notificationManager.showReminderNotification(updated, settings.hideContentOnLockscreen)
                                } else {
                                    app.notificationManager.showSavedNotification(updated, settings.hideContentOnLockscreen)
                                }
                            }
                        }
                    }

                    LinkNotificationManager.ACTION_MOVE_TO_VAULT -> {
                        val existing = app.repository.getNoteById(noteId)
                        if (existing != null && !existing.isHidden) {
                            app.repository.setHidden(existing, hidden = true)
                            app.saveSoundPlayer.playVaultAction(settings.soundPreset)
                        }
                        if (notificationId > 0) {
                            app.notificationManager.cancelNotification(notificationId)
                        }
                    }

                    LinkNotificationManager.ACTION_SNOOZE_1H -> {
                        val oneHourLater = System.currentTimeMillis() + 60L * 60L * 1000L
                        app.repository.setReminder(noteId, oneHourLater)
                        if (notificationId > 0) {
                            app.notificationManager.cancelNotification(notificationId)
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
