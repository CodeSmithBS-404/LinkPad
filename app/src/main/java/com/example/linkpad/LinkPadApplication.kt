package com.example.linkpad

import android.app.Application
import com.example.linkpad.data.LinkNoteRepository
import com.example.linkpad.data.backup.BackupManager
import com.example.linkpad.data.local.LinkPadDatabase
import com.example.linkpad.data.local.LocalThumbnailStore
import com.example.linkpad.data.metadata.MetadataFetcher
import com.example.linkpad.data.preferences.VaultPreferences
import com.example.linkpad.ui.share.DirectShareShortcuts
import com.example.linkpad.worker.NotificationHelper
import com.example.linkpad.worker.ReminderScheduler

class LinkPadApplication : Application() {

    val database: LinkPadDatabase by lazy {
        LinkPadDatabase.getInstance(this)
    }

    val metadataFetcher: MetadataFetcher by lazy {
        MetadataFetcher()
    }

    val thumbnailStore: LocalThumbnailStore by lazy {
        LocalThumbnailStore(this)
    }

    val reminderScheduler: ReminderScheduler by lazy {
        ReminderScheduler(this)
    }

    val vaultPreferences: VaultPreferences by lazy {
        VaultPreferences(this)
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
            reminderScheduler = reminderScheduler
        )
    }

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.ensureChannel(this)
        DirectShareShortcuts.publish(this)
    }
}
