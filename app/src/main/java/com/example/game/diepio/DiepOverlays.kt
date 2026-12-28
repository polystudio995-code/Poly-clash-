package com.example.game.diepio

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.FredokaFont
import com.example.ui.theme.TitanOneFont

@Composable
fun ModeObjectiveStrip(hud: DiepHudSnapshot) {
    when (hud.gameMode) {
        GameMode.BATTLE_ROYALE -> {
            Row(
                modifier = Modifier.padding(top = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(color = Color(0xCC333333), shape = RoundedCornerShape(50), border = BorderStroke(1.5.dp, Color(0xFFFF7043))) {
                    Text(
                        text = "ALIVE: ${hud.aliveTanksCount}",
                        fontSize = 9.5.sp, fontWeight = FontWeight.Bold, fontFamily = FredokaFont,
                        color = Color.White, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                Surface(color = Color(0xCCFF5722), shape = RoundedCornerShape(50)) {
                    Text(
                        text = "STORM ${hud.stormRadiusPct}%",
                        fontSize = 9.5.sp, fontWeight = FontWeight.Bold, fontFamily = FredokaFont,
                        color = Color.White, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
        GameMode.BOSS_RAID -> {
            Row(
                modifier = Modifier.padding(top = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(color = Color(hud.squadRole.colorInt), shape = RoundedCornerShape(50), border = BorderStroke(1.5.dp, Color.White)) {
                    Text(
                        text = "ROLE: ${hud.squadRole.label.uppercase()}",
                        fontSize = 9.5.sp, fontWeight = FontWeight.Bold, fontFamily = FredokaFont,
                        color = Color(0xFF1A1A1A), modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                if (hud.raidBossPhase > 0) {
                    Surface(color = Color(0xCCFF2E63), shape = RoundedCornerShape(50)) {
                        Text(
                            text = "PHASE ${hud.raidBossPhase}/3",
                            fontSize = 9.5.sp, fontWeight = FontWeight.Bold, fontFamily = FredokaFont,
                            color = Color.White, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
        GameMode.DOMINATION -> if (hud.dominators.isNotEmpty()) {
            Row(
                modifier = Modifier.padding(top = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                hud.dominators.forEachIndexed { idx, dom ->
                    val col = Color(dom.owner?.fillColor ?: 0xFFFFE869.toInt())
                    Surface(
                        color = col,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.5.dp, Color(0xFF333333))
                    ) {
                        Text(
                            text = "D${idx + 1}",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FredokaFont,
                            color = Color(0xFF1E1E1E),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
        GameMode.TAG -> if (hud.tagCounts.isNotEmpty()) {
            Row(
                modifier = Modifier.padding(top = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (tc in hud.tagCounts) {
                    Surface(
                        color = Color(tc.team.fillColor),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(
                            if (tc.team == hud.playerTeam) 2.dp else 1.dp,
                            if (tc.team == hud.playerTeam) Color.White else Color(tc.team.strokeColor)
                        )
                    ) {
                        Text(
                            text = "${tc.team.label.take(1)}:${tc.score}",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FredokaFont,
                            color = Color.White,
                            style = TextStyle(shadow = Shadow(Color(0xFF222222), Offset(0f, 1f), 1.5f)),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Surface(
                    color = Color(0xCC333333),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = "${hud.arenaShrinkPct}%",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FredokaFont,
                        color = Color(0xFFFF7043),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
        GameMode.CTF -> if (hud.flagScores.isNotEmpty()) {
            Row(
                modifier = Modifier.padding(top = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (fs in hud.flagScores) {
                    Surface(
                        color = Color(fs.team.fillColor),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(
                            if (fs.team == hud.playerTeam) 2.dp else 1.dp,
                            if (fs.team == hud.playerTeam) Color.White else Color(fs.team.strokeColor)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Filled.Flag, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
                            Text(
                                text = "${fs.score}/10",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FredokaFont,
                                color = Color.White
                            )
                        }
                    }
                }
                if (hud.carryingFlagTeam != null) {
                    Surface(
                        color = Color(0xFFFFE869),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "RETURN FLAG!",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FredokaFont,
                            color = Color(0xFF222222),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
        GameMode.TEAMS_2, GameMode.TEAMS_3, GameMode.TEAMS_4 -> if (hud.teamScores.isNotEmpty()) {
            Row(
                modifier = Modifier.padding(top = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                for (ts in hud.teamScores) {
                    Surface(
                        color = Color(ts.team.fillColor),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(
                            width = if (ts.team == hud.playerTeam) 2.dp else 1.dp,
                            color = if (ts.team == hud.playerTeam) Color.White else Color(ts.team.strokeColor)
                        )
                    ) {
                        Text(
                            text = "${ts.team.label.take(1)}: ${if (ts.score >= 1000) "%.1fk".format(ts.score / 1000f) else ts.score}",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FredokaFont,
                            color = Color.White,
                            style = TextStyle(shadow = Shadow(Color(0xFF222222), Offset(0f, 1f), 1.5f)),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
        else -> Unit
    }

    if (hud.bossActive) {
        val accent = Color(hud.bossAccentColor)
        Spacer(modifier = Modifier.height(4.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .width(232.dp)
                    .height(18.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xDD262930))
                    .border(1.5.dp, accent, RoundedCornerShape(50)),
                contentAlignment = Alignment.CenterStart
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(hud.bossHpFrac.coerceIn(0.03f, 1f))
                        .fillMaxHeight()
                        .background(accent.copy(alpha = 0.85f), RoundedCornerShape(50))
                )
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Filled.Warning, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
                    Text(
                        text = "${hud.bossName.uppercase()} · ${formatBossTimer(hud.bossActiveRemainingSec)}",
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FredokaFont,
                        color = Color.White,
                        maxLines = 1,
                        style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                    )
                }
            }
            if (hud.bossAbilityLabel.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = hud.bossAbilityLabel.uppercase(),
                    fontSize = 7.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FredokaFont,
                    color = accent,
                    maxLines = 1
                )
            }
        }
    } else if (hud.showBossRespawnTimer) {
        Spacer(modifier = Modifier.height(4.dp))
        Surface(
            color = Color(0xBB262930),
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, Color(0x88FFE869)),
            modifier = Modifier.widthIn(min = 184.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = Color(0xFFFFE869), modifier = Modifier.size(10.dp))
                Text(
                    text = "NEXT: ${hud.nextBossName.uppercase()} · ${formatBossTimer(hud.bossRespawnRemainingSec)}",
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FredokaFont,
                    color = Color.White,
                    maxLines = 1,
                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                )
            }
        }
    }
}

// UpgradeTreeDialog moved to UpgradeTreeDialog.kt for modular interactive path highlighting.

@Composable
fun BodyUpgradeDialog(
    currentBody: BodyUpgrade,
    onSelect: (BodyUpgrade) -> Unit,
    selectedLv60Pet: PetTankType? = null,
    onSelectLv60Pet: (PetTankType?) -> Unit = {},
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color(0xF5EFEFEF),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(3.dp, Color(0xFF4A4A4A)),
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.9f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF3E3E3E))
                        .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.Shield, contentDescription = null, tint = Color(0xFF6CF0EC), modifier = Modifier.size(18.dp))
                        Text(
                            text = "LV 60 FITTINGS & PET",
                            fontFamily = TitanOneFont,
                            fontSize = 16.sp,
                            color = Color(0xFFFFE869)
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("body_dialog_close")) {
                        Icon(Icons.Filled.Close, contentDescription = "Close body picker", tint = Color.White)
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "HULL FITTINGS (FREE AT LV 60)",
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = Color(0xFF4A4A4A)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (body in BodyUpgrade.entries) {
                            val selected = body == currentBody
                            val icon = when (body) {
                                BodyUpgrade.NONE -> Icons.Filled.RadioButtonUnchecked
                                BodyUpgrade.ARMOR_PLATE -> Icons.Filled.Shield
                                BodyUpgrade.RECOIL_FINS -> Icons.Filled.Bolt
                                BodyUpgrade.DUAL_SCOPES -> Icons.Filled.TrackChanges
                                BodyUpgrade.TWIN_THRUST -> Icons.Filled.Whatshot
                                BodyUpgrade.HEAL_AURA -> Icons.Filled.Favorite
                                BodyUpgrade.DAMAGE_AURA -> Icons.Filled.Whatshot
                                BodyUpgrade.AUTO_TURRET -> Icons.Filled.TrackChanges
                                BodyUpgrade.SPIKE_SAW -> Icons.Filled.Bolt
                            }
                            Surface(
                                color = if (selected) Color(body.colorInt).copy(alpha = 0.28f) else Color.White,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    width = if (selected) 3.dp else 1.5.dp,
                                    color = if (selected) Color(body.colorInt) else Color(0xFFAAAAAA)
                                ),
                                modifier = Modifier
                                    .width(102.dp)
                                    .clickable { onSelect(body) }
                                    .testTag("body_pick_${body.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(Color(body.colorInt)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(icon, contentDescription = body.label, tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                    Text(
                                        text = body.label,
                                        fontFamily = FredokaFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = Color(0xFF222222),
                                        textAlign = TextAlign.Center,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = body.desc,
                                        fontFamily = FredokaFont,
                                        fontSize = 9.sp,
                                        color = Color(0xFF555555),
                                        textAlign = TextAlign.Center,
                                        lineHeight = 11.sp,
                                        maxLines = 2
                                    )
                                    if (selected) {
                                        Text(
                                            text = "EQUIPPED",
                                            fontFamily = FredokaFont,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 8.sp,
                                            color = Color(0xFF1F8C4C)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = "FREE LV 60 COMPANION PET",
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = Color(0xFF1F6E43)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val petOptions: List<PetTankType?> = listOf(null) + LEVEL_60_FREE_PETS
                        for (pet in petOptions) {
                            val selected = pet == selectedLv60Pet
                            val badgeColor = if (pet == null) Color(0xFF78909C) else Color(pet.bodyColorHex)
                            val petIcon = when (pet) {
                                null -> Icons.Filled.RadioButtonUnchecked
                                PetTankType.SPARK_PUP -> Icons.Filled.Bolt
                                PetTankType.SHIELD_TORTOISE -> Icons.Filled.Shield
                                PetTankType.HEAL_FAIRY -> Icons.Filled.Favorite
                                else -> Icons.Filled.TrackChanges
                            }
                            Surface(
                                color = if (selected) badgeColor.copy(alpha = 0.28f) else Color.White,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    width = if (selected) 3.dp else 1.5.dp,
                                    color = if (selected) badgeColor else Color(0xFFAAAAAA)
                                ),
                                modifier = Modifier
                                    .width(116.dp)
                                    .clickable { onSelectLv60Pet(pet) }
                                    .testTag("lv60_pet_${pet?.id ?: "none"}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(badgeColor),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            petIcon,
                                            contentDescription = pet?.displayName ?: "No LV 60 pet",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = pet?.displayName ?: "None",
                                        fontFamily = FredokaFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = Color(0xFF222222),
                                        textAlign = TextAlign.Center,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = pet?.roleLabel ?: "OFF",
                                        fontFamily = FredokaFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 8.5.sp,
                                        color = Color(0xFF1F6E43),
                                        maxLines = 1
                                    )
                                    Text(
                                        text = pet?.abilitySummary ?: "Disable bonus pet",
                                        fontFamily = FredokaFont,
                                        fontSize = 9.sp,
                                        color = Color(0xFF555555),
                                        textAlign = TextAlign.Center,
                                        lineHeight = 11.sp,
                                        maxLines = 2
                                    )
                                    if (selected) {
                                        Text(
                                            text = "EQUIPPED",
                                            fontFamily = FredokaFont,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 8.sp,
                                            color = Color(0xFF1F8C4C)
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

@Composable
fun AchievementsDialog(
    unlocked: Set<String>,
    dailyKills: Int = 0,
    dailyGoal: Int = 5,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val dailyDone = dailyKills >= dailyGoal
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color(0xF5EFEFEF),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(3.dp, Color(0xFF4A4A4A)),
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth(0.88f)
                .fillMaxHeight(0.82f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF3E3E3E))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = Color(0xFFFFE869), modifier = Modifier.size(20.dp))
                        Text(
                            text = "ACHIEVEMENTS (${unlocked.size}/${AchievementDef.entries.size})",
                            fontFamily = TitanOneFont,
                            fontSize = 15.sp,
                            color = Color(0xFFFFE869)
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp).testTag("achievements_close")) {
                        Icon(Icons.Filled.Close, contentDescription = "Close achievements", tint = Color.White)
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        Surface(
                            color = if (dailyDone) Color(0xFFFFF8D6) else Color(0xFFE5F4FF),
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(2.dp, if (dailyDone) Color(0xFFE0A800) else Color(0xFF0085A8))
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (dailyDone) "★ DAILY CHALLENGE COMPLETE!" else "DAILY CHALLENGE",
                                        fontFamily = FredokaFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = if (dailyDone) Color(0xFF9C6D00) else Color(0xFF006D8C)
                                    )
                                    Text(
                                        text = "${dailyKills.coerceAtMost(dailyGoal)}/$dailyGoal KOs",
                                        fontFamily = FredokaFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = Color(0xFF222222)
                                    )
                                }
                                Spacer(modifier = Modifier.height(5.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(Color(0xFFCCCCCC))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth((dailyKills.toFloat() / dailyGoal).coerceIn(0f, 1f))
                                            .fillMaxHeight()
                                            .background(if (dailyDone) Color(0xFFFFD54F) else Color(0xFF00B2E1), RoundedCornerShape(50))
                                    )
                                }
                            }
                        }
                    }
                    items(AchievementDef.entries) { ach ->
                        val isDone = ach.name in unlocked
                        Surface(
                            color = if (isDone) Color(0xFFE3FCEF) else Color(0xFFE2E2E2),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.5.dp, if (isDone) Color(0xFF1F8C4C) else Color(0xFFAAAAAA))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(if (isDone) Color(0xFF43FF91) else Color(0xFFBDBDBD)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isDone) Icons.Filled.CheckCircle else Icons.Filled.Lock,
                                        contentDescription = null,
                                        tint = if (isDone) Color(0xFF1F8C4C) else Color(0xFF666666),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = ach.title,
                                        fontFamily = FredokaFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = Color(0xFF222222)
                                    )
                                    Text(
                                        text = ach.desc,
                                        fontFamily = FredokaFont,
                                        fontSize = 10.5.sp,
                                        color = Color(0xFF555555)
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
