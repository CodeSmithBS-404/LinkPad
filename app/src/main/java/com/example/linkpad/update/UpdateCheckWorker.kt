package com.example.linkpad.update

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.linkpad.BuildConfig
import com.example.linkpad.LinkPadApplication
import com.example.linkpad.MainActivity
import com.example.linkpad.R
import java.util.concurrent.TimeUnit

class UpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? LinkPadApplication ?: return Result.success()
        val settings = app.vaultPreferences.currentSettings()
        if (!settings.autoCheckUpdatesEnabled) return Result.success()

        app.vaultPreferences.setLastUpdateCheckAt(System.currentTimeMillis())
        when (val result = app.updateChecker.checkLatestRelease(BuildConfig.VERSION_NAME)) {
            is UpdateCheckResult.Available -> {
                val release = result.release
                if (release.tagName != settings.lastNotifiedUpdateTag) {
                    showUpdateNotification(applicationContext, release)
                    app.vaultPreferences.setLastNotifiedUpdateTag(release.tagName)
                }
            }
            else -> Unit
        }
        return Result.success()
    }

    companion object {
        const val CHANNEL_UPDATES = "updates_channel"
        const val EXTRA_OPEN_UPDATE_DIALOG = "extra_open_update_dialog"
        private const val UPDATE_NOTIFICATION_ID = 77_001
        private const val PERIODIC_WORK_NAME = "linkpad_periodic_update_check"
        const val LAUNCH_CHECK_THROTTLE_MS = 6L * 60L * 60L * 1000L

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_UPDATES,
                context.getString(R.string.updates_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.updates_channel_desc)
            }
            manager.createNotificationChannel(channel)
        }

        fun schedulePeriodicCheck(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .build()
            val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(24, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun showUpdateNotification(context: Context, release: ReleaseInfo) {
            ensureChannel(context)
            val bodyLine = release.releaseNotes
                .lineSequence()
                .map { it.trim().trimStart('#', '-', '*', ' ') }
                .firstOrNull { it.isNotEmpty() }
                ?: "Tap to download and install the latest build."

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_OPEN_UPDATE_DIALOG, true)
            }
            val openPending = PendingIntent.getActivity(
                context,
                UPDATE_NOTIFICATION_ID + 1,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val downloadTarget = release.apkDownloadUrl ?: release.htmlUrl
            val downloadIntent = Intent(Intent.ACTION_VIEW, downloadTarget.toUri()).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            val downloadPending = PendingIntent.getActivity(
                context,
                UPDATE_NOTIFICATION_ID + 2,
                downloadIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_UPDATES)
                .setSmallIcon(R.drawable.ic_tile_linkpad)
                .setContentTitle("LinkPad ${release.tagName} is available")
                .setContentText(bodyLine)
                .setStyle(NotificationCompat.BigTextStyle().bigText(bodyLine))
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(openPending)
                .addAction(0, "Download", downloadPending)
                .build()

            try {
                NotificationManagerCompat.from(context).notify(UPDATE_NOTIFICATION_ID, notification)
            } catch (_: SecurityException) {
                // Notification permission not granted
            }
        }
    }
}
