package com.ultron.app.data

import android.content.Context
import com.ultron.app.model.AppSettings

class UltronPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("ultron_prefs", Context.MODE_PRIVATE)

    fun loadSettings(): AppSettings {
        return AppSettings(
            backendBaseUrl = prefs.getString(KEY_BACKEND_URL, DEFAULT_BACKEND_URL) ?: DEFAULT_BACKEND_URL,
            googleClientId = prefs.getString(KEY_GOOGLE_CLIENT_ID, "") ?: "",
            speechLocale = prefs.getString(KEY_SPEECH_LOCALE, "en-IN") ?: "en-IN",
            wakeWordEnabled = prefs.getBoolean(KEY_WAKE_WORD, false),
            deviceTtsFallbackEnabled = prefs.getBoolean(KEY_TTS_FALLBACK, true),
            allowYouTubeReplyScope = prefs.getBoolean(KEY_YT_REPLY_SCOPE, false)
        )
    }

    fun saveSettings(settings: AppSettings) {
        prefs.edit()
            .putString(KEY_BACKEND_URL, normalizeBaseUrl(settings.backendBaseUrl))
            .putString(KEY_GOOGLE_CLIENT_ID, settings.googleClientId.trim())
            .putString(KEY_SPEECH_LOCALE, settings.speechLocale.ifBlank { "en-IN" })
            .putBoolean(KEY_WAKE_WORD, settings.wakeWordEnabled)
            .putBoolean(KEY_TTS_FALLBACK, settings.deviceTtsFallbackEnabled)
            .putBoolean(KEY_YT_REPLY_SCOPE, settings.allowYouTubeReplyScope)
            .apply()
    }

    fun saveOAuthRequestState(codeVerifier: String, state: String) {
        prefs.edit()
            .putString(KEY_PKCE_VERIFIER, codeVerifier)
            .putString(KEY_OAUTH_STATE, state)
            .apply()
    }

    fun getPkceVerifier(): String? = prefs.getString(KEY_PKCE_VERIFIER, null)

    fun getOAuthState(): String? = prefs.getString(KEY_OAUTH_STATE, null)

    fun clearOAuthRequestState() {
        prefs.edit()
            .remove(KEY_PKCE_VERIFIER)
            .remove(KEY_OAUTH_STATE)
            .apply()
    }

    fun saveGoogleTokens(accessToken: String, refreshToken: String?, expiresInSeconds: Long) {
        val expiresAt = System.currentTimeMillis() + (expiresInSeconds.coerceAtLeast(60) * 1000L)
        val editor = prefs.edit()
            .putString(KEY_ACCESS_TOKEN, accessToken)
            .putLong(KEY_TOKEN_EXPIRES_AT, expiresAt)
        if (!refreshToken.isNullOrBlank()) {
            editor.putString(KEY_REFRESH_TOKEN, refreshToken)
        }
        editor.apply()
    }

    fun getGoogleAccessToken(): String = prefs.getString(KEY_ACCESS_TOKEN, "") ?: ""

    fun getGoogleRefreshToken(): String = prefs.getString(KEY_REFRESH_TOKEN, "") ?: ""

    fun isGoogleTokenExpired(): Boolean {
        val token = getGoogleAccessToken()
        if (token.isBlank()) return true
        val expiresAt = prefs.getLong(KEY_TOKEN_EXPIRES_AT, 0L)
        if (expiresAt == 0L) return false // manually pasted token without expiry metadata
        return System.currentTimeMillis() >= (expiresAt - 60_000L)
    }

    fun clearGoogleTokens() {
        prefs.edit()
            .remove(KEY_ACCESS_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .remove(KEY_TOKEN_EXPIRES_AT)
            .remove(KEY_PKCE_VERIFIER)
            .remove(KEY_OAUTH_STATE)
            .apply()
    }

    companion object {
        const val DEFAULT_BACKEND_URL = "http://10.0.2.2:3000"
        private const val KEY_BACKEND_URL = "backend_base_url"
        private const val KEY_GOOGLE_CLIENT_ID = "google_client_id"
        private const val KEY_SPEECH_LOCALE = "speech_locale"
        private const val KEY_WAKE_WORD = "wake_word_enabled"
        private const val KEY_TTS_FALLBACK = "device_tts_fallback"
        private const val KEY_YT_REPLY_SCOPE = "yt_reply_scope"
        private const val KEY_PKCE_VERIFIER = "pkce_verifier"
        private const val KEY_OAUTH_STATE = "oauth_state"
        private const val KEY_ACCESS_TOKEN = "google_access_token"
        private const val KEY_REFRESH_TOKEN = "google_refresh_token"
        private const val KEY_TOKEN_EXPIRES_AT = "google_token_expires_at"

        fun normalizeBaseUrl(raw: String): String {
            val trimmed = raw.trim().trimEnd('/')
            if (trimmed.isBlank()) return DEFAULT_BACKEND_URL
            return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                trimmed
            } else {
                "https://$trimmed"
            }
        }
    }
}
