package com.example.game.diepio

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.session.BotArchetype
import com.example.game.session.BotBehavior
import com.example.game.session.OfflineSandboxConfig
import com.example.ui.theme.FredokaFont
import com.example.ui.theme.TitanOneFont
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SandboxCustomizationDialog(
    config: OfflineSandboxConfig,
    activeBotCount: Int,
    currentTank: TankClass,
    isCelestial: Boolean,
    onBotCountChange: (Int) -> Unit,
    onDifficultyChange: (BotArchetype) -> Unit,
    onBehaviorChange: (BotBehavior) -> Unit,
    onUnlimitedHealthChange: (Boolean) -> Unit,
    onSpeedMultiplierChange: (Float) -> Unit,
    onBulletPowerChange: (Float) -> Unit,
    onOpenTankEvolution: () -> Unit,
    onMaxStats: () -> Unit,
    onToggleCelestial: () -> Unit,
    onResetStats: () -> Unit,
    onResetDefaults: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val numStyle = TextStyle(fontFeatureSettings = "tnum")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xAA000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .testTag("sandbox_custom_backdrop"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color(0xF81A2232),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(2.5.dp, Color(0xFFFFE869)),
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.90f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .testTag("sandbox_custom_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF232F46))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = "Sandbox settings",
                            tint = Color(0xFFFFE869),
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "SANDBOX CUSTOMIZE",
                                fontFamily = TitanOneFont,
                                fontSize = 17.sp,
                                color = Color(0xFFFFE869),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "5000 × 5000 MAP • LOCAL OFFLINE",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = Color(0xFF43FF91),
                                maxLines = 1
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("sandbox_custom_close")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close customization menu",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                // Scrollable Body
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // ---- SECTION 1: AI BOTS ----
                    SectionHeader(icon = Icons.Filled.SmartToy, title = "AI BOTS", accent = Color(0xFF00B2E1))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Bot Count (1 – 50)",
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = Color.White
                        )
                        Surface(
                            color = Color(0xFF2B3A55),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, Color(0xFF00B2E1))
                        ) {
                            Text(
                                text = "${config.botCount} (live: $activeBotCount)",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = Color(0xFF6CF0EC),
                                style = numStyle,
                                modifier = Modifier
                                    .padding(horizontal = 10.dp, vertical = 3.dp)
                                    .testTag("sandbox_bot_count_label")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = { onBotCountChange((config.botCount - 1).coerceIn(1, 50)) },
                            enabled = config.botCount > 1,
                            modifier = Modifier
                                .background(Color(0xFF2B3A55), RoundedCornerShape(10.dp))
                                .testTag("sandbox_bot_minus")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Remove,
                                contentDescription = "Remove one bot",
                                tint = Color.White
                            )
                        }

                        Slider(
                            value = config.botCount.toFloat(),
                            onValueChange = { onBotCountChange(it.roundToInt().coerceIn(1, 50)) },
                            valueRange = 1f..50f,
                            steps = 48,
                            colors = SliderDefaults.colors(
                                thumbColor = Color(0xFFFFE869),
                                activeTrackColor = Color(0xFF00B2E1),
                                inactiveTrackColor = Color(0xFF2E3B52)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sandbox_bot_slider")
                        )

                        IconButton(
                            onClick = { onBotCountChange((config.botCount + 1).coerceIn(1, 50)) },
                            enabled = config.botCount < 50,
                            modifier = Modifier
                                .background(Color(0xFF2B3A55), RoundedCornerShape(10.dp))
                                .testTag("sandbox_bot_plus")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Add one bot",
                                tint = Color.White
                            )
                        }
                    }

                    // Bot Difficulty
                    Text(
                        text = "Bot Difficulty",
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = Color.White
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BotArchetype.entries.forEach { diff ->
                            val selected = config.botDifficulty == diff
                            val accent = when (diff) {
                                BotArchetype.EASY -> Color(0xFF43FF91)
                                BotArchetype.NORMAL -> Color(0xFFFFE869)
                                BotArchetype.HARD -> Color(0xFFFF5E62)
                            }
                            SelectOptionChip(
                                label = diff.label,
                                selected = selected,
                                activeColor = accent,
                                testTag = "sandbox_diff_${diff.name.lowercase()}",
                                onClick = { onDifficultyChange(diff) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Bot Behavior
                    Text(
                        text = "Bot Behavior",
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = Color.White
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BotBehavior.entries.forEach { behavior ->
                            val selected = config.botBehavior == behavior
                            val accent = when (behavior) {
                                BotBehavior.AGGRESSIVE -> Color(0xFFFF6E72)
                                BotBehavior.PASSIVE -> Color(0xFF6CF0EC)
                                BotBehavior.RANDOM -> Color(0xFFC77DFF)
                            }
                            SelectOptionChip(
                                label = behavior.label,
                                selected = selected,
                                activeColor = accent,
                                testTag = "sandbox_behavior_${behavior.name.lowercase()}",
                                onClick = { onBehaviorChange(behavior) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    HorizontalDivider(color = Color(0x33FFFFFF))

                    // ---- SECTION 2: PLAYER & GAME RULES ----
                    SectionHeader(icon = Icons.Filled.Shield, title = "PLAYER & RULES", accent = Color(0xFF43FF91))

                    Surface(
                        color = Color(0xFF232F46),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (config.unlimitedHealth) Color(0xFF43FF91) else Color(0x44FFFFFF)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = "Unlimited health",
                                    tint = if (config.unlimitedHealth) Color(0xFF43FF91) else Color(0xFF9EAEC6)
                                )
                                Column {
                                    Text(
                                        text = "Unlimited Health",
                                        fontFamily = FredokaFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Invulnerable god mode in offline sandbox",
                                        fontFamily = FredokaFont,
                                        fontSize = 11.sp,
                                        color = Color(0xFFB6C4DC)
                                    )
                                }
                            }
                            Switch(
                                checked = config.unlimitedHealth,
                                onCheckedChange = onUnlimitedHealthChange,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFF14211A),
                                    checkedTrackColor = Color(0xFF43FF91)
                                ),
                                modifier = Modifier.testTag("sandbox_unlimited_hp_switch")
                            )
                        }
                    }

                    // Speed Multiplier
                    RuleSliderRow(
                        icon = Icons.Filled.Speed,
                        label = "Speed Multiplier",
                        valueText = String.format(Locale.US, "%.1f×", config.speedMultiplier),
                        value = config.speedMultiplier,
                        valueRange = 0.5f..3.0f,
                        accent = Color(0xFF6CF0EC),
                        testTag = "sandbox_speed_slider",
                        onValueChange = onSpeedMultiplierChange
                    )

                    // Bullet Power / Damage
                    RuleSliderRow(
                        icon = Icons.Filled.Bolt,
                        label = "Bullet Power / Damage",
                        valueText = String.format(Locale.US, "%.1f×", config.bulletPowerMultiplier),
                        value = config.bulletPowerMultiplier,
                        valueRange = 0.5f..5.0f,
                        accent = Color(0xFFFFA94D),
                        testTag = "sandbox_bullet_power_slider",
                        onValueChange = onBulletPowerChange
                    )

                    HorizontalDivider(color = Color(0x33FFFFFF))

                    // ---- SECTION 3: INSTANT TANK EVOLUTION & UPGRADES ----
                    SectionHeader(icon = Icons.Filled.Upgrade, title = "INSTANT EVOLUTION", accent = Color(0xFFFFE869))

                    Button(
                        onClick = {
                            onDismiss()
                            onOpenTankEvolution()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFFFE869),
                            contentColor = Color(0xFF1B1F27)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("sandbox_instant_evolve_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GridView,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = "SWITCH / EVOLVE TANK (${currentTank.displayName.uppercase()})",
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SelectOptionChip(
                            label = "MAX STATS",
                            selected = false,
                            activeColor = Color(0xFF43FF91),
                            testTag = "sandbox_custom_max_stats",
                            onClick = onMaxStats,
                            modifier = Modifier.weight(1f),
                            icon = Icons.Filled.Upgrade
                        )
                        SelectOptionChip(
                            label = if (isCelestial) "LV 60 ★ ON" else "LV 60 ★",
                            selected = isCelestial,
                            activeColor = Color(0xFFFFE869),
                            testTag = "sandbox_custom_lv60",
                            onClick = onToggleCelestial,
                            modifier = Modifier.weight(1f),
                            icon = Icons.Filled.Star
                        )
                        SelectOptionChip(
                            label = "RESET PTS",
                            selected = false,
                            activeColor = Color(0xFFEEB690),
                            testTag = "sandbox_custom_reset_stats",
                            onClick = onResetStats,
                            modifier = Modifier.weight(1f),
                            icon = Icons.Filled.RestartAlt
                        )
                    }
                }

                // Footer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF232F46))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onResetDefaults,
                        border = BorderStroke(1.5.dp, Color(0xFF9EAEC6)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("sandbox_custom_reset_defaults")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RestartAlt,
                            contentDescription = "Reset defaults",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = "Defaults",
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF43FF91),
                            contentColor = Color(0xFF14211A)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("sandbox_custom_done")
                    ) {
                        Text(
                            text = "APPLY & CLOSE",
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(icon: ImageVector, title: String, accent: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = accent,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = title,
            fontFamily = TitanOneFont,
            fontSize = 13.sp,
            color = accent
        )
    }
}

@Composable
private fun RuleSliderRow(
    icon: ImageVector,
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    accent: Color,
    testTag: String,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(imageVector = icon, contentDescription = label, tint = accent, modifier = Modifier.size(17.dp))
                Text(
                    text = label,
                    fontFamily = FredokaFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = Color.White
                )
            }
            Text(
                text = valueText,
                fontFamily = FredokaFont,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = accent,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = Color(0xFF2E3B52)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}

@Composable
private fun SelectOptionChip(
    label: String,
    selected: Boolean,
    activeColor: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    Surface(
        color = if (selected) activeColor else Color(0xFF2B3A55),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) Color.White else Color(0x44FFFFFF)
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) Color(0xFF182030) else Color.White,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.size(4.dp))
            }
            Text(
                text = label,
                fontFamily = FredokaFont,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = if (selected) Color(0xFF182030) else Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
