package com.example.linkpad.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import androidx.core.net.toUri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

sealed interface InstallLaunchResult {
    data object LaunchedInstaller : InstallLaunchResult
    data object NeedsInstallPermission : InstallLaunchResult
    data class Failed(val message: String) : InstallLaunchResult
}

class ApkDownloaderAndInstaller(
    private val context: Context,
    private val client: OkHttpClient = defaultClient()
) {

    suspend fun downloadApk(
        downloadUrl: String,
        onProgress: (Float) -> Unit
    ): File? = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Clean older cached APKs / temp files before downloading
        updatesDir.listFiles()?.forEach { oldFile ->
            runCatching { oldFile.delete() }
        }

        val tempFile = File(updatesDir, "LinkPad-update.apk.tmp")
        val targetFile = File(updatesDir, "LinkPad-update.apk")

        try {
            val request = Request.Builder()
                .url(downloadUrl)
                .header("User-Agent", "LinkPad-Android")
                .build()

            client.newCall(request).execute().use { response ->
                if (response.code != 200) return@withContext null
                val body = response.body
                val totalBytes = body.contentLength()
                var bytesRead = 0L
                val buffer = ByteArray(16 * 1024)

                body.byteStream().use { input ->
                    tempFile.outputStream().use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            bytesRead += read
                            if (totalBytes > 0L) {
                                onProgress((bytesRead.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                    }
                }

                // Validate minimum size (> 500 KB) and PK ZIP/APK header bytes
                if (!tempFile.exists() || tempFile.length() <= MIN_APK_BYTES || !hasPkHeader(tempFile)) {
                    tempFile.delete()
                    return@withContext null
                }

                // Atomic rename into final APK location
                val renamed = tempFile.renameTo(targetFile) || run {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                    true
                }
                if (!renamed || !targetFile.exists()) {
                    tempFile.delete()
                    return@withContext null
                }

                onProgress(1f)
                targetFile
            }
        } catch (e: CancellationException) {
            tempFile.delete()
            targetFile.delete()
            throw e
        } catch (_: Exception) {
            tempFile.delete()
            targetFile.delete()
            null
        }
    }

    fun launchInstaller(apkFile: File): InstallLaunchResult {
        if (!apkFile.exists() || apkFile.length() <= MIN_APK_BYTES || !hasPkHeader(apkFile)) {
            return InstallLaunchResult.Failed("Downloaded file is not a valid APK")
        }

        // Verify package identity & strictly higher versionCode before opening system installer
        val archiveInfo: PackageInfo? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageArchiveInfo(
                apkFile.absolutePath,
                PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, 0)
        }

        if (archiveInfo == null) {
            return InstallLaunchResult.Failed("Could not inspect update APK archive")
        }

        val currentVersionCode = getCurrentVersionCode()
        val archiveVersionCode = PackageInfoCompat.getLongVersionCode(archiveInfo)
        val validationError = validateArchive(
            archivePackageName = archiveInfo.packageName,
            archiveVersionCode = archiveVersionCode,
            currentPackageName = context.packageName,
            currentVersionCode = currentVersionCode
        )
        if (validationError != null) {
            return InstallLaunchResult.Failed(validationError)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            runCatching {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    "package:${context.packageName}".toUri()
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(permIntent)
            }
            return InstallLaunchResult.NeedsInstallPermission
        }

        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            InstallLaunchResult.LaunchedInstaller
        } catch (e: Exception) {
            InstallLaunchResult.Failed(e.message ?: "Unable to launch package installer")
        }
    }

    private fun getCurrentVersionCode(): Long {
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
        return PackageInfoCompat.getLongVersionCode(info)
    }

    private fun hasPkHeader(file: File): Boolean {
        return runCatching {
            file.inputStream().use { input ->
                val header = ByteArray(2)
                input.read(header) == 2 && hasZipMagicBytes(header)
            }
        }.getOrDefault(false)
    }

    companion object {
        const val MIN_APK_BYTES = 500L * 1024L // > 500 KB

        fun hasZipMagicBytes(bytes: ByteArray): Boolean =
            bytes.size >= 2 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()

        /**
         * Pure-Kotlin archive validation helper (unit-testable).
         * Returns null when valid, or a user-facing error message otherwise.
         */
        fun validateArchive(
            archivePackageName: String?,
            archiveVersionCode: Long,
            currentPackageName: String,
            currentVersionCode: Long
        ): String? {
            if (archivePackageName != currentPackageName) {
                return "Update package mismatch ($archivePackageName vs $currentPackageName)"
            }
            if (archiveVersionCode <= currentVersionCode) {
                return "Downloaded build (v$archiveVersionCode) is not newer than installed (v$currentVersionCode)"
            }
            return null
        }

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }
}
