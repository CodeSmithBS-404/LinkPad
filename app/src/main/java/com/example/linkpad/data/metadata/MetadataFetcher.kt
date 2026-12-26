package com.example.linkpad.data.metadata

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.jsoup.Jsoup
import java.net.URI
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class LinkMetadata(
    val url: String,
    val title: String,
    val thumbnailUrl: String?,
    val platform: Platform,
    val fetchedSuccessfully: Boolean
)

class MetadataFetcher(
    private val client: OkHttpClient = defaultHttpClient()
) {

    suspend fun fetch(rawUrl: String): LinkMetadata = withContext(Dispatchers.IO) {
        val url = rawUrl.trim()
        val platform = PlatformDetector.detect(url)
        val fallbackTitle = buildFallbackTitle(url, platform)

        // Tier 1: YouTube fast path via oEmbed + deterministic thumbnail fallback
        if (platform == Platform.YOUTUBE) {
            val ytResult = fetchYouTubeMetadata(url, fallbackTitle)
            if (ytResult != null) return@withContext ytResult
        }

        // Tier 2: Open Graph & HTML metadata via OkHttp + Jsoup
        val ogResult = fetchOpenGraphMetadata(url, platform, fallbackTitle)
        if (ogResult != null) return@withContext ogResult

        // Tier 3: Graceful fallback (never fails saving)
        LinkMetadata(
            url = url,
            title = fallbackTitle,
            thumbnailUrl = if (platform == Platform.YOUTUBE) {
                extractYouTubeVideoId(url)?.let { "https://img.youtube.com/vi/$it/hqdefault.jpg" }
            } else {
                null
            },
            platform = platform,
            fetchedSuccessfully = false
        )
    }

    private fun fetchYouTubeMetadata(url: String, fallbackTitle: String): LinkMetadata? {
        val videoId = extractYouTubeVideoId(url)
        val fallbackThumbnail = videoId?.let { "https://img.youtube.com/vi/$it/hqdefault.jpg" }

        return try {
            val encodedUrl = URLEncoder.encode(url, Charsets.UTF_8.name())
            val oembedUrl = "https://www.youtube.com/oembed?url=$encodedUrl&format=json"
            val request = Request.Builder()
                .url(oembedUrl)
                .header("User-Agent", MOBILE_USER_AGENT)
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return fallbackThumbnail?.let {
                        LinkMetadata(
                            url = url,
                            title = fallbackTitle,
                            thumbnailUrl = it,
                            platform = Platform.YOUTUBE,
                            fetchedSuccessfully = false
                        )
                    }
                }
                val body = response.body.string()
                val json = JSONObject(body)
                val title = json.optString("title").trim().takeIf { it.isNotEmpty() } ?: fallbackTitle
                val thumb = json.optString("thumbnail_url").trim().takeIf { it.isNotEmpty() } ?: fallbackThumbnail
                LinkMetadata(
                    url = url,
                    title = title,
                    thumbnailUrl = thumb,
                    platform = Platform.YOUTUBE,
                    fetchedSuccessfully = true
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            fallbackThumbnail?.let {
                LinkMetadata(
                    url = url,
                    title = fallbackTitle,
                    thumbnailUrl = it,
                    platform = Platform.YOUTUBE,
                    fetchedSuccessfully = false
                )
            }
        }
    }

    private fun fetchOpenGraphMetadata(
        url: String,
        platform: Platform,
        fallbackTitle: String
    ): LinkMetadata? {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", MOBILE_USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "en-US,en;q=0.9")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null

                val contentType = response.header("Content-Type")?.lowercase().orEmpty()
                if (contentType.isNotEmpty() && !contentType.contains("html") && !contentType.contains("xml")) {
                    return null
                }

                val bodyBytes = response.body.byteStream().use { stream ->
                    readLimitedBytes(stream)
                }
                val html = bodyBytes.toString(Charsets.UTF_8)
                if (html.isBlank()) return null

                val baseUrl = response.request.url.toString()
                val document = Jsoup.parse(html, baseUrl)

                val rawTitle = firstNonBlank(
                    document.selectFirst("meta[property=og:title]")?.attr("content"),
                    document.selectFirst("meta[name=twitter:title]")?.attr("content"),
                    document.selectFirst("meta[property=twitter:title]")?.attr("content"),
                    document.title()
                )?.let { sanitizeTitle(it, platform) }

                val rawImage = firstNonBlank(
                    document.selectFirst("meta[property=og:image:secure_url]")?.attr("content"),
                    document.selectFirst("meta[property=og:image]")?.attr("content"),
                    document.selectFirst("meta[name=twitter:image:src]")?.attr("content"),
                    document.selectFirst("meta[name=twitter:image]")?.attr("content"),
                    document.selectFirst("meta[property=twitter:image]")?.attr("content")
                )

                val resolvedImage = resolveImageUrl(baseUrl, rawImage)
                val finalTitle = rawTitle ?: fallbackTitle
                val gotSomethingUseful = rawTitle != null || resolvedImage != null

                if (!gotSomethingUseful) return null

                LinkMetadata(
                    url = url,
                    title = finalTitle,
                    thumbnailUrl = resolvedImage,
                    platform = platform,
                    fetchedSuccessfully = true
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private fun readLimitedBytes(stream: java.io.InputStream): ByteArray {
        val buffer = ByteArray(8192)
        val output = java.io.ByteArrayOutputStream()
        var totalRead = 0
        while (totalRead < MAX_HTML_BYTES) {
            val toRead = minOf(buffer.size, MAX_HTML_BYTES - totalRead)
            val read = stream.read(buffer, 0, toRead)
            if (read == -1) break
            output.write(buffer, 0, read)
            totalRead += read
        }
        return output.toByteArray()
    }

    private fun resolveImageUrl(baseUrl: String, candidate: String?): String? {
        if (candidate.isNullOrBlank()) return null
        val trimmed = candidate.trim()
        return try {
            val resolved = URI(baseUrl).resolve(trimmed).toString()
            if (resolved.startsWith("http://", ignoreCase = true) ||
                resolved.startsWith("https://", ignoreCase = true)
            ) {
                resolved
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun sanitizeTitle(raw: String, platform: Platform): String? {
        val normalized = raw.replace(Regex("\\s+"), " ").trim()
        if (normalized.isEmpty()) return null

        // Filter out unhelpful generic bot-wall titles
        val lower = normalized.lowercase()
        val isGenericLoginWall = when (platform) {
            Platform.INSTAGRAM -> lower == "instagram" || lower == "login • instagram"
            Platform.X -> lower == "x" || lower == "log in to x"
            else -> false
        }
        if (isGenericLoginWall) return null

        return normalized.take(200)
    }

    private fun buildFallbackTitle(url: String, platform: Platform): String {
        return when (platform) {
            Platform.INSTAGRAM -> when {
                url.contains("/reel/", ignoreCase = true) || url.contains("/reels/", ignoreCase = true) -> "Instagram Reel"
                url.contains("/p/", ignoreCase = true) -> "Instagram Post"
                url.contains("/stories/", ignoreCase = true) -> "Instagram Story"
                else -> platform.fallbackTitle
            }
            Platform.DISCORD -> when {
                url.contains("discord.gg", ignoreCase = true) || url.contains("/invite/", ignoreCase = true) -> "Discord Invite"
                else -> platform.fallbackTitle
            }
            Platform.TWITCH -> when {
                url.contains("/clip/", ignoreCase = true) || url.contains("clips.twitch.tv", ignoreCase = true) -> "Twitch Clip"
                else -> platform.fallbackTitle
            }
            Platform.YOUTUBE -> when {
                url.contains("/shorts/", ignoreCase = true) -> "YouTube Short"
                else -> platform.fallbackTitle
            }
            else -> PlatformDetector.fallbackTitle(url, platform)
        }
    }

    private fun firstNonBlank(vararg values: String?): String? =
        values.firstOrNull { !it.isNullOrBlank() }?.trim()

    companion object {
        private const val TIMEOUT_SECONDS = 6L
        private const val MAX_HTML_BYTES = 1024 * 1024 // 1 MB
        private const val MOBILE_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

        private val YOUTUBE_ID_PATTERNS = listOf(
            Regex("""youtu\.be/([A-Za-z0-9_-]{11})"""),
            Regex("""youtube\.com/watch\?.*v=([A-Za-z0-9_-]{11})"""),
            Regex("""youtube\.com/shorts/([A-Za-z0-9_-]{11})"""),
            Regex("""youtube\.com/embed/([A-Za-z0-9_-]{11})"""),
            Regex("""youtube\.com/live/([A-Za-z0-9_-]{11})""")
        )

        fun extractYouTubeVideoId(url: String): String? {
            for (pattern in YOUTUBE_ID_PATTERNS) {
                val match = pattern.find(url)
                if (match != null) return match.groupValues[1]
            }
            return null
        }

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .callTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }
}
