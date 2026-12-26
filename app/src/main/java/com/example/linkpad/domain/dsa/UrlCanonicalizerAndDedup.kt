package com.example.linkpad.domain.dsa

import com.example.linkpad.data.local.LinkNoteEntity
import java.net.URI

object UrlCanonicalizerAndDedup {

    private val TRACKING_EXACT_PARAMS = setOf(
        "igsh", "igshid", "si", "fbclid", "gclid", "feature", "ref", "ref_src", "s", "t", "spm"
    )

    private val YOUTUBE_ID_PATTERNS = listOf(
        Regex("""youtu\.be/([A-Za-z0-9_-]{11})"""),
        Regex("""youtube\.com/watch\?.*v=([A-Za-z0-9_-]{11})"""),
        Regex("""youtube\.com/shorts/([A-Za-z0-9_-]{11})"""),
        Regex("""youtube\.com/embed/([A-Za-z0-9_-]{11})"""),
        Regex("""youtube\.com/live/([A-Za-z0-9_-]{11})""")
    )

    /**
     * Normalizes URLs by stripping tracking params, unifying host aliases,
     * trimming trailing slashes, and canonicalizing YouTube video/Shorts links.
     */
    fun canonicalize(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ""

        // Special canonical form for YouTube video links
        for (pattern in YOUTUBE_ID_PATTERNS) {
            val match = pattern.find(trimmed)
            if (match != null) {
                return "https://youtube.com/watch?v=${match.groupValues[1]}"
            }
        }

        return try {
            val uri = URI(trimmed)
            val scheme = (uri.scheme ?: "https").lowercase()
            var host = (uri.host ?: return trimmed.lowercase().trimEnd('/')).lowercase()
            host = host.removePrefix("www.").removePrefix("m.")
            host = when (host) {
                "instagr.am" -> "instagram.com"
                "twitter.com" -> "x.com"
                else -> host
            }

            val rawPath = uri.rawPath.orEmpty()
            val normalizedPath = if (rawPath.length > 1) rawPath.trimEnd('/') else rawPath

            val keptQuery = uri.rawQuery
                ?.split('&')
                ?.filter { pair ->
                    if (pair.isBlank()) return@filter false
                    val key = pair.substringBefore('=').lowercase()
                    !key.startsWith("utm_") && key !in TRACKING_EXACT_PARAMS
                }
                ?.sorted()
                ?.joinToString("&")
                ?.takeIf { it.isNotEmpty() }

            buildString {
                append(scheme)
                append("://")
                append(host)
                append(normalizedPath)
                if (keptQuery != null) {
                    append("?")
                    append(keptQuery)
                }
            }
        } catch (_: Exception) {
            trimmed.lowercase().trimEnd('/')
        }
    }

    /**
     * O(1) HashMap-backed duplicate detector keyed by canonical URL.
     */
    class DuplicateIndex(items: List<LinkNoteEntity> = emptyList()) {

        private val byCanonicalUrl = HashMap<String, LinkNoteEntity>(items.size.coerceAtLeast(16))

        init {
            rebuild(items)
        }

        fun rebuild(items: List<LinkNoteEntity>) {
            byCanonicalUrl.clear()
            for (item in items) {
                val url = item.url ?: continue
                if (item.isTrashed) continue
                val key = canonicalize(url)
                if (key.isNotEmpty() && key !in byCanonicalUrl) {
                    byCanonicalUrl[key] = item
                }
            }
        }

        fun findDuplicate(rawUrl: String): LinkNoteEntity? {
            val key = canonicalize(rawUrl)
            if (key.isEmpty()) return null
            return byCanonicalUrl[key]
        }
    }
}
