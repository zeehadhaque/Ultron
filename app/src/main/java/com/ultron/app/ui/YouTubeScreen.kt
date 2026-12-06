package com.ultron.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultron.app.model.YouTubeSummaryResponse

@Composable
fun YouTubeScreen(
    isSignedIn: Boolean,
    loading: Boolean,
    error: String?,
    data: YouTubeSummaryResponse?,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestReplyConfirmation: (parentId: String, author: String, draft: String) -> Unit
) {
    val editableDrafts = remember(data) {
        mutableStateMapOf<String, String>().apply {
            data?.aiInsights?.replyDrafts?.forEach { put(it.commentId, it.draft) }
        }
    }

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
                    text = "YouTube Studio AI",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Button(
                    onClick = onRefresh,
                    enabled = !loading,
                    colors = ButtonDefaults.buttonColors(containerColor = UltronColors.RedCore)
                ) {
                    Text(if (loading) "Loading..." else "Refresh")
                }
            }
        }

        if (!isSignedIn) {
            item {
                SectionCard {
                    Text(
                        text = "Google account not connected",
                        color = UltronColors.WarningAmber,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Sign in with Google (YouTube Data API v3, read-only first) in Settings to load your channel stats, comment summaries, reply drafts, and 5 video ideas.",
                        color = UltronColors.TextMuted,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(onClick = onOpenSettings) {
                        Text("Open Settings", color = Color.White)
                    }
                }
            }
        }

        if (loading) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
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

        if (data != null) {
            item {
                SectionCard {
                    Text(
                        text = data.channel.title,
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatPill("Subscribers", data.channel.subscribers.toString())
                        StatPill("Views", data.channel.totalViews.toString())
                        StatPill("Videos", data.channel.videoCount.toString())
                    }
                }
            }

            item {
                SectionCard {
                    Text(
                        text = "Comment Summary",
                        color = UltronColors.RedHighlight,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = data.aiInsights.commentSummary,
                        color = Color.White,
                        fontSize = 14.sp
                    )
                }
            }

            if (data.aiInsights.videoIdeas.isNotEmpty()) {
                item {
                    SectionCard {
                        Text(
                            text = "5 Video Ideas (From What Is Working)",
                            color = UltronColors.RedHighlight,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        data.aiInsights.videoIdeas.forEachIndexed { idx, idea ->
                            Text(
                                text = "${idx + 1}. $idea",
                                color = Color.White,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            if (data.aiInsights.replyDrafts.isNotEmpty()) {
                item {
                    Text(
                        text = "Reply Drafts (Never posted without your OK)",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
                items(data.aiInsights.replyDrafts, key = { it.commentId }) { draft ->
                    val currentDraft = editableDrafts[draft.commentId] ?: draft.draft
                    SectionCard {
                        Text(
                            text = "Reply to ${draft.author}",
                            color = UltronColors.RedHighlight,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = currentDraft,
                            onValueChange = { editableDrafts[draft.commentId] = it },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = UltronColors.RedHighlight,
                                unfocusedBorderColor = UltronColors.CardBorder
                            )
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                onRequestReplyConfirmation(draft.commentId, draft.author, currentDraft)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = UltronColors.RedCore)
                        ) {
                            Text("Review & Confirm Reply")
                        }
                    }
                }
            }

            if (data.videos.isNotEmpty()) {
                item {
                    Text(
                        text = "Latest Videos",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
                items(data.videos, key = { it.id }) { v ->
                    SectionCard {
                        Text(text = v.title, color = Color.White, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${v.views} views  •  ${v.likes} likes  •  ${v.comments} comments",
                            color = UltronColors.TextMuted,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SectionCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(UltronColors.CardBg)
            .border(1.dp, UltronColors.CardBorder, RoundedCornerShape(14.dp))
            .padding(14.dp)
    ) {
        content()
    }
}

@Composable
private fun StatPill(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(text = label, color = UltronColors.TextMuted, fontSize = 11.sp)
    }
}
