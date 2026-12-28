package com.example.game.diepio

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Hexagon
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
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
fun SandboxQuickSwitcher(
    currentTank: TankClass,
    fillColor: Int,
    strokeColor: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onOpenGallery: () -> Unit,
    modifier: Modifier = Modifier
) {
    val playable = remember { TankClass.entries.toList() }
    val idx = (playable.indexOf(currentTank).coerceAtLeast(0)) + 1
    val total = playable.size

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Surface(
            color = Color(0xCC3B3B3B),
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(1.5.dp, Color(0xFF262626)),
            modifier = Modifier
                .size(width = 30.dp, height = 34.dp)
                .clickable(onClick = onPrev)
                .testTag("sandbox_prev_tank")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Previous tank",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Surface(
            color = Color(0xE6FFE869),
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(1.5.dp, Color(0xFF9E7B13)),
            modifier = Modifier
                .height(34.dp)
                .clickable(onClick = onOpenGallery)
                .testTag("sandbox_open_gallery")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Canvas(modifier = Modifier.size(20.dp)) {
                    drawIntoCanvas { c ->
                        drawTankPreviewOnCompose(
                            canvas = c.nativeCanvas,
                            cx = size.width * 0.45f,
                            cy = size.height * 0.5f,
                            radius = size.minDimension * 0.28f,
                            tankClass = currentTank,
                            angleDeg = -20f,
                            tankColor = fillColor,
                            strokeColor = strokeColor
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Filled.GridView,
                    contentDescription = null,
                    tint = Color(0xFF222222),
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "$idx/$total",
                    fontFamily = FredokaFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = Color(0xFF222222),
                    maxLines = 1
                )
            }
        }

        Surface(
            color = Color(0xCC3B3B3B),
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(1.5.dp, Color(0xFF262626)),
            modifier = Modifier
                .size(width = 30.dp, height = 34.dp)
                .clickable(onClick = onNext)
                .testTag("sandbox_next_tank")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Next tank",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun SandboxActionStrip(
    godMode: Boolean,
    isCelestial: Boolean,
    showStats: Boolean,
    dummyCount: Int,
    onToggleGodMode: () -> Unit,
    onToggleCelestial: () -> Unit,
    onRollMods: () -> Unit,
    onToggleStats: () -> Unit,
    onMaxStats: () -> Unit,
    onResetStats: () -> Unit,
    onSpawnBot: () -> Unit,
    onSpawnAlpha: () -> Unit,
    onSpawnBoss: () -> Unit,
    onSelfDestruct: () -> Unit,
    onClearBots: () -> Unit,
    onOpenCustomize: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SandboxMiniChip(
                label = "CUSTOM",
                icon = Icons.Filled.Tune,
                active = true,
                activeColor = Color(0xFFFFE869),
                testTag = "sandbox_open_custom",
                onClick = onOpenCustomize
            )
            SandboxMiniChip(
                label = "MODS",
                icon = Icons.Filled.AutoAwesome,
                active = true,
                activeColor = Color(0xFFFF4D94),
                testTag = "sandbox_roll_mods",
                onClick = onRollMods
            )
            SandboxMiniChip(
                label = if (isCelestial) "LV60★" else "LV60",
                icon = Icons.Filled.Star,
                active = isCelestial,
                activeColor = Color(0xFFFFE869),
                testTag = "sandbox_celestial_toggle",
                onClick = onToggleCelestial
            )
            SandboxMiniChip(
                label = if (godMode) "GOD" else "MORTAL",
                icon = Icons.Filled.Shield,
                active = godMode,
                activeColor = Color(0xFF43FF91),
                testTag = "sandbox_god_toggle",
                onClick = onToggleGodMode
            )
            SandboxMiniChip(
                label = "STATS",
                icon = Icons.Filled.Tune,
                active = showStats,
                activeColor = Color(0xFF6CF0EC),
                testTag = "sandbox_stats_toggle",
                onClick = onToggleStats
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SandboxMiniChip(
                label = "MAX",
                icon = Icons.Filled.Upgrade,
                active = false,
                activeColor = Color(0xFFFFE869),
                testTag = "sandbox_max_stats",
                onClick = onMaxStats
            )
            SandboxMiniChip(
                label = "RST",
                icon = Icons.Filled.RestartAlt,
                active = false,
                activeColor = Color(0xFFEEB690),
                testTag = "sandbox_reset_stats",
                onClick = onResetStats
            )
            SandboxMiniChip(
                label = "O",
                icon = Icons.Filled.Close,
                active = false,
                activeColor = Color(0xFFF14E54),
                testTag = "sandbox_self_destruct",
                onClick = onSelfDestruct
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SandboxMiniChip(
                label = "+BOT",
                icon = Icons.Filled.PersonAdd,
                active = false,
                activeColor = Color(0xFFF14E54),
                testTag = "sandbox_spawn_bot",
                onClick = onSpawnBot
            )
            SandboxMiniChip(
                label = "+BOSS",
                icon = Icons.Filled.Warning,
                active = false,
                activeColor = Color(0xFFC0C0C0),
                testTag = "sandbox_spawn_boss",
                onClick = onSpawnBoss
            )
            SandboxMiniChip(
                label = "+α",
                icon = Icons.Filled.Hexagon,
                active = false,
                activeColor = Color(0xFF768DFC),
                testTag = "sandbox_spawn_alpha",
                onClick = onSpawnAlpha
            )
            if (dummyCount > 0) {
                SandboxMiniChip(
                    label = "CLR",
                    icon = Icons.Filled.DeleteSweep,
                    active = true,
                    activeColor = Color(0xFFFF6E72),
                    testTag = "sandbox_clear_bots",
                    onClick = onClearBots
                )
            }
        }
    }
}

@Composable
private fun SandboxMiniChip(
    label: String,
    icon: ImageVector,
    active: Boolean,
    activeColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = if (active) activeColor else Color(0xCC3C3C3C),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.5.dp, Color(0xFF262626)),
        modifier = Modifier
            .height(28.dp)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) Color(0xFF222222) else Color.White,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = label,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FredokaFont,
                color = if (active) Color(0xFF222222) else Color.White
            )
        }
    }
}

@Composable
fun SandboxTankGallery(
    currentTank: TankClass,
    fillColor: Int,
    strokeColor: Int,
    onSelectTank: (TankClass) -> Unit,
    onSelectColor: (TeamColor) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val grouped = remember {
        listOf(
            "LEVEL 1 STARTER" to TankClass.entries.filter { it.tier == 1 },
            "LEVEL 15 CORE CLASSES" to TankClass.entries.filter { it.tier == 15 },
            "LEVEL 30 SPECIALIZATIONS" to TankClass.entries.filter { it.tier == 30 },
            "LEVEL 45 MASTER CLASSES" to TankClass.entries.filter { it.tier == 45 },
            "LEVEL 60 APEX EVOLUTIONS" to TankClass.entries.filter { it.tier == 60 }
        )
    }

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
                .widthIn(max = 680.dp)
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.88f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val playableCount = TankClass.entries.size
                        Text(
                            text = "ALL TANKS ($playableCount)",
                            fontFamily = TitanOneFont,
                            fontSize = 18.sp,
                            color = Color(0xFFFFE869)
                        )
                        // Live color swatches to inspect all tanks in any team color!
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            for (team in TeamColor.entries) {
                                val selected = fillColor == team.fillColor
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(Color(team.fillColor))
                                        .border(
                                            width = if (selected) 2.5.dp else 1.5.dp,
                                            color = if (selected) Color.White else Color(team.strokeColor),
                                            shape = CircleShape
                                        )
                                        .clickable { onSelectColor(team) }
                                        .testTag("gallery_color_${team.name.lowercase()}")
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("sandbox_gallery_close")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close tank gallery",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Tank Grid grouped by Tier
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 104.dp),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    for ((header, list) in grouped) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                text = header,
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = Color(0xFF555555),
                                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                            )
                        }
                        items(list, key = { it.name }) { cls ->
                            val isSelected = cls == currentTank
                            SandboxTankCard(
                                tankClass = cls,
                                isSelected = isSelected,
                                fillColor = fillColor,
                                strokeColor = strokeColor,
                                onClick = {
                                    onSelectTank(cls)
                                    onDismiss()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SandboxTankCard(
    tankClass: TankClass,
    isSelected: Boolean,
    fillColor: Int,
    strokeColor: Int,
    onClick: () -> Unit
) {
    val lineageAccent = Color(tankClass.lineage.accentHex)
    val badgeText = when {
        tankClass.lineage.isOriginal && tankClass.tier == 60 -> "★ ${tankClass.lineage.label.uppercase()}"
        tankClass.lineage.isOriginal -> "NEW · ${tankClass.lineage.label.uppercase()}"
        tankClass.tier == 60 -> "LV 60 APEX"
        else -> tankClass.roleTag
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(tankClass.cardColor))
            .border(
                width = if (isSelected) 3.5.dp else 2.2.dp,
                color = if (isSelected) Color.White else lineageAccent,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(4.dp)
            .testTag("sandbox_tank_${tankClass.name.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = if (isSelected) "★ ACTIVE" else badgeText,
            fontSize = 7.5.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FredokaFont,
            color = Color(0xFF1A1A1A),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Canvas(modifier = Modifier.size(46.dp)) {
            drawIntoCanvas { c ->
                drawTankPreviewOnCompose(
                    canvas = c.nativeCanvas,
                    cx = size.width * 0.48f,
                    cy = size.height * 0.50f,
                    radius = size.minDimension * 0.24f,
                    tankClass = tankClass,
                    angleDeg = -20f,
                    tankColor = fillColor,
                    strokeColor = strokeColor
                )
            }
        }
        Text(
            text = tankClass.displayName,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FredokaFont,
            color = Color(0xFF1E1E1E),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}
