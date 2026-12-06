package com.ultron.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultron.app.model.CallNoteRecord
import com.ultron.app.model.CallNotesResponse
import com.ultron.app.model.TwilioStatus

@Composable
fun CallNotesScreen(
    isListening: Boolean,
    partialTranscript: String,
    transcript: String,
    loading: Boolean,
    error: String?,
    latestResult: CallNotesResponse?,
    savedRecords: List<CallNoteRecord>,
    twilioStatus: TwilioStatus?,
    twilioError: String?,
    onTranscriptChange: (String) -> Unit,
    onToggleListening: () -> Unit,
    onSummarize: () -> Unit,
    onSaveActionToMemory: (String) -> Unit,
    onDeleteRecord: (CallNoteRecord) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Call Notes Mode",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Put your phone call on speaker, tap Start Listening, and Ultron will transcribe and summarize with action items.",
                color = UltronColors.TextMuted,
                fontSize = 13.sp
            )
        }

        item {
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onToggleListening,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isListening) Color(0xFFB91C1C) else UltronColors.RedCore
                        )
                    ) {
                        Text(if (isListening) "Stop Listening" else "Start Speaker Listening")
                    }
                    OutlinedButton(
                        onClick = onSummarize,
                        enabled = !loading && transcript.isNotBlank()
                    ) {
                        Text("Summarize", color = Color.White)
                    }
                }

                if (partialTranscript.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Hearing: $partialTranscript",
                        color = UltronColors.RedHighlight,
                        fontSize = 12.sp
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = transcript,
                    onValueChange = onTranscriptChange,
                    label = { Text("Speakerphone Transcript (or paste notes)", color = UltronColors.TextMuted) },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = UltronColors.RedHighlight,
                        unfocusedBorderColor = UltronColors.CardBorder
                    )
                )
            }
        }

        if (loading) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    CircularProgressIndicator(color = UltronColors.RedHighlight)
                }
            }
        }

        if (!error.isNullOrBlank()) {
            item {
                SectionCard {
                    Text(text = error, color = UltronColors.ErrorRed, fontSize = 14.sp)
                }
            }
        }

        if (latestResult != null) {
            item {
                SectionCard {
                    Text(
                        text = "Latest Call Summary",
                        color = UltronColors.RedHighlight,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(text = latestResult.summary, color = Color.White, fontSize = 14.sp)
                    if (latestResult.actionItems.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Action Items",
                            color = UltronColors.SuccessGreen,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        latestResult.actionItems.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "• $item",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { onSaveActionToMemory("Action item: $item") }) {
                                    Text("Remember", color = UltronColors.RedHighlight, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Optional Twilio add-on setup note from PDF
        item {
            SectionCard {
                Text(
                    text = "Real Phone Answering (Optional Twilio Add-On)",
                    color = UltronColors.WarningAmber,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                val statusLine = when {
                    !twilioError.isNullOrBlank() -> twilioError
                    twilioStatus == null -> "Optional module on backend (/api/twilio)."
                    twilioStatus.configured -> "Twilio webhook is configured on your backend."
                    else -> twilioStatus.note
                }
                Text(
                    text = statusLine,
                    color = if (!twilioError.isNullOrBlank()) UltronColors.ErrorRed else UltronColors.TextMuted,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Setup: set TWILIO_ACCOUNT_SID, TWILIO_AUTH_TOKEN, and TWILIO_PHONE_NUMBER in backend/.env and point your Twilio Voice webhook to POST /api/twilio.",
                    color = UltronColors.TextMuted,
                    fontSize = 12.sp
                )
            }
        }

        if (savedRecords.isNotEmpty()) {
            item {
                Text(
                    text = "Saved Call Notes (${savedRecords.size})",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
            items(savedRecords, key = { it.id }) { rec ->
                SectionCard {
                    Text(text = rec.summary, color = Color.White, fontSize = 14.sp)
                    rec.actionItems.forEach { action ->
                        Text(text = "• $action", color = UltronColors.TextMuted, fontSize = 12.sp)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { onDeleteRecord(rec) }) {
                            Text("Delete", color = UltronColors.ErrorRed, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}
