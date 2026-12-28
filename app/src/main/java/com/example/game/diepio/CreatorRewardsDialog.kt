package com.example.game.diepio

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.FredokaFont
import com.example.ui.theme.TitanOneFont
import java.text.NumberFormat
import java.util.Locale
import kotlinx.coroutines.delay

private val ClassicGridBg = Color(0xFFCDCDCD)
private val ClassicGridLine = Color(0xFFB7B9BA)
private val ClassicPanelFill = Color(0xFFE8E8E8)
private val ClassicPanelBorder = Color(0xFF444444)
private val ClassicTextDark = Color(0xFF222222)
private val ClassicTextMuted = Color(0xFF555555)
private val ClassicCyan = Color(0xFF00B2E1)
private val ClassicCyanDark = Color(0xFF0085A8)
private val ClassicGreen = Color(0xFF43B56E)
private val ClassicGreenDark = Color(0xFF2C7F4B)
private val ClassicGold = Color(0xFFFFE869)
private val ClassicGoldDark = Color(0xFFC4A100)
private val ClassicRed = Color(0xFFF14E54)

@Composable
fun CreatorRewardsDialog(
    state: CreatorRewardsState,
    worldCoins: Int,
    onSubmitVideo: (String) -> Boolean,
    onRefreshViews: () -> Unit,
    onClaimMilestone: (CreatorRewardMilestone) -> Boolean,
    onClearStatusMessage: () -> Unit,
    onBackToLobby: () -> Unit
) {
    var linkInput by remember { mutableStateOf("") }
    val formatter = remember { NumberFormat.getIntegerInstance(Locale.US) }

    LaunchedEffect(state.statusMessage) {
        if (!state.statusMessage.isNullOrBlank()) {
            delay(4000L)
            onClearStatusMessage()
        }
    }

    Dialog(
        onDismissRequest = onBackToLobby,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler(onBack = onBackToLobby)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ClassicGridBg)
                .testTag("creator_rewards_screen")
        ) {
            // Exact classic light-gray arena grid background
            Canvas(modifier = Modifier.fillMaxSize()) {
                val step = 28.dp.toPx()
                val stroke = 1.dp.toPx()
                var x = 0f
                while (x <= size.width) {
                    drawLine(
                        color = ClassicGridLine,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = stroke
                    )
                    x += step
                }
                var y = 0f
                while (y <= size.height) {
                    drawLine(
                        color = ClassicGridLine,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = stroke
                    )
                    y += step
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header row: Back to Lobby + Title + Synced Coin Balance
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Button(
                            onClick = onBackToLobby,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ClassicPanelFill,
                                contentColor = ClassicTextDark
                            ),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(2.5.dp, ClassicPanelBorder),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("creator_rewards_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to Lobby",
                                tint = ClassicTextDark,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Back to Lobby",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = ClassicTextDark
                            )
                        }

                        Surface(
                            color = ClassicGold,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(2.5.dp, ClassicGoldDark),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("creator_rewards_coin_balance")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MonetizationOn,
                                    contentDescription = "Coin balance",
                                    tint = ClassicTextDark,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "${formatter.format(worldCoins)} Coins",
                                    fontFamily = TitanOneFont,
                                    fontSize = 14.sp,
                                    color = ClassicTextDark
                                )
                            }
                        }
                    }

                    // Screen title banner
                    Surface(
                        color = ClassicPanelFill,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(3.dp, ClassicPanelBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "CREATOR REWARDS",
                                fontFamily = TitanOneFont,
                                fontSize = 24.sp,
                                color = ClassicCyanDark
                            )
                            Text(
                                text = "Submit your YouTube, Shorts, or Reels links to track views and claim coin milestones.",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp,
                                color = ClassicTextMuted
                            )
                        }
                    }

                    // Feedback banner
                    if (!state.statusMessage.isNullOrBlank()) {
                        Surface(
                            color = if (state.isError) Color(0xFFFFE4E6) else Color(0xFFD9F7E4),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(
                                2.5.dp,
                                if (state.isError) ClassicRed else ClassicGreenDark
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("creator_rewards_status_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (state.isError) Icons.Filled.Lock else Icons.Filled.CheckCircle,
                                    contentDescription = "Reward status",
                                    tint = if (state.isError) ClassicRed else ClassicGreenDark,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = state.statusMessage,
                                    fontFamily = FredokaFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = ClassicTextDark
                                )
                            }
                        }
                    }

                    // Stats Section: Total Creator Views | Submitted Videos | Total Coins Earned
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CreatorStatCard(
                            label = "Total Creator Views",
                            value = formatter.format(state.totalViews),
                            accent = ClassicCyanDark,
                            icon = Icons.Filled.Visibility,
                            testTag = "creator_stat_total_views",
                            modifier = Modifier.weight(1f)
                        )
                        CreatorStatCard(
                            label = "Submitted Videos",
                            value = formatter.format(state.videos.size),
                            accent = Color(0xFF8A65C2),
                            icon = Icons.Filled.VideoLibrary,
                            testTag = "creator_stat_submitted_videos",
                            modifier = Modifier.weight(1f)
                        )
                        CreatorStatCard(
                            label = "Total Coins Earned",
                            value = formatter.format(state.totalCoinsEarned),
                            accent = ClassicGoldDark,
                            icon = Icons.Filled.MonetizationOn,
                            testTag = "creator_stat_coins_earned",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Video Submission Card
                    Surface(
                        color = ClassicPanelFill,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(3.dp, ClassicPanelBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "SUBMIT VIDEO",
                                    fontFamily = TitanOneFont,
                                    fontSize = 16.sp,
                                    color = ClassicTextDark
                                )
                                if (state.videos.isNotEmpty()) {
                                    OutlinedButton(
                                        onClick = onRefreshViews,
                                        border = BorderStroke(2.dp, ClassicCyanDark),
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("creator_refresh_views_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = "Refresh simulated views",
                                            tint = ClassicCyanDark,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Refresh Views",
                                            fontFamily = FredokaFont,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.5.sp,
                                            color = ClassicCyanDark
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .background(Color.White, RoundedCornerShape(6.dp))
                                        .border(2.5.dp, ClassicPanelBorder, RoundedCornerShape(6.dp))
                                        .padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (linkInput.isEmpty()) {
                                        Text(
                                            text = "Paste YouTube / Shorts / Reels link",
                                            fontFamily = FredokaFont,
                                            fontSize = 13.sp,
                                            color = Color(0xFF888888),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = linkInput,
                                        onValueChange = { linkInput = it.take(240) },
                                        singleLine = true,
                                        textStyle = TextStyle(
                                            color = ClassicTextDark,
                                            fontFamily = FredokaFont,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        ),
                                        cursorBrush = SolidColor(ClassicCyan),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("creator_video_link_input")
                                    )
                                }

                                Button(
                                    onClick = {
                                        if (onSubmitVideo(linkInput)) {
                                            linkInput = ""
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ClassicCyan,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(2.5.dp, ClassicCyanDark),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("creator_submit_video_button")
                                ) {
                                    Text(
                                        text = "Submit Video",
                                        fontFamily = TitanOneFont,
                                        fontSize = 13.sp,
                                        color = Color.White
                                    )
                                }
                            }

                            Text(
                                text = "Accepted: youtube.com, youtu.be, youtube.com/shorts/, instagram.com/reel/ • View counts shown locally are simulated estimates until live platform verification is linked.",
                                fontFamily = FredokaFont,
                                fontSize = 11.sp,
                                color = ClassicTextMuted
                            )

                            if (state.videos.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    state.videos.forEachIndexed { idx, video ->
                                        Surface(
                                            color = Color.White,
                                            shape = RoundedCornerShape(6.dp),
                                            border = BorderStroke(1.5.dp, Color(0xFFB0B0B0)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("creator_video_item_$idx")
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Surface(
                                                    color = when (video.platform) {
                                                        CreatorVideoPlatform.INSTAGRAM_REELS -> Color(0xFFE1306C)
                                                        else -> Color(0xFFD92638)
                                                    },
                                                    shape = RoundedCornerShape(4.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.PlayArrow,
                                                            contentDescription = video.platform.label,
                                                            tint = Color.White,
                                                            modifier = Modifier.size(12.dp)
                                                        )
                                                        Text(
                                                            text = video.platform.label.uppercase(),
                                                            fontFamily = FredokaFont,
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 9.5.sp,
                                                            color = Color.White
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = video.url,
                                                    fontFamily = FredokaFont,
                                                    fontSize = 11.5.sp,
                                                    color = ClassicTextDark,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = "${formatter.format(video.views)} views",
                                                    fontFamily = FredokaFont,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 11.5.sp,
                                                    color = ClassicCyanDark
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // View-Based Coin Reward Milestones
                    Surface(
                        color = ClassicPanelFill,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(3.dp, ClassicPanelBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "VIEW MILESTONES",
                                fontFamily = TitanOneFont,
                                fontSize = 16.sp,
                                color = ClassicTextDark
                            )

                            CREATOR_REWARD_MILESTONES.forEach { milestone ->
                                val status = state.statusFor(milestone)
                                val progress = (state.totalViews.toFloat() / milestone.targetViews.toFloat())
                                    .coerceIn(0f, 1f)
                                MilestoneRow(
                                    milestone = milestone,
                                    currentViews = state.totalViews,
                                    progress = progress,
                                    status = status,
                                    formatter = formatter,
                                    onClaim = { onClaimMilestone(milestone) }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun CreatorStatCard(
    label: String,
    value: String,
    accent: Color,
    icon: ImageVector,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ClassicPanelFill,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(2.5.dp, ClassicPanelBorder),
        modifier = modifier.testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = value,
                fontFamily = TitanOneFont,
                fontSize = 18.sp,
                color = ClassicTextDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                fontFamily = FredokaFont,
                fontWeight = FontWeight.Bold,
                fontSize = 10.5.sp,
                color = ClassicTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MilestoneRow(
    milestone: CreatorRewardMilestone,
    currentViews: Long,
    progress: Float,
    status: MilestoneStatus,
    formatter: NumberFormat,
    onClaim: () -> Unit
) {
    val rowBorder = when (status) {
        MilestoneStatus.CLAIMED -> ClassicGreenDark
        MilestoneStatus.CLAIM -> ClassicGoldDark
        MilestoneStatus.LOCKED -> Color(0xFF999999)
    }

    Surface(
        color = Color.White,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(2.dp, rowBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("creator_milestone_${milestone.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${formatter.format(milestone.targetViews)} Views",
                        fontFamily = TitanOneFont,
                        fontSize = 14.sp,
                        color = ClassicTextDark
                    )
                    Surface(
                        color = ClassicGold,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.5.dp, ClassicGoldDark)
                    ) {
                        Text(
                            text = "${formatter.format(milestone.coinReward)} Coins",
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = ClassicTextDark,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFFD8D8D8))
                        .border(1.dp, Color(0xFF999999), RoundedCornerShape(50))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .height(10.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                when (status) {
                                    MilestoneStatus.CLAIMED -> ClassicGreen
                                    MilestoneStatus.CLAIM -> ClassicCyan
                                    MilestoneStatus.LOCKED -> Color(0xFF8C8C8C)
                                }
                            )
                    )
                }

                Text(
                    text = "${formatter.format(currentViews.coerceAtMost(milestone.targetViews))} / ${formatter.format(milestone.targetViews)} views",
                    fontFamily = FredokaFont,
                    fontSize = 11.sp,
                    color = ClassicTextMuted
                )
            }

            Button(
                onClick = onClaim,
                enabled = status == MilestoneStatus.CLAIM,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ClassicGreen,
                    contentColor = Color.White,
                    disabledContainerColor = when (status) {
                        MilestoneStatus.CLAIMED -> Color(0xFFCCEBD8)
                        else -> Color(0xFFD4D4D4)
                    },
                    disabledContentColor = when (status) {
                        MilestoneStatus.CLAIMED -> ClassicGreenDark
                        else -> Color(0xFF666666)
                    }
                ),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(
                    2.dp,
                    when (status) {
                        MilestoneStatus.CLAIM -> ClassicGreenDark
                        MilestoneStatus.CLAIMED -> ClassicGreen
                        MilestoneStatus.LOCKED -> Color(0xFF999999)
                    }
                ),
                modifier = Modifier
                    .height(48.dp)
                    .widthIn(min = 104.dp)
                    .testTag("creator_milestone_btn_${milestone.id}")
            ) {
                Text(
                    text = when (status) {
                        MilestoneStatus.CLAIM -> "CLAIM"
                        MilestoneStatus.CLAIMED -> "CLAIMED"
                        MilestoneStatus.LOCKED -> "LOCKED"
                    },
                    fontFamily = TitanOneFont,
                    fontSize = 12.sp
                )
            }
        }
    }
}
