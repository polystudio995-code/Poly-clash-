package com.example.game.diepio

import android.graphics.Paint
import android.graphics.Path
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Shield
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
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.FredokaFont
import com.example.ui.theme.TitanOneFont
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ==================== 1. ROGUELIKE 1-OF-3 MODIFIER CARD PICKER ====================

@Composable
fun ModifierPickDialog(
    choices: List<AmmoModifier>,
    equipped: Map<AmmoModifier, Int>,
    onPick: (AmmoModifier) -> Unit
) {
    if (choices.isEmpty()) return
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color(0xF51A1F2E),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(3.dp, Color(0xFFFFD54F)),
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth(0.92f)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color(0xFFFFD54F), modifier = Modifier.size(20.dp))
                    Text(
                        text = "CHOOSE AN AMMO MODIFIER",
                        fontFamily = TitanOneFont,
                        fontSize = 17.sp,
                        color = Color(0xFFFFD54F)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    for (mod in choices) {
                        val stack = equipped[mod] ?: 0
                        val icon = when (mod) {
                            AmmoModifier.RICOCHET -> Icons.Filled.Replay
                            AmmoModifier.CHAIN_LIGHTNING -> Icons.Filled.ElectricBolt
                            AmmoModifier.PIERCING_LASER -> Icons.Filled.FlashOn
                            AmmoModifier.SPLIT_SHOT -> Icons.Filled.CallSplit
                            AmmoModifier.VAMPIRIC_HULL -> Icons.Filled.Favorite
                            AmmoModifier.FROST_ROUNDS -> Icons.Filled.AcUnit
                            AmmoModifier.CRIT_OVERLOAD -> Icons.Filled.Bolt
                        }
                        Surface(
                            color = Color(0xFF252D42),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(2.5.dp, Color(mod.colorInt)),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onPick(mod) }
                                .testTag("mod_card_${mod.name.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(Color(mod.colorInt)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(icon, contentDescription = mod.title, tint = Color(0xFF141824), modifier = Modifier.size(24.dp))
                                }
                                Text(
                                    text = mod.title,
                                    fontFamily = FredokaFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = Color.White,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = mod.desc,
                                    fontFamily = FredokaFont,
                                    fontSize = 10.sp,
                                    color = Color(0xFFC8D2E8),
                                    textAlign = TextAlign.Center,
                                    lineHeight = 12.sp,
                                    minLines = 2
                                )
                                Surface(
                                    color = Color(mod.colorInt).copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = if (stack > 0) "LVL ${stack + 1}" else mod.shortTag,
                                        fontFamily = FredokaFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp,
                                        color = Color(mod.colorInt),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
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

// ==================== 2. MODULAR TANK GARAGE ====================

@Composable
fun GarageDialog(
    scrap: Int,
    equippedChassis: GarageChassis,
    equippedTurret: GarageTurret,
    equippedGadget: GarageGadget,
    unlockedParts: Set<String>,
    onSelectChassis: (GarageChassis) -> Unit,
    onSelectTurret: (GarageTurret) -> Unit,
    onSelectGadget: (GarageGadget) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    var tab by remember { mutableIntStateOf(0) }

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
                .widthIn(max = 620.dp)
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.84f)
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
                        .background(Color(0xFF363C4A))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Build, contentDescription = null, tint = Color(0xFFFFD54F), modifier = Modifier.size(18.dp))
                        Text("TANK GARAGE", fontFamily = TitanOneFont, fontSize = 16.sp, color = Color(0xFFFFD54F))
                        Surface(color = Color(0xFF232833), shape = RoundedCornerShape(50)) {
                            Text(
                                text = "⚙ $scrap SCRAP",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = Color(0xFF43FF91),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp).testTag("garage_close")) {
                        Icon(Icons.Filled.Close, contentDescription = "Close garage", tint = Color.White)
                    }
                }

                // Category tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFE0E0E0))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("CHASSIS", "TURRET", "GADGET").forEachIndexed { idx, label ->
                        val active = tab == idx
                        Surface(
                            color = if (active) Color(0xFF00B2E1) else Color(0xFFBBBBBB),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .height(30.dp)
                                .clickable { tab = idx }
                                .testTag("garage_tab_${label.lowercase()}")
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    fontFamily = FredokaFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = if (active) Color.White else Color(0xFF222222)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .horizontalScroll(rememberScrollState())
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    when (tab) {
                        0 -> for (ch in GarageChassis.entries) {
                            val unlocked = ch.cost == 0 || "C_${ch.name}" in unlockedParts
                            GaragePartCard(
                                title = ch.label,
                                desc = ch.desc,
                                cost = ch.cost,
                                colorInt = ch.colorInt,
                                unlocked = unlocked,
                                equipped = ch == equippedChassis,
                                canAfford = scrap >= ch.cost,
                                testTag = "garage_chassis_${ch.name.lowercase()}",
                                onClick = { onSelectChassis(ch) }
                            )
                        }
                        1 -> for (tur in GarageTurret.entries) {
                            val unlocked = tur.cost == 0 || "T_${tur.name}" in unlockedParts
                            GaragePartCard(
                                title = tur.label,
                                desc = tur.desc,
                                cost = tur.cost,
                                colorInt = tur.colorInt,
                                unlocked = unlocked,
                                equipped = tur == equippedTurret,
                                canAfford = scrap >= tur.cost,
                                testTag = "garage_turret_${tur.name.lowercase()}",
                                onClick = { onSelectTurret(tur) }
                            )
                        }
                        else -> for (gad in GarageGadget.entries) {
                            val unlocked = gad.cost == 0 || "G_${gad.name}" in unlockedParts
                            GaragePartCard(
                                title = gad.label,
                                desc = gad.desc,
                                cost = gad.cost,
                                colorInt = gad.colorInt,
                                unlocked = unlocked,
                                equipped = gad == equippedGadget,
                                canAfford = scrap >= gad.cost,
                                testTag = "garage_gadget_${gad.name.lowercase()}",
                                onClick = { onSelectGadget(gad) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GaragePartCard(
    title: String,
    desc: String,
    cost: Int,
    colorInt: Int,
    unlocked: Boolean,
    equipped: Boolean,
    canAfford: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = if (equipped) Color(colorInt).copy(alpha = 0.24f) else Color.White,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = if (equipped) 3.dp else 1.5.dp,
            color = if (equipped) Color(colorInt) else Color(0xFF999999)
        ),
        modifier = Modifier
            .width(128.dp)
            .fillMaxHeight(0.92f)
            .clickable(enabled = unlocked || canAfford, onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(colorInt)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when {
                        equipped -> Icons.Filled.Check
                        unlocked -> Icons.Filled.Shield
                        else -> Icons.Filled.Lock
                    },
                    contentDescription = title,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = title,
                    fontFamily = FredokaFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = Color(0xFF222222),
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = desc,
                    fontFamily = FredokaFont,
                    fontSize = 9.5.sp,
                    color = Color(0xFF555555),
                    textAlign = TextAlign.Center,
                    lineHeight = 12.sp
                )
            }
            Surface(
                color = when {
                    equipped -> Color(0xFF1F8C4C)
                    unlocked -> Color(0xFF00B2E1)
                    canAfford -> Color(0xFFFF9F1C)
                    else -> Color(0xFFAAAAAA)
                },
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = when {
                        equipped -> "EQUIPPED"
                        unlocked -> "EQUIP"
                        else -> "⚙ $cost"
                    },
                    fontFamily = FredokaFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
        }
    }
}

// ==================== 3. RANKED LEAGUES & CLAN WARS ====================

@Composable
fun LeagueClanDialog(
    trophies: Int,
    selectedClan: ClanId,
    clanPoints: Map<ClanId, Int>,
    onSelectClan: (ClanId) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val currentTier = LeagueTier.forTrophies(trophies)
    val nextTier = LeagueTier.entries.firstOrNull { it.minTrophies > trophies }
    val tierProgress = if (nextTier == null) 1f else {
        ((trophies - currentTier.minTrophies).toFloat() / (nextTier.minTrophies - currentTier.minTrophies).coerceAtLeast(1)).coerceIn(0f, 1f)
    }
    val sortedClans = ClanId.entries.sortedByDescending { clanPoints[it] ?: 0 }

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
                .fillMaxHeight(0.86f)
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
                        .background(Color(0xFF363C4A))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = Color(currentTier.colorInt), modifier = Modifier.size(20.dp))
                        Text("RANKED & CLAN WARS", fontFamily = TitanOneFont, fontSize = 15.sp, color = Color.White)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp).testTag("league_close")) {
                        Icon(Icons.Filled.Close, contentDescription = "Close league", tint = Color.White)
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(2.dp, Color(currentTier.colorInt))
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${currentTier.label.uppercase()} LEAGUE",
                                        fontFamily = TitanOneFont,
                                        fontSize = 16.sp,
                                        color = Color(currentTier.colorInt)
                                    )
                                    Text(
                                        text = "🏆 $trophies" + (nextTier?.let { " / ${it.minTrophies}" } ?: " MAX"),
                                        fontFamily = FredokaFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = Color(0xFF222222)
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(Color(0xFFDDDDDD))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(tierProgress.coerceAtLeast(0.04f))
                                            .fillMaxHeight()
                                            .background(Color(currentTier.colorInt), RoundedCornerShape(50))
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    for (tier in LeagueTier.entries) {
                                        Text(
                                            text = tier.label.take(3).uppercase(),
                                            fontSize = 9.sp,
                                            fontFamily = FredokaFont,
                                            fontWeight = if (tier == currentTier) FontWeight.Bold else FontWeight.Normal,
                                            color = if (tier == currentTier) Color(tier.colorInt) else Color(0xFF777777)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "CLAN TERRITORY WAR (LOCAL SEASON)",
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = Color(0xFF555555)
                        )
                    }

                    items(sortedClans) { clan ->
                        val isMine = clan == selectedClan
                        val pts = clanPoints[clan] ?: 0
                        Surface(
                            color = if (isMine) Color(clan.colorInt).copy(alpha = 0.16f) else Color.White,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(if (isMine) 2.5.dp else 1.5.dp, if (isMine) Color(clan.colorInt) else Color(0xFFBBBBBB)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectClan(clan) }
                                .testTag("clan_pick_${clan.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(Color(clan.colorInt)))
                                    Text(
                                        text = "${clan.tag} ${clan.label}",
                                        fontFamily = FredokaFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp,
                                        color = Color(0xFF222222)
                                    )
                                    if (isMine) {
                                        Text(
                                            text = "JOINED",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FredokaFont,
                                            color = Color(clan.colorInt)
                                        )
                                    }
                                }
                                Text(
                                    text = "%,d PTS".format(pts),
                                    fontFamily = FredokaFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = Color(0xFF333333)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==================== 4. LIVE 3-SECOND SLOW-MO KILL-CAM REPLAY ====================

@Composable
fun KillCamCanvas(
    frames: List<ReplayFrame>,
    modifier: Modifier = Modifier
) {
    if (frames.isEmpty()) return
    var frameIndex by remember(frames) { mutableIntStateOf(0) }
    LaunchedEffect(frames) {
        while (true) {
            delay(100L) // Recorded at 20Hz -> 100ms step = 0.5x dramatic slow-mo!
            frameIndex = (frameIndex + 1) % frames.size
        }
    }
    val frame = frames[frameIndex.coerceIn(0, frames.lastIndex)]
    val fillPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    val strokePaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.5f } }
    val path = remember { Path() }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFFCDCDCD))
            .border(2.dp, Color(0xFFF14E54), RoundedCornerShape(8.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val scale = (size.minDimension / 540f).coerceAtLeast(0.18f)
            drawIntoCanvas { c ->
                val nc = c.nativeCanvas
                nc.save()
                nc.translate(size.width * 0.5f, size.height * 0.5f)
                nc.scale(scale, scale)
                nc.translate(-frame.camX, -frame.camY)

                for (b in frame.bullets) {
                    fillPaint.color = b.colorInt
                    nc.drawCircle(b.x, b.y, b.radius, fillPaint)
                }
                for (e in frame.entities) {
                    if (e.isShape && e.sides >= 3) {
                        path.reset()
                        for (i in 0 until e.sides) {
                            val a = e.angleRad + (2.0 * PI * i / e.sides).toFloat()
                            val px = e.x + cos(a) * e.radius
                            val py = e.y + sin(a) * e.radius
                            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                        }
                        path.close()
                        fillPaint.color = e.colorInt; nc.drawPath(path, fillPaint)
                        strokePaint.color = e.strokeInt; nc.drawPath(path, strokePaint)
                    } else {
                        fillPaint.color = e.colorInt
                        nc.drawCircle(e.x, e.y, e.radius, fillPaint)
                        strokePaint.color = if (e.isPlayer) 0xFFFFFFFF.toInt() else e.strokeInt
                        nc.drawCircle(e.x, e.y, e.radius, strokePaint)
                    }
                }
                nc.restore()
            }
        }
        Surface(
            color = Color(0xCCF14E54),
            shape = RoundedCornerShape(4.dp),
            modifier = Modifier.align(Alignment.TopStart).padding(5.dp)
        ) {
            Text(
                text = "● KILL-CAM 0.5×",
                fontFamily = FredokaFont,
                fontWeight = FontWeight.Bold,
                fontSize = 8.5.sp,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
            )
        }
    }
}
