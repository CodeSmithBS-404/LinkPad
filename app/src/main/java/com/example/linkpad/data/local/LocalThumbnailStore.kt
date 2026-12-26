package com.example.linkpad.data.local

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

class LocalThumbnailStore(
    context: Context,
    private val client: OkHttpClient = defaultClient()
) {

    private val normalDir = File(context.filesDir, "thumbs")
    private val vaultDir = File(context.filesDir, "vault_thumbs")

    fun prepareDirectories() {
        ensureDirectoryWithNoMedia(normalDir)
        ensureDirectoryWithNoMedia(vaultDir)
    }

    suspend fun downloadAndSave(
        remoteUrl: String?,
        isHidden: Boolean
    ): String? = withContext(Dispatchers.IO) {
        if (remoteUrl.isNullOrBlank()) return@withContext null
        val targetDir = if (isHidden) vaultDir else normalDir
        ensureDirectoryWithNoMedia(targetDir)

        try {
            val request = Request.Builder()
                .url(remoteUrl)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
                        "(KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                )
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null

                val contentType = response.header("Content-Type")?.lowercase().orEmpty()
                if (contentType.isNotEmpty() && !contentType.startsWith("image/")) {
                    return@withContext null
                }

                val extension = when {
                    contentType.contains("png") -> "png"
                    contentType.contains("webp") -> "webp"
                    contentType.contains("gif") -> "gif"
                    else -> "jpg"
                }

                val bytes = response.body.bytes()
                if (bytes.isEmpty() || bytes.size > MAX_IMAGE_BYTES) return@withContext null

                val file = File(targetDir, "thumb_${UUID.randomUUID()}.$extension")
                file.writeBytes(bytes)
                file.absolutePath
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Moves a local thumbnail between thumbs/ and vault_thumbs/ when a note's hidden state changes.
     */
    suspend fun moveThumbnail(
        currentPath: String?,
        toHidden: Boolean
    ): String? = withContext(Dispatchers.IO) {
        if (currentPath.isNullOrBlank()) return@withContext null
        val source = File(currentPath)
        if (!source.exists()) return@withContext null

        val targetDir = if (toHidden) vaultDir else normalDir
        ensureDirectoryWithNoMedia(targetDir)

        if (source.parentFile?.absolutePath == targetDir.absolutePath) {
            return@withContext source.absolutePath
        }

        val destination = File(targetDir, source.name)
        return@withContext try {
            if (source.renameTo(destination)) {
                destination.absolutePath
            } else {
                source.copyTo(destination, overwrite = true)
                source.delete()
                destination.absolutePath
            }
        } catch (_: Exception) {
            currentPath
        }
    }

    suspend fun deleteThumbnail(path: String?) = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext
        try {
            val file = File(path)
            if (file.exists() && isManagedPath(file)) {
                file.delete()
            }
        } catch (_: Exception) {
            // Best-effort cleanup
        }
    }

    private fun isManagedPath(file: File): Boolean {
        val parentPath = file.parentFile?.absolutePath ?: return false
        return parentPath == normalDir.absolutePath || parentPath == vaultDir.absolutePath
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
        private const val MAX_IMAGE_BYTES = 6 * 1024 * 1024 // 6 MB

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .callTimeout(8, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }
}
