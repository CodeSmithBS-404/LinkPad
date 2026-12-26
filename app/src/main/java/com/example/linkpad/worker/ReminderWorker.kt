package com.example.linkpad.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.linkpad.LinkPadApplication

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val noteId = inputData.getLong(KEY_NOTE_ID, -1L)
        if (noteId <= 0L) return Result.success()

        val app = applicationContext as? LinkPadApplication ?: return Result.failure()
        val note = app.database.linkNoteDao().getById(noteId) ?: return Result.success()

        NotificationHelper.showReminderNotification(
            context = applicationContext,
            noteId = note.id,
            title = if (note.isHidden) "Saved Vault Link" else note.title,
            url = if (note.isHidden) "Tap to open LinkPad" else note.url
        )

        app.database.linkNoteDao().updateReminder(note.id, null)
        return Result.success()
    }

    companion object {
        const val KEY_NOTE_ID = "note_id"
    }
}
