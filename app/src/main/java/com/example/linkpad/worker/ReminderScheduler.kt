package com.example.linkpad.worker

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

class ReminderScheduler(private val context: Context) {

    fun schedule(noteId: Long, triggerAtMillis: Long) {
        val delayMs = (triggerAtMillis - System.currentTimeMillis()).coerceAtLeast(1_000L)
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(ReminderWorker.KEY_NOTE_ID to noteId))
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            workName(noteId),
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancel(noteId: Long) {
        WorkManager.getInstance(context).cancelUniqueWork(workName(noteId))
    }

    private fun workName(noteId: Long): String = "linkpad_reminder_$noteId"
}
