package com.example.game.multiplayer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.diepio.GameMode
import com.example.game.diepio.GarageChassis
import com.example.game.diepio.GarageTurret
import com.example.game.diepio.LobbyTeamChatBox
import com.example.game.diepio.SquadRole
import com.example.game.diepio.TeamChatMessage
import com.example.game.diepio.TeamColor
import com.example.ui.theme.FredokaFont
import com.example.ui.theme.TitanOneFont

@Composable
fun MultiplayerAuthGateDialog(
    pendingRoomCode: String?,
    onSignedIn: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    var authError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xAA000000))
            .clickable(enabled = false) {},
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color(0xF5151B28),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(3.dp, Color(0xFF00B2E1)),
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(0.9f)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Groups,
                            contentDescription = null,
                            tint = Color(0xFF00E5FF),
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = "SQUAD LOBBY",
                            fontFamily = TitanOneFont,
                            fontSize = 20.sp,
                            color = Color.White
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("auth_gate_close_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                if (!pendingRoomCode.isNullOrBlank()) {
                    Surface(
                        color = Color(0xFF23324A),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.5.dp, Color(0xFFFFD54F))
                    ) {
                        Text(
                            text = "Invite received for room $pendingRoomCode",
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color(0xFFFFD54F),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                Text(
                    text = "Sign in with Google to create private rooms, share invite links, and sync real-time matches with friends.",
                    fontFamily = FredokaFont,
                    fontSize = 12.5.sp,
                    color = Color(0xFFD0DCEB),
                    textAlign = TextAlign.Center
                )

                GoogleSignInButton(
                    onAuthSuccess = onSignedIn,
                    onAuthError = { authError = it },
                    modifier = Modifier.fillMaxWidth()
                )

                authError?.let { err ->
                    Text(
                        text = err,
                        fontFamily = FredokaFont,
                        fontSize = 11.sp,
                        color = Color(0xFFFF6B6B),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
fun MultiplayerLobbyDialog(
    currentUserId: String,
    userDisplayName: String,
    playerName: String,
    preferredTeam: TeamColor,
    squadRole: SquadRole,
    equippedChassis: GarageChassis,
    equippedTurret: GarageTurret,
    myRoomsState: UiState<List<MultiplayerRoom>>,
    activeRoom: MultiplayerRoom?,
    roomPlayers: List<RoomPlayer>,
    isBusy: Boolean,
    errorMessage: String?,
    statusMessage: String?,
    initialJoinCode: String?,
    onCreateRoom: (GameMode, Int, Boolean) -> Unit,
    onJoinRoom: (String) -> Unit,
    onOpenRoom: (String) -> Unit,
    onToggleReady: () -> Unit,
    onSelectTeam: (TeamColor) -> Unit,
    onSelectRole: (SquadRole) -> Unit,
    onUpdateHostSettings: (GameMode, Int, Boolean) -> Unit,
    onStartMatch: () -> Unit,
    onLeaveRoom: () -> Unit,
    onShareInvite: (MultiplayerRoom) -> Unit,
    onSignOut: () -> Unit,
    onClearMessages: () -> Unit,
    onDismiss: () -> Unit,
    chatMessages: List<TeamChatMessage> = emptyList(),
    onSendChatMessage: (String) -> Unit = {},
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
    BackHandler(onBack = {
        if (activeRoom != null) onLeaveRoom() else onDismiss()
    })
    val clipboard = LocalClipboardManager.current
    var joinCodeInput by remember(initialJoinCode) { mutableStateOf(initialJoinCode ?: "") }
    var selectedMode by remember { mutableStateOf(GameMode.TEAMS_4) }
    var selectedMaxPlayers by remember { mutableIntStateOf(4) }
    var privateRoom by remember { mutableStateOf(true) }
    var copiedBanner by remember { mutableStateOf(false) }

    LaunchedEffect(copiedBanner) {
        if (copiedBanner) {
            kotlinx.coroutines.delay(1800)
            copiedBanner = false
        }
    }

    val effectiveName = playerName.trim().ifEmpty { userDisplayName.ifEmpty { "Player" } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xAA000000))
            .clickable(enabled = false) {},
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color(0xF5151B28),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(3.dp, Color(0xFF00B2E1)),
            modifier = Modifier
                .widthIn(max = 660.dp)
                .fillMaxWidth(0.94f)
                .padding(vertical = 10.dp)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Groups, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(22.dp))
                        Text(
                            text = if (activeRoom != null) "ROOM ${activeRoom.roomCode}" else "MULTIPLAYER LOBBY",
                            fontFamily = TitanOneFont,
                            fontSize = 18.sp,
                            color = Color.White
                        )
                        Surface(
                            color = Color(0xFF1E3A2F),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = effectiveName,
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = Color(0xFF43FF91),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("multiplayer_sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out", tint = Color(0xFFB0BEC5), modifier = Modifier.size(20.dp))
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("multiplayer_close_button")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                    }
                }

                // Inline banners
                errorMessage?.let { msg ->
                    Surface(
                        color = Color(0xFF4A1F24),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, Color(0xFFF14E54)),
                        modifier = Modifier.fillMaxWidth().clickable { onClearMessages() }
                    ) {
                        Text(
                            text = msg,
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = Color(0xFFFF8A80),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
                if (copiedBanner || statusMessage != null) {
                    Surface(
                        color = Color(0xFF18362B),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, Color(0xFF43FF91)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (copiedBanner) "Room code copied!" else statusMessage ?: "",
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = Color(0xFF43FF91),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                if (activeRoom == null) {
                    // ---- CREATE / JOIN / MY ROOMS VIEW ----
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Left: Create Private / Public Room
                        Surface(
                            color = Color(0xFF1D273B),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.5.dp, Color(0xFF2D3E5E)),
                            modifier = Modifier.weight(1.1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("CREATE GROUP", fontFamily = FredokaFont, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF00E5FF))

                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    for (mode in listOf(GameMode.WORLD_MATCH, GameMode.TEAMS_4, GameMode.TEAMS_2, GameMode.FFA, GameMode.BATTLE_ROYALE, GameMode.BOSS_RAID, GameMode.CTF)) {
                                        val picked = mode == selectedMode
                                        Surface(
                                            color = if (picked) Color(mode.accentColor) else Color(0xFF2A364F),
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier
                                                .clickable { selectedMode = mode }
                                                .testTag("mp_mode_${mode.name.lowercase()}")
                                        ) {
                                            Text(
                                                text = mode.label,
                                                fontFamily = FredokaFont,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp,
                                                color = if (picked) Color(0xFF111827) else Color.White,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("MAX:", fontFamily = FredokaFont, fontSize = 10.sp, color = Color(0xFFB0BEC5))
                                    for (cap in listOf(2, 4, 6, 8)) {
                                        val picked = cap == selectedMaxPlayers
                                        Surface(
                                            color = if (picked) Color(0xFFFFD54F) else Color(0xFF2A364F),
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier.clickable { selectedMaxPlayers = cap }
                                        ) {
                                            Text(
                                                text = "$cap",
                                                fontFamily = FredokaFont,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp,
                                                color = if (picked) Color(0xFF111827) else Color.White,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.weight(1f))
                                    Surface(
                                        color = if (privateRoom) Color(0xFF3E2F5B) else Color(0xFF1E3A2F),
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.dp, if (privateRoom) Color(0xFFBF7FF5) else Color(0xFF43FF91)),
                                        modifier = Modifier.clickable { privateRoom = !privateRoom }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                if (privateRoom) Icons.Filled.Lock else Icons.Filled.Public,
                                                contentDescription = "Room privacy",
                                                tint = Color.White,
                                                modifier = Modifier.size(11.dp)
                                            )
                                            Text(
                                                text = if (privateRoom) "PRIVATE" else "GROUP",
                                                fontFamily = FredokaFont,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 9.5.sp,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }

                                Button(
                                    onClick = { onCreateRoom(selectedMode, selectedMaxPlayers, privateRoom) },
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00B2E1)),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("create_room_button")
                                ) {
                                    if (isBusy) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Filled.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("CREATE ROOM", fontFamily = TitanOneFont, fontSize = 13.sp, color = Color.White)
                                    }
                                }
                            }
                        }

                        // Right: Join by Invite Code + Active Rooms
                        Surface(
                            color = Color(0xFF1D273B),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.5.dp, Color(0xFF2D3E5E)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("JOIN WITH CODE", fontFamily = FredokaFont, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFFFFD54F))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .background(Color(0xFF0F1624), RoundedCornerShape(8.dp))
                                            .border(2.dp, Color(0xFF3E4E6E), RoundedCornerShape(8.dp))
                                            .padding(horizontal = 10.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        if (joinCodeInput.isEmpty()) {
                                            Text("AB12CD", fontFamily = FredokaFont, fontSize = 14.sp, color = Color(0xFF64748B))
                                        }
                                        BasicTextField(
                                            value = joinCodeInput,
                                            onValueChange = { raw ->
                                                joinCodeInput = raw.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }.take(6)
                                            },
                                            singleLine = true,
                                            textStyle = TextStyle(
                                                color = Color.White,
                                                fontFamily = TitanOneFont,
                                                fontSize = 16.sp
                                            ),
                                            cursorBrush = SolidColor(Color(0xFFFFD54F)),
                                            modifier = Modifier.fillMaxWidth().testTag("join_room_code_input")
                                        )
                                    }
                                    Button(
                                        onClick = { onJoinRoom(joinCodeInput) },
                                        enabled = !isBusy && joinCodeInput.length == 6,
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF9F1C)),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.height(48.dp).testTag("join_room_button")
                                    ) {
                                        Text("JOIN", fontFamily = TitanOneFont, fontSize = 13.sp, color = Color.White)
                                    }
                                }

                                Text("MY ACTIVE ROOMS", fontFamily = FredokaFont, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = Color(0xFF94A3B8))
                                when (myRoomsState) {
                                    is UiState.Loading -> Text("Loading...", fontFamily = FredokaFont, fontSize = 11.sp, color = Color(0xFF94A3B8))
                                    is UiState.Error -> Text(myRoomsState.message, fontFamily = FredokaFont, fontSize = 10.sp, color = Color(0xFFFF8A80))
                                    is UiState.Success -> {
                                        if (myRoomsState.data.isEmpty()) {
                                            Text("No active rooms yet.", fontFamily = FredokaFont, fontSize = 10.5.sp, color = Color(0xFF64748B))
                                        } else {
                                            LazyColumn(
                                                modifier = Modifier.height(72.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                items(myRoomsState.data, key = { it.roomCode }) { r ->
                                                    Surface(
                                                        color = Color(0xFF28354F),
                                                        shape = RoundedCornerShape(6.dp),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clickable { onOpenRoom(r.roomCode) }
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(
                                                                text = "${r.roomCode} • ${r.gameMode}",
                                                                fontFamily = FredokaFont,
                                                                fontWeight = FontWeight.Bold,
                                                                fontSize = 11.sp,
                                                                color = Color.White
                                                            )
                                                            Text(
                                                                text = "${r.memberUids.size}/${r.maxPlayers} ${r.status}",
                                                                fontFamily = FredokaFont,
                                                                fontSize = 10.sp,
                                                                color = Color(0xFF43FF91)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // ---- ACTIVE WAITING ROOM VIEW ----
                    val isHost = activeRoom.hostUid == currentUserId
                    val me = roomPlayers.firstOrNull { it.uid == currentUserId }
                    val modeEnum = GameMode.entries.firstOrNull { it.name == activeRoom.gameMode } ?: GameMode.TEAMS_4
                    val readyCount = roomPlayers.count { it.ready }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Room invite code card
                        Surface(
                            color = Color(0xFF1D273B),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.5.dp, Color(0xFFFFD54F)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "${modeEnum.label} • SEED #${activeRoom.matchSeed}",
                                        fontFamily = FredokaFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = Color(0xFFFFD54F)
                                    )
                                    Text(
                                        text = "polyclash://join?room=${activeRoom.roomCode}",
                                        fontFamily = FredokaFont,
                                        fontSize = 10.sp,
                                        color = Color(0xFFB0BEC5),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(activeRoom.roomCode))
                                            copiedBanner = true
                                        },
                                        modifier = Modifier.testTag("copy_room_code_button")
                                    ) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy room code", tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { onShareInvite(activeRoom) },
                                        modifier = Modifier.testTag("share_room_invite_button")
                                    ) {
                                        Icon(Icons.Filled.Share, contentDescription = "Share invite link", tint = Color(0xFF00E5FF), modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        if (isHost) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                for (m in listOf(GameMode.WORLD_MATCH, GameMode.TEAMS_4, GameMode.TEAMS_2, GameMode.FFA, GameMode.BATTLE_ROYALE, GameMode.BOSS_RAID)) {
                                    val picked = m == modeEnum
                                    Surface(
                                        color = if (picked) Color(m.accentColor) else Color(0xFF28354F),
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier.clickable {
                                            onUpdateHostSettings(m, activeRoom.maxPlayers.toInt(), activeRoom.privateRoom)
                                        }
                                    ) {
                                        Text(
                                            text = m.label,
                                            fontFamily = FredokaFont,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 9.5.sp,
                                            color = if (picked) Color(0xFF111827) else Color.White,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Player list + Team Chat side by side
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1.1f)
                                .height(106.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            items(roomPlayers, key = { it.uid }) { p ->
                                val teamColor = TeamColor.entries.firstOrNull { it.name == p.team } ?: TeamColor.BLUE
                                Surface(
                                    color = Color(0xFF1D273B),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(
                                        width = if (p.uid == currentUserId) 2.dp else 1.dp,
                                        color = if (p.ready) Color(0xFF43FF91) else Color(0xFF334155)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(14.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(teamColor.fillColor))
                                                    .border(1.5.dp, Color.White, CircleShape)
                                            )
                                            Text(
                                                text = p.displayName + if (p.uid == activeRoom.hostUid) " ★" else "",
                                                fontFamily = FredokaFont,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                color = if (p.uid != currentUserId) Color(0xFF80DEEA) else Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = if (p.uid != currentUserId) {
                                                    Modifier
                                                        .clickable {
                                                            onOpenDirectChat(
                                                                ChatPeer(
                                                                    uid = p.uid,
                                                                    name = p.displayName,
                                                                    team = p.team
                                                                )
                                                            )
                                                        }
                                                        .testTag("lobby_dm_player_${p.uid.take(8)}")
                                                } else Modifier
                                            )
                                            Surface(color = Color(0xFF28354F), shape = RoundedCornerShape(4.dp)) {
                                                Text(
                                                    text = "${p.team} • ${p.squadRole}",
                                                    fontFamily = FredokaFont,
                                                    fontSize = 9.sp,
                                                    color = Color(0xFFCBD5E1),
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = if (p.ready) "READY" else "WAIT",
                                            fontFamily = FredokaFont,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 9.5.sp,
                                            color = if (p.ready) Color(0xFF43FF91) else Color(0xFFFFD54F)
                                        )
                                    }
                                }
                            }
                        }

                        LobbyTeamChatBox(
                            messages = chatMessages,
                            team = preferredTeam,
                            onSendMessage = onSendChatMessage,
                            activeDmPeer = activeDmPeer,
                            directMessages = directMessages,
                            isVoiceUploading = isVoiceUploading,
                            chatError = chatError,
                            onClearChatError = onClearChatError,
                            onOpenDirectChat = onOpenDirectChat,
                            onCloseDirectChat = onCloseDirectChat,
                            onSendDirectMessage = onSendDirectMessage,
                            onSendVoiceClip = onSendVoiceClip,
                            onSendDirectVoiceClip = onSendDirectVoiceClip,
                            modifier = Modifier.weight(0.95f)
                        )
                    }

                    // Bottom Controls: Team/Role + Ready + Start + Leave
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color(0xFF15263B),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.5.dp, Color(preferredTeam.fillColor)),
                            modifier = Modifier.testTag("lobby_auto_balance_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(preferredTeam.fillColor))
                                )
                                Text(
                                    text = "AUTO-TEAM",
                                    fontFamily = FredokaFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.5.sp,
                                    color = Color(0xFFE0F7FA)
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (r in SquadRole.entries) {
                                val sel = r == squadRole
                                Surface(
                                    color = if (sel) Color(r.colorInt) else Color(0xFF28354F),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.clickable { onSelectRole(r) }
                                ) {
                                    Text(
                                        text = r.label.uppercase(),
                                        fontFamily = FredokaFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.5.sp,
                                        color = if (sel) Color(0xFF111827) else Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        Button(
                            onClick = onToggleReady,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (me?.ready == true) Color(0xFF43FF91) else Color(0xFF334155)
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.height(48.dp).testTag("room_ready_button")
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = if (me?.ready == true) Color(0xFF111827) else Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (me?.ready == true) "READY" else "READY?",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (me?.ready == true) Color(0xFF111827) else Color.White
                            )
                        }

                        if (isHost) {
                            Button(
                                onClick = onStartMatch,
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00B2E1)),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.height(48.dp).testTag("room_start_match_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("START ($readyCount/${roomPlayers.size})", fontFamily = TitanOneFont, fontSize = 12.sp, color = Color.White)
                            }
                        }

                        IconButton(
                            onClick = onLeaveRoom,
                            modifier = Modifier.testTag("room_leave_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Leave room", tint = Color(0xFFF14E54))
                        }
                    }
                }
            }
        }
    }
}
