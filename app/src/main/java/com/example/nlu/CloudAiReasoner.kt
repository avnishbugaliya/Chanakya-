package com.example.nlu

/**
 * Single abstraction for optional cloud AI escalation.
 * Because Firebase setup was declined, this defaults to OfflineFallbackCloudAiReasoner
 * with transparent notice (no hardcoded API keys or direct Gemini REST calls).
 */
data class CloudReasoningResponse(
    val text: String,
    val isFromCloud: Boolean,
    val notice: String?
)

interface CloudAiReasoner {
    suspend fun reason(query: String, contextSummary: String): CloudReasoningResponse
}

class OfflineFallbackCloudAiReasoner : CloudAiReasoner {
    override suspend fun reason(query: String, contextSummary: String): CloudReasoningResponse {
        val notice = "Optional Gemini cloud escalation requires enabling Firebase AI Logic in AI Studio. Returning offline semantic guidance."
        val offlineGuidance = buildString {
            append("Offline Chanakya Guidance: ")
            append("For \"$query\", local semantic engine is active with zero network dependency. ")
            if (contextSummary.isNotBlank()) {
                append("Related local context: $contextSummary. ")
            }
            append("If you need open-ended cloud LLM reasoning later, connect Firebase AI Logic.")
        }
        return CloudReasoningResponse(
            text = offlineGuidance,
            isFromCloud = false,
            notice = notice
        )
    }
}
