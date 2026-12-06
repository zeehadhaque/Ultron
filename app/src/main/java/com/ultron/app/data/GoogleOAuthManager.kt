package com.ultron.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom

class GoogleOAuthManager(
    private val context: Context,
    private val prefs: UltronPreferences
) {
    fun buildAuthorizationIntent(clientId: String, allowYouTubeReply: Boolean): Intent? {
        val cleanId = clientId.trim()
        if (cleanId.isBlank()) return null

        val verifier = generateRandomUrlSafe(64)
        val state = generateRandomUrlSafe(24)
        prefs.saveOAuthRequestState(verifier, state)

        val challenge = sha256Base64Url(verifier)
        val ytScope = if (allowYouTubeReply) {
            "https://www.googleapis.com/auth/youtube.force-ssl"
        } else {
            "https://www.googleapis.com/auth/youtube.readonly"
        }
        val scopes = listOf(
            ytScope,
            "https://www.googleapis.com/auth/calendar.readonly",
            "https://www.googleapis.com/auth/calendar.events"
        ).joinToString(" ")

        // Native Android PKCE flow uses custom app scheme com.ultron.app:/oauth2redirect (never a Web http://localhost redirect)
        val authUri = Uri.parse("https://accounts.google.com/o/oauth2/v2/auth").buildUpon()
            .appendQueryParameter("client_id", cleanId)
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("scope", scopes)
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("access_type", "offline")
            .appendQueryParameter("prompt", "consent")
            .appendQueryParameter("state", state)
            .build()

        return Intent(Intent.ACTION_VIEW, authUri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun launchSignIn(clientId: String, allowYouTubeReply: Boolean): Boolean {
        val intent = buildAuthorizationIntent(clientId, allowYouTubeReply) ?: return false
        val canHandle = intent.resolveActivity(context.packageManager) != null
        if (!canHandle) return false
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun generateRandomUrlSafe(byteCount: Int): String {
        val bytes = ByteArray(byteCount)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun sha256Base64Url(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    companion object {
        const val REDIRECT_URI = "com.ultron.app:/oauth2redirect"
    }
}
