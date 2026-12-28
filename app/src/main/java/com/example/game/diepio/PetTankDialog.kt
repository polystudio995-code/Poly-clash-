package com.example.game.diepio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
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
fun PetTankStoreDialog(
    activePet: ActivePetState,
    petAdState: PetAdWatchState,
    worldCoins: Int = 0,
    isOnline: Boolean = true,
    isSignedIn: Boolean = false,
    onBuyPet: (PetTankType) -> Unit,
    onBuyAllPets: () -> Unit = {},
    onUnlockPetWithCoins: (PetTankType) -> Boolean = { false },
    onToggleEquipPet: (PetTankType) -> Boolean = { false },
    onWatchPetAd: (PetTankType) -> Unit,
    onDismiss: () -> Unit
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            now = System.currentTimeMillis()
        }
    }
    val ownedList = activePet.activeOwnedPets(now)
    val equippedList = activePet.equippedPets(now)
    val allPetsOn = activePet.hasAllPetsActive(now)
    val totalPets = PetTankType.entries.size

    var currentPage by remember { mutableIntStateOf(equippedList.firstOrNull()?.page ?: 1) }
    var swapNotice by remember { mutableStateOf<String?>(null) }
    val pagePets = remember(currentPage) { PetTankType.forPage(currentPage) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xF6131A24),
            border = BorderStroke(2.5.dp, if (allPetsOn) Color(0xFF43FF91) else Color(0xFFFFB74D)),
            modifier = Modifier
                .widthIn(max = 860.dp)
                .fillMaxWidth(0.96f)
                .padding(vertical = 8.dp)
                .testTag("pet_store_dialog")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(0x33FFB74D)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Pets,
                                contentDescription = "Pet Tanks",
                                tint = Color(0xFFFFB74D),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "PET TANKS ($totalPets)",
                                fontFamily = TitanOneFont,
                                fontSize = 17.sp,
                                color = Color(0xFFFFD54F)
                            )
                            Text(
                                text = "All bought pets stay ON until expiry • Pick up to $MAX_EQUIPPED_PETS for match",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                color = Color(0xFF43FF91)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = { currentPage = if (currentPage == 1) 2 else 1 },
                            modifier = Modifier.testTag("pet_prev_page")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Previous page",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        PetPagePill(
                            label = "PAGE 1",
                            selected = currentPage == 1,
                            onClick = { currentPage = 1 },
                            tag = "pet_page_1_tab"
                        )
                        PetPagePill(
                            label = "PAGE 2",
                            selected = currentPage == 2,
                            onClick = { currentPage = 2 },
                            tag = "pet_page_2_tab"
                        )
                        IconButton(
                            onClick = { currentPage = if (currentPage == 2) 1 else 2 },
                            modifier = Modifier.testTag("pet_next_page")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Next page",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("close_pet_store_dialog")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // World Match Coins & Exclusivity Banner
                Surface(
                    color = Color(0xFF2B220A),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.5.dp, Color(0xFFFFC107)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pet_world_coins_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MonetizationOn,
                                contentDescription = "World Match coins",
                                tint = Color(0xFFFFD54F),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isOnline) {
                                    "Coins: WORLD MATCH only (+$WORLD_MATCH_COINS_PER_STEP / 10k score) • Unlocked pets work in ALL modes!"
                                } else {
                                    "OFFLINE • Coins earn in World Match only • Unlocked pets work offline & in all modes!"
                                },
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = Color(0xFFFFECB3),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            color = Color(0xFFFFC107),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "%,d COINS".format(worldCoins),
                                fontFamily = TitanOneFont,
                                fontSize = 10.5.sp,
                                color = Color(0xFF1A1400),
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                modifier = Modifier
                                    .padding(horizontal = 10.dp, vertical = 3.dp)
                                    .testTag("pet_store_world_coins_value")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Match Slots (Max 3) + All-Pets Status Strip
                Surface(
                    color = if (allPetsOn) Color(0xFF143026) else Color(0xFF192433),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.5.dp,
                        if (allPetsOn) Color(0xFF43FF91) else Color(0xFFFFB74D).copy(alpha = 0.7f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = if (allPetsOn) Color(0xFF43FF91) else Color(0xFFFFD54F),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (allPetsOn) {
                                        "ALL $totalPets PETS ON · IN MATCH ${equippedList.size}/$MAX_EQUIPPED_PETS"
                                    } else {
                                        "ON: ${ownedList.size}/$totalPets · IN MATCH: ${equippedList.size}/$MAX_EQUIPPED_PETS"
                                    },
                                    fontFamily = FredokaFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = Color.White,
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Button(
                                    onClick = {
                                        onBuyAllPets()
                                        swapNotice = if (isSignedIn) {
                                            "All $totalPets pets are ON until expiry! Choose any $MAX_EQUIPPED_PETS for your match."
                                        } else {
                                            "Sign in required for Shop purchase. Rewarded ads remain free!"
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (allPetsOn) Color(0xFF43FF91) else Color(0xFFFFD54F)
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("pet_buy_all_button")
                                ) {
                                    Text(
                                        text = if (allPetsOn) "EXTEND ALL (${PET_BUY_DURATION_DAYS}d)" else "BUY ALL $PET_BUY_ALL_PRICE (${PET_BUY_DURATION_DAYS}d)",
                                        fontFamily = TitanOneFont,
                                        fontSize = 10.sp,
                                        color = Color(0xFF0F172A),
                                        maxLines = 1
                                    )
                                }

                                TextButton(
                                    onClick = onDismiss,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("close_pet_dialog_button")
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

                        Spacer(modifier = Modifier.height(6.dp))

                        // 3 Selected Match Slots
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            for (slot in 0 until MAX_EQUIPPED_PETS) {
                                val slotPet = equippedList.getOrNull(slot)
                                Surface(
                                    color = if (slotPet != null) Color(0xFF223346) else Color(0xFF131B26),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        1.5.dp,
                                        if (slotPet != null) Color(slotPet.bodyColorHex) else Color(0xFF3A4A5E)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clickable(enabled = slotPet != null) {
                                            if (slotPet != null) {
                                                onToggleEquipPet(slotPet)
                                                swapNotice = "Unequipped ${slotPet.displayName} from slot ${slot + 1} (still owned until expiry)."
                                            }
                                        }
                                        .testTag("pet_match_slot_$slot")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (slotPet != null) Color(slotPet.bodyColorHex) else Color(0xFF3A4A5E)
                                                    )
                                            )
                                            Text(
                                                text = slotPet?.displayName ?: "SLOT ${slot + 1} EMPTY",
                                                fontFamily = FredokaFont,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.5.sp,
                                                color = if (slotPet != null) Color.White else Color(0xFF64748B),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (slotPet != null) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = "Remove ${slotPet.displayName}",
                                                tint = Color(0xFFFF8A80),
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (swapNotice != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = swapNotice ?: "",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = Color(0xFFFFD54F),
                                modifier = Modifier.testTag("pet_swap_notice")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Page label
                Text(
                    text = if (currentPage == 1) "PAGE 1 / 2 • COMBAT PETS (1–5)" else "PAGE 2 / 2 • ELITE PETS (6–10)",
                    fontFamily = FredokaFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.5.sp,
                    color = if (currentPage == 1) Color(0xFF43FF91) else Color(0xFFFFD54F),
                    modifier = Modifier.align(Alignment.Start)
                )

                Spacer(modifier = Modifier.height(6.dp))

                // 5 Pet Cards on Current Page
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (pet in pagePets) {
                        val ownedEntry = activePet.ownedEntry(pet, now)
                        val isOwned = ownedEntry != null
                        val slotIdx = activePet.equippedSlotIndex(pet, now)
                        val isEquipped = slotIdx >= 0
                        val adsWatched = petAdState.countFor(pet)
                        val bodyColor = Color(pet.bodyColorHex)
                        val adProgress = (adsWatched.toFloat() / PET_ADS_REQUIRED.toFloat()).coerceIn(0f, 1f)

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF1C2634),
                            border = BorderStroke(
                                width = when {
                                    isEquipped -> 2.5.dp
                                    isOwned -> 2.dp
                                    else -> 1.5.dp
                                },
                                color = when {
                                    isEquipped -> Color(0xFF43FF91)
                                    isOwned -> Color(0xFFFFD54F)
                                    else -> bodyColor.copy(alpha = 0.8f)
                                }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pet_card_${pet.id}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(bodyColor.copy(alpha = 0.16f), Color.Transparent)
                                        )
                                    )
                                    .padding(horizontal = 7.dp, vertical = 7.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Surface(
                                    color = when {
                                        isEquipped -> Color(0xFF43FF91)
                                        isOwned -> Color(0xFFFFD54F)
                                        else -> bodyColor
                                    },
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = when {
                                            isEquipped -> "MATCH #${slotIdx + 1}"
                                            isOwned -> "ON · ${ownedEntry.remainingLabel(now)}"
                                            else -> pet.roleLabel
                                        },
                                        fontFamily = FredokaFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 8.5.sp,
                                        color = Color(0xFF121820),
                                        maxLines = 1,
                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(3.dp))

                                PetTankPreviewCanvas(
                                    pet = pet,
                                    modifier = Modifier.size(50.dp)
                                )

                                Spacer(modifier = Modifier.height(2.dp))

                                Text(
                                    text = pet.displayName,
                                    fontFamily = TitanOneFont,
                                    fontSize = 11.sp,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = pet.abilitySummary,
                                    fontFamily = FredokaFont,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 9.sp,
                                    color = Color(0xFFCBD5E1),
                                    maxLines = 2,
                                    minLines = 2,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 11.sp
                                )

                                Spacer(modifier = Modifier.height(4.dp))

                                // Match Selection Toggle (shown when pet is owned / ON until expiry)
                                if (isOwned) {
                                    Button(
                                        onClick = {
                                            val ok = onToggleEquipPet(pet)
                                            swapNotice = when {
                                                !ok -> "Max $MAX_EQUIPPED_PETS pets in match! Tap a selected pet to remove it first."
                                                isEquipped -> "Removed ${pet.displayName} from match (still ON until expiry)."
                                                else -> "Selected ${pet.displayName} for match!"
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isEquipped) Color(0xFF43FF91) else Color(0xFF283A4E)
                                        ),
                                        border = if (isEquipped) null else BorderStroke(1.5.dp, Color(0xFF43FF91)),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("pet_equip_${pet.id}")
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = if (isEquipped) "SELECTED ✓" else "SELECT",
                                                fontFamily = TitanOneFont,
                                                fontSize = 9.5.sp,
                                                color = if (isEquipped) Color(0xFF0F172A) else Color(0xFF43FF91),
                                                maxLines = 1
                                            )
                                            Text(
                                                text = if (isEquipped) "TAP TO SWAP" else "FOR MATCH",
                                                fontFamily = FredokaFont,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 7.5.sp,
                                                color = if (isEquipped) Color(0xFF0F172A) else Color.White,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                }

                                // Unlock with 2,000 World Match Coins -> Universal all-mode use, strict 6-hour timer
                                val canAffordCoins = worldCoins >= PET_WORLD_COIN_COST
                                Button(
                                    onClick = {
                                        val unlocked = onUnlockPetWithCoins(pet)
                                        swapNotice = if (unlocked) {
                                            "Unlocked ${pet.displayName} for ${PET_WORLD_COIN_DURATION_HOURS}h — usable in ALL modes!"
                                        } else {
                                            "Need %,d more World Match coins (earn +10 / 10k score in World Match).".format(
                                                (PET_WORLD_COIN_COST - worldCoins).coerceAtLeast(0)
                                            )
                                        }
                                    },
                                    enabled = canAffordCoins,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFFFC107),
                                        disabledContainerColor = Color(0xFF312A1C)
                                    ),
                                    border = BorderStroke(
                                        1.dp,
                                        if (canAffordCoins) Color.White else Color(0xFF6B5B2A)
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("pet_coin_unlock_${pet.id}")
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "%,d COINS".format(PET_WORLD_COIN_COST),
                                            fontFamily = TitanOneFont,
                                            fontSize = 9.5.sp,
                                            color = if (canAffordCoins) Color(0xFF1A1400) else Color(0xFFB5A46D),
                                            maxLines = 1,
                                            style = TextStyle(fontFeatureSettings = "tnum")
                                        )
                                        Text(
                                            text = "${PET_WORLD_COIN_DURATION_HOURS}H STRICT",
                                            fontFamily = FredokaFont,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 8.sp,
                                            color = if (canAffordCoins) Color(0xFF1A1400) else Color(0xFF9E9270),
                                            maxLines = 1
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                // Buy $0.50 -> 3 Days
                                Button(
                                    onClick = {
                                        val willAutoEquip = !isOwned && equippedList.size < MAX_EQUIPPED_PETS
                                        onBuyPet(pet)
                                        swapNotice = when {
                                            !isSignedIn -> "Sign in required for Shop purchase. Rewarded ads remain free!"
                                            isOwned -> "Extended ${pet.displayName} by $PET_BUY_DURATION_DAYS days."
                                            willAutoEquip -> "${pet.displayName} is ON and selected for match!"
                                            else -> "${pet.displayName} is ON! Swap a match slot to bring it in."
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = bodyColor),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("pet_buy_${pet.id}")
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = if (isOwned) "EXTEND" else "BUY $PET_BUY_PRICE",
                                            fontFamily = TitanOneFont,
                                            fontSize = 9.5.sp,
                                            color = Color(0xFF0F172A),
                                            maxLines = 1
                                        )
                                        Text(
                                            text = "${PET_BUY_DURATION_DAYS} DAYS",
                                            fontFamily = FredokaFont,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 8.5.sp,
                                            color = Color(0xFF0F172A)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                // Watch 10 Ads -> 1 Day
                                Button(
                                    onClick = { onWatchPetAd(pet) },
                                    enabled = !petAdState.isPlayingAd,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF283548),
                                        disabledContainerColor = Color(0xFF1F2A38)
                                    ),
                                    border = BorderStroke(1.dp, Color(0xFF00D4FF)),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("pet_ad_${pet.id}")
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "AD $adsWatched/$PET_ADS_REQUIRED",
                                            fontFamily = FredokaFont,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 9.5.sp,
                                            color = Color(0xFF80F3FF),
                                            maxLines = 1,
                                            style = TextStyle(fontFeatureSettings = "tnum")
                                        )
                                        Text(
                                            text = "1 DAY FREE",
                                            fontFamily = FredokaFont,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 8.sp,
                                            color = Color.White
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(3.dp))
                                LinearProgressIndicator(
                                    progress = { adProgress },
                                    color = Color(0xFF00D4FF),
                                    trackColor = Color(0xFF2E3B4E),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(50))
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(7.dp))

                // Page Indicator Dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = if (currentPage == 1) 20.dp else 8.dp, height = 8.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (currentPage == 1) Color(0xFF43FF91) else Color(0xFF475569))
                    )
                    Box(
                        modifier = Modifier
                            .size(width = if (currentPage == 2) 20.dp else 8.dp, height = 8.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (currentPage == 2) Color(0xFFFFD54F) else Color(0xFF475569))
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Coins earn exclusively in World Match • Unlocked pets work in ALL modes (regional & offline) • Strict ${PET_WORLD_COIN_DURATION_HOURS}h expiry • Max $MAX_EQUIPPED_PETS pets per match",
                    fontFamily = FredokaFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = 9.5.sp,
                    color = Color(0xFF90A4AE),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun PetPagePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        color = if (selected) Color(0xFFFFD54F) else Color(0xFF222E3E),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.5.dp, if (selected) Color.White else Color(0xFF475569)),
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
                fontSize = 10.5.sp,
                color = if (selected) Color(0xFF141B24) else Color.White
            )
        }
    }
}

@Composable
fun PetTankPreviewCanvas(
    pet: PetTankType,
    modifier: Modifier = Modifier
) {
    val bodyColor = Color(pet.bodyColorHex)
    val strokeColor = Color(pet.strokeColorHex)
    val accentColor = Color(pet.accentColorHex)
    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val r = size.minDimension * 0.25f

        if (pet.shieldAura) {
            drawCircle(
                color = accentColor.copy(alpha = 0.28f),
                radius = r * 1.75f,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.85f),
                radius = r * 1.75f,
                center = Offset(cx, cy),
                style = Stroke(width = 2.dp.toPx())
            )
        }
        if (pet.isCrown) {
            drawCircle(
                color = accentColor.copy(alpha = 0.30f),
                radius = r * 1.7f,
                center = Offset(cx, cy)
            )
        }

        // Barrels
        val bLen = r * pet.barrelLength
        val bW = r * pet.barrelWidth
        for (deg in pet.barrelAnglesDeg) {
            rotate(degrees = deg - 25f, pivot = Offset(cx, cy)) {
                drawRoundRect(
                    color = Color(0xFF999999),
                    topLeft = Offset(cx, cy - bW * 0.5f),
                    size = Size(bLen, bW),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
                drawRoundRect(
                    color = Color(0xFF424242),
                    topLeft = Offset(cx, cy - bW * 0.5f),
                    size = Size(bLen, bW),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                    style = Stroke(width = 1.6.dp.toPx())
                )
            }
        }

        // Cute pet ears / wings nubs
        drawCircle(color = strokeColor, radius = r * 0.36f, center = Offset(cx - r * 0.65f, cy - r * 0.65f))
        drawCircle(color = accentColor, radius = r * 0.22f, center = Offset(cx - r * 0.65f, cy - r * 0.65f))
        drawCircle(color = strokeColor, radius = r * 0.36f, center = Offset(cx + r * 0.65f, cy - r * 0.65f))
        drawCircle(color = accentColor, radius = r * 0.22f, center = Offset(cx + r * 0.65f, cy - r * 0.65f))

        // Tank Body
        drawCircle(color = bodyColor, radius = r, center = Offset(cx, cy))
        drawCircle(color = strokeColor, radius = r, center = Offset(cx, cy), style = Stroke(width = 2.4.dp.toPx()))

        // Inner highlight / cute eye dot
        drawCircle(color = accentColor, radius = r * 0.34f, center = Offset(cx, cy))
        if (pet.healPerSec > 0f && !pet.isCrown) {
            drawRect(
                color = Color.White,
                topLeft = Offset(cx - r * 0.1f, cy - r * 0.28f),
                size = Size(r * 0.2f, r * 0.56f)
            )
            drawRect(
                color = Color.White,
                topLeft = Offset(cx - r * 0.28f, cy - r * 0.1f),
                size = Size(r * 0.56f, r * 0.2f)
            )
        }
    }
}

@Composable
fun PetTestAdOverlay(
    pet: PetTankType,
    adsWatchedBefore: Int,
    countdownSec: Int
) {
    val adNumber = (adsWatchedBefore + 1).coerceAtMost(PET_ADS_REQUIRED)
    val progress = (1f - countdownSec / 3f).coerceIn(0f, 1f)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xDD0B0F17)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF1A2230),
            border = BorderStroke(2.5.dp, Color(pet.bodyColorHex)),
            modifier = Modifier
                .widthIn(max = 380.dp)
                .fillMaxWidth(0.86f)
                .testTag("pet_test_ad_overlay")
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    color = Color(pet.bodyColorHex),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = "PET REWARDED AD PREVIEW",
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = Color(0xFF0B141D),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                PetTankPreviewCanvas(pet = pet, modifier = Modifier.size(62.dp))
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = Color(0xFF00D4FF),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Ad $adNumber of $PET_ADS_REQUIRED",
                        fontFamily = TitanOneFont,
                        fontSize = 21.sp,
                        color = Color.White
                    )
                }
                Text(
                    text = "Unlock ${pet.displayName} for $PET_AD_DURATION_DAYS day after $PET_ADS_REQUIRED ads",
                    fontFamily = FredokaFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.5.sp,
                    color = Color(0xFFB8C7D9),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    color = Color(pet.bodyColorHex),
                    trackColor = Color(0xFF2D394B),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(50))
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Counting down ${countdownSec.coerceAtLeast(1)}s • AdMob Preview",
                    fontFamily = FredokaFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = Color(0xFF43FF91)
                )
            }
        }
    }
}
