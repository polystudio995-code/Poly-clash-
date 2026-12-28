package com.example.game.diepio

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.FredokaFont
import com.example.ui.theme.TitanOneFont
import kotlinx.coroutines.delay

@Composable
fun FriendsUidDialog(
    state: FriendPartyState,
    gameMode: GameMode,
    isSignedIn: Boolean,
    activeRoomCode: String,
    onJoinFriend: (String) -> Boolean,
    onLeaveParty: () -> Unit,
    onRemoveFriend: (String) -> Unit,
    onShareInvite: (String?) -> Unit,
    onPlayWithParty: () -> Unit,
    onOpenSquadRooms: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }

    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var inputUid by remember { mutableStateOf("") }
    var copiedMyUid by remember { mutableStateOf(false) }

    LaunchedEffect(copiedMyUid) {
        if (copiedMyUid) {
            delay(1800L)
            copiedMyUid = false
        }
    }

    val activeTeam = remember(state.myUid, state.activeFriendUid, gameMode) {
        val fUid = state.activeFriendUid
        if (!fUid.isNullOrBlank()) computeSharedFriendTeam(state.myUid, fUid, gameMode) else null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB8050810))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color(0xFA131B2B),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(2.5.dp, Color(0xFF00E5FF)),
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth(0.92f)
                .heightIn(max = 420.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .testTag("friends_uid_dialog")
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF1A2438), Color(0xFF0E1421))
                        )
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(Color(0xFF00B2E1)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.GroupAdd,
                                contentDescription = "Friends to Play",
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "FRIENDS TO PLAY • UID",
                                fontFamily = TitanOneFont,
                                fontSize = 15.sp,
                                color = Color.White
                            )
                            Text(
                                text = if (isSignedIn) "Google Account Linked • Same Team Party" else "Guest Mode • Local Permanent UID",
                                fontFamily = FredokaFont,
                                fontSize = 10.sp,
                                color = if (isSignedIn) Color(0xFF43FF91) else Color(0xFF94A3B8)
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("friends_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close Friends Dialog",
                            tint = Color(0xFFE2E8F0),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // My Permanent UID Card
                Surface(
                    color = Color(0xFF0E1B2B),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.5.dp, Color(0x8800E5FF)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "YOUR PERMANENT UID",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = Color(0xFF80F3FF)
                            )
                            Text(
                                text = formatUidForDisplay(state.myUid),
                                fontFamily = TitanOneFont,
                                fontSize = 18.sp,
                                color = Color(0xFFFFE082),
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                modifier = Modifier.testTag("my_player_uid_value")
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(
                                onClick = {
                                    clipboard.setText(AnnotatedString(state.myUid))
                                    copiedMyUid = true
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (copiedMyUid) Color(0xFF43FF91) else Color(0xFF23324D),
                                    contentColor = if (copiedMyUid) Color(0xFF0E1421) else Color.White
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("copy_my_uid_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = "Copy UID",
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (copiedMyUid) "COPIED!" else "COPY UID",
                                    fontFamily = FredokaFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.5.sp
                                )
                            }
                            IconButton(
                                onClick = { onShareInvite(state.activeFriendUid) },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF23324D))
                                    .testTag("share_uid_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Share,
                                    contentDescription = "Share UID invite",
                                    tint = Color(0xFF80F3FF),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Enter Friend UID Input + JOIN FRIEND / SEND INVITE
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(Color(0xFF0A101B))
                            .border(1.5.dp, Color(0x6643FF91), RoundedCornerShape(9.dp))
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (inputUid.isEmpty()) {
                            Text(
                                text = "Friend's 8-digit UID (e.g. 48291736)",
                                fontFamily = FredokaFont,
                                fontSize = 11.5.sp,
                                color = Color(0xFF64748B),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = inputUid,
                            onValueChange = { raw -> inputUid = sanitizePlayerUid(raw) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            textStyle = TextStyle(
                                color = Color.White,
                                fontFamily = TitanOneFont,
                                fontSize = 15.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            cursorBrush = SolidColor(Color(0xFF43FF91)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("friend_uid_input")
                        )
                    }
                    Button(
                        onClick = {
                            if (onJoinFriend(inputUid)) {
                                inputUid = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF43FF91),
                            contentColor = Color(0xFF0B1F16)
                        ),
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("join_friend_uid_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PersonAdd,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "JOIN FRIEND",
                            fontFamily = TitanOneFont,
                            fontSize = 10.5.sp
                        )
                    }
                    Button(
                        onClick = { onShareInvite(inputUid.takeIf(::isValidFriendUid)) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF283A5A),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("send_friend_invite_button")
                    ) {
                        Text(
                            text = "INVITE",
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp
                        )
                    }
                }

                // Inline status / error message
                val feedback = state.errorMessage ?: state.statusMessage
                if (!feedback.isNullOrBlank()) {
                    val isErr = state.errorMessage != null
                    Surface(
                        color = if (isErr) Color(0xFF3E191E) else Color(0xFF103125),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isErr) Color(0xFFFF6E6E) else Color(0xFF43FF91)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("friend_feedback_banner")
                    ) {
                        Text(
                            text = feedback,
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.5.sp,
                            color = if (isErr) Color(0xFFFFB3B3) else Color(0xFF8CFFBE),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                // Active Friend Party Banner (same lobby & same team locked together)
                if (state.isInFriendParty && state.activeFriendUid != null) {
                    val teamColor = activeTeam?.let { Color(it.fillColor) } ?: Color(0xFF00E5FF)
                    Surface(
                        color = Color(0xFF142A3E),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.5.dp, teamColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("active_friend_party_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = "Same Team Locked",
                                tint = teamColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "PARTY: UID ${formatUidForDisplay(state.activeFriendUid)} • LOBBY ${state.sharedLobbyCode}",
                                    fontFamily = FredokaFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.5.sp,
                                    color = Color.White,
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                                Text(
                                    text = if (activeTeam != null) {
                                        "Locked together on ${activeTeam.label} Team • Others auto-balanced"
                                    } else {
                                        "Same server seed #${state.sharedServerSeed} • Switch to Team mode for same team"
                                    },
                                    fontFamily = FredokaFont,
                                    fontSize = 9.5.sp,
                                    color = Color(0xFFB3E5FC)
                                )
                            }
                            Button(
                                onClick = onPlayWithParty,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = teamColor,
                                    contentColor = Color(0xFF0E1421)
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("play_friend_party_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                                Text("PLAY", fontFamily = TitanOneFont, fontSize = 10.5.sp)
                            }
                            Button(
                                onClick = onLeaveParty,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF3E2226),
                                    contentColor = Color(0xFFFFAB91)
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("leave_friend_party_button")
                            ) {
                                Text("LEAVE", fontFamily = FredokaFont, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                            }
                        }
                    }
                }

                // Saved Friends List (or helpful empty state)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "RECENT FRIENDS (${state.savedFriends.size})",
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = Color(0xFF94A3B8)
                    )
                    if (isSignedIn) {
                        Text(
                            text = if (activeRoomCode.isNotBlank()) "Room: $activeRoomCode" else "Open Squad Rooms →",
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = Color(0xFF80F3FF),
                            modifier = Modifier
                                .clickable {
                                    onDismiss()
                                    onOpenSquadRooms()
                                }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }

                if (state.savedFriends.isEmpty()) {
                    Surface(
                        color = Color(0x660B101C),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0x22FFFFFF)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No friends added yet. Share your UID above or enter a friend's 8-digit UID to join the same server & team together!",
                            fontFamily = FredokaFont,
                            fontSize = 10.5.sp,
                            color = Color(0xFF94A3B8),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 120.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x660B101C))
                            .padding(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(state.savedFriends, key = { it.uid }) { friend ->
                            val isActive = state.activeFriendUid == friend.uid
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isActive) Color(0xFF15344A) else Color(0x88162032))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (isActive) Color(0xFF43FF91) else Color(0xFF64748B))
                                    )
                                    Column {
                                        Text(
                                            text = "UID ${formatUidForDisplay(friend.uid)}",
                                            fontFamily = TitanOneFont,
                                            fontSize = 11.5.sp,
                                            color = Color.White,
                                            style = TextStyle(fontFeatureSettings = "tnum")
                                        )
                                        Text(
                                            text = if (isActive) "Linked in party" else friend.label,
                                            fontFamily = FredokaFont,
                                            fontSize = 9.5.sp,
                                            color = if (isActive) Color(0xFF8CFFBE) else Color(0xFF94A3B8)
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (!isActive) {
                                        Button(
                                            onClick = { onJoinFriend(friend.uid) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = Color(0xFF00B2E1),
                                                contentColor = Color.White
                                            ),
                                            shape = RoundedCornerShape(7.dp),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("JOIN", fontFamily = TitanOneFont, fontSize = 10.sp)
                                        }
                                    }
                                    IconButton(
                                        onClick = { onRemoveFriend(friend.uid) }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = "Remove friend",
                                            tint = Color(0xFFFF8A80),
                                            modifier = Modifier.size(18.dp)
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
