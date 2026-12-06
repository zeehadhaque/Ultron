package com.ultron.app.data

import com.ultron.app.model.ApiResult
import com.ultron.app.model.CalendarEvent
import com.ultron.app.model.CalendarResponse
import com.ultron.app.model.CallNotesResponse
import com.ultron.app.model.ChatMessage
import com.ultron.app.model.StockNewsItem
import com.ultron.app.model.StockQuoteResponse
import com.ultron.app.model.TwilioStatus
import com.ultron.app.model.YouTubeChannel
import com.ultron.app.model.YouTubeComment
import com.ultron.app.model.YouTubeInsights
import com.ultron.app.model.YouTubeReplyDraft
import com.ultron.app.model.YouTubeSummaryResponse
import com.ultron.app.model.YouTubeVideo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class UltronChatResponse(
    val reply: String,
    val audioBase64: String?,
    val remember: String?
)

data class OAuthTokenResponse(
    val accessToken: String,
    val refreshToken: String?,
    val expiresIn: Long
)

class UltronApiClient {

    suspend fun checkHealth(baseUrl: String): ApiResult<String> = withContext(Dispatchers.IO) {
        when (val res = request("GET", "$baseUrl/health", null, null)) {
            is ApiResult.Error -> res
            is ApiResult.Success -> {
                val ok = res.data.optBoolean("ok", false)
                val svc = res.data.optString("service", "ultron-backend")
                if (ok) ApiResult.Success("Connected to $svc")
                else ApiResult.Error("Unexpected health response", "The backend did not report healthy.")
            }
        }
    }

    suspend fun chat(
        baseUrl: String,
        message: String,
        history: List<ChatMessage>,
        memory: List<String>,
        context: String = ""
    ): ApiResult<UltronChatResponse> = withContext(Dispatchers.IO) {
        val historyArr = JSONArray()
        history.takeLast(12).forEach { msg ->
            val part = JSONObject().put("text", msg.text)
            val parts = JSONArray().put(part)
            historyArr.put(
                JSONObject()
                    .put("role", if (msg.isUser) "user" else "model")
                    .put("parts", parts)
            )
        }
        val memArr = JSONArray()
        memory.forEach { memArr.put(it) }

        val body = JSONObject()
            .put("message", message)
            .put("history", historyArr)
            .put("memory", memArr)
            .put("context", context)

        when (val res = request("POST", "$baseUrl/api/ultron", body, null)) {
            is ApiResult.Error -> res
            is ApiResult.Success -> {
                val obj = res.data
                ApiResult.Success(
                    UltronChatResponse(
                        reply = obj.optString("reply", "..."),
                        audioBase64 = obj.optString("audio").takeIf { it.isNotBlank() && it != "null" },
                        remember = obj.optString("remember").takeIf { it.isNotBlank() && it != "null" }
                    )
                )
            }
        }
    }

    suspend fun fetchYouTubeSummary(
        baseUrl: String,
        accessToken: String
    ): ApiResult<YouTubeSummaryResponse> = withContext(Dispatchers.IO) {
        when (val res = request("GET", "$baseUrl/api/youtube", null, accessToken)) {
            is ApiResult.Error -> res
            is ApiResult.Success -> {
                val obj = res.data
                val chObj = obj.optJSONObject("channel") ?: JSONObject()
                val channel = YouTubeChannel(
                    id = chObj.optString("id"),
                    title = chObj.optString("title", "YouTube Channel"),
                    subscribers = chObj.optLong("subscribers", 0),
                    totalViews = chObj.optLong("totalViews", 0),
                    videoCount = chObj.optLong("videoCount", 0)
                )

                val videos = mutableListOf<YouTubeVideo>()
                val vArr = obj.optJSONArray("videos") ?: JSONArray()
                for (i in 0 until vArr.length()) {
                    val v = vArr.optJSONObject(i) ?: continue
                    videos.add(
                        YouTubeVideo(
                            id = v.optString("id"),
                            title = v.optString("title"),
                            publishedAt = v.optString("publishedAt"),
                            views = v.optLong("views", 0),
                            likes = v.optLong("likes", 0),
                            comments = v.optLong("comments", 0)
                        )
                    )
                }

                val comments = mutableListOf<YouTubeComment>()
                val cArr = obj.optJSONArray("comments") ?: JSONArray()
                for (i in 0 until cArr.length()) {
                    val c = cArr.optJSONObject(i) ?: continue
                    comments.add(
                        YouTubeComment(
                            commentId = c.optString("commentId"),
                            videoId = c.optString("videoId"),
                            videoTitle = c.optString("videoTitle"),
                            author = c.optString("author", "Viewer"),
                            text = c.optString("text")
                        )
                    )
                }

                val insightsObj = obj.optJSONObject("aiInsights") ?: JSONObject()
                val drafts = mutableListOf<YouTubeReplyDraft>()
                val dArr = insightsObj.optJSONArray("replyDrafts") ?: JSONArray()
                for (i in 0 until dArr.length()) {
                    val d = dArr.optJSONObject(i) ?: continue
                    drafts.add(
                        YouTubeReplyDraft(
                            commentId = d.optString("commentId"),
                            author = d.optString("author", "Viewer"),
                            draft = d.optString("draft")
                        )
                    )
                }
                val ideas = mutableListOf<String>()
                val iArr = insightsObj.optJSONArray("videoIdeas") ?: JSONArray()
                for (i in 0 until iArr.length()) {
                    val idea = iArr.optString(i)
                    if (idea.isNotBlank()) ideas.add(idea)
                }

                ApiResult.Success(
                    YouTubeSummaryResponse(
                        channel = channel,
                        videos = videos,
                        comments = comments,
                        aiInsights = YouTubeInsights(
                            commentSummary = insightsObj.optString("commentSummary", "No recent comments."),
                            replyDrafts = drafts,
                            videoIdeas = ideas
                        ),
                        spokenSummary = obj.optString("spokenSummary", "YouTube analytics loaded."),
                        audioBase64 = obj.optString("audio").takeIf { it.isNotBlank() && it != "null" }
                    )
                )
            }
        }
    }

    suspend fun postYouTubeReply(
        baseUrl: String,
        accessToken: String,
        parentId: String,
        textOriginal: String
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("confirmed", true)
            .put("parentId", parentId)
            .put("textOriginal", textOriginal)
        when (val res = request("POST", "$baseUrl/api/youtube?action=reply", body, accessToken)) {
            is ApiResult.Error -> res
            is ApiResult.Success -> ApiResult.Success(res.data.optBoolean("posted", true))
        }
    }

    suspend fun fetchCalendarEvents(
        baseUrl: String,
        accessToken: String
    ): ApiResult<CalendarResponse> = withContext(Dispatchers.IO) {
        when (val res = request("GET", "$baseUrl/api/calendar", null, accessToken)) {
            is ApiResult.Error -> res
            is ApiResult.Success -> {
                val obj = res.data
                val events = mutableListOf<CalendarEvent>()
                val eArr = obj.optJSONArray("events") ?: JSONArray()
                for (i in 0 until eArr.length()) {
                    val ev = eArr.optJSONObject(i) ?: continue
                    events.add(parseCalendarEvent(ev))
                }
                val nextObj = obj.optJSONObject("nextEvent")
                ApiResult.Success(
                    CalendarResponse(
                        events = events,
                        nextEvent = nextObj?.let { parseCalendarEvent(it) },
                        spokenSummary = obj.optString("spokenSummary", "Calendar loaded."),
                        audioBase64 = obj.optString("audio").takeIf { it.isNotBlank() && it != "null" }
                    )
                )
            }
        }
    }

    suspend fun createCalendarEvent(
        baseUrl: String,
        accessToken: String,
        summary: String,
        startIso: String,
        endIso: String,
        description: String
    ): ApiResult<CalendarResponse> = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("action", "create")
            .put("confirmed", true)
            .put("summary", summary)
            .put("startIso", startIso)
            .put("endIso", endIso)
            .put("description", description)

        when (val res = request("POST", "$baseUrl/api/calendar?action=create", body, accessToken)) {
            is ApiResult.Error -> res
            is ApiResult.Success -> {
                val obj = res.data
                ApiResult.Success(
                    CalendarResponse(
                        events = emptyList(),
                        nextEvent = null,
                        spokenSummary = obj.optString("spokenSummary", "Booked $summary."),
                        audioBase64 = obj.optString("audio").takeIf { it.isNotBlank() && it != "null" }
                    )
                )
            }
        }
    }

    suspend fun fetchStockQuote(
        baseUrl: String,
        symbolOrName: String
    ): ApiResult<StockQuoteResponse> = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(symbolOrName.trim(), "UTF-8")
        when (val res = request("GET", "$baseUrl/api/stocks?symbol=$encoded", null, null)) {
            is ApiResult.Error -> res
            is ApiResult.Success -> {
                val obj = res.data
                val newsList = mutableListOf<StockNewsItem>()
                val nArr = obj.optJSONArray("news") ?: JSONArray()
                for (i in 0 until nArr.length()) {
                    val n = nArr.optJSONObject(i) ?: continue
                    newsList.add(
                        StockNewsItem(
                            title = n.optString("title"),
                            publisher = n.optString("publisher"),
                            link = n.optString("link")
                        )
                    )
                }
                ApiResult.Success(
                    StockQuoteResponse(
                        symbol = obj.optString("symbol", symbolOrName.uppercase()),
                        name = obj.optString("name", symbolOrName),
                        currency = obj.optString("currency", "USD"),
                        price = if (obj.isNull("price")) null else obj.optDouble("price"),
                        previousClose = if (obj.isNull("previousClose")) null else obj.optDouble("previousClose"),
                        changePercent = if (obj.isNull("changePercent")) null else obj.optDouble("changePercent"),
                        news = newsList,
                        explanation = obj.optString("explanation", ""),
                        disclaimer = obj.optString(
                            "disclaimer",
                            "Information only — not financial advice. No trading actions."
                        ),
                        audioBase64 = obj.optString("audio").takeIf { it.isNotBlank() && it != "null" }
                    )
                )
            }
        }
    }

    suspend fun summarizeCallNotes(
        baseUrl: String,
        transcript: String,
        memory: List<String>
    ): ApiResult<CallNotesResponse> = withContext(Dispatchers.IO) {
        val memArr = JSONArray()
        memory.forEach { memArr.put(it) }
        val body = JSONObject()
            .put("transcript", transcript)
            .put("memory", memArr)

        when (val res = request("POST", "$baseUrl/api/call-notes", body, null)) {
            is ApiResult.Error -> res
            is ApiResult.Success -> {
                val obj = res.data
                val items = mutableListOf<String>()
                val arr = obj.optJSONArray("actionItems") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i)
                    if (item.isNotBlank()) items.add(item)
                }
                ApiResult.Success(
                    CallNotesResponse(
                        summary = obj.optString("summary", "No summary available."),
                        actionItems = items,
                        spokenReply = obj.optString("spokenReply", obj.optString("summary", "Call notes summarized.")),
                        audioBase64 = obj.optString("audio").takeIf { it.isNotBlank() && it != "null" }
                    )
                )
            }
        }
    }

    suspend fun exchangeOAuthCode(
        baseUrl: String,
        code: String,
        codeVerifier: String,
        redirectUri: String
    ): ApiResult<OAuthTokenResponse> = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("grantType", "authorization_code")
            .put("code", code)
            .put("codeVerifier", codeVerifier)
            .put("redirectUri", redirectUri)

        when (val res = request("POST", "$baseUrl/api/oauth", body, null)) {
            is ApiResult.Error -> res
            is ApiResult.Success -> parseOAuthResponse(res.data)
        }
    }

    suspend fun refreshOAuthToken(
        baseUrl: String,
        refreshToken: String
    ): ApiResult<OAuthTokenResponse> = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("grantType", "refresh_token")
            .put("refreshToken", refreshToken)

        when (val res = request("POST", "$baseUrl/api/oauth", body, null)) {
            is ApiResult.Error -> res
            is ApiResult.Success -> parseOAuthResponse(res.data)
        }
    }

    suspend fun fetchTwilioStatus(baseUrl: String): ApiResult<TwilioStatus> = withContext(Dispatchers.IO) {
        when (val res = request("GET", "$baseUrl/api/twilio", null, null)) {
            is ApiResult.Error -> res
            is ApiResult.Success -> {
                val obj = res.data
                ApiResult.Success(
                    TwilioStatus(
                        optionalAddOn = obj.optBoolean("optionalAddOn", true),
                        configured = obj.optBoolean("configured", false),
                        note = obj.optString("note", "Twilio real call answering is an optional paid add-on.")
                    )
                )
            }
        }
    }

    private fun parseOAuthResponse(obj: JSONObject): ApiResult<OAuthTokenResponse> {
        val access = obj.optString("access_token")
        if (access.isBlank()) {
            val errDesc = obj.optString("error_description").ifBlank { obj.optString("error", "OAuth failed") }
            return ApiResult.Error(errDesc, "Google sign-in failed: $errDesc")
        }
        return ApiResult.Success(
            OAuthTokenResponse(
                accessToken = access,
                refreshToken = obj.optString("refresh_token").takeIf { it.isNotBlank() && it != "null" },
                expiresIn = obj.optLong("expires_in", 3600L)
            )
        )
    }

    private fun parseCalendarEvent(ev: JSONObject): CalendarEvent {
        return CalendarEvent(
            id = ev.optString("id"),
            summary = ev.optString("summary", "(Untitled)"),
            start = ev.optString("start"),
            end = ev.optString("end"),
            location = ev.optString("location"),
            description = ev.optString("description")
        )
    }

    private fun request(
        method: String,
        urlString: String,
        jsonBody: JSONObject?,
        bearerToken: String?
    ): ApiResult<JSONObject> {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL(urlString)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 15_000
                readTimeout = 35_000
                setRequestProperty("Accept", "application/json")
                if (!bearerToken.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer $bearerToken")
                }
                if (jsonBody != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    OutputStreamWriter(outputStream, Charsets.UTF_8).use { writer ->
                        writer.write(jsonBody.toString())
                        writer.flush()
                    }
                }
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val raw = stream?.let {
                BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() }
            } ?: "{}"

            val parsed = try {
                JSONObject(raw)
            } catch (_: Exception) {
                JSONObject().put("error", raw)
            }

            if (code in 200..299) {
                ApiResult.Success(parsed)
            } else {
                val errMsg = parsed.optString("error").ifBlank { "HTTP $code" }
                val spoken = parsed.optString("spokenError").ifBlank {
                    when (code) {
                        401 -> "Your login expired or is missing. Check Google sign-in in Settings."
                        else -> "I hit an error talking to the server."
                    }
                }
                ApiResult.Error(message = errMsg, spokenError = spoken, statusCode = code)
            }
        } catch (e: Exception) {
            ApiResult.Error(
                message = e.message ?: "Network error",
                spokenError = "I couldn't reach the Ultron backend. Check your server URL in Settings."
            )
        } finally {
            conn?.disconnect()
        }
    }
}
