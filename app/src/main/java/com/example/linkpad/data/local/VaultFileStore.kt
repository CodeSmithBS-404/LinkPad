package com.example.linkpad.data.local

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import com.example.linkpad.data.model.AttachmentMeta
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class VaultFileStore(private val context: Context) {

    val appFilesDir: File = File(context.filesDir, "app_files")
    val vaultFilesDir: File = File(context.filesDir, "vault_files")

    fun prepareDirectories() {
        ensureDirectoryWithNoMedia(appFilesDir)
        ensureDirectoryWithNoMedia(vaultFilesDir)
    }

    suspend fun importFromUri(
        uri: Uri,
        isHidden: Boolean
    ): AttachmentMeta? = withContext(Dispatchers.IO) {
        val targetDir = if (isHidden) vaultFilesDir else appFilesDir
        ensureDirectoryWithNoMedia(targetDir)

        try {
            val contentResolver = context.contentResolver
            val displayName = queryDisplayName(uri) ?: "file_${System.currentTimeMillis()}"
            val mimeType = contentResolver.getType(uri) ?: inferMimeType(displayName)
            val safeExt = sanitizeExtension(displayName, mimeType)
            val storedFile = File(targetDir, "att_${UUID.randomUUID()}$safeExt")

            val inputStream = contentResolver.openInputStream(uri) ?: return@withContext null
            inputStream.use { input ->
                storedFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }

            if (storedFile.length() == 0L) {
                storedFile.delete()
                return@withContext null
            }

            AttachmentMeta(
                path = storedFile.absolutePath,
                displayName = displayName,
                mimeType = mimeType
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun moveAttachments(
        attachments: List<AttachmentMeta>,
        toHidden: Boolean
    ): List<AttachmentMeta> = withContext(Dispatchers.IO) {
        if (attachments.isEmpty()) return@withContext emptyList()
        val targetDir = if (toHidden) vaultFilesDir else appFilesDir
        ensureDirectoryWithNoMedia(targetDir)

        attachments.map { meta ->
            val source = File(meta.path)
            if (!source.exists()) return@map meta
            val targetPath = resolveTargetPath(
                currentPath = source.absolutePath,
                toHidden = toHidden,
                appFilesDirPath = appFilesDir.absolutePath,
                vaultFilesDirPath = vaultFilesDir.absolutePath
            )
            if (targetPath == source.absolutePath) return@map meta

            val destination = File(targetPath)
            val moved = try {
                if (source.renameTo(destination)) {
                    true
                } else {
                    source.copyTo(destination, overwrite = true)
                    source.delete()
                    true
                }
            } catch (_: Exception) {
                false
            }
            if (moved) meta.copy(path = destination.absolutePath) else meta
        }
    }

    suspend fun deleteAttachments(attachments: List<AttachmentMeta>) = withContext(Dispatchers.IO) {
        attachments.forEach { meta ->
            try {
                val file = File(meta.path)
                if (file.exists() && isManagedPath(file)) {
                    file.delete()
                }
            } catch (_: Exception) {
                // Best-effort cleanup
            }
        }
    }

    private fun isManagedPath(file: File): Boolean {
        val parent = file.parentFile?.absolutePath ?: return false
        return parent == appFilesDir.absolutePath || parent == vaultFilesDir.absolutePath
    }

    private fun queryDisplayName(uri: Uri): String? {
        if (uri.scheme != "content") {
            return uri.lastPathSegment?.substringAfterLast('/')
        }
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun inferMimeType(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
    }

    private fun sanitizeExtension(displayName: String, mimeType: String): String {
        val rawExt = displayName.substringAfterLast('.', "").lowercase()
            .filter { it.isLetterOrDigit() }
            .take(8)
        if (rawExt.isNotEmpty()) return ".$rawExt"
        val fromMime = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
        return if (!fromMime.isNullOrBlank()) ".$fromMime" else ""
    }

    private fun ensureDirectoryWithNoMedia(dir: File) {
        if (!dir.exists()) {
            dir.mkdirs()
        }
        val noMedia = File(dir, ".nomedia")
        if (!noMedia.exists()) {
            runCatching { noMedia.createNewFile() }
        }
    }

    companion object {
        /**
         * Pure path migration helper (unit-testable without Android runtime).
         */
        fun resolveTargetPath(
            currentPath: String,
            toHidden: Boolean,
            appFilesDirPath: String,
            vaultFilesDirPath: String
        ): String {
            val fileName = currentPath.replace('\\', '/').substringAfterLast('/')
            val targetDir = (if (toHidden) vaultFilesDirPath else appFilesDirPath).trimEnd('/', '\\')
            val sep = if (targetDir.contains('\\') && !targetDir.contains('/')) '\\' else '/'
            return "$targetDir$sep$fileName"
        }
    }
}
