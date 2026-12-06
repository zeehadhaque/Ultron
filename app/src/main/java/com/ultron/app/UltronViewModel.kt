package com.ultron.app

import android.app.Application
import android.media.AudioManager
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ultron.app.data.GoogleOAuthManager
import com.ultron.app.data.UltronApiClient
import com.ultron.app.data.UltronDatabaseHelper
import com.ultron.app.data.UltronPreferences
import com.ultron.app.model.ApiResult
import com.ultron.app.model.AppSettings
import com.ultron.app.model.CalendarResponse
import com.ultron.app.model.CallNoteRecord
import com.ultron.app.model.CallNotesResponse
import com.ultron.app.model.ChatMessage
import com.ultron.app.model.MemoryFact
import com.ultron.app.model.OrbState
import com.ultron.app.model.PendingCalendarEvent
import com.ultron.app.model.PendingYouTubeReply
import com.ultron.app.model.StockQuoteResponse
import com.ultron.app.model.TwilioStatus
import com.ultron.app.model.UltronTab
import com.ultron.app.model.YouTubeSummaryResponse
import com.ultron.app.voice.UltronSpeechController
import com.ultron.app.voice.VoiceAudioPlayer
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

class UltronViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = UltronPreferences(application)
    private val db = UltronDatabaseHelper(application)
    private val api = UltronApiClient()
    private val oauth = GoogleOAuthManager(application, prefs)
    private val audioPlayer = VoiceAudioPlayer(application)
    private val speechController = UltronSpeechController(application)

    var activeTab by mutableStateOf(UltronTab.ORB)
        private set

    var orbState by mutableStateOf(OrbState.IDLE)
        private set

    var statusText by mutableStateOf("Tap the core and say \"Hey Ultron\"")
        private set

    var partialTranscript by mutableStateOf("")
        private set

    var activeVoiceSource by mutableStateOf<String?>(null)
        private set

    var settings by mutableStateOf(prefs.loadSettings())
        private set

    var isGoogleSignedIn by mutableStateOf(prefs.getGoogleAccessToken().isNotBlank())
        private set

    var messages by mutableStateOf(db.getRecentChatMessages())
        private set

    var memories by mutableStateOf(db.getAllMemories())
        private set

    var youtubeData by mutableStateOf<YouTubeSummaryResponse?>(null)
        private set

    var youtubeLoading by mutableStateOf(false)
        private set

    var youtubeError by mutableStateOf<String?>(null)
        private set

    var pendingYouTubeReply by mutableStateOf<PendingYouTubeReply?>(null)
        private set

    var calendarData by mutableStateOf<CalendarResponse?>(null)
        private set

    var calendarLoading by mutableStateOf(false)
        private set

    var calendarError by mutableStateOf<String?>(null)
        private set

    var pendingCalendarEvent by mutableStateOf<PendingCalendarEvent?>(null)
        private set

    var stockQuery by mutableStateOf("")
        private set

    var stockData by mutableStateOf<StockQuoteResponse?>(null)
        private set

    var stockLoading by mutableStateOf(false)
        private set

    var stockError by mutableStateOf<String?>(null)
        private set

    var isRecordingCallNotes by mutableStateOf(false)
        private set

    var callTranscript by mutableStateOf("")
        private set

    var latestCallNotes by mutableStateOf<CallNotesResponse?>(null)
        private set

    var savedCallNotes by mutableStateOf(db.getAllCallNotes())
        private set

    var callNotesLoading by mutableStateOf(false)
        private set

    var callNotesError by mutableStateOf<String?>(null)
        private set

    var twilioStatus by mutableStateOf<TwilioStatus?>(null)
        private set

    var twilioError by mutableStateOf<String?>(null)
        private set

    var backendHealthMessage by mutableStateOf<String?>(null)
        private set

    var oauthStatusMessage by mutableStateOf<String?>(null)
        private set

    var hasAudioPermission by mutableStateOf(false)

    fun selectTab(tab: UltronTab) {
        activeTab = tab
        if (tab == UltronTab.CALLS && twilioStatus == null) {
            refreshTwilioStatus()
        }
    }

    fun onPermissionUpdated(granted: Boolean) {
        hasAudioPermission = granted
        if (granted && settings.wakeWordEnabled && orbState == OrbState.IDLE && !isRecordingCallNotes) {
            startWakeWordListening()
        }
    }

    fun onOrbTapped(requestAudioPermission: () -> Unit) {
        if (orbState == OrbState.SPEAKING) {
            audioPlayer.stop()
            orbState = OrbState.IDLE
            statusText = idlePrompt()
            return
        }
        if (orbState == OrbState.LISTENING) {
            speechController.stop()
            orbState = OrbState.IDLE
            partialTranscript = ""
            statusText = idlePrompt()
            return
        }
        if (!hasAudioPermission) {
            requestAudioPermission()
            return
        }
        startSingleVoiceCapture()
    }

    private fun startSingleVoiceCapture() {
        audioPlayer.stop()
        partialTranscript = ""
        orbState = OrbState.LISTENING
        statusText = "Listening..."
        speechController.startSingleListen(
            locale = settings.speechLocale,
            onPartial = { partial ->
                partialTranscript = partial
            },
            onFinal = { finalText ->
                partialTranscript = ""
                val cleaned = stripWakeWord(finalText)
                if (cleaned.isNotBlank()) {
                    submitUserInput(cleaned)
                } else {
                    orbState = OrbState.IDLE
                    statusText = "Yes? Tell me what you need."
                }
            },
            onError = { err ->
                partialTranscript = ""
                orbState = OrbState.IDLE
                statusText = err
                if (!err.contains("Didn't catch", ignoreCase = true) && !err.contains("No speech", ignoreCase = true)) {
                    speakOutLoud(null, err, isError = true)
                }
            },
            onEnded = {
                if (orbState == OrbState.LISTENING) {
                    orbState = OrbState.IDLE
                    statusText = idlePrompt()
                }
                if (settings.wakeWordEnabled && !isRecordingCallNotes && orbState == OrbState.IDLE) {
                    startWakeWordListening()
                }
            }
        )
    }

    private fun startWakeWordListening() {
        if (!hasAudioPermission || !settings.wakeWordEnabled || isRecordingCallNotes) return
        speechController.startContinuousListen(
            locale = settings.speechLocale,
            onPartial = { partial ->
                if (containsWakeWord(partial)) {
                    partialTranscript = partial
                }
            },
            onFinal = { text ->
                if (containsWakeWord(text)) {
                    val command = stripWakeWord(text)
                    partialTranscript = ""
                    if (command.isNotBlank()) {
                        speechController.stop()
                        submitUserInput(command)
                    } else {
                        speechController.stop()
                        startSingleVoiceCapture()
                    }
                }
            },
            onError = { err ->
                if (err.contains("permission", ignoreCase = true) ||
                    err.contains("not installed", ignoreCase = true)
                ) {
                    statusText = err
                    appendChatMessage(ChatMessage(isUser = false, text = err, isError = true))
                }
            }
        )
    }

    fun submitUserInput(rawText: String) {
        val text = stripWakeWord(rawText.trim()).ifBlank { rawText.trim() }
        if (text.isBlank()) return

        appendChatMessage(ChatMessage(isUser = true, text = text))

        val lower = text.lowercase()

        // 1. Confirmation responses for pending Calendar event or YouTube reply
        if (pendingCalendarEvent != null && isAffirmative(lower)) {
            confirmAndCreateCalendarEvent()
            return
        }
        if (pendingCalendarEvent != null && isNegative(lower)) {
            dismissPendingCalendarEvent()
            speakAndLog("Okay, I cancelled that Calendar event.", null)
            return
        }
        if (pendingYouTubeReply != null && isAffirmative(lower)) {
            confirmAndPostYouTubeReply()
            return
        }
        if (pendingYouTubeReply != null && isNegative(lower)) {
            dismissPendingYouTubeReply()
            speakAndLog("Okay, I did not post that YouTube reply.", null)
            return
        }

        // 2. Voice command to forget memory ("forget that", "forget <topic>", "bhool jao")
        if (isForgetCommand(lower)) {
            handleForgetCommand(text)
            return
        }

        // 3. YouTube intent
        if (lower.contains("youtube") || lower.contains("channel stats") ||
            lower.contains("subscriber") || lower.contains("video idea") ||
            lower.contains("my comments")
        ) {
            loadYouTubeSummary(speakResult = true, switchTab = true)
            return
        }

        // 4. Calendar intent
        if (lower.contains("calendar") || lower.contains("meeting") ||
            lower.contains("schedule") || lower.contains("appointment") ||
            (lower.contains("book") && (lower.contains("event") || lower.contains("meeting") || lower.contains("call")))
        ) {
            if (lower.startsWith("schedule ") || lower.startsWith("book ") || lower.startsWith("create ") ||
                lower.contains("add event") || lower.contains("book a meeting") || lower.contains("schedule a meeting")
            ) {
                prepareCalendarEventFromVoice(text)
            } else {
                loadCalendarEvents(speakResult = true, switchTab = true)
            }
            return
        }

        // 5. Call notes intent
        if (lower.contains("call notes") || lower.contains("speakerphone mode") || lower.contains("summarize call")) {
            activeTab = UltronTab.CALLS
            speakAndLog("Opening Call Notes mode. Put your call on speaker and tap Start Listening.", null)
            return
        }

        // 6. Stock intent
        if (hasStockTrigger(lower)) {
            val stockCandidate = extractStockQuery(text)
            if (stockCandidate != null) {
                lookupStock(stockCandidate, speakResult = true, switchTab = true)
            } else {
                speakAndLog("Please tell me the stock name or ticker symbol you want me to explain.", null, isError = true)
            }
            return
        }

        // 7. General Gemini AI conversation + ElevenLabs voice output + Memory extraction
        askGeminiChat(text)
    }

    private fun askGeminiChat(text: String) {
        orbState = OrbState.THINKING
        statusText = "Thinking..."
        val baseUrl = settings.backendBaseUrl
        val memFacts = memories.map { it.fact }
        val context = buildLiveContextSummary()
        val historySnapshot = messages.dropLast(1) // exclude the just-added user msg (sent as message)

        viewModelScope.launch {
            when (val res = api.chat(baseUrl, text, historySnapshot, memFacts, context)) {
                is ApiResult.Success -> {
                    val data = res.data
                    var remembered: String? = null
                    if (!data.remember.isNullOrBlank()) {
                        val saved = db.insertMemory(data.remember)
                        if (saved != null) {
                            memories = db.getAllMemories()
                            remembered = saved.fact
                        }
                    }
                    appendChatMessage(
                        ChatMessage(
                            isUser = false,
                            text = data.reply,
                            rememberedFact = remembered
                        )
                    )
                    speakOutLoud(data.audioBase64, data.reply, isError = false, voiceError = data.voiceError)
                }

                is ApiResult.Error -> {
                    val msg = res.spokenError
                    appendChatMessage(ChatMessage(isUser = false, text = msg, isError = true))
                    speakOutLoud(null, msg, isError = true)
                }
            }
        }
    }

    private fun handleForgetCommand(rawText: String) {
        val lower = rawText.lowercase().trim()
        val isGenericForgetLast = lower == "forget that" ||
            lower == "forget it" ||
            lower == "forget last" ||
            lower == "forget the last thing" ||
            lower == "bhool jao" ||
            lower == "ye bhool jao"

        if (isGenericForgetLast) {
            val removed = db.deleteMostRecentMemory()
            memories = db.getAllMemories()
            val reply = if (removed != null) {
                "Done. I forgot: ${removed.fact}"
            } else {
                "Your memory list is already empty."
            }
            speakAndLog(reply, null)
            return
        }

        val topic = rawText
            .replace(Regex("(?i)^(please\\s+)?forget(\\s+about|\\s+that)?\\s*"), "")
            .replace(Regex("(?i)\\s*\\bbhool\\s+jao\\b\\s*$"), "")
            .trim()
        if (topic.isBlank()) {
            val removed = db.deleteMostRecentMemory()
            memories = db.getAllMemories()
            val reply = if (removed != null) {
                "Done. I forgot: ${removed.fact}"
            } else {
                "Your memory list is already empty."
            }
            speakAndLog(reply, null)
            return
        }

        val deleted = db.deleteMemoriesMatching(topic)
        memories = db.getAllMemories()
        val reply = if (deleted.isNotEmpty()) {
            "Done. I forgot ${deleted.size} item${if (deleted.size > 1) "s" else ""}: ${deleted.joinToString("; ") { it.fact }}"
        } else {
            "I didn't find any saved memory matching \"$topic\". You can also edit or delete facts on the Memory tab."
        }
        speakAndLog(reply, null)
    }

    // --- Memory CRUD ---
    fun addMemoryFact(fact: String) {
        if (fact.isBlank()) return
        db.insertMemory(fact)
        memories = db.getAllMemories()
    }

    fun updateMemoryFact(id: Long, newFact: String) {
        if (newFact.isBlank()) return
        db.updateMemory(id, newFact)
        memories = db.getAllMemories()
    }

    fun deleteMemoryFact(id: Long) {
        db.deleteMemory(id)
        memories = db.getAllMemories()
    }

    fun clearAllMemories() {
        db.clearAllMemories()
        memories = emptyList()
    }

    fun clearChatHistory() {
        db.clearChatHistory()
        messages = emptyList()
    }

    // --- YouTube ---
    fun loadYouTubeSummary(speakResult: Boolean = true, switchTab: Boolean = false) {
        if (switchTab) activeTab = UltronTab.YOUTUBE
        youtubeLoading = true
        youtubeError = null
        if (speakResult) {
            orbState = OrbState.THINKING
            statusText = "Checking YouTube..."
        }

        viewModelScope.launch {
            when (val res = callWithGoogleAuth { token -> api.fetchYouTubeSummary(settings.backendBaseUrl, token) }) {
                is ApiResult.Success -> {
                    youtubeLoading = false
                    youtubeData = res.data
                    youtubeError = res.data.insightsWarning
                    if (speakResult) {
                        appendChatMessage(ChatMessage(isUser = false, text = res.data.spokenSummary))
                        speakOutLoud(res.data.audioBase64, res.data.spokenSummary, isError = false, voiceError = res.data.voiceError)
                    }
                }

                is ApiResult.Error -> {
                    youtubeLoading = false
                    youtubeError = res.spokenError
                    if (speakResult) {
                        speakAndLog(res.spokenError, null, isError = true)
                    }
                }
            }
        }
    }

    fun requestYouTubeReplyConfirmation(parentId: String, author: String, draftText: String) {
        if (draftText.isBlank()) return
        pendingYouTubeReply = PendingYouTubeReply(
            parentId = parentId,
            author = author,
            textOriginal = draftText.trim()
        )
    }

    fun dismissPendingYouTubeReply() {
        pendingYouTubeReply = null
    }

    fun confirmAndPostYouTubeReply() {
        val pending = pendingYouTubeReply ?: return
        pendingYouTubeReply = null
        youtubeLoading = true

        viewModelScope.launch {
            when (
                val res = callWithGoogleAuth { token ->
                    api.postYouTubeReply(settings.backendBaseUrl, token, pending.parentId, pending.textOriginal)
                }
            ) {
                is ApiResult.Success -> {
                    youtubeLoading = false
                    val msg = "Posted your reply to ${pending.author}."
                    speakAndLog(msg, null)
                    loadYouTubeSummary(speakResult = false, switchTab = false)
                }

                is ApiResult.Error -> {
                    youtubeLoading = false
                    youtubeError = res.spokenError
                    speakAndLog(res.spokenError, null, isError = true)
                }
            }
        }
    }

    // --- Calendar ---
    fun loadCalendarEvents(speakResult: Boolean = true, switchTab: Boolean = false) {
        if (switchTab) activeTab = UltronTab.CALENDAR
        calendarLoading = true
        calendarError = null
        if (speakResult) {
            orbState = OrbState.THINKING
            statusText = "Checking Google Calendar..."
        }

        viewModelScope.launch {
            when (val res = callWithGoogleAuth { token -> api.fetchCalendarEvents(settings.backendBaseUrl, token) }) {
                is ApiResult.Success -> {
                    calendarLoading = false
                    calendarData = res.data
                    calendarError = null
                    if (speakResult) {
                        appendChatMessage(ChatMessage(isUser = false, text = res.data.spokenSummary))
                        speakOutLoud(res.data.audioBase64, res.data.spokenSummary, isError = false, voiceError = res.data.voiceError)
                    }
                }

                is ApiResult.Error -> {
                    calendarLoading = false
                    calendarError = res.spokenError
                    if (speakResult) {
                        speakAndLog(res.spokenError, null, isError = true)
                    }
                }
            }
        }
    }

    fun requestCalendarEventConfirmation(summary: String, startIso: String, endIso: String, description: String = "") {
        if (summary.isBlank() || startIso.isBlank() || endIso.isBlank()) return
        pendingCalendarEvent = PendingCalendarEvent(
            summary = summary.trim(),
            startIso = startIso.trim(),
            endIso = endIso.trim(),
            description = description.trim()
        )
    }

    fun dismissPendingCalendarEvent() {
        pendingCalendarEvent = null
    }

    fun confirmAndCreateCalendarEvent() {
        val pending = pendingCalendarEvent ?: return
        pendingCalendarEvent = null
        calendarLoading = true
        orbState = OrbState.THINKING
        statusText = "Booking event..."

        viewModelScope.launch {
            when (
                val res = callWithGoogleAuth { token ->
                    api.createCalendarEvent(
                        settings.backendBaseUrl,
                        token,
                        pending.summary,
                        pending.startIso,
                        pending.endIso,
                        pending.description
                    )
                }
            ) {
                is ApiResult.Success -> {
                    calendarLoading = false
                    appendChatMessage(ChatMessage(isUser = false, text = res.data.spokenSummary))
                    speakOutLoud(res.data.audioBase64, res.data.spokenSummary, isError = false, voiceError = res.data.voiceError)
                    loadCalendarEvents(speakResult = false, switchTab = false)
                }

                is ApiResult.Error -> {
                    calendarLoading = false
                    calendarError = res.spokenError
                    speakAndLog(res.spokenError, null, isError = true)
                }
            }
        }
    }

    private fun prepareCalendarEventFromVoice(utterance: String) {
        val zone = ZoneId.systemDefault()
        val now = ZonedDateTime.now(zone)
        val lower = utterance.lowercase()

        // 1. Parse target date
        var targetDate = LocalDate.now(zone)
        var hasExplicitDate = false
        when {
            lower.contains("day after tomorrow") || lower.contains("parso") -> {
                targetDate = targetDate.plusDays(2)
                hasExplicitDate = true
            }
            lower.contains("tomorrow") || Regex("\\bkal\\b").containsMatchIn(lower) -> {
                targetDate = targetDate.plusDays(1)
                hasExplicitDate = true
            }
            lower.contains("today") || Regex("\\baaj\\b").containsMatchIn(lower) -> {
                hasExplicitDate = true
            }
            else -> {
                val weekdays = mapOf(
                    "monday" to java.time.DayOfWeek.MONDAY,
                    "tuesday" to java.time.DayOfWeek.TUESDAY,
                    "wednesday" to java.time.DayOfWeek.WEDNESDAY,
                    "thursday" to java.time.DayOfWeek.THURSDAY,
                    "friday" to java.time.DayOfWeek.FRIDAY,
                    "saturday" to java.time.DayOfWeek.SATURDAY,
                    "sunday" to java.time.DayOfWeek.SUNDAY
                )
                for ((name, dow) in weekdays) {
                    if (Regex("\\b$name\\b").containsMatchIn(lower)) {
                        var daysAhead = (dow.value - targetDate.dayOfWeek.value + 7) % 7
                        if (daysAhead == 0) daysAhead = 7
                        targetDate = targetDate.plusDays(daysAhead.toLong())
                        hasExplicitDate = true
                        break
                    }
                }
            }
        }

        // 2. Parse spoken clock time (e.g. "at 4 pm", "4:30 pm", "16:30", "noon", "midnight", "shaam 5 baje")
        var parsedHour: Int? = null
        var parsedMinute = 0
        var matchedTimeSnippet: String? = null

        val noonMatch = Regex("""\b(?:at\s+)?(?:12(?::00)?\s*)?noon\b""").find(lower)
        val midnightMatch = Regex("""\b(?:at\s+)?(?:12(?::00)?\s*)?midnight\b""").find(lower)
        when {
            noonMatch != null -> {
                parsedHour = 12
                matchedTimeSnippet = noonMatch.value
            }
            midnightMatch != null -> {
                parsedHour = 0
                matchedTimeSnippet = midnightMatch.value
            }
            else -> {
                val timeRegex = Regex(
                    """\b(?:at\s+|subah\s+|shaam\s+|raat\s+)?(\d{1,2})(?:[:.](\d{2}))?\s*(a\.?m\.?|p\.?m\.?|baje)?\b"""
                )
                val match = timeRegex.findAll(lower).firstOrNull { m ->
                    val h = m.groupValues[1].toIntOrNull() ?: return@firstOrNull false
                    val hasMeridiemOrColon = m.groupValues[2].isNotBlank() ||
                        m.groupValues[3].isNotBlank() ||
                        m.value.trim().startsWith("at ") ||
                        m.value.trim().startsWith("subah ") ||
                        m.value.trim().startsWith("shaam ") ||
                        m.value.trim().startsWith("raat ")
                    hasMeridiemOrColon && h in 0..23
                }
                if (match != null) {
                    var hour = match.groupValues[1].toInt()
                    val minute = match.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: 0
                    val suffix = match.groupValues[3].replace(".", "")
                    val prefix = match.value.trim()
                    if (suffix == "pm" && hour in 1..11) {
                        hour += 12
                    } else if (suffix == "am" && hour == 12) {
                        hour = 0
                    } else if ((prefix.startsWith("shaam") || prefix.startsWith("raat")) && hour in 1..11) {
                        hour += 12
                    } else if ((prefix.startsWith("raat") || prefix.startsWith("subah")) && hour == 12) {
                        hour = 0
                    }
                    if (hour in 0..23) {
                        parsedHour = hour
                        parsedMinute = minute
                        matchedTimeSnippet = match.value
                    }
                }
            }
        }

        // 3. Parse optional duration ("for 45 minutes", "for 1 hour")
        var durationMinutes = 30L
        var durationSnippet: String? = null
        val durationRegex = Regex("""\bfor\s+(\d+)\s*(hour|hours|hr|hrs|minute|minutes|min|mins)\b""")
        durationRegex.find(lower)?.let { dm ->
            val qty = dm.groupValues[1].toLongOrNull()
            val unit = dm.groupValues[2]
            if (qty != null && qty > 0) {
                durationMinutes = if (unit.startsWith("h")) qty * 60 else qty
                durationSnippet = dm.value
            }
        }

        val startTime = if (parsedHour != null) {
            val candidate = ZonedDateTime.of(targetDate, java.time.LocalTime.of(parsedHour, parsedMinute), zone)
            if (!hasExplicitDate && candidate.isBefore(now)) candidate.plusDays(1) else candidate
        } else {
            val nextHour = now.plusHours(1).withMinute(0).withSecond(0).withNano(0)
            if (targetDate == now.toLocalDate()) {
                nextHour
            } else {
                ZonedDateTime.of(targetDate, nextHour.toLocalTime(), zone)
            }
        }
        val endTime = startTime.plusMinutes(durationMinutes)
        val isoFormatter = DateTimeFormatter.ISO_OFFSET_DATE_TIME

        var cleanedTitle = utterance
            .replace(Regex("(?i)^(please\\s+)?(schedule|book|create|add)(\\s+an?\\s+(event|meeting|call))?(\\s+(for|titled|called|with))?\\s*"), "")
            .replace(Regex("(?i)\\b(day after tomorrow|tomorrow|today|aaj|kal|parso|monday|tuesday|wednesday|thursday|friday|saturday|sunday)\\b"), " ")
        if (matchedTimeSnippet != null) {
            cleanedTitle = cleanedTitle.replace(
                Regex("""(?<!\w)${Regex.escape(matchedTimeSnippet.trim())}(?!\w)""", RegexOption.IGNORE_CASE),
                " "
            )
        }
        if (durationSnippet != null) {
            cleanedTitle = cleanedTitle.replace(
                Regex("""(?<!\w)${Regex.escape(durationSnippet.trim())}(?!\w)""", RegexOption.IGNORE_CASE),
                " "
            )
        }
        cleanedTitle = cleanedTitle
            .replace(Regex("\\s+"), " ")
            .replace(Regex("(?i)\\s+\\b(at|on|for|around)\\b$"), "")
            .trim(' ', ',', '.', '-', ':')
            .ifBlank { "Ultron Scheduled Meeting" }

        activeTab = UltronTab.CALENDAR
        pendingCalendarEvent = PendingCalendarEvent(
            summary = cleanedTitle,
            startIso = startTime.format(isoFormatter),
            endIso = endTime.format(isoFormatter),
            description = "Prepared by Ultron from voice request: $utterance"
        )
        val spokenWhen = startTime.format(DateTimeFormatter.ofPattern("EEE, MMM d 'at' h:mm a"))
        val timeNote = if (parsedHour == null) " (defaulted to next hour since no time was specified)" else ""
        speakAndLog(
            "I prepared \"$cleanedTitle\" for $spokenWhen$timeNote. Please confirm before I book it.",
            null
        )
    }

    // --- Stocks ---
    fun updateStockQuery(value: String) {
        stockQuery = value
    }

    fun lookupStock(symbolOrName: String, speakResult: Boolean = true, switchTab: Boolean = false) {
        val clean = symbolOrName.trim()
        if (clean.isBlank()) return
        stockQuery = clean
        if (switchTab) activeTab = UltronTab.STOCKS
        stockLoading = true
        stockError = null
        if (speakResult) {
            orbState = OrbState.THINKING
            statusText = "Checking $clean..."
        }

        viewModelScope.launch {
            when (val res = api.fetchStockQuote(settings.backendBaseUrl, clean)) {
                is ApiResult.Success -> {
                    stockLoading = false
                    stockData = res.data
                    stockError = null
                    if (speakResult) {
                        val reply = "${res.data.name} (${res.data.symbol}): ${res.data.explanation}"
                        appendChatMessage(ChatMessage(isUser = false, text = reply))
                        speakOutLoud(
                            res.data.audioBase64,
                            res.data.explanation,
                            isError = false,
                            voiceError = res.data.voiceError
                        )
                    }
                }

                is ApiResult.Error -> {
                    stockLoading = false
                    stockError = res.spokenError
                    if (speakResult) {
                        speakAndLog(res.spokenError, null, isError = true)
                    }
                }
            }
        }
    }

    // --- Call Notes ---
    fun updateCallTranscript(value: String) {
        callTranscript = value
    }

    fun toggleCallNotesListening(requestAudioPermission: () -> Unit) {
        if (isRecordingCallNotes) {
            stopCallNotesListening()
            return
        }
        if (!hasAudioPermission) {
            requestAudioPermission()
            return
        }
        audioPlayer.stop()
        enableSpeakerphone(true)
        isRecordingCallNotes = true
        callNotesError = null
        orbState = OrbState.LISTENING
        statusText = "Call Notes listening (put phone on speaker)..."

        speechController.startContinuousListen(
            locale = settings.speechLocale,
            onPartial = { partial ->
                partialTranscript = partial
            },
            onFinal = { chunk ->
                partialTranscript = ""
                callTranscript = if (callTranscript.isBlank()) chunk else "$callTranscript\n$chunk"
            },
            onError = { err ->
                callNotesError = err
            }
        )
    }

    fun stopCallNotesListening() {
        isRecordingCallNotes = false
        partialTranscript = ""
        speechController.stop()
        enableSpeakerphone(false)
        orbState = OrbState.IDLE
        statusText = idlePrompt()
    }

    fun summarizeCurrentCallNotes() {
        if (isRecordingCallNotes) {
            stopCallNotesListening()
        }
        val transcript = callTranscript.trim()
        if (transcript.isBlank()) {
            val msg = "Record or paste a call transcript first so I can summarize it."
            callNotesError = msg
            speakOutLoud(null, msg, isError = true)
            return
        }

        callNotesLoading = true
        callNotesError = null
        orbState = OrbState.THINKING
        statusText = "Summarizing call notes..."

        viewModelScope.launch {
            val memFacts = memories.map { it.fact }
            when (val res = api.summarizeCallNotes(settings.backendBaseUrl, transcript, memFacts)) {
                is ApiResult.Success -> {
                    callNotesLoading = false
                    latestCallNotes = res.data
                    db.insertCallNote(transcript, res.data.summary, res.data.actionItems)
                    savedCallNotes = db.getAllCallNotes()
                    appendChatMessage(ChatMessage(isUser = false, text = res.data.spokenReply))
                    speakOutLoud(
                        res.data.audioBase64,
                        res.data.spokenReply,
                        isError = false,
                        voiceError = res.data.voiceError
                    )
                }

                is ApiResult.Error -> {
                    callNotesLoading = false
                    callNotesError = res.spokenError
                    speakAndLog(res.spokenError, null, isError = true)
                }
            }
        }
    }

    fun deleteCallNote(record: CallNoteRecord) {
        db.deleteCallNote(record.id)
        savedCallNotes = db.getAllCallNotes()
    }

    fun refreshTwilioStatus() {
        twilioError = null
        viewModelScope.launch {
            when (val res = api.fetchTwilioStatus(settings.backendBaseUrl)) {
                is ApiResult.Success -> {
                    twilioStatus = res.data
                    twilioError = null
                }
                is ApiResult.Error -> {
                    twilioError = "Unable to check Twilio status (${res.message})."
                }
            }
        }
    }

    // --- Settings & Google OAuth ---
    fun updateSettings(newSettings: AppSettings) {
        val normalized = newSettings.copy(
            backendBaseUrl = UltronPreferences.normalizeBaseUrl(newSettings.backendBaseUrl)
        )
        settings = normalized
        prefs.saveSettings(normalized)
        if (normalized.wakeWordEnabled && hasAudioPermission && orbState == OrbState.IDLE && !isRecordingCallNotes) {
            startWakeWordListening()
        } else if (!normalized.wakeWordEnabled && !isRecordingCallNotes && orbState != OrbState.LISTENING) {
            speechController.stop()
        }
    }

    fun testBackendHealth() {
        backendHealthMessage = "Checking..."
        viewModelScope.launch {
            when (val res = api.checkHealth(settings.backendBaseUrl)) {
                is ApiResult.Success -> backendHealthMessage = res.data
                is ApiResult.Error -> backendHealthMessage = "Error: ${res.message}"
            }
        }
    }

    fun startGoogleSignIn() {
        val clientId = settings.googleClientId.trim()
        if (clientId.isBlank()) {
            oauthStatusMessage = "Enter your Google OAuth Client ID first (from Google Cloud Console)."
            return
        }
        val launched = oauth.launchSignIn(clientId, settings.allowYouTubeReplyScope)
        oauthStatusMessage = if (launched) {
            "Complete Google sign-in in your browser..."
        } else {
            "Could not open browser for Google OAuth."
        }
    }

    fun saveManualAccessToken(token: String) {
        val clean = token.trim()
        if (clean.isBlank()) return
        prefs.saveGoogleTokens(clean, null, 3600L)
        isGoogleSignedIn = true
        oauthStatusMessage = "Saved access token."
    }

    fun signOutGoogle() {
        prefs.clearGoogleTokens()
        isGoogleSignedIn = false
        youtubeData = null
        calendarData = null
        oauthStatusMessage = "Signed out of Google."
    }

    fun handleOAuthRedirect(uri: Uri?) {
        if (uri == null) return
        if (uri.scheme != "com.ultron.app" || uri.path != "/oauth2redirect") return

        val error = uri.getQueryParameter("error")
        if (!error.isNullOrBlank()) {
            prefs.clearOAuthRequestState()
            oauthStatusMessage = "Google OAuth cancelled or failed: $error"
            return
        }

        val code = uri.getQueryParameter("code")
        val returnedState = uri.getQueryParameter("state")
        val expectedState = prefs.getOAuthState()
        val verifier = prefs.getPkceVerifier()
        prefs.clearOAuthRequestState()

        if (code.isNullOrBlank() || verifier.isNullOrBlank()) {
            oauthStatusMessage = "Missing OAuth authorization code."
            return
        }
        if (expectedState != null && returnedState != expectedState) {
            oauthStatusMessage = "OAuth state mismatch. Please retry sign-in."
            return
        }

        oauthStatusMessage = "Exchanging authorization code..."
        viewModelScope.launch {
            when (
                val res = api.exchangeOAuthCode(
                    settings.backendBaseUrl,
                    code,
                    verifier,
                    GoogleOAuthManager.REDIRECT_URI,
                    settings.googleClientId
                )
            ) {
                is ApiResult.Success -> {
                    prefs.saveGoogleTokens(
                        res.data.accessToken,
                        res.data.refreshToken,
                        res.data.expiresIn
                    )
                    isGoogleSignedIn = true
                    oauthStatusMessage = "Google connected (YouTube + Calendar ready)."
                }

                is ApiResult.Error -> {
                    oauthStatusMessage = "OAuth exchange failed: ${res.message}"
                    speakAndLog(res.spokenError, null, isError = true)
                }
            }
        }
    }

    private suspend fun <T> callWithGoogleAuth(
        block: suspend (token: String) -> ApiResult<T>
    ): ApiResult<T> {
        val token = ensureValidGoogleToken()
        if (token.isNullOrBlank()) {
            return ApiResult.Error(
                message = "Google OAuth token missing",
                spokenError = "I couldn't reach your Google account, check your login in Settings.",
                statusCode = 401
            )
        }
        val first = block(token)
        if (first is ApiResult.Error && first.statusCode == 401) {
            val refreshed = forceRefreshGoogleToken()
            if (!refreshed.isNullOrBlank() && refreshed != token) {
                return block(refreshed)
            }
        }
        return first
    }

    private suspend fun ensureValidGoogleToken(): String? {
        val current = prefs.getGoogleAccessToken()
        if (current.isBlank()) return null
        if (!prefs.isGoogleTokenExpired()) return current

        return forceRefreshGoogleToken() ?: current
    }

    private suspend fun forceRefreshGoogleToken(): String? {
        val refresh = prefs.getGoogleRefreshToken()
        if (refresh.isBlank()) return null

        return when (val res = api.refreshOAuthToken(settings.backendBaseUrl, refresh, settings.googleClientId)) {
            is ApiResult.Success -> {
                prefs.saveGoogleTokens(
                    res.data.accessToken,
                    res.data.refreshToken ?: refresh,
                    res.data.expiresIn
                )
                isGoogleSignedIn = true
                res.data.accessToken
            }

            is ApiResult.Error -> null
        }
    }

    private fun speakAndLog(
        text: String,
        audioBase64: String?,
        isError: Boolean = false,
        voiceError: String? = null
    ) {
        appendChatMessage(ChatMessage(isUser = false, text = text, isError = isError))
        speakOutLoud(audioBase64, text, isError = isError, voiceError = voiceError)
    }

    private fun speakOutLoud(
        audioBase64: String?,
        text: String,
        isError: Boolean,
        voiceError: String? = null
    ) {
        var voiceFailureNote: String? = if (
            audioBase64.isNullOrBlank() &&
            !voiceError.isNullOrBlank() &&
            !settings.deviceTtsFallbackEnabled
        ) {
            voiceError
        } else {
            null
        }
        if (voiceFailureNote != null) {
            appendChatMessage(ChatMessage(isUser = false, text = voiceFailureNote, isError = true))
        }

        audioPlayer.play(
            audioBase64 = audioBase64,
            fallbackText = text,
            allowDeviceTtsFallback = settings.deviceTtsFallbackEnabled,
            onStarted = { source ->
                activeVoiceSource = source
                orbState = OrbState.SPEAKING
                statusText = if (isError) "Speaking error ($source)" else "Speaking ($source)"
            },
            onCompleted = {
                activeVoiceSource = null
                orbState = OrbState.IDLE
                statusText = voiceFailureNote ?: idlePrompt()
                if (settings.wakeWordEnabled && !isRecordingCallNotes) {
                    startWakeWordListening()
                }
            },
            onUnavailable = { reason ->
                val detail = if (!voiceError.isNullOrBlank() && audioBase64.isNullOrBlank()) {
                    "$voiceError $reason"
                } else {
                    reason
                }
                voiceFailureNote = detail
                statusText = detail
                appendChatMessage(ChatMessage(isUser = false, text = detail, isError = true))
            }
        )
    }

    private fun appendChatMessage(msg: ChatMessage) {
        db.insertChatMessage(msg)
        messages = (messages + msg).takeLast(40)
    }

    private fun buildLiveContextSummary(): String {
        val parts = mutableListOf<String>()
        youtubeData?.let { yt ->
            parts.add("YouTube channel ${yt.channel.title}: ${yt.channel.subscribers} subscribers, ${yt.channel.totalViews} views.")
        }
        calendarData?.nextEvent?.let { ev ->
            parts.add("Next Calendar event: ${ev.summary} at ${ev.start}.")
        }
        stockData?.let { st ->
            parts.add("Last looked-up stock: ${st.symbol} at ${st.price} ${st.currency}.")
        }
        return parts.joinToString(" ")
    }

    private fun enableSpeakerphone(enabled: Boolean) {
        try {
            val am = getApplication<Application>().getSystemService(AudioManager::class.java)
            am?.isSpeakerphoneOn = enabled
        } catch (_: Exception) {
        }
    }

    private fun idlePrompt(): String {
        return "Tap the core and say \"Hey Ultron\""
    }

    private fun containsWakeWord(text: String): Boolean {
        val lower = text.lowercase()
        return lower.contains("hey ultron") || lower.contains("hi ultron") || lower.startsWith("ultron")
    }

    private fun stripWakeWord(text: String): String {
        return text
            .replace(Regex("(?i)^\\s*(hey|hi|ok|okay)\\s+ultron[,\\s]*"), "")
            .replace(Regex("(?i)^\\s*ultron[,\\s]*"), "")
            .trim()
    }

    private fun isAffirmative(lower: String): Boolean {
        return lower == "yes" || lower == "confirm" || lower == "ok" || lower == "okay" ||
            lower.contains("yes book") || lower.contains("confirm") || lower.contains("post it") ||
            lower.contains("book it") || lower == "haan" || lower == "ha"
    }

    private fun isNegative(lower: String): Boolean {
        return lower == "no" || lower == "cancel" || lower == "don't" || lower == "nahi" ||
            lower.contains("cancel it") || lower.contains("do not")
    }

    private fun isForgetCommand(lower: String): Boolean {
        return lower == "forget that" ||
            lower == "forget it" ||
            lower.startsWith("forget ") ||
            lower.startsWith("please forget ") ||
            lower.contains("bhool jao")
    }

    private fun hasStockTrigger(lower: String): Boolean {
        return STOCK_TRIGGER_REGEX.containsMatchIn(lower)
    }

    private fun extractStockQuery(text: String): String? {
        val lower = text.lowercase()
        if (!hasStockTrigger(lower)) return null

        val cleaned = text
            .replace(Regex("(?i)\\b(explain|what is happening with|check|tell me about|how is|price of|news for|the|stocks?|shares?|price|news|doing|today|please|ticker)\\b"), " ")
            .replace(Regex("[^A-Za-z0-9.\\-\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return cleaned.ifBlank { null }
    }

    companion object {
        private val STOCK_TRIGGER_REGEX = Regex(
            """\b(stocks?|share\s+price|shares?|stock\s+price|stock\s+news|ticker)\b"""
        )
    }

    override fun onCleared() {
        super.onCleared()
        audioPlayer.shutdown()
        speechController.shutdown()
    }
}
