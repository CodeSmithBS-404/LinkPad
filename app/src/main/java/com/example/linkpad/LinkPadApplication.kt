package com.example.linkpad

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.util.Log
import androidx.work.Configuration
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.request.crossfade
import com.example.linkpad.audio.SaveSoundPlayer
import com.example.linkpad.data.LinkNoteRepository
import com.example.linkpad.data.backup.BackupManager
import com.example.linkpad.data.local.LinkPadDatabase
import com.example.linkpad.data.local.LocalThumbnailStore
import com.example.linkpad.data.local.VaultFileStore
import com.example.linkpad.data.metadata.MetadataFetcher
import com.example.linkpad.data.preferences.AppearancePreferences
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

class LinkPadApplication : Application(), Configuration.Provider, SingletonImageLoader.Factory {

    /**
     * App-scoped IO coroutine scope that survives Activity.finish() (e.g. ShareReceiverActivity).
     */
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(Log.ERROR)
            .build()

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return ImageLoader.Builder(context)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.15)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_cache"))
                    .maxSizeBytes(40L * 1024L * 1024L) // 40 MB cap
                    .build()
            }
            .crossfade(true)
            .build()
    }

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

    val appearancePreferences: AppearancePreferences by lazy {
        AppearancePreferences(this)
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

    val videoNoteAiEngine: com.example.linkpad.ai.VideoNoteAiEngine by lazy {
        com.example.linkpad.ai.VideoNoteAiEngine()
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

    @Volatile
    private var startedActivityCount = 0

    override fun onCreate() {
        super.onCreate()

        // Release static AudioTrack resources immediately when the app goes to background
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) {
                startedActivityCount++
            }
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) {
                startedActivityCount = (startedActivityCount - 1).coerceAtLeast(0)
                if (startedActivityCount == 0 && !activity.isChangingConfigurations) {
                    saveSoundPlayer.release()
                }
            }
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })

        try {
            notificationManager.ensureChannels()
            UpdateCheckWorker.ensureChannel(this)
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to ensure notification channels", t)
        }

        applicationScope.launch {
            try {
                appearancePreferences.runLayoutSchemaMigrationIfNeeded()
            } catch (t: Throwable) {
                Log.e(TAG, "Failed layout schema migration", t)
            }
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
                val removed = repository.cleanupOrphanBlankNotes()
                if (removed > 0) Log.d(TAG, "Cleaned up $removed orphaned blank note(s)")
            } catch (t: Throwable) {
                Log.e(TAG, "Failed blank note cleanup", t)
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

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_BACKGROUND) {
            saveSoundPlayer.release()
        }
    }

    companion object {
        private const val TAG = "LinkPadStartup"
    }
}
