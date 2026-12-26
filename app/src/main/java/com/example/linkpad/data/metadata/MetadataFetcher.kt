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

        // Tier 1: YouTube fast path via oEmbed + strict HD thumbnail probing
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
                extractYouTubeVideoId(url)?.let { probeBestYouTubeThumbnail(it) }
            } else {
                null
            },
            platform = platform,
            fetchedSuccessfully = false
        )
    }

    private fun fetchYouTubeMetadata(url: String, fallbackTitle: String): LinkMetadata? {
        val videoId = extractYouTubeVideoId(url)
        val bestHdThumb = videoId?.let { probeBestYouTubeThumbnail(it) }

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
                    return bestHdThumb?.let {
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
                val oembedThumb = json.optString("thumbnail_url").trim().takeIf { it.isNotEmpty() }
                LinkMetadata(
                    url = url,
                    title = title,
                    thumbnailUrl = bestHdThumb ?: oembedThumb,
                    platform = Platform.YOUTUBE,
                    fetchedSuccessfully = true
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            bestHdThumb?.let {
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

    /**
     * Probes YouTube thumbnails in strict HD order, skipping YouTube's tiny gray placeholder.
     */
    private fun probeBestYouTubeThumbnail(videoId: String): String {
        val candidates = youtubeThumbnailCandidates(videoId)
        for (i in 0 until candidates.lastIndex) {
            val candidateUrl = candidates[i]
            try {
                val headReq = Request.Builder()
                    .url(candidateUrl)
                    .head()
                    .header("User-Agent", MOBILE_USER_AGENT)
                    .build()
                client.newCall(headReq).execute().use { resp ->
                    val len = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                    if (resp.code == 200 && len > YOUTUBE_MIN_VALID_BYTES) {
                        return candidateUrl
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Fall through to next candidate
            }
        }
        return candidates.last()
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

                val rawImageCandidates = buildList {
                    document.select("meta[property=og:image:secure_url]").forEach { add(it.attr("content")) }
                    document.select("meta[property=og:image]").forEach { add(it.attr("content")) }
                    document.select("meta[name=twitter:image:src]").forEach { add(it.attr("content")) }
                    document.select("meta[name=twitter:image]").forEach { add(it.attr("content")) }
                    document.select("meta[property=twitter:image]").forEach { add(it.attr("content")) }
                }.mapNotNull { candidate ->
                    resolveImageUrl(baseUrl, candidate)?.let { upgradePlatformImageUrl(it) }
                }.distinct()

                val bestImage = pickBestImageCandidate(rawImageCandidates)
                val finalTitle = rawTitle ?: fallbackTitle
                if (rawTitle == null && bestImage == null) return null

                LinkMetadata(
                    url = url,
                    title = finalTitle,
                    thumbnailUrl = bestImage,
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
        private const val YOUTUBE_MIN_VALID_BYTES = 5_000L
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

        fun youtubeThumbnailCandidates(videoId: String): List<String> = listOf(
            "https://i.ytimg.com/vi/$videoId/maxresdefault.jpg",
            "https://i.ytimg.com/vi/$videoId/sddefault.jpg",
            "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
        )

        fun upgradePlatformImageUrl(url: String): String {
            var upgraded = url
            // Twitch preview template URLs -> 1280x720 HD
            upgraded = upgraded.replace("{width}x{height}", "1280x720")
            // X / Twitter image size upgrades
            if (upgraded.contains("pbs.twimg.com", ignoreCase = true) ||
                upgraded.contains("twimg.com", ignoreCase = true)
            ) {
                upgraded = upgraded
                    .replace("name=small", "name=large")
                    .replace("name=medium", "name=large")
                    .replace("name=thumb", "name=large")
            }
            return upgraded
        }

        fun pickBestImageCandidate(candidates: List<String>): String? {
            if (candidates.isEmpty()) return null
            val nonIcons = candidates.filterNot { url ->
                val lower = url.lowercase()
                lower.contains("favicon") ||
                    lower.endsWith(".ico") ||
                    lower.contains("apple-touch-icon") ||
                    lower.contains("site-icon") ||
                    lower.contains("16x16") ||
                    lower.contains("32x32") ||
                    lower.contains("48x48") ||
                    lower.contains("64x64") ||
                    lower.contains("96x96") ||
                    lower.contains("128x128") ||
                    lower.contains("180x180") ||
                    lower.contains("192x192")
            }
            if (nonIcons.isEmpty()) return null
            return nonIcons.maxByOrNull { url ->
                val lower = url.lowercase()
                when {
                    lower.contains("maxresdefault") || lower.contains("1280x720") || lower.contains("name=large") -> 100
                    lower.contains("sddefault") || lower.contains("orig") -> 80
                    lower.contains("hqdefault") -> 40
                    else -> 60
                }
            }
        }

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
