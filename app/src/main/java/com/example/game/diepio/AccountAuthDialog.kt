package com.example.game.diepio

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.game.multiplayer.GoogleSignInButton
import com.example.ui.theme.FredokaFont
import com.example.ui.theme.TitanOneFont

enum class AuthGateReason {
    SHOP,
    CLOUD_SAVE
}

sealed interface PendingAccountAction {
    data class BuyPet(val pet: PetTankType) : PendingAccountAction
    data object BuyAllPets : PendingAccountAction
    data class BuyLevelPass(val plan: LevelPassPlan) : PendingAccountAction
    data object PaidKeepLevelRespawn : PendingAccountAction
    data object OpenCloudSave : PendingAccountAction

    val reason: AuthGateReason
        get() = when (this) {
            OpenCloudSave -> AuthGateReason.CLOUD_SAVE
            else -> AuthGateReason.SHOP
        }

    val label: String
        get() = when (this) {
            is BuyPet -> "Buy ${pet.displayName} ($PET_BUY_PRICE)"
            BuyAllPets -> "Buy All ${PetTankType.entries.size} Pets ($PET_BUY_ALL_PRICE)"
            is BuyLevelPass -> "Buy ${plan.title} (${plan.priceLabel})"
            PaidKeepLevelRespawn -> "Keep Level Respawn ($RESPAWN_KEEP_LEVEL_PRICE)"
            OpenCloudSave -> "Cloud Save & Sync"
        }
}

/**
 * Strictly used for Shop purchases and Cloud Save only.
 * Gameplay and rewarded ads never open this dialog.
 */
@Composable
fun AccountActionAuthDialog(
    reason: AuthGateReason,
    actionLabel: String,
    onSignedIn: () -> Unit,
    onContinueAsGuest: () -> Unit
) {
    BackHandler(onBack = onContinueAsGuest)
    var authError by remember { mutableStateOf<String?>(null) }
    val isShop = reason == AuthGateReason.SHOP
    val accent = if (isShop) Color(0xFFFFD54F) else Color(0xFF00E5FF)

    Dialog(
        onDismissRequest = onContinueAsGuest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xAA000000))
                .clickable(enabled = false) {},
            contentAlignment = Alignment.Center
        ) {
        Surface(
            color = Color(0xF6141C28),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(2.5.dp, accent),
            modifier = Modifier
                .widthIn(max = 430.dp)
                .fillMaxWidth(0.92f)
                .testTag("account_auth_gate_dialog")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isShop) Icons.Filled.ShoppingCart else Icons.Filled.CloudUpload,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = if (isShop) "SIGN IN FOR SHOP" else "SIGN IN FOR CLOUD SAVE",
                            fontFamily = TitanOneFont,
                            fontSize = 17.sp,
                            color = Color.White
                        )
                    }
                    IconButton(
                        onClick = onContinueAsGuest,
                        modifier = Modifier.testTag("account_auth_close_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                Surface(
                    color = accent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = actionLabel,
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }

                Text(
                    text = if (isShop) {
                        "Sign in with Google to complete Shop purchases and link them to your account. Playing matches and watching rewarded ads stay free in Guest Mode."
                    } else {
                        "Sign in with Google to back up and restore your Guest progress, scores, unlocked pets, and garage items across devices."
                    },
                    fontFamily = FredokaFont,
                    fontSize = 12.sp,
                    color = Color(0xFFD0DCEB),
                    textAlign = TextAlign.Center
                )

                GoogleSignInButton(
                    onAuthSuccess = onSignedIn,
                    onAuthError = { authError = it },
                    modifier = Modifier.fillMaxWidth()
                )

                TextButton(
                    onClick = onContinueAsGuest,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("continue_as_guest_button")
                ) {
                    Text(
                        text = "CONTINUE AS GUEST",
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = Color(0xFF43FF91)
                    )
                }

                authError?.let { err ->
                    Text(
                        text = err,
                        fontFamily = FredokaFont,
                        fontSize = 11.sp,
                        color = Color(0xFFFF6B6B),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        }
    }
}

@Composable
fun CloudSaveDialog(
    accountLabel: String,
    isBusy: Boolean,
    statusMessage: String?,
    onSaveNow: () -> Unit,
    onRestoreNow: () -> Unit,
    onSignOutToGuest: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xAA000000))
                .clickable(enabled = false) {},
            contentAlignment = Alignment.Center
        ) {
        Surface(
            color = Color(0xF6141C28),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(2.5.dp, Color(0xFF43FF91)),
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth(0.92f)
                .testTag("cloud_save_dialog")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudDone,
                            contentDescription = null,
                            tint = Color(0xFF43FF91),
                            modifier = Modifier.size(24.dp)
                        )
                        Column {
                            Text(
                                text = "CLOUD SAVE",
                                fontFamily = TitanOneFont,
                                fontSize = 18.sp,
                                color = Color.White
                            )
                            Text(
                                text = accountLabel,
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.sp,
                                color = Color(0xFF43FF91)
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("cloud_save_close_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                Text(
                    text = "Back up your scores, scrap, trophies, garage unlocks, achievements, and active pets to your account.",
                    fontFamily = FredokaFont,
                    fontSize = 12.sp,
                    color = Color(0xFFD0DCEB),
                    textAlign = TextAlign.Center
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onSaveNow,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF43FF91)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("cloud_save_upload_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color(0xFF0F172A),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.CloudUpload,
                                contentDescription = null,
                                tint = Color(0xFF0F172A),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = "SAVE NOW",
                                fontFamily = TitanOneFont,
                                fontSize = 12.sp,
                                color = Color(0xFF0F172A)
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onRestoreNow,
                        enabled = !isBusy,
                        border = BorderStroke(1.5.dp, Color(0xFF00E5FF)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("cloud_save_restore_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudDownload,
                            contentDescription = null,
                            tint = Color(0xFF00E5FF),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = "RESTORE",
                            fontFamily = TitanOneFont,
                            fontSize = 12.sp,
                            color = Color(0xFF00E5FF)
                        )
                    }
                }

                statusMessage?.let { msg ->
                    Surface(
                        color = Color(0xFF1D2E3F),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = msg,
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = Color(0xFFFFD54F),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                TextButton(
                    onClick = onSignOutToGuest,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("sign_out_to_guest_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Logout,
                        contentDescription = null,
                        tint = Color(0xFFFF8A80),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = "SIGN OUT (GUEST MODE)",
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        color = Color(0xFFFF8A80)
                    )
                }
            }
        }
        }
    }
}
