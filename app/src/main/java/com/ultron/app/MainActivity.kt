package com.ultron.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.scale
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.ultron.app.model.UltronTab
import com.ultron.app.update.UpdateManager
import com.ultron.app.ui.CallNotesScreen
import com.ultron.app.ui.CalendarScreen
import com.ultron.app.ui.MemoryScreen
import com.ultron.app.ui.OrbChatScreen
import com.ultron.app.ui.SettingsScreen
import com.ultron.app.ui.StocksScreen
import com.ultron.app.ui.UltronColors
import com.ultron.app.ui.UltronTheme
import com.ultron.app.ui.YouTubeScreen

import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: UltronViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel.handleOAuthRedirect(intent?.data)

        setContent {
            UltronTheme {
                UltronRoot(viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleOAuthRedirect(intent.data)
    }
}

@Composable
private fun UltronRoot(viewModel: UltronViewModel) {
    val context = LocalContext.current

    val availableUpdate = remember { mutableStateOf<com.ultron.app.update.UltronUpdate?>(null) }
    val updateBusy = remember { mutableStateOf(false) }
    val updateScope = rememberCoroutineScope()
    val pulseTransition = rememberInfiniteTransition(label = "update-pulse")
    val pulseScale = pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "update-scale"
    )

    LaunchedEffect(Unit) {
        availableUpdate.value = UpdateManager.checkForUpdate(BuildConfig.VERSION_NAME)
    }


    val audioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onPermissionUpdated(granted)
    }

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.onPermissionUpdated(granted)
    }

    val requestMic: () -> Unit = {
        audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(UltronColors.BgTop, UltronColors.BgBottom)
                )
            )
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 36.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_ultron_logo),
                            contentDescription = "ULTRON reactor logo",
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "ULTRON",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 3.sp,
                            modifier = Modifier.padding(start = 9.dp)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        availableUpdate.value?.let { update ->
                            Button(
                                onClick = {
                                    updateScope.launch {
                                        updateBusy.value = true
                                        try {
                                            UpdateManager.downloadAndInstall(context, update)
                                        } catch (error: Exception) {
                                            Toast.makeText(
                                                context,
                                                "Update failed: ${error.message ?: "Please try again"}",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        } finally {
                                            updateBusy.value = false
                                        }
                                    }
                                },
                                modifier = Modifier.scale(pulseScale.value),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = UltronColors.RedCore
                                )
                            ) {
                                Text(
                                    if (updateBusy.value) "DOWNLOADING" else "UPDATE ${update.versionName}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                        IconButton(onClick = { viewModel.selectTab(UltronTab.MEMORY) }) {
                            Icon(
                                imageVector = Icons.Filled.Bookmark,
                                contentDescription = "Memory",
                                tint = if (viewModel.activeTab == UltronTab.MEMORY) UltronColors.RedHighlight else Color.White
                            )
                        }
                        IconButton(onClick = { viewModel.selectTab(UltronTab.SETTINGS) }) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = "Settings",
                                tint = if (viewModel.activeTab == UltronTab.SETTINGS) UltronColors.RedHighlight else Color.White
                            )
                        }
                    }
                }
            },
            bottomBar = {
                NavigationBar(
                    containerColor = Color(0xCC0A080E),
                    contentColor = Color.White
                ) {
                    val primaryTabs = listOf(
                        UltronTab.ORB to Icons.Filled.GraphicEq,
                        UltronTab.YOUTUBE to Icons.Filled.PlayCircle,
                        UltronTab.CALENDAR to Icons.Filled.CalendarMonth,
                        UltronTab.CALLS to Icons.Filled.Call,
                        UltronTab.STOCKS to Icons.Filled.ShowChart
                    )
                    primaryTabs.forEach { (tab, icon) ->
                        val selected = viewModel.activeTab == tab
                        NavigationBarItem(
                            selected = selected,
                            onClick = { viewModel.selectTab(tab) },
                            icon = { Icon(icon, contentDescription = tab.label) },
                            label = { Text(tab.label, fontSize = 11.sp, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = UltronColors.RedHighlight,
                                selectedTextColor = UltronColors.RedHighlight,
                                unselectedIconColor = UltronColors.TextMuted,
                                unselectedTextColor = UltronColors.TextMuted,
                                indicatorColor = Color(0x33E0102A)
                            )
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (viewModel.activeTab) {
                    UltronTab.ORB -> OrbChatScreen(
                        orbState = viewModel.orbState,
                        statusText = viewModel.statusText,
                        partialTranscript = viewModel.partialTranscript,
                        messages = viewModel.messages,
                        onOrbTapped = { viewModel.onOrbTapped(requestMic) },
                        onSendMessage = { viewModel.submitUserInput(it) }
                    )

                    UltronTab.YOUTUBE -> YouTubeScreen(
                        isSignedIn = viewModel.isGoogleSignedIn,
                        loading = viewModel.youtubeLoading,
                        error = viewModel.youtubeError,
                        data = viewModel.youtubeData,
                        onRefresh = { viewModel.loadYouTubeSummary(speakResult = true) },
                        onOpenSettings = { viewModel.selectTab(UltronTab.SETTINGS) },
                        onRequestReplyConfirmation = { id, author, draft ->
                            viewModel.requestYouTubeReplyConfirmation(id, author, draft)
                        }
                    )

                    UltronTab.CALENDAR -> CalendarScreen(
                        isSignedIn = viewModel.isGoogleSignedIn,
                        loading = viewModel.calendarLoading,
                        error = viewModel.calendarError,
                        data = viewModel.calendarData,
                        onRefresh = { viewModel.loadCalendarEvents(speakResult = true) },
                        onOpenSettings = { viewModel.selectTab(UltronTab.SETTINGS) },
                        onRequestCreateEvent = { summary, start, end, desc ->
                            viewModel.requestCalendarEventConfirmation(summary, start, end, desc)
                        }
                    )

                    UltronTab.CALLS -> CallNotesScreen(
                        isListening = viewModel.isRecordingCallNotes,
                        partialTranscript = viewModel.partialTranscript,
                        transcript = viewModel.callTranscript,
                        loading = viewModel.callNotesLoading,
                        error = viewModel.callNotesError,
                        latestResult = viewModel.latestCallNotes,
                        savedRecords = viewModel.savedCallNotes,
                        twilioStatus = viewModel.twilioStatus,
                        twilioError = viewModel.twilioError,
                        onTranscriptChange = { viewModel.updateCallTranscript(it) },
                        onToggleListening = { viewModel.toggleCallNotesListening(requestMic) },
                        onSummarize = { viewModel.summarizeCurrentCallNotes() },
                        onSaveActionToMemory = { viewModel.addMemoryFact(it) },
                        onDeleteRecord = { viewModel.deleteCallNote(it) }
                    )

                    UltronTab.STOCKS -> StocksScreen(
                        query = viewModel.stockQuery,
                        loading = viewModel.stockLoading,
                        error = viewModel.stockError,
                        data = viewModel.stockData,
                        onQueryChange = { viewModel.updateStockQuery(it) },
                        onSearch = { viewModel.lookupStock(it, speakResult = true) }
                    )

                    UltronTab.MEMORY -> MemoryScreen(
                        memories = viewModel.memories,
                        onAddMemory = { viewModel.addMemoryFact(it) },
                        onUpdateMemory = { id, text -> viewModel.updateMemoryFact(id, text) },
                        onDeleteMemory = { viewModel.deleteMemoryFact(it) },
                        onClearAll = { viewModel.clearAllMemories() }
                    )

                    UltronTab.SETTINGS -> SettingsScreen(
                        settings = viewModel.settings,
                        isGoogleSignedIn = viewModel.isGoogleSignedIn,
                        backendHealthMessage = viewModel.backendHealthMessage,
                        oauthStatusMessage = viewModel.oauthStatusMessage,
                        onSaveSettings = { viewModel.updateSettings(it) },
                        onTestHealth = { viewModel.testBackendHealth() },
                        onStartGoogleSignIn = { viewModel.startGoogleSignIn() },
                        onSaveManualToken = { viewModel.saveManualAccessToken(it) },
                        onSignOutGoogle = { viewModel.signOutGoogle() },
                        onClearChatHistory = { viewModel.clearChatHistory() }
                    )
                }
            }
        }
    }

    // Mandatory Confirmation Dialog for Google Calendar Event Creation
    viewModel.pendingCalendarEvent?.let { pending ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissPendingCalendarEvent() },
            title = { Text("Confirm Calendar Event") },
            text = {
                Column {
                    Text("Ultron only books events after you confirm:")
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Title: ${pending.summary}", fontWeight = FontWeight.Bold)
                    Text("Start: ${pending.startIso}")
                    Text("End: ${pending.endIso}")
                    if (pending.description.isNotBlank()) {
                        Text("Notes: ${pending.description}")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmAndCreateCalendarEvent() },
                    colors = ButtonDefaults.buttonColors(containerColor = UltronColors.RedCore)
                ) {
                    Text("Confirm & Book")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissPendingCalendarEvent() }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Mandatory Confirmation Dialog for YouTube Reply Posting
    viewModel.pendingYouTubeReply?.let { pending ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissPendingYouTubeReply() },
            title = { Text("Confirm YouTube Reply") },
            text = {
                Column {
                    Text("Ultron never posts a YouTube reply without your OK:")
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("To: ${pending.author}", fontWeight = FontWeight.Bold)
                    Text("Reply: \"${pending.textOriginal}\"")
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmAndPostYouTubeReply() },
                    colors = ButtonDefaults.buttonColors(containerColor = UltronColors.RedCore)
                ) {
                    Text("Confirm & Post")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissPendingYouTubeReply() }) {
                    Text("Cancel")
                }
            }
        )
    }
}
