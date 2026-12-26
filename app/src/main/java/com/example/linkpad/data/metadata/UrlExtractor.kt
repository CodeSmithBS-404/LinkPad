package com.example.linkpad.data.metadata

import java.net.URI

object UrlExtractor {

    private val SCHEME_URL_REGEX = Regex(
        pattern = """https?://[^\s<>"{}|\\^`\[\]]+""",
        option = RegexOption.IGNORE_CASE
    )

    // Matches bare domains (e.g., instagram.com/reel/..., youtu.be/..., x.com/...) inside noisy captions
    private val BARE_DOMAIN_REGEX = Regex(
        pattern = """(?<![@\w/.])(?:www\.|m\.)?(?:[a-z0-9-]+\.)+(?:com|org|net|io|co|be|gg|tv|am|it|dev|app|ai|me|ly|sh|uk|de|in|xyz|info)(?:/[^\s<>"{}|\\^`\[\]]*)?""",
        option = RegexOption.IGNORE_CASE
    )

    private val TRAILING_PUNCTUATION = setOf('.', ',', ';', ':', '!', '?', ')', ']', '}', '\'', '"', '>', '#')

    /**
     * Extracts the first valid URL from noisy multi-line captions, emojis, hashtags,
     * supporting both explicit http(s):// links and bare domain links (auto-prepending https://).
     */
    fun extractFirstUrl(rawText: String?): String? {
        if (rawText.isNullOrBlank()) return null

        SCHEME_URL_REGEX.find(rawText)?.let { match ->
            val cleaned = trimTrailingPunctuation(match.value.trim())
            if (isValidHttpUrl(cleaned)) return cleaned
        }

        BARE_DOMAIN_REGEX.findAll(rawText).forEach { match ->
            val rawCandidate = trimTrailingPunctuation(match.value.trim())
            // Skip tokens that look like file extensions or version strings (e.g. "app.v2")
            if (rawCandidate.startsWith("http", ignoreCase = true) && rawCandidate.contains("://")) return@forEach
            val candidate = "https://$rawCandidate"
            if (isValidHttpUrl(candidate)) return candidate
        }

        return null
    }

    /**
     * Normalizes user-entered text that may omit a scheme (e.g., "youtube.com/watch?v=...").
     */
    fun normalizeUserInput(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null

        extractFirstUrl(trimmed)?.let { return it }

        if (!trimmed.contains(" ") && trimmed.contains(".")) {
            val candidate = "https://$trimmed"
            val cleaned = trimTrailingPunctuation(candidate)
            if (isValidHttpUrl(cleaned)) return cleaned
        }
        return null
    }

    fun extractHost(url: String): String? {
        return try {
            URI(url).host?.lowercase()?.removePrefix("www.")?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    private fun trimTrailingPunctuation(url: String): String {
        var result = url
        while (result.isNotEmpty()) {
            val last = result.last()
            if (last in TRAILING_PUNCTUATION) {
                if (last == ')' && result.count { it == '(' } >= result.count { it == ')' }) {
                    break
                }
                result = result.dropLast(1)
            } else {
                // Trim trailing non-ASCII emojis attached right onto a URL
                if (last.code > 127 && !last.isLetterOrDigit()) {
                    result = result.dropLast(1)
                } else {
                    break
                }
            }
        }
        return result
    }

    private fun isValidHttpUrl(candidate: String): Boolean {
        return try {
            val uri = URI(candidate)
            val scheme = uri.scheme?.lowercase()
            val host = uri.host
            (scheme == "http" || scheme == "https") &&
                !host.isNullOrBlank() &&
                host.contains('.') &&
                !host.startsWith('.') &&
                !host.endsWith('.')
        } catch (_: Exception) {
            false
        }
    }
}
