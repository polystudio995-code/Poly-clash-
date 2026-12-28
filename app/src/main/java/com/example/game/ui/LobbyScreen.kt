package com.example.game.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.data.ChampionType
import com.example.game.data.PlayerRecords
import com.example.ui.theme.ArenaCardBorder
import com.example.ui.theme.ArenaDeepNavy
import com.example.ui.theme.ArenaEmerald
import com.example.ui.theme.ArenaGlass
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.SunAmber
import com.example.ui.theme.SunGold
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun LobbyScreen(
    records: PlayerRecords,
    onSelectChampion: (ChampionType) -> Unit,
    onPlayClick: () -> Unit,
    onToggleMute: () -> Unit,
    onHeroTap: () -> Unit = {}
) {
    val selected = records.selectedChampion

    Box(modifier = Modifier.fillMaxSize()) {
        // Subtle top & bottom gradient scrims so floating HUD stays razor-sharp over the 3D showcase
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xCC07101E), Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(330.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0xE007101E), Color(0xF507101E))
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top stats row + sound toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatPill(
                        icon = Icons.Filled.EmojiEvents,
                        value = records.trophies.toString(),
                        tint = SunGold
                    )
                    StatPill(
                        icon = Icons.Filled.MilitaryTech,
                        value = records.wins.toString(),
                        tint = ArenaEmerald
                    )
                    StatPill(
                        icon = Icons.Filled.Star,
                        value = records.bestKos.toString(),
                        tint = ElectricCyan
                    )
                }

                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(ArenaGlass)
                        .border(1.dp, ArenaCardBorder, CircleShape)
                        .testTag("lobby_mute_button")
                ) {
                    Icon(
                        imageVector = if (records.soundMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = stringResource(if (records.soundMuted) R.string.sound_off_desc else R.string.sound_on_desc),
                        tint = if (records.soundMuted) TextSecondary else TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Hero Game Title
            Text(
                text = "Poly Clash",
                style = MaterialTheme.typography.displayLarge.copy(
                    brush = Brush.verticalGradient(listOf(Color(0xFFFFF59D), SunGold, SunAmber)),
                    shadow = Shadow(
                        color = Color(0xCC060C18),
                        offset = Offset(0f, 6f),
                        blurRadius = 10f
                    )
                )
            )
            Surface(
                color = selected.secondaryColor.copy(alpha = 0.22f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, selected.secondaryColor.copy(alpha = 0.6f))
            ) {
                Text(
                    text = "${selected.displayName.uppercase()}  •  ${selected.role.uppercase()}",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                )
            }

            // Middle open window reveals the live rotating 3D champion on the pedestal! Tap to leap & sparkle!
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clickable(
                        interactionSource = null,
                        indication = null,
                        onClick = onHeroTap
                    )
                    .testTag("lobby_hero_showcase")
            )

            // Ability preview chips for selected champion
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                AbilityChip(Icons.Filled.LocalFireDepartment, selected.attackName, selected.primaryColor)
                AbilityChip(Icons.Filled.Bolt, selected.dashName, selected.secondaryColor)
                AbilityChip(Icons.Filled.Shield, selected.ultName, SunGold)
            }

            // Champion portrait picker carousel
            Text(
                text = stringResource(R.string.select_champion_label),
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                contentPadding = PaddingValues(horizontal = 4.dp)
            ) {
                items(ChampionType.entries) { champ ->
                    ChampionCard(
                        champ = champ,
                        isSelected = champ == selected,
                        onClick = { onSelectChampion(champ) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Bold Play Battle CTA button
            Button(
                onClick = onPlayClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SunGold,
                    contentColor = ArenaDeepNavy
                ),
                shape = RoundedCornerShape(22.dp),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 10.dp, pressedElevation = 3.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 360.dp)
                    .height(60.dp)
                    .shadow(14.dp, RoundedCornerShape(22.dp), ambientColor = SunGold, spotColor = SunAmber)
                    .testTag("play_battle_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(30.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.play_action),
                    style = MaterialTheme.typography.headlineMedium,
                    color = ArenaDeepNavy
                )
            }
            Spacer(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars))
        }
    }
}

@Composable
private fun StatPill(icon: ImageVector, value: String, tint: Color) {
    Surface(
        color = ArenaGlass,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, ArenaCardBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary
            )
        }
    }
}

@Composable
private fun AbilityChip(icon: ImageVector, label: String, accent: Color) {
    Surface(
        color = ArenaGlass,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ChampionCard(
    champ: ChampionType,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) champ.primaryColor else Color(0x44FFFFFF),
        label = "champBorder"
    )
    val cardHeight by animateDpAsState(
        targetValue = if (isSelected) 104.dp else 94.dp,
        animationSpec = spring(dampingRatio = 0.7f),
        label = "champHeight"
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isSelected) Color(0xE01A2C46) else ArenaGlass,
        border = BorderStroke(if (isSelected) 2.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .width(82.dp)
            .height(cardHeight)
            .clickable(onClick = onClick)
            .testTag("champion_card_${champ.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(13.dp))
            ) {
                Image(
                    painter = painterResource(id = champ.portraitRes),
                    contentDescription = champ.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    color = champ.primaryColor,
                    shape = RoundedCornerShape(bottomEnd = 8.dp),
                    modifier = Modifier.align(Alignment.TopStart)
                ) {
                    Text(
                        text = champ.elementLabel,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        color = ArenaDeepNavy,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
            Text(
                text = champ.displayName,
                style = MaterialTheme.typography.labelSmall,
                color = if (isSelected) TextPrimary else TextSecondary,
                maxLines = 1,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }
    }
}
