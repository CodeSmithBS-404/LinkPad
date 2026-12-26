package com.example.linkpad.data.metadata

import java.net.URI

object UrlExtractor {

    private val URL_REGEX = Regex(
        pattern = """https?://[^\s<>"{}|\\^`\[\]]+""",
        option = RegexOption.IGNORE_CASE
    )

    private val TRAILING_PUNCTUATION = setOf('.', ',', ';', ':', '!', '?', ')', ']', '}', '\'', '"', '>')

    /**
     * Extracts the first valid http:// or https:// URL from noisy shared text.
     */
    fun extractFirstUrl(rawText: String?): String? {
        if (rawText.isNullOrBlank()) return null
        val match = URL_REGEX.find(rawText) ?: return null
        val cleaned = trimTrailingPunctuation(match.value.trim())
        return if (isValidHttpUrl(cleaned)) cleaned else null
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
        while (result.isNotEmpty() && result.last() in TRAILING_PUNCTUATION) {
            // Keep closing paren if URL itself contains an opening paren (e.g., Wikipedia links)
            if (result.last() == ')' && result.count { it == '(' } >= result.count { it == ')' }) {
                break
            }
            result = result.dropLast(1)
        }
        return result
    }

    private fun isValidHttpUrl(candidate: String): Boolean {
        return try {
            val uri = URI(candidate)
            val scheme = uri.scheme?.lowercase()
            (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
        } catch (_: Exception) {
            false
        }
    }
}
