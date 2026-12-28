package com.example.game.diepio

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.FredokaFont
import com.example.ui.theme.TitanOneFont

@Composable
fun SeasonalModeDialog(
    state: SeasonalState,
    worldCoins: Int,
    preferredTeam: TeamColor,
    onSelectMode: (GameMode) -> Unit,
    onSelectTeam: (TeamColor) -> Unit,
    onStartSeasonalMatch: (GameMode) -> Unit,
    onClaimPendingReward: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }

    val leaderboard = remember(
        state.playerName,
        state.seasonalBestScore,
        state.seasonalBestMode,
        state.seasonNumber
    ) {
        state.buildLeaderboard()
    }
    val playerStanding = remember(leaderboard) {
        leaderboard.firstOrNull { it.isPlayer }
    }
    val animatedProgress by animateFloatAsState(
        targetValue = state.unlockProgressFrac,
        animationSpec = tween(durationMillis = 380),
        label = "seasonal_unlock_progress"
    )
    val selectedMode = state.selectedSeasonalMode
    val selectedTeams = selectedMode.activeTeams()
    val accentBorder = if (state.isUnlocked) Color(0xFF00E5FF) else Color(0xFFFFB74D)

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
            color = Color(0xFA111827),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(2.5.dp, accentBorder),
            modifier = Modifier
                .widthIn(max = 860.dp)
                .fillMaxWidth(0.95f)
                .heightIn(max = 460.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .testTag("seasonal_mode_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF1A2236), Color(0xFF0F1522))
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFFFFD54F), Color(0xFFFF7043))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EmojiEvents,
                                contentDescription = "Seasonal Mode",
                                tint = Color(0xFF1A1405),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "SEASON ${state.seasonNumber} • SEASONAL MODE",
                                fontFamily = TitanOneFont,
                                fontSize = 16.sp,
                                color = Color(0xFFFFE082),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${state.remainingTimeLabel()} • Coins: %,d • 1st Place: %,d Coins".format(
                                    worldCoins,
                                    SEASONAL_REWARD_1ST
                                ),
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Medium,
                                fontSize = 10.5.sp,
                                color = Color(0xFF94A3B8),
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                    }

                    // Entry Gate Lock / Unlock Badge
                    Surface(
                        color = if (state.isUnlocked) Color(0xFF0E3B2B) else Color(0xFF421C1C),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(
                            1.5.dp,
                            if (state.isUnlocked) Color(0xFF43FF91) else Color(0xFFFF8A65)
                        ),
                        modifier = Modifier.testTag("seasonal_entry_gate_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (state.isUnlocked) Icons.Filled.CheckCircle else Icons.Filled.Lock,
                                contentDescription = if (state.isUnlocked) "Unlocked" else "Locked",
                                tint = if (state.isUnlocked) Color(0xFF43FF91) else Color(0xFFFFAB91),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (state.isUnlocked) "UNLOCKED • 40,000 REQ MET" else "40,000 SCORE REQUIRED",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = if (state.isUnlocked) Color(0xFF8CFFBE) else Color(0xFFFFCCBC)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("seasonal_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close Seasonal Mode",
                            tint = Color(0xFFE2E8F0),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Pending previous-season reward banner if available
                if (state.pendingRewardCoins > 0) {
                    Surface(
                        color = Color(0xFF332607),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.5.dp, Color(0xFFFFD54F)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Season ${state.pendingRewardSeason} Rank #${state.pendingRewardRank} Reward Ready: +%,d Coins!".format(
                                    state.pendingRewardCoins
                                ),
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                color = Color(0xFFFFE082)
                            )
                            Button(
                                onClick = onClaimPendingReward,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFFFC107),
                                    contentColor = Color(0xFF1A1405)
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("seasonal_claim_reward_button")
                            ) {
                                Text(
                                    text = "CLAIM +%,d".format(state.pendingRewardCoins),
                                    fontFamily = TitanOneFont,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }

                // Lock Progress Bar toward 40,000 score when locked
                if (!state.isUnlocked) {
                    Surface(
                        color = Color(0xCC21161C),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0x88FF8A65)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("seasonal_lock_progress_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Regular Match Progress: %,d / %,d score".format(
                                        state.regularScoreEarned,
                                        SEASONAL_ENTRY_SCORE_REQUIRED
                                    ),
                                    fontFamily = FredokaFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = Color(0xFFFFD54F),
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                                Text(
                                    text = "${(state.unlockProgressFrac * 100f).toInt()}% • %,d left".format(
                                        state.scoreRemainingToUnlock
                                    ),
                                    fontFamily = FredokaFont,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.5.sp,
                                    color = Color(0xFFFFAB91),
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0x44FFFFFF))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(animatedProgress.coerceIn(0f, 1f))
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(Color(0xFFFF7043), Color(0xFFFFD54F))
                                            )
                                        )
                                )
                            }
                        }
                    }
                }

                // Two-column main content: Mode Selector (Left) & Seasonal Leaderboard (Right)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // LEFT: All Standard Modes inside Seasonal Mode + Enter CTA
                    Column(
                        modifier = Modifier
                            .weight(0.46f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "MODES (${SEASONAL_AVAILABLE_MODES.size})",
                                fontFamily = TitanOneFont,
                                fontSize = 12.sp,
                                color = Color(0xFFE2E8F0)
                            )
                            Text(
                                text = if (state.isUnlocked) "Pick any standard mode" else "Preview while locked",
                                fontFamily = FredokaFont,
                                fontSize = 10.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            val rows = remember { SEASONAL_AVAILABLE_MODES.chunked(2) }
                            for (pair in rows) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    for (mode in pair) {
                                        val isSelected = mode == selectedMode
                                        val modeAccent = Color(mode.accentColor)
                                        Surface(
                                            color = when {
                                                isSelected && state.isUnlocked -> modeAccent.copy(alpha = 0.24f)
                                                isSelected -> Color(0xFF282026)
                                                else -> Color(0xFF182235)
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(
                                                width = if (isSelected) 2.dp else 1.dp,
                                                color = when {
                                                    isSelected && state.isUnlocked -> modeAccent
                                                    isSelected -> Color(0xFFFFB74D)
                                                    else -> Color(0x33FFFFFF)
                                                }
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .clickable { onSelectMode(mode) }
                                                .testTag("seasonal_mode_${mode.name.lowercase()}")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(9.dp)
                                                        .clip(CircleShape)
                                                        .background(modeAccent)
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = if (mode == GameMode.FFA) "SOLO / FFA" else mode.label,
                                                        fontFamily = FredokaFont,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 10.5.sp,
                                                        color = Color.White,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = when {
                                                            mode == GameMode.BOSS_RAID -> "5P Co-op"
                                                            mode.teamCount >= 2 -> "${mode.teamCount} Teams"
                                                            else -> "Solo"
                                                        },
                                                        fontFamily = FredokaFont,
                                                        fontSize = 9.sp,
                                                        color = Color(0xFF94A3B8)
                                                    )
                                                }
                                                if (!state.isUnlocked) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Lock,
                                                        contentDescription = "Locked",
                                                        tint = Color(0xAAFFAB91),
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (pair.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        if (selectedTeams.isNotEmpty() && state.isUnlocked) {
                            Surface(
                                color = Color(0xFF132234),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, Color(0x6600E5FF)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("seasonal_auto_balance_badge")
                            ) {
                                Text(
                                    text = "Teams are auto-balanced for fair play.",
                                    fontFamily = FredokaFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = Color(0xFF80F3FF),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Button(
                            onClick = { if (state.isUnlocked) onStartSeasonalMatch(selectedMode) },
                            enabled = state.isUnlocked,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF00C896),
                                contentColor = Color(0xFF062119),
                                disabledContainerColor = Color(0xFF2D2530),
                                disabledContentColor = Color(0xFFFFAB91)
                            ),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                2.dp,
                                if (state.isUnlocked) Color(0xFF80FFDB) else Color(0x66FF8A65)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("seasonal_enter_button")
                        ) {
                            Icon(
                                imageVector = if (state.isUnlocked) Icons.Filled.PlayArrow else Icons.Filled.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (state.isUnlocked) {
                                    "ENTER • ${if (selectedMode == GameMode.FFA) "FFA" else selectedMode.label}"
                                } else {
                                    "LOCKED • %,d LEFT".format(state.scoreRemainingToUnlock)
                                },
                                fontFamily = TitanOneFont,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // RIGHT: Seasonal Leaderboard with Exact Coin Rewards per Rank
                    Column(
                        modifier = Modifier
                            .weight(0.54f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "SEASONAL LEADERBOARD",
                                fontFamily = TitanOneFont,
                                fontSize = 12.sp,
                                color = Color(0xFFFFE082)
                            )
                            if (playerStanding != null) {
                                Surface(
                                    color = Color(0xFF172C42),
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, Color(0xFF00E5FF))
                                ) {
                                    Text(
                                        text = "YOU: #${playerStanding.rank} • %,d coins".format(playerStanding.rewardCoins),
                                        fontFamily = FredokaFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.5.sp,
                                        color = Color(0xFF80F3FF),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        style = TextStyle(fontFeatureSettings = "tnum")
                                    )
                                }
                            }
                        }

                        // Reward formula summary strip
                        Surface(
                            color = Color(0xFF1A2018),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color(0x66FFD54F)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("seasonal_reward_summary")
                        ) {
                            Text(
                                text = "1st: 10,000  •  2nd: 8,000  •  3rd: 5,000  •  4th+: −100/rank (to 0 at #53)",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                color = Color(0xFFFFE082),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }

                        // Leaderboard Header Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "RANK",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = Color(0xFF94A3B8),
                                modifier = Modifier.width(38.dp)
                            )
                            Text(
                                text = "PLAYER",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = Color(0xFF94A3B8),
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "SCORE",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = Color(0xFF94A3B8),
                                modifier = Modifier.width(64.dp)
                            )
                            Text(
                                text = "REWARD",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = Color(0xFFFFD54F),
                                modifier = Modifier.width(76.dp)
                            )
                        }

                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0x880B101C))
                                .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(10.dp))
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                .testTag("seasonal_leaderboard_list"),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            items(
                                items = leaderboard,
                                key = { "${it.rank}_${it.isPlayer}_${it.name}" }
                            ) { entry ->
                                SeasonalLeaderboardRow(entry = entry)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SeasonalLeaderboardRow(entry: SeasonalLeaderboardEntry) {
    val rankBg = when (entry.rank) {
        1 -> Color(0xFFFFC107)
        2 -> Color(0xFFCBD5E1)
        3 -> Color(0xFFD97736)
        else -> if (entry.isPlayer) Color(0xFF00E5FF) else Color(0xFF28344B)
    }
    val rankFg = if (entry.rank in 1..3 || entry.isPlayer) Color(0xFF141820) else Color(0xFFE2E8F0)
    val rowBg = when {
        entry.isPlayer -> Color(0xFF16324A)
        entry.rank == 1 -> Color(0x33FFC107)
        entry.rank == 2 -> Color(0x26CBD5E1)
        entry.rank == 3 -> Color(0x26D97736)
        else -> Color(0x66162032)
    }
    val rowBorder = when {
        entry.isPlayer -> Color(0xFF00E5FF)
        entry.rank == 1 -> Color(0x88FFC107)
        entry.rank == 2 -> Color(0x66CBD5E1)
        entry.rank == 3 -> Color(0x66D97736)
        else -> Color(0x18FFFFFF)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(rowBg)
            .border(if (entry.isPlayer || entry.rank <= 3) 1.5.dp else 0.5.dp, rowBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 6.dp, vertical = 5.dp)
            .testTag(if (entry.isPlayer) "seasonal_rank_player" else "seasonal_rank_${entry.rank}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(34.dp)
                .height(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(rankBg),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "#${entry.rank}",
                fontFamily = TitanOneFont,
                fontSize = 10.sp,
                color = rankFg,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (entry.rank == 1) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = "First Place",
                    tint = Color(0xFFFFD54F),
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = if (entry.isPlayer) "${entry.name} (YOU)" else entry.name,
                fontFamily = FredokaFont,
                fontWeight = if (entry.isPlayer || entry.rank <= 3) FontWeight.Bold else FontWeight.Medium,
                fontSize = 11.sp,
                color = if (entry.isPlayer) Color(0xFF80F3FF) else Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (entry.isBotBenchmark) {
                Text(
                    text = "BOT",
                    fontFamily = FredokaFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 7.5.sp,
                    color = Color(0xFF94A3B8),
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0x3394A3B8))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }
        Text(
            text = if (entry.score > 0) "%,d".format(entry.score) else "—",
            fontFamily = FredokaFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.5.sp,
            color = Color(0xFFCBD5E1),
            modifier = Modifier.width(64.dp),
            style = TextStyle(fontFeatureSettings = "tnum")
        )
        Row(
            modifier = Modifier.width(76.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.MonetizationOn,
                contentDescription = "Coins",
                tint = if (entry.rewardCoins > 0) Color(0xFFFFC107) else Color(0xFF64748B),
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = "%,d".format(entry.rewardCoins),
                fontFamily = TitanOneFont,
                fontSize = 10.5.sp,
                color = if (entry.rewardCoins > 0) Color(0xFFFFE082) else Color(0xFF64748B),
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }
    }
}
