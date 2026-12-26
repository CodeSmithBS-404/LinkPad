package com.example.linkpad.ai

data class GeneratedVideoNotes(
    val markdownNotes: String,
    val sourceMode: String, // "SMART_LOCAL" or "GEMINI_AI"
    val hasAiContext: Boolean = true,
    val fallbackReason: String? = null
)

/**
 * Facade delegating to [LocalContentSummaryEngine] so existing callers and tests stay clean.
 */
class VideoNoteAiEngine(
    private val summaryEngine: LocalContentSummaryEngine = LocalContentSummaryEngine()
) {
    suspend fun generateNotes(
        url: String,
        fallbackTitle: String,
        geminiApiKey: String? = null,
        geminiModel: String = "gemini-3.5-flash-lite",
        bypassQualityGate: Boolean = false
    ): GeneratedVideoNotes {
        val result = summaryEngine.summarize(
            url = url,
            fallbackTitle = fallbackTitle,
            geminiApiKey = geminiApiKey,
            geminiModel = geminiModel,
            bypassQualityGate = bypassQualityGate
        )
        return GeneratedVideoNotes(
            markdownNotes = result.summaryMarkdown.orEmpty(),
            sourceMode = result.sourceMode ?: LocalContentSummaryEngine.SOURCE_SMART_LOCAL,
            hasAiContext = result.hasAiContext,
            fallbackReason = result.fallbackReason
        )
    }

    companion object {
        const val SOURCE_SMART_LOCAL = LocalContentSummaryEngine.SOURCE_SMART_LOCAL
        const val SOURCE_GEMINI_AI = LocalContentSummaryEngine.SOURCE_GEMINI_AI

        fun extractTimestamps(text: String): List<String> =
            LocalContentSummaryEngine.extractTimestamps(text)
    }
}
