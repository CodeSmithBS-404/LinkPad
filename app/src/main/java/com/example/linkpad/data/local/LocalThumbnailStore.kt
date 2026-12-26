package com.example.linkpad.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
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

                val rawBytes = response.body.bytes()
                if (rawBytes.isEmpty() || rawBytes.size > MAX_IMAGE_BYTES) return@withContext null

                // Reject tiny favicons / low-res icons so they are never stretched full-bleed
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
                if (!isValidThumbnailDimensions(bounds.outWidth, bounds.outHeight)) {
                    return@withContext null
                }

                // Preserve crisp original bytes directly if valid and <= 2 MB and width <= 1440px
                val needsResize = bounds.outWidth > MAX_WIDTH_PX
                val finalBytes: ByteArray
                val extension: String

                if (!needsResize && rawBytes.size <= DIRECT_SAVE_MAX_BYTES) {
                    finalBytes = rawBytes
                    extension = when {
                        contentType.contains("png") -> "png"
                        contentType.contains("webp") -> "webp"
                        contentType.contains("gif") -> "gif"
                        else -> "jpg"
                    }
                } else {
                    val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                        ?: return@withContext null
                    val targetBmp = if (decoded.width > MAX_WIDTH_PX) {
                        val scale = MAX_WIDTH_PX.toFloat() / decoded.width.toFloat()
                        val newH = (decoded.height * scale).toInt().coerceAtLeast(1)
                        Bitmap.createScaledBitmap(decoded, MAX_WIDTH_PX, newH, true).also {
                            if (it !== decoded) decoded.recycle()
                        }
                    } else {
                        decoded
                    }
                    val stream = ByteArrayOutputStream()
                    targetBmp.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)
                    targetBmp.recycle()
                    finalBytes = stream.toByteArray()
                    extension = "jpg"
                }

                val file = File(targetDir, "thumb_${UUID.randomUUID()}.$extension")
                file.writeBytes(finalBytes)
                file.absolutePath
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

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

    /**
     * Checks natural image dimensions without decoding full pixels.
     * Returns true if the file is missing, unreadable, or smaller than 240x140 px.
     */
    fun isLowResThumbnail(path: String?): Boolean {
        if (path.isNullOrBlank()) return true
        return try {
            val file = File(path)
            if (!file.exists()) return true
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            !isValidThumbnailDimensions(bounds.outWidth, bounds.outHeight)
        } catch (_: Exception) {
            true
        }
    }

    suspend fun deleteIfLowRes(path: String?): Boolean = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext false
        if (isLowResThumbnail(path)) {
            deleteThumbnail(path)
            true
        } else {
            false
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
        const val MIN_THUMB_WIDTH_PX = 240
        const val MIN_THUMB_HEIGHT_PX = 140
        private const val MAX_IMAGE_BYTES = 10 * 1024 * 1024 // 10 MB download ceiling
        private const val DIRECT_SAVE_MAX_BYTES = 2 * 1024 * 1024 // 2 MB lossless passthrough
        private const val MAX_WIDTH_PX = 1440
        private const val JPEG_QUALITY = 92

        fun isValidThumbnailDimensions(width: Int, height: Int): Boolean =
            width >= MIN_THUMB_WIDTH_PX && height >= MIN_THUMB_HEIGHT_PX

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .callTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }
}
