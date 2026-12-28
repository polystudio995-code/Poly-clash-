package com.example.game.diepio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.FredokaFont
import com.example.ui.theme.TitanOneFont

@Composable
fun LevelPassStoreDialog(
    activePass: ActiveLevelPassState,
    onPurchasePlan: (LevelPassPlan) -> Unit,
    onDismiss: () -> Unit
) {
    val isCurrentlyActive = activePass.isActive()
    var selectedCategory by remember { mutableStateOf<StorePlanCategory?>(null) }
    var onlyLevel60 by remember { mutableStateOf(false) }

    val visibleGroups = remember(selectedCategory, onlyLevel60) {
        when {
            onlyLevel60 -> StorePlanGroup.entries.filter {
                it == StorePlanGroup.CELESTIAL_PASS || it == StorePlanGroup.CELESTIAL_VIP_COMBO
            }
            selectedCategory == null -> StorePlanGroup.entries
            else -> StorePlanGroup.entries.filter { it.category == selectedCategory }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xF7121922),
            border = BorderStroke(2.5.dp, Color(0xFFFFD54F)),
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth(0.95f)
                .heightIn(max = 520.dp)
                .padding(vertical = 8.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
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
                                .clip(CircleShape)
                                .background(Color(0x33FFD54F)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WorkspacePremium,
                                contentDescription = "Store Passes",
                                tint = Color(0xFFFFD54F),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "PASSES, PETS & COMBOS",
                                fontFamily = TitanOneFont,
                                fontSize = 17.sp,
                                color = Color(0xFFFFD54F),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "27 Plans • Start LV 15–60 • Earning LV 60 + Pet is FREE in all matches",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                color = Color(0xFFB8C7D9),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_plans_dialog")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Active pass banner
                if (isCurrentlyActive && activePass.activePlan != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        color = Color(0xFF1A332A),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.5.dp, Color(activePass.activePlan.accentHex)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = Color(activePass.activePlan.accentHex),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "ACTIVE ${activePass.activePlan.code}: ${activePass.activePlan.title} • ${activePass.remainingLabel()} left",
                                    fontFamily = FredokaFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                            }
                            TextButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("close_pass_dialog_button")
                            ) {
                                Text(
                                    text = "CLOSE",
                                    fontFamily = FredokaFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = Color(0xFFE2E8F0)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Category filter tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StoreCategoryTab(
                        label = "ALL (27)",
                        selected = !onlyLevel60 && selectedCategory == null,
                        accent = Color(0xFFFFD54F),
                        tag = "tab_plans_all",
                        onClick = { onlyLevel60 = false; selectedCategory = null }
                    )
                    StoreCategoryTab(
                        label = "★ LV 60 (6)",
                        selected = onlyLevel60,
                        accent = Color(0xFFFFAB40),
                        tag = "tab_plans_lv60",
                        onClick = { onlyLevel60 = true; selectedCategory = null }
                    )
                    StoreCategoryTab(
                        label = "LEVELS (12)",
                        selected = !onlyLevel60 && selectedCategory == StorePlanCategory.LEVEL_PASS,
                        accent = Color(0xFF00D4FF),
                        tag = "tab_plans_levels",
                        onClick = { onlyLevel60 = false; selectedCategory = StorePlanCategory.LEVEL_PASS }
                    )
                    StoreCategoryTab(
                        label = "10 PETS (3)",
                        selected = !onlyLevel60 && selectedCategory == StorePlanCategory.PET_BUNDLE,
                        accent = Color(0xFFFF80AB),
                        tag = "tab_plans_pets",
                        onClick = { onlyLevel60 = false; selectedCategory = StorePlanCategory.PET_BUNDLE }
                    )
                    StoreCategoryTab(
                        label = "COMBOS (12)",
                        selected = !onlyLevel60 && selectedCategory == StorePlanCategory.COMBO,
                        accent = Color(0xFFFFC107),
                        tag = "tab_plans_combos",
                        onClick = { onlyLevel60 = false; selectedCategory = StorePlanCategory.COMBO }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Scrollable grouped plan grid (3 cards per row: 7 / 15 / 30 days)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = true)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    for (group in visibleGroups) {
                        val groupPlans = LevelPassPlan.byGroup(group)
                        val groupAccent = Color(group.accentHex)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = when (group.category) {
                                        StorePlanCategory.PET_BUNDLE -> Icons.Filled.Pets
                                        StorePlanCategory.COMBO -> Icons.Filled.WorkspacePremium
                                        StorePlanCategory.LEVEL_PASS -> Icons.Filled.Bolt
                                    },
                                    contentDescription = null,
                                    tint = groupAccent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = group.title.uppercase(),
                                    fontFamily = FredokaFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp,
                                    color = groupAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                for (plan in groupPlans) {
                                    val isActiveThis = isCurrentlyActive && activePass.activePlan == plan
                                    val accent = Color(plan.accentHex)
                                    val isHighlighted = isActiveThis || plan.durationDays == 30
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFF1D2735),
                                        border = BorderStroke(
                                            width = if (isHighlighted) 2.dp else 1.2.dp,
                                            color = if (isActiveThis) Color.White else accent.copy(alpha = if (isHighlighted) 1f else 0.72f)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { onPurchasePlan(plan) }
                                            .testTag("plan_card_${plan.code.lowercase()}")
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .background(
                                                    Brush.verticalGradient(
                                                        colors = listOf(accent.copy(alpha = 0.14f), Color.Transparent)
                                                    )
                                                )
                                                .padding(horizontal = 7.dp, vertical = 7.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Surface(
                                                color = accent,
                                                shape = RoundedCornerShape(50)
                                            ) {
                                                Text(
                                                    text = if (isActiveThis) "${plan.code} • ON" else plan.badgeLabel,
                                                    fontFamily = FredokaFont,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 8.5.sp,
                                                    color = Color(0xFF121820),
                                                    maxLines = 1,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = plan.durationLabel.uppercase(),
                                                fontFamily = TitanOneFont,
                                                fontSize = 14.sp,
                                                color = Color.White,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = plan.subtitle,
                                                fontFamily = FredokaFont,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 9.sp,
                                                color = Color(0xFFCFD8E3),
                                                textAlign = TextAlign.Center,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Button(
                                                onClick = { onPurchasePlan(plan) },
                                                colors = ButtonDefaults.buttonColors(containerColor = accent),
                                                shape = RoundedCornerShape(8.dp),
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(48.dp)
                                                    .testTag("buy_plan_${plan.code.lowercase()}")
                                            ) {
                                                Text(
                                                    text = if (isActiveThis) "+${plan.priceLabel}" else plan.priceLabel,
                                                    fontFamily = TitanOneFont,
                                                    fontSize = 13.5.sp,
                                                    color = Color(0xFF121820),
                                                    style = TextStyle(fontFeatureSettings = "tnum")
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Surface(
                    color = Color(0xFF212C3B),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RespawnRuleChip(
                            iconColor = Color(0xFFFFD54F),
                            label = "After Death: $RESPAWN_KEEP_LEVEL_PRICE Same Lvl"
                        )
                        RespawnRuleChip(
                            iconColor = Color(0xFF00D4FF),
                            label = "Or Watch $RESPAWN_ADS_REQUIRED Ads"
                        )
                        RespawnRuleChip(
                            iconColor = Color(0xFF43FF91),
                            label = "Free: −$RESPAWN_LEVEL_PENALTY (<$RESPAWN_HIGH_LEVEL_FLOOR) • Lv $RESPAWN_HIGH_LEVEL_FLOOR (${RESPAWN_HIGH_LEVEL_FLOOR}+)"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "TEST BILLING PREVIEW • No real card charge yet (connect Google Play Billing & AdMob for live store)",
                    fontFamily = FredokaFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = 9.sp,
                    color = Color(0xFF90A4AE),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun StoreCategoryTab(
    label: String,
    selected: Boolean,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) accent else Color(0xFF1E293B),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.5.dp, if (selected) Color.White else accent.copy(alpha = 0.55f)),
        modifier = Modifier
            .height(48.dp)
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontFamily = FredokaFont,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = if (selected) Color(0xFF121820) else Color(0xFFE2E8F0),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RespawnRuleChip(iconColor: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.Bolt,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = label,
            fontFamily = FredokaFont,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = Color.White
        )
    }
}

@Composable
fun TestRewardedAdOverlay(
    adState: RespawnAdState,
    deathLevel: Int
) {
    val adNumber = (adState.adsWatched + 1).coerceAtMost(adState.adsRequired)
    val progress = (1f - adState.adCountdownSec / 3f).coerceIn(0f, 1f)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xDD0B0F17)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF1A2230),
            border = BorderStroke(2.5.dp, Color(0xFF00D4FF)),
            modifier = Modifier
                .widthIn(max = 380.dp)
                .fillMaxWidth(0.86f)
                .testTag("test_ad_overlay")
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    color = Color(0xFF00D4FF),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = "TEST REWARDED AD",
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = Color(0xFF0B141D),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Playing ad",
                    tint = Color(0xFF00D4FF),
                    modifier = Modifier.size(42.dp)
                )
                Text(
                    text = "Ad $adNumber of ${adState.adsRequired}",
                    fontFamily = TitanOneFont,
                    fontSize = 22.sp,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Watch all ${adState.adsRequired} ads to respawn at Level $deathLevel",
                    fontFamily = FredokaFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = Color(0xFFB8C7D9),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(14.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    color = Color(0xFF00D4FF),
                    trackColor = Color(0xFF2D394B),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(50))
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Reward in ${adState.adCountdownSec.coerceAtLeast(1)}s • AdMob Preview",
                    fontFamily = FredokaFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = Color(0xFF43FF91)
                )
            }
        }
    }
}
