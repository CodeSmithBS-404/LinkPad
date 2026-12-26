package com.example.linkpad.ui.components

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.linkpad.data.model.AttachmentMeta
import java.io.File

fun openPrivateAttachment(
    context: Context,
    attachment: AttachmentMeta,
    onError: (String) -> Unit
) {
    try {
        val file = File(attachment.path)
        if (!file.exists()) {
            onError("File not found")
            return
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, attachment.mimeType.ifBlank { "*/*" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        onError("No app found to open ${attachment.displayName}")
    }
}
