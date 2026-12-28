package com.example.game.diepio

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.FredokaFont
import com.example.ui.theme.TitanOneFont

const val MIN_CREATOR_AUDIENCE = 100

enum class CreatorPlatform(
    val label: String,
    val audienceUnit: String,
    val handleHint: String,
    val isStreaming: Boolean
) {
    YOUTUBE("YouTube", "subscribers", "@yourchannel or youtube.com/@name", true),
    TWITCH("Twitch", "followers", "twitch.tv/yourname or yourname", true),
    KICK("Kick", "followers", "kick.com/yourname or yourname", true),
    TIKTOK("TikTok", "followers", "@yourhandle", true),
    FACEBOOK("Facebook", "followers", "fb.gg/yourpage", true),
    REDDIT("Reddit", "followers/members", "u/username or r/subreddit", false),
    DISCORD("Discord", "members", "discord.gg/invite or server name", false);

    companion object {
        fun fromStored(name: String?): CreatorPlatform =
            entries.firstOrNull { it.name == name } ?: YOUTUBE
    }
}

data class CreatorProfile(
    val platform: CreatorPlatform = CreatorPlatform.YOUTUBE,
    val handle: String = "",
    val audienceCount: Int = 0,
    val isVerified: Boolean = false,
    val verifiedAtEpochMs: Long = 0L
) {
    val isEligible: Boolean
        get() = isVerified && handle.isNotBlank() && audienceCount >= MIN_CREATOR_AUDIENCE
}

object CreatorVerificationValidator {
    private val validCharsRegex = Regex("^[A-Za-z0-9_.@/:\\-\\s]+$")

    fun validate(platform: CreatorPlatform, rawHandle: String, rawCount: String): String? {
        val handle = rawHandle.trim()
        if (handle.length < 3) {
            return "Enter your valid ${platform.label} channel, profile, or server handle (min 3 characters)."
        }
        if (!validCharsRegex.matches(handle)) {
            return "Handle contains unsupported characters. Use letters, numbers, @, _, -, or a URL."
        }
        val lower = handle.lowercase()
        if (platform == CreatorPlatform.REDDIT &&
            !(lower.startsWith("u/") || lower.startsWith("r/") || lower.contains("reddit.com/"))
        ) {
            return "Reddit handles must start with u/ (profile), r/ (community), or include reddit.com/."
        }
        val count = rawCount.trim().replace(",", "").toIntOrNull()
            ?: return "Enter a valid number of ${platform.audienceUnit}."
        if (count < MIN_CREATOR_AUDIENCE) {
            return "At least $MIN_CREATOR_AUDIENCE ${platform.audienceUnit} are required on ${platform.label} to unlock Creator Mode."
        }
        return null
    }
}

/**
 * Creator Verification Dialog gating Creator Mode (AI Autopilot Bot + Auto-Recording).
 * Requires at least 100 followers, subscribers, or members on a streaming platform, Reddit, or Discord.
 */
@Composable
fun CreatorVerificationDialog(
    profile: CreatorProfile,
    onVerify: (CreatorPlatform, String, Int) -> String?,
    onUnlink: () -> Unit,
    onStartCreatorMode: () -> Unit,
    onOpenStreamStudio: () -> Unit = {},
    isStreamLive: Boolean = false,
    onDismiss: () -> Unit
) {
    var selectedPlatform by remember(profile) { mutableStateOf(profile.platform) }
    var handleText by remember(profile) { mutableStateOf(profile.handle) }
    var countText by remember(profile) {
        mutableStateOf(if (profile.audienceCount > 0) profile.audienceCount.toString() else "")
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val parsedCount = countText.trim().replace(",", "").toIntOrNull() ?: 0
    val meetsThreshold = parsedCount >= MIN_CREATOR_AUDIENCE

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Color(0xFF0E172E),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(2.dp, if (profile.isEligible) Color(0xFF43FF91) else Color(0xFF00E5FF)),
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 560.dp)
                .heightIn(max = 540.dp)
                .padding(vertical = 12.dp)
                .testTag("creator_verification_dialog")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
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
                        Icon(
                            imageVector = if (profile.isEligible) Icons.Filled.VerifiedUser else Icons.Filled.Lock,
                            contentDescription = if (profile.isEligible) "Verified creator" else "Creator verification required",
                            tint = if (profile.isEligible) Color(0xFF43FF91) else Color(0xFFFFD54F),
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "CREATOR MODE",
                                fontFamily = TitanOneFont,
                                fontSize = 18.sp,
                                color = Color(0xFF00E5FF)
                            )
                            Text(
                                text = "Requires $MIN_CREATOR_AUDIENCE+ followers, subscribers, or members",
                                fontFamily = FredokaFont,
                                fontSize = 11.sp,
                                color = Color(0xFFB5C7E0)
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("creator_dialog_close")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close creator verification",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Already Verified Card
                if (profile.isEligible) {
                    Surface(
                        color = Color(0xFF0B2A24),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.5.dp, Color(0xFF43FF91)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Eligible creator status",
                                    tint = Color(0xFF43FF91),
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "VERIFIED • ${profile.platform.label.uppercase()}",
                                        fontFamily = FredokaFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = Color(0xFF43FF91)
                                    )
                                    Text(
                                        text = "${profile.handle} • %,d ${profile.platform.audienceUnit}".format(profile.audienceCount),
                                        fontFamily = FredokaFont,
                                        fontSize = 11.sp,
                                        color = Color.White
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    onUnlink()
                                    errorMsg = null
                                },
                                border = BorderStroke(1.dp, Color(0xFFFF8A80)),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("creator_unlink_button")
                            ) {
                                Text(
                                    text = "UNLINK",
                                    fontFamily = FredokaFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = Color(0xFFFF8A80)
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onStartCreatorMode,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF43FF91),
                            contentColor = Color(0xFF071120)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("creator_launch_verified_button")
                    ) {
                        Text(
                            text = "ENABLE CREATOR MODE AI",
                            fontFamily = TitanOneFont,
                            fontSize = 14.sp
                        )
                    }

                    Button(
                        onClick = onOpenStreamStudio,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isStreamLive) Color(0xFFD92638) else Color(0xFF151E3B),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.8.dp,
                            if (isStreamLive) Color(0xFFFF8A80) else Color(0xFF00E5FF)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("creator_menu_go_live_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LiveTv,
                            contentDescription = "Open Go Live Studio",
                            tint = if (isStreamLive) Color.White else Color(0xFFFF5252),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isStreamLive) "LIVE STUDIO (BROADCASTING)" else "GO LIVE STUDIO",
                            fontFamily = TitanOneFont,
                            fontSize = 13.sp,
                            color = Color.White
                        )
                    }
                } else {
                    // Platform Selector
                    Text(
                        text = "SELECT PLATFORM",
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = Color(0xFF9FB2CC)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CreatorPlatform.entries.forEach { plat ->
                            val selected = plat == selectedPlatform
                            Box(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) Color(0xFF00B2E1) else Color(0xFF17233F))
                                    .border(
                                        1.5.dp,
                                        if (selected) Color(0xFF9DF6FF) else Color(0xFF2B3D66),
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        selectedPlatform = plat
                                        errorMsg = null
                                    }
                                    .padding(horizontal = 14.dp)
                                    .testTag("creator_platform_${plat.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = plat.label,
                                    fontFamily = FredokaFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = if (selected) Color(0xFF071120) else Color.White
                                )
                            }
                        }
                    }

                    // Channel / Profile Handle Input
                    OutlinedTextField(
                        value = handleText,
                        onValueChange = {
                            handleText = it.take(80)
                            errorMsg = null
                        },
                        singleLine = true,
                        label = { Text("${selectedPlatform.label} Handle or URL", fontFamily = FredokaFont, fontSize = 12.sp) },
                        placeholder = { Text(selectedPlatform.handleHint, fontFamily = FredokaFont, fontSize = 12.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFF00E5FF),
                            unfocusedBorderColor = Color(0xFF2B3D66),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedLabelColor = Color(0xFF00E5FF),
                            unfocusedLabelColor = Color(0xFF9FB2CC),
                            cursorColor = Color(0xFF00E5FF)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("creator_handle_input")
                    )

                    // Follower / Subscriber Count Input
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = countText,
                            onValueChange = { raw ->
                                countText = raw.filter { it.isDigit() }.take(9)
                                errorMsg = null
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            label = {
                                Text(
                                    selectedPlatform.audienceUnit.replaceFirstChar { it.uppercase() },
                                    fontFamily = FredokaFont,
                                    fontSize = 12.sp
                                )
                            },
                            placeholder = { Text("Min $MIN_CREATOR_AUDIENCE", fontFamily = FredokaFont, fontSize = 12.sp) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = if (meetsThreshold) Color(0xFF43FF91) else Color(0xFF00E5FF),
                                unfocusedBorderColor = Color(0xFF2B3D66),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedLabelColor = if (meetsThreshold) Color(0xFF43FF91) else Color(0xFF00E5FF),
                                unfocusedLabelColor = Color(0xFF9FB2CC),
                                cursorColor = Color(0xFF00E5FF)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("creator_count_input")
                        )

                        Surface(
                            color = if (meetsThreshold) Color(0xFF0B2A24) else Color(0xFF2A1419),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.5.dp,
                                if (meetsThreshold) Color(0xFF43FF91) else Color(0xFFFF8A80)
                            )
                        ) {
                            Text(
                                text = if (meetsThreshold) "✓ 100+ OK" else "NEED 100+",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = if (meetsThreshold) Color(0xFF43FF91) else Color(0xFFFF8A80),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp)
                            )
                        }
                    }

                    if (!errorMsg.isNullOrBlank()) {
                        Surface(
                            color = Color(0xFF2E1218),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color(0xFFFF5252)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMsg.orEmpty(),
                                fontFamily = FredokaFont,
                                fontSize = 11.sp,
                                color = Color(0xFFFF8A80),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = "Creator Mode replaces touch/keyboard inputs with bot AI and records up to 30s of replay clips. Accounts must accurately meet the 100+ audience threshold (self-declaration check until live OAuth linking is configured).",
                        fontFamily = FredokaFont,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        color = Color(0xFF8FA5C4)
                    )

                    Button(
                        onClick = {
                            val err = onVerify(selectedPlatform, handleText, parsedCount)
                            if (err != null) {
                                errorMsg = err
                            } else {
                                onStartCreatorMode()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (meetsThreshold) Color(0xFF00E5FF) else Color(0xFF33415C),
                            contentColor = if (meetsThreshold) Color(0xFF071120) else Color(0xFFB5C7E0)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("creator_verify_submit_button")
                    ) {
                        Text(
                            text = if (meetsThreshold) "VERIFY & UNLOCK CREATOR MODE" else "VERIFY ACCOUNT (100+ REQUIRED)",
                            fontFamily = TitanOneFont,
                            fontSize = 13.sp
                        )
                    }

                    OutlinedButton(
                        onClick = onOpenStreamStudio,
                        border = BorderStroke(
                            1.5.dp,
                            if (isStreamLive) Color(0xFFFF5252) else Color(0xFF00E5FF)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("creator_menu_go_live_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LiveTv,
                            contentDescription = "Open Go Live Studio",
                            tint = if (isStreamLive) Color(0xFFFF5252) else Color(0xFF00E5FF),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isStreamLive) "OPEN LIVE STUDIO (ACTIVE)" else "GO LIVE STUDIO & PRESETS",
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = if (isStreamLive) Color(0xFFFF8A80) else Color(0xFF00E5FF)
                        )
                    }
                }
            }
        }
    }
}
