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
import com.ultron.app.model.CalendarResponse
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

@Composable
fun CalendarScreen(
    isSignedIn: Boolean,
    loading: Boolean,
    error: String?,
    data: CalendarResponse?,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestCreateEvent: (summary: String, startIso: String, endIso: String, description: String) -> Unit
) {
    val zone = remember { ZoneId.systemDefault() }
    val defaultStart = remember {
        ZonedDateTime.of(LocalDate.now(zone), LocalTime.now(zone).plusHours(1).withMinute(0).withSecond(0).withNano(0), zone)
    }
    var title by remember { mutableStateOf("") }
    var startIso by remember { mutableStateOf(defaultStart.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)) }
    var endIso by remember { mutableStateOf(defaultStart.plusMinutes(30).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)) }
    var description by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Google Calendar",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Button(
                    onClick = onRefresh,
                    enabled = !loading,
                    colors = ButtonDefaults.buttonColors(containerColor = UltronColors.RedCore)
                ) {
                    Text(if (loading) "Loading..." else "Today & Tomorrow")
                }
            }
        }

        if (!isSignedIn) {
            item {
                SectionCard {
                    Text(
                        text = "Connect Google Calendar in Settings",
                        color = UltronColors.WarningAmber,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Sign in with Google to read today's and tomorrow's events and create new events after confirmation.",
                        color = UltronColors.TextMuted,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(onClick = onOpenSettings) {
                        Text("Open Settings", color = Color.White)
                    }
                }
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

        data?.nextEvent?.let { next ->
            item {
                SectionCard {
                    Text(
                        text = "NEXT UP",
                        color = UltronColors.RedHighlight,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = next.summary,
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = "${next.start} -> ${next.end}", color = UltronColors.TextMuted, fontSize = 13.sp)
                    if (next.location.isNotBlank()) {
                        Text(text = "Location: ${next.location}", color = UltronColors.TextMuted, fontSize = 12.sp)
                    }
                }
            }
        }

        if (data != null) {
            item {
                Text(
                    text = "Events (Today & Tomorrow): ${data.events.size}",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
            if (data.events.isEmpty()) {
                item {
                    SectionCard {
                        Text(
                            text = "No events scheduled for today or tomorrow.",
                            color = UltronColors.TextMuted,
                            fontSize = 14.sp
                        )
                    }
                }
            } else {
                items(data.events, key = { it.id }) { ev ->
                    SectionCard {
                        Text(text = ev.summary, color = Color.White, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(text = "${ev.start} -> ${ev.end}", color = UltronColors.TextMuted, fontSize = 12.sp)
                        if (ev.description.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(text = ev.description, color = UltronColors.TextMuted, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Create event form (always gated by confirmation dialog)
        item {
            SectionCard {
                Text(
                    text = "Prepare New Event (Requires Confirmation)",
                    color = UltronColors.RedHighlight,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                CalendarField("Event Title", title) { title = it }
                Spacer(modifier = Modifier.height(8.dp))
                CalendarField("Start ISO-8601", startIso) { startIso = it }
                Spacer(modifier = Modifier.height(8.dp))
                CalendarField("End ISO-8601", endIso) { endIso = it }
                Spacer(modifier = Modifier.height(8.dp))
                CalendarField("Notes / Description (optional)", description) { description = it }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { onRequestCreateEvent(title, startIso, endIso, description) },
                    enabled = title.isNotBlank() && startIso.isNotBlank() && endIso.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = UltronColors.RedCore)
                ) {
                    Text("Review & Confirm Booking")
                }
            }
        }
    }
}

@Composable
private fun CalendarField(label: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = UltronColors.TextMuted) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedBorderColor = UltronColors.RedHighlight,
            unfocusedBorderColor = UltronColors.CardBorder
        )
    )
}
