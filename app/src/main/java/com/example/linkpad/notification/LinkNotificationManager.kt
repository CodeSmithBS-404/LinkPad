package com.example.linkpad.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.example.linkpad.MainActivity
import com.example.linkpad.R
import com.example.linkpad.data.local.LinkNoteEntity
import com.example.linkpad.data.metadata.Platform
import com.example.linkpad.data.model.EntryType
import com.example.linkpad.domain.dsa.ThumbnailLruCache
import com.example.linkpad.ui.share.ShareReceiverActivity
import com.example.linkpad.util.DateTimeFormatter
import java.io.File

class LinkNotificationManager(private val context: Context) {

    private val thumbnailCache = ThumbnailLruCache()

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val savedChannel = NotificationChannel(
            CHANNEL_SAVED,
            context.getString(R.string.saved_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.saved_channel_desc)
            setSound(null, null)
        }

        val reminderChannel = NotificationChannel(
            CHANNEL_REMINDERS,
            context.getString(R.string.reminder_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.reminder_channel_desc)
        }

        val quickCaptureChannel = NotificationChannel(
            CHANNEL_QUICK_CAPTURE,
            context.getString(R.string.quick_capture_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.quick_capture_channel_desc)
            setShowBadge(false)
            setSound(null, null)
        }

        manager.createNotificationChannels(listOf(savedChannel, reminderChannel, quickCaptureChannel))
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showSavedNotification(
        entity: LinkNoteEntity,
        hideContentOnLockscreen: Boolean
    ) {
        postRichCard(
            entity = entity,
            channelId = CHANNEL_SAVED,
            notificationId = savedNotificationId(entity.id),
            isReminder = false,
            hideContentOnLockscreen = hideContentOnLockscreen
        )
    }

    fun showReminderNotification(
        entity: LinkNoteEntity,
        hideContentOnLockscreen: Boolean
    ) {
        postRichCard(
            entity = entity,
            channelId = CHANNEL_REMINDERS,
            notificationId = reminderNotificationId(entity.id),
            isReminder = true,
            hideContentOnLockscreen = hideContentOnLockscreen
        )
    }

    fun cancelNotification(notificationId: Int) {
        runCatching { NotificationManagerCompat.from(context).cancel(notificationId) }
    }

    fun showQuickCaptureBar() {
        ensureChannels()
        if (!hasNotificationPermission()) return

        val clipboardIntent = Intent(context, ShareReceiverActivity::class.java).apply {
            action = ShareReceiverActivity.ACTION_SAVE_CLIPBOARD
            putExtra(ShareReceiverActivity.EXTRA_READ_CLIPBOARD, true)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val clipboardPending = PendingIntent.getActivity(
            context,
            REQ_QUICK_CLIPBOARD,
            clipboardIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val newNoteIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_CREATE_NOTE, true)
        }
        val newNotePending = PendingIntent.getActivity(
            context,
            REQ_QUICK_NOTE,
            newNoteIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val openAppPending = PendingIntent.getActivity(
            context,
            REQ_QUICK_OPEN,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_QUICK_CAPTURE)
            .setSmallIcon(R.drawable.ic_tile_linkpad)
            .setContentTitle("LinkPad Quick Capture")
            .setContentText("Save a copied link or start a quick note anytime")
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppPending)
            .addAction(0, "Save Copied Link", clipboardPending)
            .addAction(0, "New Quick Note", newNotePending)
            .build()

        notifySafely(QUICK_CAPTURE_NOTIFICATION_ID, notification)
    }

    fun hideQuickCaptureBar() {
        cancelNotification(QUICK_CAPTURE_NOTIFICATION_ID)
    }

    private fun postRichCard(
        entity: LinkNoteEntity,
        channelId: String,
        notificationId: Int,
        isReminder: Boolean,
        hideContentOnLockscreen: Boolean
    ) {
        ensureChannels()
        if (!hasNotificationPermission()) return

        val maskLockscreen = entity.isHidden || hideContentOnLockscreen
        val platform = Platform.fromKey(entity.platform)
        val entryType = EntryType.fromKey(entity.entryType)
        val badgeText = if (entryType == EntryType.LINK) platform.displayName else entryType.label
        val timestampText = DateTimeFormatter.formatTimestamp(
            if (isReminder && entity.reminderAt != null) entity.reminderAt else entity.createdAt
        )
        val bodySummary = buildString {
            append(badgeText)
            append(" • ")
            append(timestampText)
            if (entity.note.isNotBlank()) {
                append("\n")
                append(entity.note.take(140))
            }
        }

        val bigBitmap = if (entity.isHidden) {
            renderProtectedBitmap()
        } else {
            loadSafeThumbnail(entity.localThumbnailPath) ?: renderPlatformBitmap(platform, badgeText)
        }

        // Content intent opens note inside LinkPad
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_NOTE_ID, entity.id)
        }
        val openAppPending = PendingIntent.getActivity(
            context,
            notificationId + 1,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Action 1: Open URL directly (or note inside app if no URL)
        val openActionIntent = if (!entity.isHidden && !entity.url.isNullOrBlank()) {
            Intent(Intent.ACTION_VIEW, entity.url.toUri()).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
        } else {
            openAppIntent
        }
        val openActionPending = PendingIntent.getActivity(
            context,
            notificationId + 2,
            openActionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Action 2: Inline RemoteInput "Add Note"
        val remoteInput = RemoteInput.Builder(KEY_REMOTE_NOTE_TEXT)
            .setLabel("Add or append a note...")
            .build()
        val addNoteIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_ADD_NOTE
            putExtra(EXTRA_NOTE_ID, entity.id)
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(EXTRA_IS_REMINDER, isReminder)
        }
        val addNoteFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val addNotePending = PendingIntent.getBroadcast(
            context,
            notificationId + 3,
            addNoteIntent,
            addNoteFlags
        )
        val addNoteAction = NotificationCompat.Action.Builder(
            R.drawable.ic_tile_linkpad,
            "Add Note",
            addNotePending
        ).addRemoteInput(remoteInput).build()

        // Privacy-aware public lockscreen version
        val publicBuilder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(if (maskLockscreen) R.drawable.ic_lock_notif else R.drawable.ic_tile_linkpad)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        val publicVersion = if (maskLockscreen) {
            publicBuilder
                .setContentTitle("LinkPad • Protected item")
                .setContentText("Unlock to view details")
                .build()
        } else {
            publicBuilder
                .setContentTitle(entity.title)
                .setContentText("$badgeText • $timestampText")
                .setLargeIcon(bigBitmap)
                .build()
        }

        val displayTitle = if (entity.isHidden) "Protected Vault item" else entity.title
        val displaySubtext = if (isReminder) "Revisit Reminder • $badgeText" else "Saved • $badgeText"

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(if (entity.isHidden) R.drawable.ic_lock_notif else R.drawable.ic_tile_linkpad)
            .setContentTitle(displayTitle)
            .setContentText(if (entity.isHidden) "Unlock LinkPad to view" else bodySummary)
            .setSubText(displaySubtext)
            .setAutoCancel(true)
            .setPriority(if (isReminder) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setContentIntent(openAppPending)
            .addAction(0, "Open", openActionPending)

        if (!entity.isHidden) {
            builder.setLargeIcon(bigBitmap)
            builder.setStyle(
                NotificationCompat.BigPictureStyle()
                    .bigPicture(bigBitmap)
                    .bigLargeIcon(null as Bitmap?)
                    .setBigContentTitle(entity.title)
                    .setSummaryText(bodySummary)
            )
            builder.addAction(addNoteAction)

            // Action 3: Move to Vault
            val vaultIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = ACTION_MOVE_TO_VAULT
                putExtra(EXTRA_NOTE_ID, entity.id)
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            }
            val vaultPending = PendingIntent.getBroadcast(
                context,
                notificationId + 4,
                vaultIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(R.drawable.ic_lock_notif, "Move to Vault", vaultPending)
        }

        if (isReminder) {
            // Action 4: Snooze 1h
            val snoozeIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = ACTION_SNOOZE_1H
                putExtra(EXTRA_NOTE_ID, entity.id)
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            }
            val snoozePending = PendingIntent.getBroadcast(
                context,
                notificationId + 5,
                snoozeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Snooze 1h", snoozePending)
        }

        notifySafely(notificationId, builder.build())
    }

    private fun notifySafely(id: Int, notification: android.app.Notification) {
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // Permission revoked at runtime
        }
    }

    private fun loadSafeThumbnail(path: String?): Bitmap? {
        if (path.isNullOrBlank()) return null
        thumbnailCache.get(path)?.let { return it }
        val file = File(path)
        if (!file.exists()) return null

        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sampleSize = 1
            while (
                bounds.outWidth / sampleSize > MAX_BMP_WIDTH ||
                bounds.outHeight / sampleSize > MAX_BMP_HEIGHT
            ) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return null
            val result = if (decoded.width > MAX_BMP_WIDTH || decoded.height > MAX_BMP_HEIGHT) {
                val scale = minOf(
                    MAX_BMP_WIDTH.toFloat() / decoded.width,
                    MAX_BMP_HEIGHT.toFloat() / decoded.height
                )
                val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
                val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }
            thumbnailCache.put(path, result)
            result
        } catch (_: Exception) {
            null
        }
    }

    private fun renderPlatformBitmap(platform: Platform, label: String): Bitmap {
        val width = MAX_BMP_WIDTH
        val height = MAX_BMP_HEIGHT
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565)
        val canvas = Canvas(bitmap)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                platform.accentColor.toArgb(),
                platform.gradientEndColor.toArgb(),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x33FFFFFF
        }
        canvas.drawRoundRect(RectF(width / 2f - 150f, height / 2f - 48f, width / 2f + 150f, height / 2f + 48f), 48f, 48f, pillPaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 46f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val y = height / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(label, width / 2f, y, textPaint)
        return bitmap
    }

    private fun renderProtectedBitmap(): Bitmap {
        val bitmap = Bitmap.createBitmap(MAX_BMP_WIDTH, MAX_BMP_HEIGHT, Bitmap.Config.RGB_565)
        val canvas = Canvas(bitmap)
        canvas.drawColor(0xFF141821.toInt())
        return bitmap
    }

    companion object {
        const val CHANNEL_SAVED = "link_saved_channel"
        const val CHANNEL_REMINDERS = "reminders_channel"
        const val CHANNEL_QUICK_CAPTURE = "quick_capture_channel"

        const val ACTION_ADD_NOTE = "com.example.linkpad.ACTION_ADD_NOTE"
        const val ACTION_MOVE_TO_VAULT = "com.example.linkpad.ACTION_MOVE_TO_VAULT"
        const val ACTION_SNOOZE_1H = "com.example.linkpad.ACTION_SNOOZE_1H"

        const val KEY_REMOTE_NOTE_TEXT = "key_remote_note_text"
        const val EXTRA_NOTE_ID = "extra_note_id"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val EXTRA_IS_REMINDER = "extra_is_reminder"
        const val EXTRA_CREATE_NOTE = "extra_create_note"

        private const val QUICK_CAPTURE_NOTIFICATION_ID = 90001
        private const val REQ_QUICK_CLIPBOARD = 90011
        private const val REQ_QUICK_NOTE = 90012
        private const val REQ_QUICK_OPEN = 90013

        private const val MAX_BMP_WIDTH = 720
        private const val MAX_BMP_HEIGHT = 405

        fun savedNotificationId(noteId: Long): Int = 10_000 + (noteId.toInt() and 0xFFFF) * 10
        fun reminderNotificationId(noteId: Long): Int = 200_000 + (noteId.toInt() and 0xFFFF) * 10
    }
}
