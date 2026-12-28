package com.example.game.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.data.ChampionType
import com.example.game.data.GamePhase
import com.example.game.data.MatchResult
import com.example.game.model.HudSnapshot
import com.example.game.model.MinimapDotKind
import com.example.ui.theme.ArenaCardBorder
import com.example.ui.theme.ArenaCrimson
import com.example.ui.theme.ArenaDeepNavy
import com.example.ui.theme.ArenaEmerald
import com.example.ui.theme.ArenaGlass
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.StormMagenta
import com.example.ui.theme.StormViolet
import com.example.ui.theme.SunGold
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Composable
fun GameHudOverlay(
    hud: HudSnapshot,
    phase: GamePhase,
    champion: ChampionType,
    soundMuted: Boolean,
    lastResult: MatchResult?,
    onMoveInput: (Float, Float) -> Unit,
    onAimState: (Boolean, Float, Float) -> Unit,
    onFire: (Float?, Float?) -> Unit,
    onDash: () -> Unit,
    onUltimate: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onToggleMute: () -> Unit,
    onPlayAgain: () -> Unit,
    onReturnLobby: () -> Unit
) {
    val density = LocalDensity.current

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Storm danger vignette pulse when player is outside safe zone
        if (hud.playerInStorm && phase == GamePhase.PLAYING) {
            val inf = rememberInfiniteTransition(label = "stormVig")
            val pulse by inf.animateFloat(
                initialValue = 0.25f,
                targetValue = 0.58f,
                animationSpec = infiniteRepeatable(tween(450), RepeatMode.Reverse),
                label = "vigAlpha"
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.Transparent, StormMagenta.copy(alpha = pulse))
                        )
                    )
            )
        }

        // 2. World-space floating HP bars & damage/evolve numbers
        if (phase == GamePhase.PLAYING) {
            Box(modifier = Modifier.fillMaxSize()) {
                for (bar in hud.bars) {
                    val widthDp = if (bar.isBoss) 96.dp else if (bar.isMob) 46.dp else 64.dp
                    val xOff = with(density) { (bar.screenX - (widthDp.toPx() / 2f)).roundToInt() }
                    val yOff = with(density) { (bar.screenY - 22.dp.toPx()).roundToInt() }
                    Column(
                        modifier = Modifier.offset { IntOffset(xOff, yOff) },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (!bar.isMob && bar.label.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Surface(
                                    color = if (bar.isApex) SunGold else if (bar.isPlayer) ArenaEmerald else Color(0xCC0D1828),
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = if (bar.isApex) "★" else "${bar.level}",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (bar.isApex || bar.isPlayer) ArenaDeepNavy else TextPrimary,
                                        modifier = Modifier.padding(horizontal = 3.dp)
                                    )
                                }
                                Text(
                                    text = bar.label,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        shadow = Shadow(Color.Black, Offset(0f, 1.5f), 2f)
                                    )
                                )
                                if (bar.heldOrbs > 0) {
                                    Text(
                                        text = "◆${bar.heldOrbs}",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SunGold
                                    )
                                }
                            }
                        } else if (bar.isBoss) {
                            Text(
                                text = bar.label,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = StormMagenta
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(widthDp)
                                .height(if (bar.isBoss) 8.dp else 6.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xAA070E1A))
                                .border(0.75.dp, Color(0x88FFFFFF), RoundedCornerShape(4.dp))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(bar.hpFraction)
                                    .height(if (bar.isBoss) 8.dp else 6.dp)
                                    .background(
                                        when {
                                            bar.isPlayer -> ArenaEmerald
                                            bar.isBoss -> StormMagenta
                                            bar.isMob -> SunGold
                                            else -> ArenaCrimson
                                        }
                                    )
                            )
                            if (bar.shieldFraction > 0.01f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(bar.shieldFraction.coerceAtMost(1f))
                                        .height(if (bar.isBoss) 8.dp else 6.dp)
                                        .background(ElectricCyan.copy(alpha = 0.72f))
                                )
                            }
                        }
                    }
                }

                for (ft in hud.floatingTexts) {
                    val xOff = with(density) { (ft.screenX - 40.dp.toPx()).roundToInt() }
                    val yOff = with(density) { ft.screenY.roundToInt() }
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(xOff, yOff) }
                            .width(80.dp)
                            .alpha(ft.alpha),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = ft.text,
                            fontSize = if (ft.isLarge) 16.sp else 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(ft.argb),
                            style = MaterialTheme.typography.labelLarge.copy(
                                shadow = Shadow(Color.Black, Offset(0f, 2f), 3f)
                            )
                        )
                    }
                }
            }
        }

        // 3. Top Match Status Bar + Radar Minimap
        if (phase == GamePhase.PLAYING) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    // Left: Alive, KOs, Orbs, Level bar
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            HudBadge(Icons.Filled.Groups, "${hud.aliveCount}", ArenaEmerald)
                            HudBadge(Icons.Filled.Whatshot, "${hud.playerKos}", ArenaCrimson)
                            HudBadge(Icons.Filled.AutoAwesome, "${hud.playerHeldOrbs}", SunGold)
                        }
                        // Evolution progress strip
                        Surface(
                            color = ArenaGlass,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (hud.playerIsApex) SunGold else ArenaCardBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (hud.playerIsApex) "APEX" else "LV ${hud.playerLevel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hud.playerIsApex) SunGold else ElectricCyan
                                )
                                LinearProgressIndicator(
                                    progress = { hud.playerXpProgress },
                                    color = if (hud.playerIsApex) SunGold else ElectricCyan,
                                    trackColor = Color(0x44FFFFFF),
                                    modifier = Modifier
                                        .width(72.dp)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                )
                            }
                        }
                    }

                    // Right: Radar Minimap + Mute + Pause
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            RadarMinimap(hud = hud)
                            Surface(
                                color = if (hud.stormWarning) StormMagenta.copy(alpha = 0.85f) else ArenaGlass,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "${hud.stormPhaseLabel} • ${hud.matchTimeSeconds}s",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = onPause,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(ArenaGlass)
                                    .border(1.dp, ArenaCardBorder, CircleShape)
                                    .testTag("pause_button")
                            ) {
                                Icon(Icons.Filled.Pause, contentDescription = stringResource(R.string.pause_desc), tint = TextPrimary, modifier = Modifier.size(20.dp))
                            }
                            IconButton(
                                onClick = onToggleMute,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(ArenaGlass)
                                    .border(1.dp, ArenaCardBorder, CircleShape)
                                    .testTag("hud_mute_button")
                            ) {
                                Icon(
                                    imageVector = if (soundMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = stringResource(if (soundMuted) R.string.sound_off_desc else R.string.sound_on_desc),
                                    tint = if (soundMuted) TextSecondary else TextPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // Kill feed pills
                Column(
                    modifier = Modifier.padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    for (entry in hud.killFeed.take(2)) {
                        Surface(
                            color = if (entry.isPlayerInvolved) Color(0xCCFF9800) else Color(0x990D1828),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "${entry.killer} KO ${entry.victim}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (entry.isPlayerInvolved) ArenaDeepNavy else TextPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // Center-top dynamic alert banners (Stealth / Goal Banking / Boss / Evolution)
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = 86.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AnimatedVisibility(visible = hud.bossAlertTimer > 0f, enter = fadeIn() + scaleIn(), exit = fadeOut()) {
                    Surface(
                        color = StormMagenta,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.5.dp, Color.White)
                    ) {
                        Text(
                            text = stringResource(R.string.boss_alert),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
                AnimatedVisibility(visible = hud.comboBannerTimer > 0f, enter = fadeIn() + scaleIn(), exit = fadeOut()) {
                    Surface(
                        color = Color(0xEEFF6D00),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(2.dp, Color(0xFFFFF59D))
                    ) {
                        Text(
                            text = hud.comboBannerText,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                }
                AnimatedVisibility(visible = hud.evolveBannerTimer > 0f, enter = fadeIn() + scaleIn(), exit = fadeOut()) {
                    Surface(
                        color = SunGold,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(2.dp, Color.White)
                    ) {
                        Text(
                            text = stringResource(R.string.evolve_banner),
                            style = MaterialTheme.typography.titleLarge,
                            color = ArenaDeepNavy,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                }
                AnimatedVisibility(visible = hud.playerStealthed, enter = fadeIn(), exit = fadeOut()) {
                    Surface(
                        color = Color(0xCC123A24),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, ArenaEmerald)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.VisibilityOff, contentDescription = null, tint = ArenaEmerald, modifier = Modifier.size(14.dp))
                            Text(stringResource(R.string.stealth_badge), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ArenaEmerald)
                        }
                    }
                }
                if (hud.bankingProgress > 0.02f) {
                    Surface(
                        color = Color(0xDD1A263C),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.5.dp, SunGold)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(stringResource(R.string.goal_banking), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = SunGold)
                            Spacer(modifier = Modifier.height(3.dp))
                            LinearProgressIndicator(
                                progress = { hud.bankingProgress },
                                color = SunGold,
                                trackColor = Color(0x44FFFFFF),
                                modifier = Modifier
                                    .width(96.dp)
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                        }
                    }
                }
            }

            // 4. Bottom Dual-Stick Arcade Touch Controls!
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                MoveJoystick(onMove = onMoveInput)

                // Right action cluster: Dash, Ultimate, and big Aim/Fire stick
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AbilityButton(
                            label = stringResource(R.string.ult_label),
                            icon = Icons.Filled.AutoAwesome,
                            accentColor = SunGold,
                            cooldownFraction = hud.ultCooldownFraction,
                            buttonSizeDp = 62,
                            testTag = "ultimate_button",
                            onClick = onUltimate
                        )
                        AbilityButton(
                            label = stringResource(R.string.dash_label),
                            icon = Icons.Filled.Bolt,
                            accentColor = ElectricCyan,
                            cooldownFraction = hud.dashCooldownFraction,
                            buttonSizeDp = 58,
                            testTag = "dash_button",
                            onClick = onDash
                        )
                    }
                    AttackJoystick(
                        accentColor = champion.primaryColor,
                        onAimState = onAimState,
                        onFire = onFire
                    )
                }
            }
        }

        // 5. Pause Overlay
        if (phase == GamePhase.PAUSED) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xAA07101E)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = Color(0xF0152338),
                    shape = RoundedCornerShape(28.dp),
                    border = BorderStroke(1.5.dp, ArenaCardBorder),
                    modifier = Modifier
                        .padding(24.dp)
                        .widthIn(max = 320.dp)
                        .fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("PAUSED", style = MaterialTheme.typography.displayMedium, color = SunGold)
                        Button(
                            onClick = onResume,
                            colors = ButtonDefaults.buttonColors(containerColor = ArenaEmerald, contentColor = ArenaDeepNavy),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("resume_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.resume_action), style = MaterialTheme.typography.titleLarge)
                        }
                        OutlinedButton(
                            onClick = onReturnLobby,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, ArenaCardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("quit_match_button")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = null, tint = TextPrimary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.quit_match), style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                        }
                    }
                }
            }
        }

        // 6. Victory / Eliminated Result Sheet
        if (phase == GamePhase.GAME_OVER && lastResult != null) {
            ResultOverlay(
                result = lastResult,
                onPlayAgain = onPlayAgain,
                onReturnLobby = onReturnLobby
            )
        }
    }
}

@Composable
private fun HudBadge(icon: androidx.compose.ui.graphics.vector.ImageVector, value: String, tint: Color) {
    Surface(
        color = ArenaGlass,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
            Text(value, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
        }
    }
}

@Composable
private fun RadarMinimap(hud: HudSnapshot) {
    Box(
        modifier = Modifier
            .size(78.dp)
            .clip(CircleShape)
            .background(Color(0xBB0D1D2E))
            .border(1.5.dp, Color(0x88FFFFFF), CircleShape)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            val cx = size.width / 2f
            val cy = size.height / 2f

            // Meadow disc
            drawCircle(color = Color(0xFF1F5A38), radius = r * 0.94f, center = Offset(cx, cy))
            // Central lagoon
            drawCircle(color = Color(0xFF1689B0), radius = r * 0.16f, center = Offset(cx, cy))
            // Storm safe ring
            drawCircle(
                color = StormViolet,
                radius = r * hud.stormRadiusNorm * 0.94f,
                center = Offset(cx, cy),
                style = Stroke(width = 2.5f)
            )

            for (dot in hud.minimapDots) {
                val px = cx + dot.normX * (r * 0.88f)
                val py = cy + dot.normZ * (r * 0.88f)
                when (dot.kind) {
                    MinimapDotKind.GOAL -> drawCircle(SunGold, radius = 4f, center = Offset(px, py), style = Stroke(width = 1.8f))
                    MinimapDotKind.BERRY -> drawCircle(ArenaEmerald, radius = 2.2f, center = Offset(px, py))
                    MinimapDotKind.BOSS -> drawCircle(StormMagenta, radius = 5.2f, center = Offset(px, py))
                    MinimapDotKind.ENEMY -> drawCircle(ArenaCrimson, radius = 3.2f, center = Offset(px, py))
                    MinimapDotKind.PLAYER -> drawCircle(Color.White, radius = 4.2f, center = Offset(px, py))
                }
            }
        }
    }
}

@Composable
private fun MoveJoystick(onMove: (Float, Float) -> Unit) {
    val maxRadiusPx = with(LocalDensity.current) { 42.dp.toPx() }
    var knobX by remember { mutableStateOf(0f) }
    var knobY by remember { mutableStateOf(0f) }

    Box(
        modifier = Modifier
            .size(126.dp)
            .clip(CircleShape)
            .background(Color(0x550E1C2E))
            .border(2.dp, Color(0x66FFFFFF), CircleShape)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val down = awaitPointerEvent().changes.firstOrNull { it.pressed } ?: continue
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val pointerId = down.id
                        fun updateFrom(pos: Offset) {
                            var nx = pos.x - center.x
                            var ny = pos.y - center.y
                            val dist = sqrt(nx * nx + ny * ny)
                            if (dist > maxRadiusPx) {
                                nx = (nx / dist) * maxRadiusPx
                                ny = (ny / dist) * maxRadiusPx
                            }
                            knobX = nx
                            knobY = ny
                            onMove(nx / maxRadiusPx, ny / maxRadiusPx)
                        }
                        updateFrom(down.position)
                        down.consume()
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            updateFrom(change.position)
                            change.consume()
                        }
                        knobX = 0f; knobY = 0f
                        onMove(0f, 0f)
                    }
                }
            }
            .testTag("move_joystick"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(knobX.roundToInt(), knobY.roundToInt()) }
                .size(54.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0xEEFFFFFF), Color(0xAA9FB6D4))))
                .border(2.dp, Color.White, CircleShape)
        )
    }
}

@Composable
private fun AttackJoystick(
    accentColor: Color,
    onAimState: (Boolean, Float, Float) -> Unit,
    onFire: (Float?, Float?) -> Unit
) {
    val maxRadiusPx = with(LocalDensity.current) { 34.dp.toPx() }
    var knobX by remember { mutableStateOf(0f) }
    var knobY by remember { mutableStateOf(0f) }

    Box(
        modifier = Modifier
            .size(104.dp)
            .clip(CircleShape)
            .background(accentColor.copy(alpha = 0.25f))
            .border(2.5.dp, accentColor, CircleShape)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val down = awaitPointerEvent().changes.firstOrNull { it.pressed } ?: continue
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val pointerId = down.id
                        var dragged = false
                        down.consume()
                        onAimState(true, 0f, 0f)
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            var nx = change.position.x - center.x
                            var ny = change.position.y - center.y
                            val dist = sqrt(nx * nx + ny * ny)
                            if (dist > 14f) dragged = true
                            if (dist > maxRadiusPx) {
                                nx = (nx / dist) * maxRadiusPx
                                ny = (ny / dist) * maxRadiusPx
                            }
                            knobX = nx
                            knobY = ny
                            onAimState(dragged, nx / maxRadiusPx, ny / maxRadiusPx)
                            change.consume()
                        }
                        val mag = sqrt(knobX * knobX + knobY * knobY)
                        if (dragged && mag > 12f) {
                            onFire(knobX / mag, knobY / mag)
                        } else {
                            onFire(null, null)
                        }
                        knobX = 0f; knobY = 0f
                        onAimState(false, 0f, 0f)
                    }
                }
            }
            .testTag("attack_button"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(knobX.roundToInt(), knobY.roundToInt()) }
                .size(58.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(accentColor, accentColor.copy(alpha = 0.72f))))
                .border(2.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.LocalFireDepartment,
                contentDescription = stringResource(R.string.fire_label),
                tint = ArenaDeepNavy,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}

@Composable
private fun AbilityButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: Color,
    cooldownFraction: Float,
    buttonSizeDp: Int,
    testTag: String,
    onClick: () -> Unit
) {
    val isReady = cooldownFraction <= 0.01f
    Box(
        modifier = Modifier
            .size(buttonSizeDp.dp)
            .clip(CircleShape)
            .background(if (isReady) accentColor.copy(alpha = 0.88f) else Color(0xAA0F1C2E))
            .clickable(enabled = isReady, onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = if (isReady) Color.White else Color(0x44FFFFFF),
                style = Stroke(width = 4f)
            )
            if (!isReady) {
                drawArc(
                    color = accentColor,
                    startAngle = -90f,
                    sweepAngle = 360f * (1f - cooldownFraction),
                    useCenter = false,
                    style = Stroke(width = 6f, cap = StrokeCap.Round),
                    size = Size(size.width, size.height)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isReady) ArenaDeepNavy else TextSecondary,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                color = if (isReady) ArenaDeepNavy else TextSecondary
            )
        }
    }
}

@Composable
private fun ResultOverlay(
    result: MatchResult,
    onPlayAgain: () -> Unit,
    onReturnLobby: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xBB060E1C)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color(0xF2152338),
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(2.dp, if (result.isVictory) SunGold else ArenaCrimson),
            modifier = Modifier
                .padding(20.dp)
                .widthIn(max = 360.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(if (result.isVictory) R.string.victory_title else R.string.defeat_title),
                    style = MaterialTheme.typography.displayMedium,
                    color = if (result.isVictory) SunGold else ArenaCrimson
                )
                Text(
                    text = "RANK #${result.placement} / ${result.totalPlayers}",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(14.dp))

                // Champion Portrait Badge
                Box(
                    modifier = Modifier
                        .size(86.dp)
                        .clip(CircleShape)
                        .border(3.dp, result.champion.primaryColor, CircleShape)
                ) {
                    Image(
                        painter = painterResource(id = result.champion.portraitRes),
                        contentDescription = result.champion.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Trophy delta pill
                Surface(
                    color = if (result.trophyDelta >= 0) ArenaEmerald.copy(alpha = 0.2f) else ArenaCrimson.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, if (result.trophyDelta >= 0) ArenaEmerald else ArenaCrimson)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = SunGold, modifier = Modifier.size(18.dp))
                        val sign = if (result.trophyDelta >= 0) "+" else ""
                        Text("$sign${result.trophyDelta} TROPHIES", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ResultStat("KOs", "${result.kos}")
                    ResultStat("LEVEL", if (result.finalLevel >= 4) "APEX" else "${result.finalLevel}")
                    ResultStat("BANKED", "${result.orbsBanked}")
                    ResultStat("TIME", "${result.survivalSeconds}s")
                }

                Spacer(modifier = Modifier.height(18.dp))

                Button(
                    onClick = onPlayAgain,
                    colors = ButtonDefaults.buttonColors(containerColor = SunGold, contentColor = ArenaDeepNavy),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("play_again_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.play_again), style = MaterialTheme.typography.titleLarge)
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onReturnLobby,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, ArenaCardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("return_lobby_button")
                ) {
                    Text(stringResource(R.string.return_lobby), style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                }
            }
        }
    }
}

@Composable
private fun ResultStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
    }
}
