package com.ultron.app.model

enum class OrbState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING
}

enum class UltronTab(val label: String) {
    ORB("Ultron"),
    YOUTUBE("YouTube"),
    CALENDAR("Calendar"),
    CALLS("Call Notes"),
    STOCKS("Stocks"),
    MEMORY("Memory"),
    SETTINGS("Settings")
}

data class ChatMessage(
    val id: Long = System.currentTimeMillis(),
    val isUser: Boolean,
    val text: String,
    val rememberedFact: String? = null,
    val isError: Boolean = false
)

data class MemoryFact(
    val id: Long,
    val fact: String,
    val createdAt: Long,
    val updatedAt: Long
)

data class YouTubeChannel(
    val id: String,
    val title: String,
    val subscribers: Long,
    val totalViews: Long,
    val videoCount: Long
)

data class YouTubeVideo(
    val id: String,
    val title: String,
    val publishedAt: String,
    val views: Long,
    val likes: Long,
    val comments: Long
)

data class YouTubeComment(
    val commentId: String,
    val videoId: String,
    val videoTitle: String,
    val author: String,
    val text: String
)

data class YouTubeReplyDraft(
    val commentId: String,
    val author: String,
    val draft: String
)

data class YouTubeInsights(
    val commentSummary: String,
    val replyDrafts: List<YouTubeReplyDraft>,
    val videoIdeas: List<String>
)

data class YouTubeSummaryResponse(
    val channel: YouTubeChannel,
    val videos: List<YouTubeVideo>,
    val comments: List<YouTubeComment>,
    val aiInsights: YouTubeInsights,
    val insightsWarning: String? = null,
    val spokenSummary: String,
    val audioBase64: String?,
    val voiceError: String? = null
)

data class PendingYouTubeReply(
    val parentId: String,
    val author: String,
    val textOriginal: String
)

data class CalendarEvent(
    val id: String,
    val summary: String,
    val start: String,
    val end: String,
    val location: String,
    val description: String
)

data class CalendarResponse(
    val events: List<CalendarEvent>,
    val nextEvent: CalendarEvent?,
    val spokenSummary: String,
    val audioBase64: String?,
    val voiceError: String? = null
)

data class PendingCalendarEvent(
    val summary: String,
    val startIso: String,
    val endIso: String,
    val description: String = ""
)

data class StockNewsItem(
    val title: String,
    val publisher: String,
    val link: String
)

data class StockQuoteResponse(
    val symbol: String,
    val name: String,
    val currency: String,
    val price: Double?,
    val previousClose: Double?,
    val changePercent: Double?,
    val news: List<StockNewsItem>,
    val explanation: String,
    val explanationWarning: String? = null,
    val disclaimer: String,
    val audioBase64: String?,
    val voiceError: String? = null
)

data class CallNotesResponse(
    val summary: String,
    val actionItems: List<String>,
    val spokenReply: String,
    val audioBase64: String?,
    val voiceError: String? = null
)

data class CallNoteRecord(
    val id: Long,
    val transcript: String,
    val summary: String,
    val actionItems: List<String>,
    val createdAt: Long
)

data class TwilioStatus(
    val optionalAddOn: Boolean,
    val configured: Boolean,
    val note: String
)

data class AppSettings(
    val backendBaseUrl: String = "http://10.0.2.2:3000",
    val googleClientId: String = "",
    val speechLocale: String = "en-IN",
    val wakeWordEnabled: Boolean = false,
    val deviceTtsFallbackEnabled: Boolean = true,
    val allowYouTubeReplyScope: Boolean = false
)

sealed class ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>()
    data class Error(
        val message: String,
        val spokenError: String,
        val statusCode: Int = 0
    ) : ApiResult<Nothing>()
}
