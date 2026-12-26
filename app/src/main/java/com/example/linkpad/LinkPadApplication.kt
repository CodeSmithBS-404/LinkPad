package com.example.linkpad

import android.app.Application
import com.example.linkpad.audio.SaveSoundPlayer
import com.example.linkpad.data.LinkNoteRepository
import com.example.linkpad.data.backup.BackupManager
import com.example.linkpad.data.local.LinkPadDatabase
import com.example.linkpad.data.local.LocalThumbnailStore
import com.example.linkpad.data.local.VaultFileStore
import com.example.linkpad.data.metadata.MetadataFetcher
import com.example.linkpad.data.preferences.VaultPreferences
import com.example.linkpad.notification.LinkNotificationManager
import com.example.linkpad.ui.share.DirectShareShortcuts
import com.example.linkpad.worker.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class LinkPadApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: LinkPadDatabase by lazy {
        LinkPadDatabase.getInstance(this)
    }

    val metadataFetcher: MetadataFetcher by lazy {
        MetadataFetcher()
    }

    val thumbnailStore: LocalThumbnailStore by lazy {
        LocalThumbnailStore(this)
    }

    val fileStore: VaultFileStore by lazy {
        VaultFileStore(this)
    }

    val reminderScheduler: ReminderScheduler by lazy {
        ReminderScheduler(this)
    }

    val vaultPreferences: VaultPreferences by lazy {
        VaultPreferences(this)
    }

    val saveSoundPlayer: SaveSoundPlayer by lazy {
        SaveSoundPlayer(this)
    }

    val notificationManager: LinkNotificationManager by lazy {
        LinkNotificationManager(this)
    }

    val backupManager: BackupManager by lazy {
        BackupManager(
            context = this,
            linkNoteDao = database.linkNoteDao(),
            collectionDao = database.collectionDao()
        )
    }

    val repository: LinkNoteRepository by lazy {
        LinkNoteRepository(
            dao = database.linkNoteDao(),
            collectionDao = database.collectionDao(),
            metadataFetcher = metadataFetcher,
            thumbnailStore = thumbnailStore,
            fileStore = fileStore,
            reminderScheduler = reminderScheduler
        )
    }

    override fun onCreate() {
        super.onCreate()
        notificationManager.ensureChannels()
        DirectShareShortcuts.publish(this)

        appScope.launch {
            val settings = vaultPreferences.currentSettings()
            if (settings.quickCaptureNotificationEnabled) {
                notificationManager.showQuickCaptureBar()
            }
        }
    }
}
