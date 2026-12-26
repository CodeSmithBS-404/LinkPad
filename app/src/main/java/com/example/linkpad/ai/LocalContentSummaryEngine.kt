package com.example.linkpad.ai

import com.example.linkpad.data.metadata.MetadataFetcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import java.util.concurrent.TimeUnit
import kotlin.math.ln

data class ExtractedPageData(
    val title: String,
    val author: String = "",
    val description: String = "",
    val headlines: List<String> = emptyList(),
    val paragraphs: List<String> = emptyList(),
    val timestamps: List<String> = emptyList(),
    val transcriptSnippet: String = ""
)

data class SummaryResult(
    val summaryMarkdown: String?,
    val hasAiContext: Boolean,
    val sourceMode: String?, // "SMART_LOCAL", "GEMINI_AI", or null when insufficient context
    val fallbackReason: String? = null
)

/**
 * Strict quality gate ensuring LinkPad NEVER fabricates empty/filler AI summaries
 * for short edits/music clips, login-walled reels, or bare index homepages.
 */
object ContextEvaluator {

    private const val MIN_NON_BOILERPLATE_CHARS = 140
    private const val MIN_MEANINGFUL_SENTENCES = 2
    private const val MIN_HEADLINES_OR_CHAPTERS = 2

    private val BOILERPLATE_PATTERNS = listOf(
        "subscribe", "follow me", "follow us", "like and share", "turn on notifications",
        "cookie policy", "accept cookies", "privacy policy", "terms of service",
        "all rights reserved", "sign in to continue", "log in to view", "create an account",
        "join our discord", "buy me a coffee", "affiliate link", "use code",
        "click the link in bio", "copyright ©"
    )

    private val LOGIN_WALL_TITLES = setOf(
        "instagram", "login • instagram", "sign in", "log in", "x", "log in to x",
        "just a moment...", "access denied", "attention required!"
    )

    fun isBoilerplateLine(line: String): Boolean {
        val lower = line.trim().lowercase()
        if (lower.length < 18) return true
        if (lower.startsWith("http://") || lower.startsWith("https://")) return true
        return BOILERPLATE_PATTERNS.any { lower.contains(it) }
    }

    fun filterMeaningfulSentences(rawLines: List<String>): List<String> {
        val seen = HashSet<String>(rawLines.size)
        val out = ArrayList<String>(rawLines.size)
        for (line in rawLines) {
            val cleaned = line.replace(Regex("\\s+"), " ").trim()
            if (cleaned.length < 24 || cleaned.length > 260) continue
            if (isBoilerplateLine(cleaned)) continue
            val norm = cleaned.lowercase()
            if (seen.add(norm)) out.add(cleaned)
        }
        return out
    }

    /**
     * Returns true ONLY when the extracted source contains genuine informational substance.
     */
    fun hasMeaningfulContext(data: ExtractedPageData): Boolean {
        val titleLower = data.title.trim().lowercase()
        if (titleLower in LOGIN_WALL_TITLES && data.transcriptSnippet.isBlank() && data.paragraphs.isEmpty()) {
            return false
        }

        val hasTranscript = data.transcriptSnippet.trim().length >= 80
        if (hasTranscript) return true

        val realChaptersOrHeadlines = (data.timestamps + data.headlines)
            .map { it.trim() }
            .filter { line ->
                val lower = line.lowercase()
                line.length >= 8 && BOILERPLATE_PATTERNS.none { lower.contains(it) }
            }
            .distinct()
        if (realChaptersOrHeadlines.size >= MIN_HEADLINES_OR_CHAPTERS) return true

        val rawSentences = buildList {
            if (data.description.isNotBlank()) addAll(splitIntoSentences(data.description))
            data.paragraphs.forEach { addAll(splitIntoSentences(it)) }
        }
        val meaningful = filterMeaningfulSentences(rawSentences)
        val totalChars = meaningful.sumOf { it.length }

        return totalChars >= MIN_NON_BOILERPLATE_CHARS && meaningful.size >= MIN_MEANINGFUL_SENTENCES
    }

    fun splitIntoSentences(raw: String): List<String> =
        raw.replace("\r", "\n")
            .split(Regex("""(?<=[.!?])\s+|\n+"""))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
}

/**
 * Context-aware on-device AI Summary & Insights Engine:
 *  - Mode 1 (`SMART_LOCAL`): Zero-API-key TF-IDF + MMR (Jaccard deduplication) sentence & headline extractor.
 *  - Mode 2 (`GEMINI_AI`): Optional BYO Google AI Studio key stored encrypted in Android Keystore.
 *  - Enforces [ContextEvaluator.hasMeaningfulContext] so context-less links stay clean with zero filler boxes.
 */
class LocalContentSummaryEngine(
    private val client: OkHttpClient = defaultClient()
) {

    suspend fun summarize(
        url: String,
        fallbackTitle: String,
        geminiApiKey: String? = null,
        geminiModel: String = "gemini-3.5-flash-lite",
        bypassQualityGate: Boolean = false
    ): SummaryResult = withContext(Dispatchers.IO) {
        val extracted = extractContent(url, fallbackTitle)
        val hasContext = ContextEvaluator.hasMeaningfulContext(extracted)

        if (!hasContext && !bypassQualityGate) {
            return@withContext SummaryResult(
                summaryMarkdown = null,
                hasAiContext = false,
                sourceMode = null
            )
        }

        if (!geminiApiKey.isNullOrBlank() && hasContext) {
            try {
                val cloudSummary = callGemini(geminiApiKey, geminiModel, url, extracted)
                if (!cloudSummary.isNullOrBlank()) {
                    return@withContext SummaryResult(
                        summaryMarkdown = cloudSummary.trim(),
                        hasAiContext = true,
                        sourceMode = SOURCE_GEMINI_AI
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val local = buildLocalSummary(extracted)
                return@withContext SummaryResult(
                    summaryMarkdown = local,
                    hasAiContext = local != null,
                    sourceMode = if (local != null) SOURCE_SMART_LOCAL else null,
                    fallbackReason = "Gemini unavailable (${e.message?.take(60) ?: "error"}). Showing local summary."
                )
            }
        }

        val local = buildLocalSummary(extracted)
        SummaryResult(
            summaryMarkdown = local,
            hasAiContext = local != null,
            sourceMode = if (local != null) SOURCE_SMART_LOCAL else null
        )
    }

    private fun extractContent(url: String, fallbackTitle: String): ExtractedPageData {
        val videoId = MetadataFetcher.extractYouTubeVideoId(url)
        if (videoId != null) {
            extractYouTube(videoId, fallbackTitle)?.let { return it }
        }
        return extractWebArticle(url, fallbackTitle)
    }

    private fun extractYouTube(videoId: String, fallbackTitle: String): ExtractedPageData? {
        return try {
            val req = Request.Builder()
                .url("https://www.youtube.com/watch?v=$videoId")
                .header("User-Agent", DESKTOP_UA)
                .header("Accept-Language", "en-US,en;q=0.9")
                .build()
            val html = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                resp.body.string().take(1_500_000)
            }
            val playerRaw = extractJsonObjectAfter(html, "var ytInitialPlayerResponse = ")
                ?: extractJsonObjectAfter(html, "ytInitialPlayerResponse = ")
                ?: return null
            val root = JSONObject(playerRaw)
            val details = root.optJSONObject("videoDetails")
            val title = details?.optString("title")?.trim().takeUnless { it.isNullOrEmpty() } ?: fallbackTitle
            val author = details?.optString("author")?.trim().orEmpty()
            val description = details?.optString("shortDescription")?.trim().orEmpty()

            val captionUrl = root.optJSONObject("captions")
                ?.optJSONObject("playerCaptionsTracklistRenderer")
                ?.optJSONArray("captionTracks")
                ?.let { tracks ->
                    var pick: String? = null
                    for (i in 0 until tracks.length()) {
                        val t = tracks.optJSONObject(i) ?: continue
                        val base = t.optString("baseUrl")
                        if (base.isNotBlank()) {
                            pick = base
                            if (t.optString("languageCode").startsWith("en")) break
                        }
                    }
                    pick
                }

            val transcript = if (!captionUrl.isNullOrBlank()) fetchTranscript(captionUrl) else ""
            val timestamps = extractTimestamps(description)
            val paras = description.lines().map { it.trim() }.filter { it.length >= 25 }.take(28)

            ExtractedPageData(
                title = title,
                author = author,
                description = description,
                paragraphs = paras,
                timestamps = timestamps,
                transcriptSnippet = transcript
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchTranscript(baseUrl: String): String {
        return try {
            val req = Request.Builder().url(baseUrl).header("User-Agent", DESKTOP_UA).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return ""
                val doc = Jsoup.parse(resp.body.string(), "", Parser.xmlParser())
                doc.select("text")
                    .map { it.text().replace(Regex("\\s+"), " ").trim() }
                    .filter { it.isNotEmpty() }
                    .joinToString(" ")
                    .take(4000)
            }
        } catch (_: Exception) {
            ""
        }
    }

    private fun extractWebArticle(url: String, fallbackTitle: String): ExtractedPageData {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", DESKTOP_UA)
                .header("Accept", "text/html,application/xhtml+xml")
                .build()
            val html = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return ExtractedPageData(title = fallbackTitle)
                resp.body.string().take(900_000)
            }
            val doc = Jsoup.parse(html, url)
            // Strip navbars, footers, ads, scripts & cookie banners
            doc.select("script, style, nav, footer, header, aside, noscript, [role=banner], [role=navigation], .cookie, .ads").remove()

            val mainContainer = doc.selectFirst("article") ?: doc.selectFirst("main") ?: doc.body()
            val title = doc.selectFirst("meta[property=og:title]")?.attr("content")?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: doc.title().trim().takeIf { it.isNotEmpty() }
                ?: fallbackTitle
            val desc = doc.selectFirst("meta[property=og:description]")?.attr("content")?.trim()
                ?: doc.selectFirst("meta[name=description]")?.attr("content")?.trim().orEmpty()
            val headlines = mainContainer.select("h1, h2, h3")
                .map { it.text().trim() }
                .filter { it.length in 10..120 && !ContextEvaluator.isBoilerplateLine(it) }
                .distinct()
                .take(8)
            val paragraphs = mainContainer.select("p")
                .map { it.text().replace(Regex("\\s+"), " ").trim() }
                .filter { it.length >= 40 && !ContextEvaluator.isBoilerplateLine(it) }
                .distinct()
                .take(20)

            ExtractedPageData(
                title = title,
                description = desc,
                headlines = headlines,
                paragraphs = paragraphs,
                timestamps = extractTimestamps(desc)
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            ExtractedPageData(title = fallbackTitle)
        }
    }

    private fun callGemini(apiKey: String, model: String, url: String, data: ExtractedPageData): String? {
        val prompt = buildString {
            appendLine("Summarize this saved link concisely in Markdown.")
            appendLine("First line: 1 crisp headline insight (no heading marker).")
            appendLine("Then 2–4 concise bullet points starting with '• '.")
            if (data.timestamps.isNotEmpty()) appendLine("Include detected chapters briefly if useful.")
            appendLine("URL: $url")
            appendLine("Title: ${data.title}")
            if (data.author.isNotBlank()) appendLine("Author: ${data.author}")
            if (data.description.isNotBlank()) appendLine("Description:\n${data.description.take(1800)}")
            if (data.transcriptSnippet.isNotBlank()) appendLine("Transcript:\n${data.transcriptSnippet.take(2600)}")
            if (data.paragraphs.isNotEmpty()) appendLine("Article:\n${data.paragraphs.take(8).joinToString("\n").take(2000)}")
        }
        val payload = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
            .put("generationConfig", JSONObject().put("temperature", 0.25).put("maxOutputTokens", 500))

        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey")
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            val json = JSONObject(resp.body.string())
            val parts = json.optJSONArray("candidates")?.optJSONObject(0)
                ?.optJSONObject("content")?.optJSONArray("parts") ?: return null
            return buildString {
                for (i in 0 until parts.length()) append(parts.optJSONObject(i)?.optString("text").orEmpty())
            }.trim().takeIf { it.isNotEmpty() }
        }
    }

    companion object {
        const val SOURCE_SMART_LOCAL = "SMART_LOCAL"
        const val SOURCE_GEMINI_AI = "GEMINI_AI"

        private const val DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

        private val TIMESTAMP_REGEX = Regex("""(?m)^\s*(?:\[)?(\d{1,2}:\d{2}(?::\d{2})?)(?:\])?\s*[-–—:]?\s*(.{3,80})$""")
        private val WORD_REGEX = Regex("""[A-Za-z0-9]{3,}""")
        private val STOP_WORDS = setOf(
            "the", "and", "for", "that", "this", "with", "you", "your", "are", "from", "have", "will",
            "was", "were", "has", "not", "but", "can", "all", "one", "out", "use", "get", "how", "why",
            "what", "when", "where", "who", "more", "about", "into", "just", "like", "also", "been",
            "they", "their", "our", "video", "watch", "subscribe", "channel", "link", "http", "https"
        )

        /**
         * Pure zero-API-key extractive summarizer using TF-IDF + MMR (Jaccard deduplication).
         * Returns `null` when content does not pass [ContextEvaluator.hasMeaningfulContext].
         */
        fun buildLocalSummary(data: ExtractedPageData): String? {
            if (!ContextEvaluator.hasMeaningfulContext(data)) return null

            val rawCandidates = buildList {
                if (data.description.isNotBlank()) addAll(ContextEvaluator.splitIntoSentences(data.description))
                if (data.transcriptSnippet.isNotBlank()) addAll(ContextEvaluator.splitIntoSentences(data.transcriptSnippet))
                data.paragraphs.forEach { addAll(ContextEvaluator.splitIntoSentences(it)) }
            }
            val sentences = ContextEvaluator.filterMeaningfulSentences(rawCandidates)
            val ranked = selectWithMmr(sentences, maxBullets = 4)

            val headline = ranked.firstOrNull()
                ?: data.headlines.firstOrNull()
                ?: data.title
            val bullets = if (ranked.size > 1) ranked.drop(1).take(3) else data.headlines.take(3)

            return buildString {
                appendLine(headline)
                if (bullets.isNotEmpty()) {
                    appendLine()
                    bullets.forEach { appendLine("• $it") }
                }
                if (data.timestamps.isNotEmpty()) {
                    appendLine()
                    appendLine("Chapters:")
                    data.timestamps.take(6).forEach { appendLine("• $it") }
                }
            }.trim()
        }

        private fun selectWithMmr(sentences: List<String>, maxBullets: Int): List<String> {
            if (sentences.isEmpty()) return emptyList()
            if (sentences.size <= 1) return sentences

            val tokenSets = sentences.map { tokenizeSet(it) }
            val df = HashMap<String, Int>()
            for (set in tokenSets) {
                for (w in set) df[w] = (df[w] ?: 0) + 1
            }
            val n = sentences.size.toDouble()
            val scores = DoubleArray(sentences.size) { idx ->
                val set = tokenSets[idx]
                if (set.isEmpty()) 0.0
                else {
                    var sum = 0.0
                    for (w in set) {
                        val idf = ln((n + 1.0) / ((df[w] ?: 1) + 1.0)) + 1.0
                        sum += idf
                    }
                    (sum / set.size) + (if (idx == 0) 0.25 else 0.0)
                }
            }

            // Greedy Maximal Marginal Relevance (MMR) with Jaccard similarity penalty
            val selected = ArrayList<Int>(maxBullets)
            val remaining = sentences.indices.toMutableList()
            while (selected.size < maxBullets && remaining.isNotEmpty()) {
                var bestIdx = -1
                var bestMmr = Double.NEGATIVE_INFINITY
                for (cand in remaining) {
                    var maxSim = 0.0
                    for (sel in selected) {
                        val sim = jaccard(tokenSets[cand], tokenSets[sel])
                        if (sim > maxSim) maxSim = sim
                    }
                    val mmr = 0.72 * scores[cand] - 0.28 * maxSim
                    if (mmr > bestMmr) {
                        bestMmr = mmr
                        bestIdx = cand
                    }
                }
                if (bestIdx < 0) break
                selected.add(bestIdx)
                remaining.remove(bestIdx)
            }
            return selected.map { sentences[it] }
        }

        private fun tokenizeSet(sentence: String): Set<String> {
            val out = HashSet<String>()
            WORD_REGEX.findAll(sentence.lowercase()).forEach { m ->
                val w = m.value
                if (w !in STOP_WORDS && !w.all(Char::isDigit)) out.add(w)
            }
            return out
        }

        private fun jaccard(a: Set<String>, b: Set<String>): Double {
            if (a.isEmpty() || b.isEmpty()) return 0.0
            var inter = 0
            for (w in a) if (w in b) inter++
            val union = a.size + b.size - inter
            return if (union == 0) 0.0 else inter.toDouble() / union.toDouble()
        }

        fun extractTimestamps(text: String): List<String> =
            TIMESTAMP_REGEX.findAll(text)
                .map { "${it.groupValues[1]} — ${it.groupValues[2].trim()}" }
                .distinct()
                .take(12)
                .toList()

        private fun extractJsonObjectAfter(html: String, marker: String): String? {
            val markerIdx = html.indexOf(marker)
            if (markerIdx < 0) return null
            val start = html.indexOf('{', markerIdx + marker.length)
            if (start < 0) return null
            var depth = 0
            var inString = false
            var escaped = false
            for (i in start until html.length) {
                val c = html[i]
                if (escaped) { escaped = false; continue }
                if (c == '\\' && inString) { escaped = true; continue }
                if (c == '"') { inString = !inString; continue }
                if (!inString) {
                    if (c == '{') depth++
                    else if (c == '}') {
                        depth--
                        if (depth == 0) return html.substring(start, i + 1)
                    }
                }
            }
            return null
        }

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(7, TimeUnit.SECONDS)
            .readTimeout(16, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }
}
