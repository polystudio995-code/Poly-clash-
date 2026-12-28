package com.example.game.diepio

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.multiplayer.ChatPeer
import com.example.game.multiplayer.MAX_VOICE_DURATION_MS
import com.example.game.multiplayer.RecordedVoiceClip
import com.example.game.multiplayer.VoicePlaybackUiState
import com.example.game.multiplayer.VoicePlayerController
import com.example.game.multiplayer.VoiceRecorder
import com.example.game.multiplayer.VoiceRecordingUiState
import com.example.game.multiplayer.formatVoiceDuration
import com.example.ui.theme.FredokaFont
import com.example.ui.theme.TitanOneFont

data class TeamChatMessage(
    val id: String,
    val senderName: String,
    val teamName: String,
    val text: String,
    val isMine: Boolean = false,
    val isBot: Boolean = false,
    val isTeamOnly: Boolean = true,
    val senderUid: String = "",
    val type: String = "text",
    val audioUrl: String = "",
    val durationMs: Long = 0L,
    val isDirectMessage: Boolean = false
) {
    val isVoice: Boolean get() = type == "voice" && audioUrl.isNotBlank()
}

val QUICK_TEAM_CALLOUTS = listOf(
    "HELP!",
    "ATTACK!",
    "DEFEND BASE",
    "GROUP UP",
    "NICE!",
    "GG!"
)

@Composable
fun TeamChatToggleButton(
    unreadCount: Int,
    teamColorInt: Int,
    isOpen: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = Color(teamColorInt)
    Box(modifier = modifier) {
        Surface(
            color = if (isOpen) accent.copy(alpha = 0.92f) else Color(0xCC16242E),
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.8.dp, if (isOpen) Color.White else accent.copy(alpha = 0.85f)),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .height(34.dp)
                .clickable(onClick = onClick)
                .testTag("team_chat_toggle_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Chat,
                    contentDescription = "Team Chat",
                    tint = if (isOpen) Color(0xFF0F172A) else accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "CHAT",
                    fontFamily = FredokaFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = if (isOpen) Color(0xFF0F172A) else Color.White
                )
            }
        }
        if (unreadCount > 0 && !isOpen) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFF4D6D))
                    .border(1.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (unreadCount > 9) "9+" else "$unreadCount",
                    fontFamily = FredokaFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
fun TeamChatPanel(
    visible: Boolean,
    messages: List<TeamChatMessage>,
    team: TeamColor?,
    isOnlineRoom: Boolean,
    roomCode: String,
    onSendMessage: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    isOnlineMatch: Boolean = false,
    rosterPeers: List<ChatPeer> = emptyList(),
    activeDmPeer: ChatPeer? = null,
    directMessages: List<TeamChatMessage> = emptyList(),
    isVoiceUploading: Boolean = false,
    chatError: String? = null,
    onClearChatError: () -> Unit = {},
    onOpenDirectChat: (ChatPeer) -> Unit = {},
    onCloseDirectChat: () -> Unit = {},
    onSendDirectMessage: (String) -> Unit = {},
    onSendVoiceClip: (RecordedVoiceClip) -> Unit = { clip -> runCatching { clip.file.delete() } },
    onSendDirectVoiceClip: (RecordedVoiceClip) -> Unit = { clip -> runCatching { clip.file.delete() } }
) {
    val context = LocalContext.current
    val voiceRecorder = remember(context) { VoiceRecorder(context) }
    val voicePlayer = remember { VoicePlayerController() }
    val recState by voiceRecorder.state.collectAsStateWithLifecycle()
    val playState by voicePlayer.state.collectAsStateWithLifecycle()
    var permissionError by remember { mutableStateOf<String?>(null) }

    val voiceEnabled = isOnlineRoom || isOnlineMatch || activeDmPeer != null
    val broadcastToGroup = activeDmPeer == null

    val sendClipForCurrentThread: (RecordedVoiceClip) -> Unit = { clip ->
        if (activeDmPeer != null) onSendDirectVoiceClip(clip) else onSendVoiceClip(clip)
    }

    LaunchedEffect(activeDmPeer?.uid, isOnlineRoom, isOnlineMatch) {
        voiceRecorder.onMaxDurationReached = { clip ->
            sendClipForCurrentThread(clip)
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionError = null
            val target = activeDmPeer?.name ?: (team?.label ?: "Squad")
            voiceRecorder.startRecording(target)
        } else {
            permissionError = "Allow mic permission to send voice notes."
        }
    }

    DisposableEffect(voiceRecorder, voicePlayer) {
        onDispose {
            voiceRecorder.release()
            voicePlayer.release()
        }
    }

    LaunchedEffect(visible) {
        if (!visible) {
            voiceRecorder.cancelRecording()
            voicePlayer.stop()
        }
    }

    val startVoiceTap: () -> Unit = {
        if (!voiceEnabled) {
            permissionError = "Connect online to use voice chat."
        } else if (recState.isRecording) {
            val clip = voiceRecorder.stopAndGetClip()
            if (clip != null) sendClipForCurrentThread(clip)
        } else {
            val hasPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPerm) {
                permissionError = null
                val target = activeDmPeer?.name ?: (team?.label ?: "Squad")
                voiceRecorder.startRecording(target)
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.92f),
        exit = fadeOut() + scaleOut(targetScale = 0.92f),
        modifier = modifier
    ) {
        val isDmMode = activeDmPeer != null
        val peerTeam = activeDmPeer?.let { p -> TeamColor.entries.firstOrNull { it.name == p.team } }
        val accent = when {
            isDmMode -> Color(peerTeam?.fillColor ?: 0xFFFFD54F.toInt())
            else -> Color(team?.fillColor ?: 0xFF00E5FF.toInt())
        }
        val activeMessages = if (isDmMode) directMessages else messages
        val listState = rememberLazyListState()
        var draft by remember { mutableStateOf("") }
        val visibleError = permissionError ?: recState.error ?: chatError

        LaunchedEffect(activeMessages.size, activeDmPeer?.uid) {
            if (activeMessages.isNotEmpty()) {
                listState.animateScrollToItem(activeMessages.lastIndex)
            }
        }

        Surface(
            color = Color(0xEC131B29),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(2.dp, accent.copy(alpha = 0.85f)),
            modifier = Modifier
                .widthIn(min = 282.dp, max = 356.dp)
                .fillMaxWidth(0.50f)
                .heightIn(max = 312.dp)
                .testTag("team_chat_panel")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isDmMode) {
                            IconButton(
                                onClick = {
                                    voiceRecorder.cancelRecording()
                                    onCloseDirectChat()
                                },
                                modifier = Modifier.testTag("dm_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back to team chat",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(accent)
                                    .border(1.dp, Color.White, CircleShape)
                            )
                        }
                        Text(
                            text = if (isDmMode) {
                                activeDmPeer?.name?.uppercase() ?: "DIRECT"
                            } else if (team != null) {
                                "${team.label.uppercase()} TEAM"
                            } else {
                                "SQUAD CHAT"
                            },
                            fontFamily = TitanOneFont,
                            fontSize = 12.sp,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            color = when {
                                isDmMode -> Color(0xFF3E2D12)
                                isOnlineRoom -> Color(0xFF14382A)
                                isOnlineMatch -> Color(0xFF103344)
                                else -> Color(0xFF28344B)
                            },
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = when {
                                    isDmMode -> "DIRECT VOICE"
                                    isOnlineRoom && roomCode.isNotEmpty() -> roomCode
                                    isOnlineMatch -> "VOICE LIVE"
                                    else -> "OFFLINE"
                                },
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 8.5.sp,
                                color = when {
                                    isDmMode -> Color(0xFFFFD54F)
                                    isOnlineRoom -> Color(0xFF43FF91)
                                    isOnlineMatch -> Color(0xFF5CE1FF)
                                    else -> Color(0xFFB0C4DE)
                                },
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            voiceRecorder.cancelRecording()
                            voicePlayer.stop()
                            onClose()
                        },
                        modifier = Modifier.testTag("team_chat_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close chat",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Inline error / upload banners (non-blocking)
                if (visibleError != null) {
                    Surface(
                        color = Color(0xFF4A1F24),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, Color(0xFFF14E54)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                permissionError = null
                                voiceRecorder.clearError()
                                onClearChatError()
                            }
                    ) {
                        Text(
                            text = visibleError,
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            color = Color(0xFFFFAB91),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                } else if (isVoiceUploading) {
                    Surface(
                        color = Color(0xFF172D45),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, Color(0xFF00E5FF).copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(11.dp),
                                strokeWidth = 1.8.dp,
                                color = Color(0xFF00E5FF)
                            )
                            Text(
                                text = "Uploading voice message...",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                color = Color(0xFF80D8FF)
                            )
                        }
                    }
                }

                // Dynamic Squad Roster + Broadcast to Group toggle (available across all online modes!)
                if (rosterPeers.isNotEmpty() || voiceEnabled) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Broadcast to Entire Group toggle
                        Surface(
                            color = if (broadcastToGroup) Color(0xFF124034) else Color(0xFF1D2A3F),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(
                                1.5.dp,
                                if (broadcastToGroup) Color(0xFF43FF91) else Color(0xFF475569)
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    if (!broadcastToGroup) {
                                        voiceRecorder.cancelRecording()
                                        onCloseDirectChat()
                                    }
                                }
                                .testTag("group_broadcast_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (broadcastToGroup) Icons.Filled.Campaign else Icons.Filled.Groups,
                                    contentDescription = "Broadcast to entire squad",
                                    tint = if (broadcastToGroup) Color(0xFF43FF91) else Color(0xFF94A3B8),
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (rosterPeers.isNotEmpty()) "GROUP (${rosterPeers.size + 1})" else "GROUP",
                                    fontFamily = FredokaFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.sp,
                                    color = if (broadcastToGroup) Color(0xFF8CFFBE) else Color(0xFFCBD5E1),
                                    maxLines = 1
                                )
                            }
                        }

                        // Active Online Squad / Team Member Chips (tap any teammate for Direct P2P Voice)
                        for (peer in rosterPeers) {
                            val isSelected = activeDmPeer?.uid == peer.uid
                            val pt = TeamColor.entries.firstOrNull { it.name == peer.team }
                            val dotCol = Color(pt?.fillColor ?: 0xFF00E5FF.toInt())
                            Surface(
                                color = if (isSelected) dotCol.copy(alpha = 0.28f) else Color(0xFF1D2A3F),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(
                                    if (isSelected) 1.6.dp else 1.dp,
                                    if (isSelected) Color(0xFFFFD54F) else dotCol.copy(alpha = 0.7f)
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        if (isSelected) {
                                            voiceRecorder.cancelRecording()
                                            onCloseDirectChat()
                                        } else {
                                            voiceRecorder.cancelRecording()
                                            onOpenDirectChat(peer)
                                        }
                                    }
                                    .testTag("chat_roster_dm_${peer.uid.take(8)}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) Color(0xFF43FF91) else dotCol)
                                    )
                                    Text(
                                        text = peer.name,
                                        fontFamily = FredokaFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp,
                                        color = if (isSelected) Color.White else Color(0xFFE2E8F0),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Message feed
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = true)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x990B101A))
                        .padding(horizontal = 7.dp, vertical = 5.dp)
                ) {
                    if (activeMessages.isEmpty()) {
                        Text(
                            text = when {
                                isDmMode -> "Direct P2P voice & chat with ${activeDmPeer?.name ?: "teammate"}."
                                isOnlineRoom -> "Group Broadcast ON — tap any teammate above for direct voice."
                                isOnlineMatch -> "Squad Voice ready! Tap GROUP to broadcast or pick a teammate above."
                                else -> "Send quick callouts to your squad! Go online to unlock voice notes."
                            },
                            fontFamily = FredokaFont,
                            fontSize = 10.sp,
                            color = Color(0xFF94A3B8),
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.testTag("team_chat_messages_list")
                        ) {
                            items(activeMessages, key = { it.id }) { msg ->
                                TeamChatMessageRow(
                                    msg = msg,
                                    playbackState = playState,
                                    onTogglePlay = {
                                        voicePlayer.togglePlay(msg.id, msg.audioUrl, msg.durationMs)
                                    },
                                    onPlayerClick = if (!isDmMode && voiceEnabled && !msg.isMine && !msg.isBot && msg.senderUid.isNotBlank()) {
                                        {
                                            onOpenDirectChat(
                                                ChatPeer(
                                                    uid = msg.senderUid,
                                                    name = msg.senderName,
                                                    team = msg.teamName
                                                )
                                            )
                                        }
                                    } else null
                                )
                            }
                        }
                    }
                }

                // Quick-chat callouts (hidden in DM mode or while recording to save space)
                if (!isDmMode && !recState.isRecording) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        for (preset in QUICK_TEAM_CALLOUTS) {
                            Surface(
                                color = Color(0xFF223047),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { onSendMessage(preset) }
                                    .testTag("quick_chat_${preset.lowercase().replace(" ", "_").replace("!", "")}")
                            ) {
                                Text(
                                    text = preset,
                                    fontFamily = FredokaFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.5.sp,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                // Recording bar OR Text Input + Mic + Send
                if (recState.isRecording) {
                    VoiceRecordingBar(
                        state = recState,
                        accent = accent,
                        onCancel = { voiceRecorder.cancelRecording() },
                        onStopAndSend = {
                            val clip = voiceRecorder.stopAndGetClip()
                            if (clip != null) sendClipForCurrentThread(clip)
                        }
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF1D283C))
                                .border(1.5.dp, Color(0xFF3E4E6E), RoundedCornerShape(8.dp))
                                .padding(horizontal = 9.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (draft.isEmpty()) {
                                Text(
                                    text = if (isDmMode) "Direct voice/msg to ${activeDmPeer?.name ?: ""}..." else "Broadcast to ${team?.label ?: "squad"}...",
                                    fontFamily = FredokaFont,
                                    fontSize = 11.sp,
                                    color = Color(0xFF64748B),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = draft,
                                onValueChange = { draft = it.take(140) },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = Color.White,
                                    fontFamily = FredokaFont,
                                    fontSize = 11.5.sp
                                ),
                                cursorBrush = SolidColor(accent),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(
                                    onSend = {
                                        val clean = draft.trim()
                                        if (clean.isNotEmpty()) {
                                            if (isDmMode) onSendDirectMessage(clean) else onSendMessage(clean)
                                            draft = ""
                                        }
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("team_chat_input")
                            )
                        }
                        // Mic button (supports tap-to-record and press-and-hold across all online modes!)
                        VoiceMicButton(
                            enabled = !isVoiceUploading && voiceEnabled,
                            accent = if (voiceEnabled) {
                                if (broadcastToGroup) Color(0xFF43FF91) else Color(0xFFFFD54F)
                            } else Color(0xFF64748B),
                            onTapToggle = startVoiceTap,
                            onHoldStart = {
                                if (!recState.isRecording) startVoiceTap()
                            },
                            onHoldRelease = {
                                if (recState.isRecording) {
                                    val clip = voiceRecorder.stopAndGetClip()
                                    if (clip != null) sendClipForCurrentThread(clip)
                                }
                            },
                            testTag = "team_chat_mic_button"
                        )
                        IconButton(
                            onClick = {
                                val clean = draft.trim()
                                if (clean.isNotEmpty()) {
                                    if (isDmMode) onSendDirectMessage(clean) else onSendMessage(clean)
                                    draft = ""
                                }
                            },
                            enabled = draft.trim().isNotEmpty(),
                            modifier = Modifier.testTag("team_chat_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send message",
                                tint = if (draft.trim().isNotEmpty()) accent else Color(0xFF64748B),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceMicButton(
    enabled: Boolean,
    accent: Color,
    onTapToggle: () -> Unit,
    onHoldStart: () -> Unit,
    onHoldRelease: () -> Unit,
    testTag: String
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(36.dp)
            .clip(CircleShape)
            .background(Color(0xFF1E2D45))
            .border(1.2.dp, accent.copy(alpha = if (enabled) 0.8f else 0.3f), CircleShape)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onTap = { onTapToggle() },
                    onLongPress = { onHoldStart() },
                    onPress = {
                        val released = tryAwaitRelease()
                        if (released) {
                            onHoldRelease()
                        }
                    }
                )
            }
            .testTag(testTag)
    ) {
        Icon(
            imageVector = Icons.Filled.Mic,
            contentDescription = "Record voice message",
            tint = if (enabled) accent else Color(0xFF64748B),
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun VoiceRecordingBar(
    state: VoiceRecordingUiState,
    accent: Color,
    onCancel: () -> Unit,
    onStopAndSend: () -> Unit
) {
    val maxSec = (state.maxDurationMs / 1000L).coerceAtLeast(1L)
    val frac = (state.elapsedMs.toFloat() / state.maxDurationMs.toFloat()).coerceIn(0f, 1f)
    Surface(
        color = Color(0xFF331822),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.5.dp, Color(0xFFFF4D6D)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("voice_recording_bar")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = onCancel,
                modifier = Modifier.testTag("voice_cancel_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "Cancel recording",
                    tint = Color(0xFFFF8A80),
                    modifier = Modifier.size(18.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFF4D6D))
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${formatVoiceDuration(state.elapsedMs)} / ${formatVoiceDuration(maxSec * 1000L)}",
                    fontFamily = FredokaFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = Color.White
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0x55FFFFFF))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(frac)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color(0xFFFF4D6D))
                    )
                }
            }
            IconButton(
                onClick = onStopAndSend,
                modifier = Modifier.testTag("voice_send_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Stop,
                    contentDescription = "Stop and send voice message",
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun VoiceMessageBubble(
    msg: TeamChatMessage,
    playbackState: VoicePlaybackUiState,
    accent: Color,
    onTogglePlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isActive = playbackState.activeMessageId == msg.id
    val isPreparing = isActive && playbackState.isPreparing
    val isPlaying = isActive && playbackState.isPlaying
    val hasError = playbackState.errorMessageId == msg.id
    val progress = playbackState.progressFor(msg.id, msg.durationMs)
    val durationLabel = if (isActive && isPlaying) {
        formatVoiceDuration(playbackState.currentPosMs)
    } else {
        formatVoiceDuration(msg.durationMs)
    }

    Surface(
        color = if (msg.isMine) accent.copy(alpha = 0.2f) else Color(0xFF1F2B42),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (hasError) Color(0xFFF14E54) else accent.copy(alpha = 0.6f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("voice_bubble_${msg.id.take(10)}")
    ) {
        Row(
            modifier = Modifier.padding(end = 8.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = onTogglePlay,
                modifier = Modifier.testTag("voice_play_button_${msg.id.take(10)}")
            ) {
                if (isPreparing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(15.dp),
                        strokeWidth = 2.dp,
                        color = accent
                    )
                } else {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause voice message" else "Play voice message",
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0x44FFFFFF))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(accent)
                    )
                }
                Text(
                    text = if (hasError) (playbackState.errorText ?: "Playback error") else durationLabel,
                    fontFamily = FredokaFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.5.sp,
                    color = if (hasError) Color(0xFFFF8A80) else Color(0xFFCBD5E1)
                )
            }
        }
    }
}

@Composable
fun TeamChatMessageRow(
    msg: TeamChatMessage,
    playbackState: VoicePlaybackUiState = VoicePlaybackUiState(),
    onTogglePlay: () -> Unit = {},
    onPlayerClick: (() -> Unit)? = null
) {
    val senderTeam = TeamColor.entries.firstOrNull { it.name == msg.teamName }
    val nameColor = when {
        msg.isMine -> Color(0xFF43FF91)
        senderTeam != null -> Color(senderTeam.fillColor)
        else -> Color(0xFF6CF0EC)
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (msg.isBot) {
                Surface(color = Color(0xFF334155), shape = RoundedCornerShape(4.dp)) {
                    Text(
                        text = "BOT",
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.sp,
                        color = Color(0xFFFFD54F),
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
            Text(
                text = if (msg.isVoice) msg.senderName else "${msg.senderName}:",
                fontFamily = FredokaFont,
                fontWeight = FontWeight.Bold,
                fontSize = 10.5.sp,
                color = nameColor,
                textDecoration = if (onPlayerClick != null) TextDecoration.Underline else TextDecoration.None,
                maxLines = 1,
                modifier = if (onPlayerClick != null) {
                    Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { onPlayerClick() }
                        .testTag("chat_sender_${msg.senderUid.take(8)}")
                } else {
                    Modifier
                }
            )
            if (!msg.isVoice) {
                Text(
                    text = msg.text,
                    fontFamily = FredokaFont,
                    fontSize = 10.5.sp,
                    color = Color(0xFFF1F5F9),
                    modifier = Modifier.weight(1f)
                )
            }
        }
        if (msg.isVoice) {
            VoiceMessageBubble(
                msg = msg,
                playbackState = playbackState,
                accent = nameColor,
                onTogglePlay = onTogglePlay
            )
        }
    }
}

@Composable
fun TeamChatPreviewToast(
    message: TeamChatMessage?,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        if (message != null) {
            val senderTeam = TeamColor.entries.firstOrNull { it.name == message.teamName }
            val borderCol = Color(senderTeam?.fillColor ?: 0xFF00E5FF.toInt())
            Surface(
                color = Color(0xDD131B29),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.5.dp, borderCol.copy(alpha = 0.85f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onTap)
                    .testTag("team_chat_preview_toast")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (message.isVoice) Icons.Filled.Mic else Icons.AutoMirrored.Filled.Chat,
                        contentDescription = "New message",
                        tint = borderCol,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (message.isVoice) {
                            "${message.senderName}: Voice (${formatVoiceDuration(message.durationMs)})"
                        } else {
                            "${message.senderName}: ${message.text}"
                        },
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 220.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun LobbyTeamChatBox(
    messages: List<TeamChatMessage>,
    team: TeamColor,
    onSendMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    activeDmPeer: ChatPeer? = null,
    directMessages: List<TeamChatMessage> = emptyList(),
    isVoiceUploading: Boolean = false,
    chatError: String? = null,
    onClearChatError: () -> Unit = {},
    onOpenDirectChat: (ChatPeer) -> Unit = {},
    onCloseDirectChat: () -> Unit = {},
    onSendDirectMessage: (String) -> Unit = {},
    onSendVoiceClip: (RecordedVoiceClip) -> Unit = { clip -> runCatching { clip.file.delete() } },
    onSendDirectVoiceClip: (RecordedVoiceClip) -> Unit = { clip -> runCatching { clip.file.delete() } }
) {
    val context = LocalContext.current
    val voiceRecorder = remember(context) { VoiceRecorder(context) }
    val voicePlayer = remember { VoicePlayerController() }
    val recState by voiceRecorder.state.collectAsStateWithLifecycle()
    val playState by voicePlayer.state.collectAsStateWithLifecycle()
    var permissionError by remember { mutableStateOf<String?>(null) }

    val sendClipForCurrent: (RecordedVoiceClip) -> Unit = { clip ->
        if (activeDmPeer != null) onSendDirectVoiceClip(clip) else onSendVoiceClip(clip)
    }
    LaunchedEffect(activeDmPeer?.uid) {
        voiceRecorder.onMaxDurationReached = { clip -> sendClipForCurrent(clip) }
    }
    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionError = null
            voiceRecorder.startRecording(activeDmPeer?.name ?: team.label)
        } else {
            permissionError = "Allow mic permission for voice notes."
        }
    }
    DisposableEffect(voiceRecorder, voicePlayer) {
        onDispose {
            voiceRecorder.release()
            voicePlayer.release()
        }
    }

    val startVoiceTap: () -> Unit = {
        if (recState.isRecording) {
            val clip = voiceRecorder.stopAndGetClip()
            if (clip != null) sendClipForCurrent(clip)
        } else {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                permissionError = null
                voiceRecorder.startRecording(activeDmPeer?.name ?: team.label)
            } else {
                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val isDmMode = activeDmPeer != null
    val peerTeam = activeDmPeer?.let { p -> TeamColor.entries.firstOrNull { it.name == p.team } }
    val accent = if (isDmMode) Color(peerTeam?.fillColor ?: 0xFFFFD54F.toInt()) else Color(team.fillColor)
    val activeMessages = if (isDmMode) directMessages else messages
    val listState = rememberLazyListState()
    var draft by remember { mutableStateOf("") }
    val visibleError = permissionError ?: recState.error ?: chatError

    LaunchedEffect(activeMessages.size, activeDmPeer?.uid) {
        if (activeMessages.isNotEmpty()) {
            listState.animateScrollToItem(activeMessages.lastIndex)
        }
    }

    Surface(
        color = Color(0xFF141C2B),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.65f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isDmMode) {
                        IconButton(
                            onClick = {
                                voiceRecorder.cancelRecording()
                                onCloseDirectChat()
                            },
                            modifier = Modifier.testTag("lobby_dm_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to team chat",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                    }
                    Text(
                        text = if (isDmMode) "DM: ${activeDmPeer?.name?.uppercase()}" else "${team.label.uppercase()} TEAM CHAT",
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isVoiceUploading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(12.dp),
                        strokeWidth = 1.8.dp,
                        color = Color(0xFF00E5FF)
                    )
                }
            }

            if (visibleError != null) {
                Text(
                    text = visibleError,
                    fontFamily = FredokaFont,
                    fontSize = 9.sp,
                    color = Color(0xFFFF8A80),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable {
                        permissionError = null
                        voiceRecorder.clearError()
                        onClearChatError()
                    }
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF0C121D))
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                if (activeMessages.isEmpty()) {
                    Text(
                        text = if (isDmMode) "Message ${activeDmPeer?.name} privately!" else "Tap a player name to DM or send voice!",
                        fontFamily = FredokaFont,
                        fontSize = 9.5.sp,
                        color = Color(0xFF64748B),
                        modifier = Modifier.align(Alignment.CenterStart)
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        items(activeMessages, key = { it.id }) { msg ->
                            TeamChatMessageRow(
                                msg = msg,
                                playbackState = playState,
                                onTogglePlay = {
                                    voicePlayer.togglePlay(msg.id, msg.audioUrl, msg.durationMs)
                                },
                                onPlayerClick = if (!isDmMode && !msg.isMine && !msg.isBot && msg.senderUid.isNotBlank()) {
                                    {
                                        onOpenDirectChat(
                                            ChatPeer(
                                                uid = msg.senderUid,
                                                name = msg.senderName,
                                                team = msg.teamName
                                            )
                                        )
                                    }
                                } else null
                            )
                        }
                    }
                }
            }

            if (recState.isRecording) {
                VoiceRecordingBar(
                    state = recState,
                    accent = accent,
                    onCancel = { voiceRecorder.cancelRecording() },
                    onStopAndSend = {
                        val clip = voiceRecorder.stopAndGetClip()
                        if (clip != null) sendClipForCurrent(clip)
                    }
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF1E293B))
                            .border(1.dp, Color(0xFF334155), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (draft.isEmpty()) {
                            Text(
                                text = if (isDmMode) "DM ${activeDmPeer?.name}..." else "Type team message...",
                                fontFamily = FredokaFont,
                                fontSize = 10.sp,
                                color = Color(0xFF64748B)
                            )
                        }
                        BasicTextField(
                            value = draft,
                            onValueChange = { draft = it.take(140) },
                            singleLine = true,
                            textStyle = TextStyle(color = Color.White, fontFamily = FredokaFont, fontSize = 11.sp),
                            cursorBrush = SolidColor(accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(
                                onSend = {
                                    val clean = draft.trim()
                                    if (clean.isNotEmpty()) {
                                        if (isDmMode) onSendDirectMessage(clean) else onSendMessage(clean)
                                        draft = ""
                                    }
                                }
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("lobby_chat_input")
                        )
                    }
                    VoiceMicButton(
                        enabled = !isVoiceUploading,
                        accent = accent,
                        onTapToggle = startVoiceTap,
                        onHoldStart = { if (!recState.isRecording) startVoiceTap() },
                        onHoldRelease = {
                            if (recState.isRecording) {
                                val clip = voiceRecorder.stopAndGetClip()
                                if (clip != null) sendClipForCurrent(clip)
                            }
                        },
                        testTag = "lobby_chat_mic_button"
                    )
                    IconButton(
                        onClick = {
                            val clean = draft.trim()
                            if (clean.isNotEmpty()) {
                                if (isDmMode) onSendDirectMessage(clean) else onSendMessage(clean)
                                draft = ""
                            }
                        },
                        enabled = draft.trim().isNotEmpty(),
                        modifier = Modifier.testTag("lobby_chat_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send team message",
                            tint = if (draft.trim().isNotEmpty()) accent else Color(0xFF64748B),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
