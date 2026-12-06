<div align="center">

<img src="assets/ultron-hero.svg" alt="ULTRON — Your Intelligence. Your Rules." width="100%" />

<br />

<h3><code>YOUR INTELLIGENCE. YOUR RULES.</code></h3>

<p>
  <strong>A native Android AI personal assistant built with Kotlin &amp; Jetpack Compose, backed by a zero-dependency Node.js / Vercel serverless proxy.</strong><br />
  Voice-first interaction, Gemini reasoning, ElevenLabs speech synthesis, YouTube Studio insights, Google Calendar scheduling, stock news explanations, speakerphone call notes, and on-device SQLite memory — with all secret API keys kept strictly off the APK.
</p>

<p>
  <a href="https://github.com/zeehadhaque/Ultron/releases/tag/v1.0.0">
    <img src="https://img.shields.io/badge/RELEASE-v1.0.0-FF2020?style=for-the-badge&logo=github&logoColor=white&labelColor=0B0C10" alt="Release v1.0.0" />
  </a>
  <img src="https://img.shields.io/badge/ANDROID-API_26--35-14161D?style=for-the-badge&logo=android&logoColor=FF2020&labelColor=0B0C10" alt="Android API 26-35" />
  <img src="https://img.shields.io/badge/KOTLIN-2.0.21-14161D?style=for-the-badge&logo=kotlin&logoColor=FF5A66&labelColor=0B0C10" alt="Kotlin 2.0.21" />
  <img src="https://img.shields.io/badge/JETPACK_COMPOSE-BOM_2024.12-14161D?style=for-the-badge&logo=jetpackcompose&logoColor=FF5A66&labelColor=0B0C10" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/GEMINI_AI-REST_v1beta-14161D?style=for-the-badge&logo=googlegemini&logoColor=FF5A66&labelColor=0B0C10" alt="Gemini AI" />
  <img src="https://img.shields.io/badge/NODE.JS-%3E%3D18_PROXY-14161D?style=for-the-badge&logo=nodedotjs&logoColor=C0C5CE&labelColor=0B0C10" alt="Node.js >= 18" />
  <img src="https://img.shields.io/badge/VERCEL-SERVERLESS-14161D?style=for-the-badge&logo=vercel&logoColor=FFFFFF&labelColor=0B0C10" alt="Vercel Serverless" />
  <img src="https://img.shields.io/badge/SECURITY-OAUTH_PKCE_S256-FF2020?style=for-the-badge&labelColor=0B0C10" alt="OAuth PKCE S256" />
</p>

<p>
  <a href="#-download-apk-v100">Download APK</a> &nbsp;◈&nbsp;
  <a href="#-feature-overview">Capabilities</a> &nbsp;◈&nbsp;
  <a href="#-architecture-overview">Architecture</a> &nbsp;◈&nbsp;
  <a href="#-installation--setup">Setup</a> &nbsp;◈&nbsp;
  <a href="#-security-notes--limitations">Security &amp; Status</a>
</p>

</div>

<img src="assets/ultron-divider.svg" alt="" width="100%" />

## ◈ System Overview

**ULTRON** pairs a dark crimson-and-obsidian native Android client (`com.ultron.app`) with a stateless Node.js backend (`backend/`) deployable locally or as Vercel Serverless Functions. Sensitive credentials (`GEMINI_API_KEY`, `ELEVENLABS_API_KEY`, optional `GOOGLE_CLIENT_SECRET`, and optional `TWILIO_*` keys) live exclusively on the server—never inside the Android APK—while personal memories, chat history, and call note summaries persist locally on-device in SQLite.

<img src="assets/ultron-divider.svg" alt="" width="100%" />

## ◈ Feature Overview

<table>
  <tr>
    <td width="50%" valign="top">
      <h3>🎙️ Reactive Voice Orb &amp; Wake Word</h3>
      <p>Animated multi-ring reactor core with tap-to-speak capture, optional continuous <code>"Hey Ultron"</code> wake listening, ElevenLabs voice playback, and queued Android TTS fallback.</p>
    </td>
    <td width="50%" valign="top">
      <h3>🧠 Gemini AI &amp; Live Context</h3>
      <p>Multi-turn Hinglish, Hindi, and English conversation powered by Gemini with sanitized turn history, injected personal memories, and live channel/calendar/stock context.</p>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>📺 YouTube Studio AI</h3>
      <p>Fetches authenticated channel metrics, recent uploads, and top comments via YouTube Data API v3; generates comment summaries, editable reply drafts, and 5 video ideas.</p>
    </td>
    <td width="50%" valign="top">
      <h3>📅 Google Calendar Assistant</h3>
      <p>Reads today's &amp; tomorrow's events in your device timezone and prepares natural-language voice bookings—always gated by explicit user confirmation.</p>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>📈 Stock Explainer (Info Only)</h3>
      <p>Resolves tickers/company names via Yahoo Finance, surfaces 5-day quote metadata and recent headlines, and summarizes market context in under 3 sentences.</p>
    </td>
    <td width="50%" valign="top">
      <h3>📞 Call Notes &amp; Optional Twilio</h3>
      <p>Speakerphone mode captures live call transcripts (or pasted notes), extracts summaries and action items via Gemini, and checks optional Twilio Voice webhook status.</p>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>🗄️ Local SQLite Memory &amp; Privacy</h3>
      <p>Stores lasting facts, chat logs, and call notes locally in <code>ultron.db</code> with full UI CRUD plus boundary-safe voice forgetting (<code>"Forget that"</code>, <code>"bhool jao"</code>).</p>
    </td>
    <td width="50%" valign="top">
      <h3>🔐 Zero-Secret APK &amp; PKCE Auth</h3>
      <p>Native Android OAuth 2.0 Authorization Code flow with <code>S256</code> PKCE, custom redirect URI <code>com.ultron.app:/oauth2redirect</code>, and server-side token exchange/refresh.</p>
    </td>
  </tr>
</table>

<img src="assets/ultron-divider.svg" alt="" width="100%" />

## ◈ Voice Assistant Capabilities

<div align="center">
  <img src="assets/ultron-orb.svg" alt="ULTRON Voice Reactor Core States" width="100%" />
</div>

- **Interactive Orb Controller** ([`UltronOrbComponent.kt`](app/src/main/java/com/ultron/app/ui/UltronOrbComponent.kt)): Dual counter-rotating rings (`8s` outer orbit, `5s` inner dashed ring) and a radial crimson core driven by `OrbState` (`IDLE`, `LISTENING`, `THINKING`, `SPEAKING`).
- **Speech Capture** ([`UltronSpeechController.kt`](app/src/main/java/com/ultron/app/voice/UltronSpeechController.kt)):
  - Tap the orb for single-turn capture (`startSingleListen`) or tap while speaking/listening to interrupt immediately.
  - Optional hands-free wake listening (`startContinuousListen`) responds to `"Hey Ultron"`, `"Hi Ultron"`, or `"Ultron..."` and surfaces permission or missing recognition-service errors cleanly.
  - Configurable speech locale in **Settings** (`en-IN` default for Hinglish, `hi-IN`, `en-US`).
- **Dual-Stage Voice Output** ([`VoiceAudioPlayer.kt`](app/src/main/java/com/ultron/app/voice/VoiceAudioPlayer.kt)):
  - **Primary**: Plays Base64 MP3 returned by **ElevenLabs** (`eleven_multilingual_v2`) via `MediaPlayer` (`USAGE_MEDIA` / `CONTENT_TYPE_SPEECH`).
  - **Fallback**: Automatically falls back to **Android `TextToSpeech`** (when enabled in Settings), queuing early utterances until TTS finishes initializing and reporting `voiceError` / `onUnavailable` diagnostics if audio cannot play.

<img src="assets/ultron-divider.svg" alt="" width="100%" />

## ◈ AI Conversation & Gemini Integration

- **Endpoint**: `POST /api/ultron` ([`backend/api/ultron.js`](backend/api/ultron.js), [`backend/api/_lib/ultronCore.js`](backend/api/_lib/ultronCore.js))
- **Model**: Calls Gemini `generateContent` (`v1beta`), defaulting to `gemini-flash-latest` (overridable via `GEMINI_MODEL`).
- **Turn Sanitization**: Both [`UltronApiClient.kt`](app/src/main/java/com/ultron/app/data/UltronApiClient.kt) and `sanitizeHistory()` in `ultronCore.js` enforce alternating `user`/`model` turns, drop error bubbles, merge consecutive same-role entries, start with `user`, and cap at the last 12 turns.
- **Context & Memory Injection**:
  - Injects saved SQLite memories into the system prompt.
  - Attaches live session context (`buildLiveContextSummary()`: latest loaded YouTube stats, next Calendar event, and last looked-up stock).
  - Automatically parses trailing `MEMORY: <fact>` lines from Gemini replies and stores them in SQLite.

<img src="assets/ultron-divider.svg" alt="" width="100%" />

## ◈ YouTube Analytics & Confirmation-Gated Replies

<p>
  <img src="https://img.shields.io/badge/YOUTUBE_DATA_API_v3-READ_&_DRAFT-FF2020?style=flat-square&logo=youtube&logoColor=white&labelColor=111218" alt="YouTube Data API v3" />
</p>

Implemented in [`backend/api/youtube.js`](backend/api/youtube.js) and [`YouTubeScreen.kt`](app/src/main/java/com/ultron/app/ui/YouTubeScreen.kt):

- **Channel & Video Metrics**: Fetches your authenticated channel's subscribers, total views, video count, up to 6 recent uploads (`views`, `likes`, `comments`), and up to 5 recent top-level comments on your top 3 videos.
- **AI Insights**: Prompts Gemini to return structured JSON containing a `commentSummary`, editable `replyDrafts`, and `5 videoIdeas`. If `GEMINI_API_KEY` is missing or Gemini fails, `insightsWarning` is surfaced while preserving raw channel/video/comment data and reporting fetched comment counts accurately.
- **Confirmation-Gated Reply Posting**:
  - Uses read-only scope (`youtube.readonly`) by default; write scope (`youtube.force-ssl`) is opt-in via Settings.
  - Posting a reply (`POST /api/youtube?action=reply`) requires an explicit confirmation dialog in [`MainActivity.kt`](app/src/main/java/com/ultron/app/MainActivity.kt) **and** `confirmed === true` enforcement on the backend.

<img src="assets/ultron-divider.svg" alt="" width="100%" />

## ◈ Google Calendar Integration

<p>
  <img src="https://img.shields.io/badge/GOOGLE_CALENDAR_API_v3-EVENTS_&_BOOKING-FF2020?style=flat-square&logo=googlecalendar&logoColor=white&labelColor=111218" alt="Google Calendar API v3" />
</p>

Implemented in [`backend/api/calendar.js`](backend/api/calendar.js), [`CalendarScreen.kt`](app/src/main/java/com/ultron/app/ui/CalendarScreen.kt), and [`UltronViewModel.kt`](app/src/main/java/com/ultron/app/UltronViewModel.kt):

- **Timezone-Aware Agenda**: Sends the device's `ZoneId`, `timeMin`, and `timeMax` (today + tomorrow) to `GET /api/calendar`, formats spoken times via `Intl.DateTimeFormat`, and highlights `nextEvent`.
- **Voice & Form Event Preparation**:
  - Natural-language parser (`prepareCalendarEventFromVoice`) understands relative dates (`today`, `tomorrow`, `day after tomorrow`, `aaj`, `kal`, `parso`, weekdays), spoken times (`noon`, `12 noon`, `midnight`, `12 midnight`, 12h/24h clocks, `subah`/`shaam`/`raat`/`baje`), and durations (`for 45 minutes`, `for 1 hour`), rolling past clock times forward rather than booking in the past.
  - Every booking (`POST /api/calendar?action=create`) requires explicit user confirmation in-app (`AlertDialog` or spoken `"yes"`/`"confirm"`/`"haan"`) and `confirmed === true` on the server.

<img src="assets/ultron-divider.svg" alt="" width="100%" />

## ◈ Stock Information & Explanations

Implemented in [`backend/api/stocks.js`](backend/api/stocks.js) and [`StocksScreen.kt`](app/src/main/java/com/ultron/app/ui/StocksScreen.kt):

- **Market Lookup**: Searches tickers or company names (e.g., `NVDA`, `RELIANCE.NS`) via Yahoo Finance `search` and `chart` (`5d` range, `1d` interval) to retrieve current price, previous close, percentage change, and up to 4 recent news items.
- **AI Commentary & Safe Fallback**: Gemini explains the price movement and news in under 3 sentences. If Gemini is unavailable, `explanationWarning` is shown in an amber notice alongside the deterministic price summary without hiding market data.
- **Strict Non-Trading Guardrail**: All responses enforce the disclaimer: *"Information only — not financial advice. No trading actions."*

<img src="assets/ultron-divider.svg" alt="" width="100%" />

## ◈ Call Notes & Summaries

Implemented in [`backend/api/call-notes.js`](backend/api/call-notes.js), [`backend/api/twilio.js`](backend/api/twilio.js), and [`CallNotesScreen.kt`](app/src/main/java/com/ultron/app/ui/CallNotesScreen.kt):

- **Speakerphone Call Notes Mode**: Toggles Android speakerphone (`AudioManager.isSpeakerphoneOn`), continuously transcribes spoken audio into an editable transcript box (or accepts pasted notes), and summarizes via Gemini into `summary`, `actionItems`, and `spokenReply`.
- **Local Persistence & Memory Save**: Saves summaries locally in SQLite (`call_notes` table) and lets you save any extracted action item into persistent Memory with one tap.
- **Optional Twilio Add-On (`/api/twilio`)**: Reports whether `TWILIO_ACCOUNT_SID`, `TWILIO_AUTH_TOKEN`, and `TWILIO_PHONE_NUMBER` are configured on the backend (displaying `twilioError` in the UI if status check fails) and serves a basic TwiML `<Say>` + `<Record>` webhook when configured with a paid Twilio number.

<img src="assets/ultron-divider.svg" alt="" width="100%" />

## ◈ Memory & Privacy

Implemented in [`UltronDatabaseHelper.kt`](app/src/main/java/com/ultron/app/data/UltronDatabaseHelper.kt) and [`MemoryScreen.kt`](app/src/main/java/com/ultron/app/ui/MemoryScreen.kt):

- **On-Device SQLite (`ultron.db`)**: Three local tables (`memories`, `call_notes`, `chat_history`)—never stored in a remote database.
- **Memory CRUD + Voice Forgetting**:
  - Add, edit, delete, or clear all facts from the **Memory** tab.
  - Say `"Forget that"` / `"bhool jao"` to remove the most recent memory, or `"Forget <topic>"` / `"<topic> bhool jao"` to delete matching entries using Unicode word-boundary matching and stop-word filtering (preventing accidental deletion of unrelated facts).
- **PKCE Authentication**: Uses native Android Google OAuth 2.0 (`S256` code challenge, CSRF `state` validation, and one-time state cleanup via `clearOAuthRequestState()`).

<img src="assets/ultron-divider.svg" alt="" width="100%" />

## ◈ Tech Stack

| Layer | Technology | Purpose |
| :--- | :--- | :--- |
| **Android UI** | Kotlin `2.0.21`, Jetpack Compose BOM `2024.12.01`, Material 3 | 7-tab dark HUD interface & custom `Canvas` Orb |
| **Android Platform** | `compileSdk 35`, `minSdk 26`, `targetSdk 35`, JVM `17` | `SpeechRecognizer`, `TextToSpeech`, `MediaPlayer`, `HttpURLConnection` |
| **Local Storage** | Android `SQLiteOpenHelper` (`ultron.db`), `SharedPreferences` | Memories, chat log, call notes, settings, OAuth tokens |
| **Backend Proxy** | Node.js `>=18.0.0` (zero external npm dependencies) | Local HTTP server ([`server.js`](backend/server.js)) & Vercel functions (`backend/api/*`) |
| **AI & Voice APIs** | Google Gemini (`v1beta`), ElevenLabs TTS (`eleven_multilingual_v2`) | Reasoning, structured insights, multilingual voice synthesis |
| **External Data** | YouTube Data API v3, Google Calendar API v3, Yahoo Finance, Twilio | Channel analytics, event booking, quotes/news, optional call webhook |

<img src="assets/ultron-divider.svg" alt="" width="100%" />

## ◈ Architecture Overview

```text
┌─────────────────────────────────────────────────────────────────────────┐
│                    ULTRON ANDROID APP (com.ultron.app)                  │
│                                                                         │
│  MainActivity (Compose HUD + Confirmation Dialogs)                      │
│       │                                                                 │
│       ▼                                                                 │
│  UltronViewModel ──┬──► UltronSpeechController (SpeechRecognizer STT)   │
│                    ├──► VoiceAudioPlayer (ElevenLabs MP3 / Device TTS)  │
│                    ├──► UltronDatabaseHelper (SQLite: ultron.db)        │
│                    ├──► GoogleOAuthManager (PKCE S256 -> Browser)       │
│                    └──► UltronApiClient (HTTPS / HTTP JSON)             │
└────────────────────────────────────┬────────────────────────────────────┘
                                     │
                                     ▼
┌─────────────────────────────────────────────────────────────────────────┐
│             BACKEND PROXY (backend/server.js or Vercel /api/*)          │
│                                                                         │
│  /health ──► /api/health    /api/ultron        /api/youtube             │
│  /api/calendar              /api/stocks        /api/call-notes          │
│  /api/oauth                 /api/twilio        _lib/ultronCore.js       │
└──────┬───────────────┬──────────────┬───────────────┬───────────────────┘
       │               │              │               │
       ▼               ▼              ▼               ▼
  Gemini API     ElevenLabs TTS   Google OAuth /   Yahoo Finance /
  (Reasoning)    (Voice Audio)    YouTube / Cal    Twilio (Optional)
```

<img src="assets/ultron-divider.svg" alt="" width="100%" />

## ◈ Installation & Setup

### Prerequisites
- **Android**: JDK 17, Android SDK 35 (`minSdk 26` / Android 8.0+)
- **Backend**: Node.js `>=18.0.0` (no `npm install` needed—zero third-party runtime dependencies)
- **Cloud / APIs**: Gemini API key, optional ElevenLabs API key + Voice ID, and a Google Cloud project for OAuth

### 1. Run the Backend Locally
```bash
cd backend
cp .env.example .env
# Edit backend/.env with your API keys
node server.js
```
Verify locally:
```bash
curl http://localhost:3000/health
# Expected: {"ok":true,"service":"ultron-backend"}
```

### 2. Deploy the Backend to Vercel (Optional)
Deploy the `backend/` directory (either run `vercel` inside `backend/` or set **Root Directory** to `backend` in Vercel Project Settings):
```bash
cd backend
npm i -g vercel
vercel
# Add the same variables in Vercel Project Settings > Environment Variables
vercel --prod
```
[`backend/vercel.json`](backend/vercel.json) rewrites `/health` to `/api/health` so health checks behave identically on Vercel and local Node. See [`backend/README.md`](backend/README.md) for the backend reference guide.

### 3. Configure Google Cloud OAuth (YouTube + Calendar)
1. In **Google Cloud Console**, enable **YouTube Data API v3** and **Google Calendar API**.
2. Configure the **OAuth consent screen** (External -> add your Gmail as a test user while in testing).
3. Go to **Credentials -> Create Credentials -> OAuth client ID -> Android** *(do not use a Web Application client ID, as Google blocks `com.ultron.app:/oauth2redirect` on Web clients)*:
   - **Package name**: `com.ultron.app`
   - **SHA-1 fingerprint**: fingerprint of your debug/release keystore
   - **Advanced settings**: enable **Custom URI scheme**
4. Set that Android OAuth Client ID in `backend/.env` (`GOOGLE_CLIENT_ID`) and in the app under **Settings -> Google OAuth Client ID**.

### 4. Connect the Android App
Open the **Settings** tab in ULTRON:
- Set **Backend Base URL** (`http://10.0.2.2:3000` for Android Emulator, your LAN IP for local Wi-Fi, or your `https://...vercel.app` URL) and tap **Save & Test Health**.
- Paste your **Google OAuth Client ID** and tap **Sign in with Google**.

<img src="assets/ultron-divider.svg" alt="" width="100%" />

## ◈ Environment Variables & API Configuration

Defined in [`backend/.env.example`](backend/.env.example):

| Variable | Required | Default | Description |
| :--- | :--- | :--- | :--- |
| `GEMINI_API_KEY` | Yes (for AI) | — | Google Gemini API key (`x-goog-api-key`) |
| `GEMINI_MODEL` | No | `gemini-flash-latest` | Gemini model ID used for `generateContent` |
| `ELEVENLABS_API_KEY` | Optional | — | ElevenLabs TTS API key (falls back to device TTS if omitted) |
| `ELEVENLABS_VOICE_ID` | Optional | — | ElevenLabs voice ID for `eleven_multilingual_v2` |
| `GOOGLE_CLIENT_ID` | For Google OAuth | — | Native Android OAuth 2.0 Client ID (also accepted from request body) |
| `GOOGLE_CLIENT_SECRET` | Optional | — | Only needed for Desktop/Installed OAuth clients; Android PKCE omits it |
| `GOOGLE_REDIRECT_URI` | No | `com.ultron.app:/oauth2redirect` | Custom URI scheme redirect for Android PKCE |
| `TWILIO_ACCOUNT_SID` | Optional | — | Paid Twilio add-on Account SID |
| `TWILIO_AUTH_TOKEN` | Optional | — | Paid Twilio add-on Auth Token |
| `TWILIO_PHONE_NUMBER` | Optional | — | Paid Twilio phone number |
| `PORT` | No | `3000` | Local HTTP port for `backend/server.js` |

<img src="assets/ultron-divider.svg" alt="" width="100%" />

## ◈ Build Instructions

From the repository root:

```bash
./gradlew compileDebugKotlin assembleDebug --no-daemon
```

The compiled debug APK is written to:
`app/build/outputs/apk/debug/app-debug.apk`

<img src="assets/ultron-divider.svg" alt="" width="100%" />

## ◈ Download APK (`v1.0.0`)

<div align="center">

<a href="https://github.com/zeehadhaque/Ultron/releases/download/v1.0.0/ULTRON-v1.0.0-debug.apk">
  <img src="https://img.shields.io/badge/DOWNLOAD_APK-ULTRON--v1.0.0--debug.apk-FF2020?style=for-the-badge&logo=android&logoColor=white&labelColor=0B0C10" alt="Download ULTRON v1.0.0 Debug APK" />
</a>
&nbsp;
<a href="https://github.com/zeehadhaque/Ultron/releases/tag/v1.0.0">
  <img src="https://img.shields.io/badge/VIEW_RELEASE-v1.0.0-14161D?style=for-the-badge&logo=github&logoColor=C0C5CE&labelColor=0B0C10" alt="View Release v1.0.0" />
</a>

</div>

- **Latest Release**: [ULTRON v1.0.0](https://github.com/zeehadhaque/Ultron/releases/tag/v1.0.0)
- **Direct APK**: [`ULTRON-v1.0.0-debug.apk`](https://github.com/zeehadhaque/Ultron/releases/download/v1.0.0/ULTRON-v1.0.0-debug.apk) (`20,129,972` bytes)

<img src="assets/ultron-divider.svg" alt="" width="100%" />

## ◈ Security Notes & Limitations

### Security Notes
- **Server-Side Secrets**: Gemini, ElevenLabs, and Twilio keys live strictly in `backend/.env` or Vercel Environment Variables and are excluded from Git via `.gitignore`.
- **Cleartext & Local Testing**: [`AndroidManifest.xml`](app/src/main/AndroidManifest.xml) enables `android:usesCleartextTraffic="true"` to support local emulator testing against `http://10.0.2.2:3000`, and `android:allowBackup="true"` is enabled. Use an `https://` backend URL in production.
- **Token Storage**: Google OAuth access/refresh tokens are stored locally in standard Android `SharedPreferences` (`ultron_prefs`) rather than `EncryptedSharedPreferences`.
- **Debug Artifact**: The published `v1.0.0` binary is a debug-signed APK (`ULTRON-v1.0.0-debug.apk`).

### Verification Status & Known Limitations
- **Verified Locally**:
  - `./gradlew compileDebugKotlin assembleDebug --no-daemon` passed.
  - `node -c` syntax validation passed on all backend JavaScript files.
  - `backend/vercel.json` validated and local `GET /health` + `GET /api/health` returned `HTTP 200 {"ok":true,"service":"ultron-backend"}`.
- **Untested Live Integrations**:
  - Live Google OAuth sign-in/refresh, Gemini API, ElevenLabs TTS, YouTube Data API v3, Google Calendar API, Yahoo Finance requests, Twilio webhooks, live Vercel deployment (requires `backend` as Vercel Root Directory), and end-to-end execution on a physical Android device or emulator have **not** been tested against live external services.

<img src="assets/ultron-divider.svg" alt="" width="100%" />

## ◈ Repository Credits

- **Repository**: [zeehadhaque/Ultron](https://github.com/zeehadhaque/Ultron)
- **License**: No `LICENSE` file is currently included in this repository (`backend/package.json` is marked `"private": true`).
