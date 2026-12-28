package com.example.game.diepio

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.FredokaFont
import com.example.ui.theme.TitanOneFont
import kotlinx.coroutines.delay

@Composable
fun CountryPickerDialog(
    selectedCountryCode: String,
    botPool: CountryBotPool,
    remotePlayersCount: Int = 0,
    onSelectCountry: (CountryInfo) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }

    var query by remember { mutableStateOf("") }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val filtered = remember(query) {
        val q = query.trim().lowercase()
        val worldMatches = q.isEmpty() ||
            "world".contains(q) ||
            "global".contains(q) ||
            "coin".contains(q) ||
            "all".contains(q)
        val countries = if (q.isEmpty()) {
            CountryDirectory.allCountries
        } else {
            CountryDirectory.allCountries.filter {
                it.name.lowercase().contains(q) || it.code.lowercase().contains(q)
            }
        }
        if (worldMatches) listOf(CountryDirectory.worldServer) + countries else countries
    }

    val totalGlobalPlaying = remember(nowMs, remotePlayersCount) {
        botPool.totalActiveBotsGlobal(nowMs) + 1 + remotePlayersCount
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xAA000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color(0xF7161F2E),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(2.5.dp, Color(0xFF43FF91)),
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxWidth(0.92f)
                .heightIn(max = 350.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Public,
                            contentDescription = "All Countries",
                            tint = Color(0xFF43FF91),
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "WORLD + COUNTRIES",
                                fontFamily = TitanOneFont,
                                fontSize = 18.sp,
                                color = Color.White
                            )
                            Text(
                                text = "World (+coins, all modes) · ${CountryDirectory.allCountries.size} countries · %,d playing".format(totalGlobalPlaying),
                                fontFamily = FredokaFont,
                                fontSize = 10.sp,
                                color = Color(0xFF8CFFBE),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_country_dialog")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Search Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF232E44))
                        .border(1.5.dp, Color(0xFF3E4E6E), RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = Color(0xFF9EB0CC),
                        modifier = Modifier.size(18.dp)
                    )
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                text = "Search World or any country (e.g. World, India, US, JP)...",
                                fontFamily = FredokaFont,
                                fontSize = 12.5.sp,
                                color = Color(0xFF7D8FA8)
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp,
                                color = Color.White
                            ),
                            cursorBrush = SolidColor(Color(0xFF43FF91)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("country_search_input")
                        )
                    }
                    if (query.isNotEmpty()) {
                        IconButton(
                            onClick = { query = "" },
                            modifier = Modifier.testTag("clear_country_search")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear search",
                                tint = Color(0xFF9EB0CC),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // Country List
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("country_list"),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    items(filtered, key = { it.code }) { country ->
                        val isWorld = CountryDirectory.isWorld(country.code)
                        val isSelected = country.code.equals(selectedCountryCode, ignoreCase = true)
                        val status = botPool.getStatus(country.code, nowMs)
                        val playingHere = if (isWorld) {
                            totalGlobalPlaying
                        } else {
                            status.activeBots + if (isSelected) 1 + remotePlayersCount else 0
                        }
                        val accentColor = if (isWorld) Color(0xFFFFC107) else Color(0xFF43FF91)

                        Surface(
                            color = when {
                                isWorld && isSelected -> Color(0xFF3E3008)
                                isWorld -> Color(0xFF2B220A)
                                isSelected -> Color(0xFF1F3E38)
                                else -> Color(0xFF202A3E)
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                if (isSelected || isWorld) 2.dp else 1.dp,
                                if (isSelected || isWorld) accentColor else Color(0xFF33425E)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable {
                                    onSelectCountry(country)
                                    onDismiss()
                                }
                                .testTag("country_item_${country.code.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(text = country.flagEmoji, fontSize = 20.sp)
                                    Column {
                                        Text(
                                            text = country.name,
                                            fontFamily = FredokaFont,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = if (isWorld) Color(0xFFFFE082) else Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = when {
                                                isWorld -> "24K×24K MEGA MAP · HUGE BASES · +$WORLD_MATCH_COINS_PER_STEP coins/10k · ${WORLD_MATCH_BASE_EASY_BOTS}E/${WORLD_MATCH_BASE_NORMAL_BOTS}N/${WORLD_MATCH_BASE_HARD_BOTS}H bots"
                                                status.respawningBots > 0 -> "${country.code} · ${status.activeBots}/${status.botCap} easy bots · ${status.respawningBots} respawn in ${formatRespawnCountdown(status.nextRespawnSec)}"
                                                else -> "${country.code} · ${status.activeBots}/${status.botCap} easy bots active"
                                            },
                                            fontFamily = FredokaFont,
                                            fontSize = 9.5.sp,
                                            color = when {
                                                isWorld -> Color(0xFFFFD54F)
                                                status.respawningBots > 0 -> Color(0xFFFFD54F)
                                                else -> Color(0xFF9EB0CC)
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(accentColor)
                                    )
                                    Text(
                                        text = if (isWorld) "%,d".format(playingHere) else "$playingHere",
                                        fontFamily = TitanOneFont,
                                        fontSize = 13.sp,
                                        color = accentColor
                                    )
                                    if (isSelected) {
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = "Selected",
                                            tint = accentColor,
                                            modifier = Modifier.size(18.dp)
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
