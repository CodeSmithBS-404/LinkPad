package com.example.linkpad

import android.app.Application
import android.util.Log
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
import com.example.linkpad.update.ApkDownloaderAndInstaller
import com.example.linkpad.update.GitHubUpdateChecker
import com.example.linkpad.update.UpdateCheckResult
import com.example.linkpad.update.UpdateCheckWorker
import com.example.linkpad.worker.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class LinkPadApplication : Application() {

    /**
     * App-scoped IO coroutine scope that survives Activity.finish() (e.g. ShareReceiverActivity).
     */
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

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

    val appearancePreferences: com.example.linkpad.data.preferences.AppearancePreferences by lazy {
        com.example.linkpad.data.preferences.AppearancePreferences(this)
    }

    val saveSoundPlayer: SaveSoundPlayer by lazy {
        SaveSoundPlayer(this)
    }

    val notificationManager: LinkNotificationManager by lazy {
        LinkNotificationManager(this)
    }

    val updateChecker: GitHubUpdateChecker by lazy {
        GitHubUpdateChecker()
    }

    val apkDownloader: ApkDownloaderAndInstaller by lazy {
        ApkDownloaderAndInstaller(this)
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

        try {
            notificationManager.ensureChannels()
            UpdateCheckWorker.ensureChannel(this)
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to ensure notification channels", t)
        }

        applicationScope.launch {
            try {
                thumbnailStore.prepareDirectories()
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to prepare thumbnail directories", t)
            }

            try {
                fileStore.prepareDirectories()
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to prepare file vault directories", t)
            }

            try {
                DirectShareShortcuts.publish(this@LinkPadApplication)
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to publish Direct Share shortcuts", t)
            }

            try {
                val settings = vaultPreferences.currentSettings()
                if (settings.quickCaptureNotificationEnabled) {
                    notificationManager.showQuickCaptureBar()
                }
                if (settings.autoCheckUpdatesEnabled) {
                    UpdateCheckWorker.schedulePeriodicCheck(this@LinkPadApplication)
                    val elapsed = System.currentTimeMillis() - settings.lastUpdateCheckAt
                    if (elapsed >= UpdateCheckWorker.LAUNCH_CHECK_THROTTLE_MS) {
                        vaultPreferences.setLastUpdateCheckAt(System.currentTimeMillis())
                        when (val res = updateChecker.checkLatestRelease(BuildConfig.VERSION_NAME)) {
                            is UpdateCheckResult.Available -> {
                                if (res.release.tagName != settings.lastNotifiedUpdateTag) {
                                    UpdateCheckWorker.showUpdateNotification(this@LinkPadApplication, res.release)
                                    vaultPreferences.setLastNotifiedUpdateTag(res.release.tagName)
                                }
                            }
                            else -> Unit
                        }
                    }
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Failed background startup tasks", t)
            }
        }
    }

    companion object {
        private const val TAG = "LinkPadStartup"
    }
}
