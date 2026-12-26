package com.example.linkpad.update

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ReleaseInfo(
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long,
    val isNewer: Boolean
)

sealed interface UpdateCheckResult {
    data class Available(val release: ReleaseInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

class GitHubUpdateChecker(
    private val client: OkHttpClient = defaultClient()
) {

    suspend fun checkLatestRelease(currentVersionName: String): UpdateCheckResult =
        withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url(LATEST_RELEASE_API)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "LinkPad-Android")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext UpdateCheckResult.Error(
                            "GitHub returned HTTP ${response.code}"
                        )
                    }
                    val body = response.body.string()
                    val json = JSONObject(body)
                    val isDraft = json.optBoolean("draft", false)
                    val isPrerelease = json.optBoolean("prerelease", false)
                    if (isDraft || isPrerelease) {
                        return@withContext UpdateCheckResult.UpToDate(currentVersionName)
                    }

                    val tagName = json.optString("tag_name").trim()
                    if (tagName.isEmpty()) {
                        return@withContext UpdateCheckResult.Error("Release tag missing")
                    }

                    val name = json.optString("name").trim().ifEmpty { "LinkPad $tagName" }
                    val notes = json.optString("body").trim()
                    val htmlUrl = json.optString("html_url").trim()
                        .ifEmpty { "https://github.com/CodeSmithBS-404/LinkPad/releases" }

                    var apkUrl: String? = null
                    var apkSize = 0L
                    val assets = json.optJSONArray("assets")
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.optJSONObject(i) ?: continue
                            val assetName = asset.optString("name").lowercase()
                            if (assetName.endsWith(".apk")) {
                                apkUrl = asset.optString("browser_download_url").takeIf { it.isNotBlank() }
                                apkSize = asset.optLong("size", 0L)
                                break
                            }
                        }
                    }

                    val newer = isNewerVersion(tagName, currentVersionName)
                    if (newer) {
                        UpdateCheckResult.Available(
                            ReleaseInfo(
                                tagName = tagName,
                                title = name,
                                releaseNotes = notes,
                                htmlUrl = htmlUrl,
                                apkDownloadUrl = apkUrl,
                                apkSizeBytes = apkSize,
                                isNewer = true
                            )
                        )
                    } else {
                        UpdateCheckResult.UpToDate(currentVersionName)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                UpdateCheckResult.Error(e.message ?: "Unable to check for updates")
            }
        }

    companion object {
        const val LATEST_RELEASE_API =
            "https://api.github.com/repos/CodeSmithBS-404/LinkPad/releases/latest"

        /**
         * Numeric semantic version comparison (strips leading 'v'/'V' and pre-release suffixes).
         * Returns true iff [remoteTag] is strictly newer than [currentVersionName].
         */
        fun isNewerVersion(remoteTag: String, currentVersionName: String): Boolean {
            val remoteParts = parseSemverParts(remoteTag)
            val currentParts = parseSemverParts(currentVersionName)
            val maxLen = maxOf(remoteParts.size, currentParts.size)
            for (i in 0 until maxLen) {
                val r = remoteParts.getOrElse(i) { 0 }
                val c = currentParts.getOrElse(i) { 0 }
                if (r != c) return r > c
            }
            return false
        }

        private fun parseSemverParts(raw: String): List<Int> {
            val cleaned = raw.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('-')
                .substringBefore('+')
            return cleaned.split('.').map { part ->
                part.trim().toIntOrNull() ?: 0
            }
        }

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(15, TimeUnit.SECONDS)
            .build()
    }
}
