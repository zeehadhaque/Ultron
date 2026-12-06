package com.ultron.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultron.app.model.AppSettings

@Composable
fun SettingsScreen(
    settings: AppSettings,
    isGoogleSignedIn: Boolean,
    backendHealthMessage: String?,
    oauthStatusMessage: String?,
    onSaveSettings: (AppSettings) -> Unit,
    onTestHealth: () -> Unit,
    onStartGoogleSignIn: () -> Unit,
    onSaveManualToken: (String) -> Unit,
    onSignOutGoogle: () -> Unit,
    onClearChatHistory: () -> Unit
) {
    var baseUrl by remember(settings.backendBaseUrl) { mutableStateOf(settings.backendBaseUrl) }
    var clientId by remember(settings.googleClientId) { mutableStateOf(settings.googleClientId) }
    var locale by remember(settings.speechLocale) { mutableStateOf(settings.speechLocale) }
    var wakeWord by remember(settings.wakeWordEnabled) { mutableStateOf(settings.wakeWordEnabled) }
    var ttsFallback by remember(settings.deviceTtsFallbackEnabled) { mutableStateOf(settings.deviceTtsFallbackEnabled) }
    var ytReplyScope by remember(settings.allowYouTubeReplyScope) { mutableStateOf(settings.allowYouTubeReplyScope) }
    var manualToken by remember { mutableStateOf("") }

    fun persist() {
        onSaveSettings(
            AppSettings(
                backendBaseUrl = baseUrl,
                googleClientId = clientId,
                speechLocale = locale,
                wakeWordEnabled = wakeWord,
                deviceTtsFallbackEnabled = ttsFallback,
                allowYouTubeReplyScope = ytReplyScope
            )
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Ultron Settings & Security",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "All API keys (GEMINI_API_KEY, ELEVENLABS_API_KEY, GOOGLE_CLIENT_SECRET, TWILIO_*) stay securely on your backend server — never inside the Android APK.",
                color = UltronColors.TextMuted,
                fontSize = 12.sp
            )
        }

        item {
            SectionCard {
                Text(
                    text = "Secure Backend Server (Step 7 & 8)",
                    color = UltronColors.RedHighlight,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text("Backend Base URL (Local or Vercel HTTPS)", color = UltronColors.TextMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = UltronColors.RedHighlight,
                        unfocusedBorderColor = UltronColors.CardBorder
                    )
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            persist()
                            onTestHealth()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = UltronColors.RedCore)
                    ) {
                        Text("Save & Test Health")
                    }
                    OutlinedButton(onClick = {
                        baseUrl = "http://10.0.2.2:3000"
                        persist()
                    }) {
                        Text("Emulator Localhost", color = Color.White)
                    }
                }
                if (!backendHealthMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = backendHealthMessage,
                        color = if (backendHealthMessage.startsWith("Error")) UltronColors.ErrorRed else UltronColors.SuccessGreen,
                        fontSize = 13.sp
                    )
                }
            }
        }

        item {
            SectionCard {
                Text(
                    text = "Google OAuth (YouTube + Calendar, Step 5)",
                    color = UltronColors.RedHighlight,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isGoogleSignedIn) "Status: Connected" else "Status: Not signed in",
                    color = if (isGoogleSignedIn) UltronColors.SuccessGreen else UltronColors.WarningAmber,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = clientId,
                    onValueChange = { clientId = it },
                    label = { Text("Google OAuth Client ID", color = UltronColors.TextMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = UltronColors.RedHighlight,
                        unfocusedBorderColor = UltronColors.CardBorder
                    )
                )
                Spacer(modifier = Modifier.height(8.dp))
                SwitchRow(
                    label = "Include YouTube Reply Write Scope (otherwise read-only)",
                    checked = ytReplyScope,
                    onCheckedChange = {
                        ytReplyScope = it
                        persist()
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            persist()
                            onStartGoogleSignIn()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = UltronColors.RedCore)
                    ) {
                        Text(if (isGoogleSignedIn) "Reconnect Google" else "Sign in with Google")
                    }
                    if (isGoogleSignedIn) {
                        OutlinedButton(onClick = onSignOutGoogle) {
                            Text("Sign Out", color = UltronColors.ErrorRed)
                        }
                    }
                }
                if (!oauthStatusMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(text = oauthStatusMessage, color = UltronColors.TextMuted, fontSize = 12.sp)
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = manualToken,
                    onValueChange = { manualToken = it },
                    label = { Text("Or paste OAuth Access Token (optional test)", color = UltronColors.TextMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = UltronColors.RedHighlight,
                        unfocusedBorderColor = UltronColors.CardBorder
                    )
                )
                if (manualToken.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(onClick = {
                        onSaveManualToken(manualToken)
                        manualToken = ""
                    }) {
                        Text("Save Token", color = Color.White)
                    }
                }
            }
        }

        item {
            SectionCard {
                Text(
                    text = "Voice & Speech Preferences",
                    color = UltronColors.RedHighlight,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = locale,
                    onValueChange = { locale = it },
                    label = { Text("Speech Locale (en-IN for Hinglish, hi-IN, en-US)", color = UltronColors.TextMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = UltronColors.RedHighlight,
                        unfocusedBorderColor = UltronColors.CardBorder
                    )
                )
                Spacer(modifier = Modifier.height(8.dp))
                SwitchRow(
                    label = "Hands-free \"Hey Ultron\" wake listening",
                    checked = wakeWord,
                    onCheckedChange = {
                        wakeWord = it
                        persist()
                    }
                )
                SwitchRow(
                    label = "Fallback to Android TTS when server audio is unavailable",
                    checked = ttsFallback,
                    onCheckedChange = {
                        ttsFallback = it
                        persist()
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { persist() },
                        colors = ButtonDefaults.buttonColors(containerColor = UltronColors.RedCore)
                    ) {
                        Text("Save Preferences")
                    }
                    OutlinedButton(onClick = onClearChatHistory) {
                        Text("Clear Chat Log", color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 13.sp,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
