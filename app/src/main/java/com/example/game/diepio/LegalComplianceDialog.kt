package com.example.game.diepio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.FredokaFont
import com.example.ui.theme.TitanOneFont

private enum class LegalTab(val label: String, val icon: ImageVector) {
    PRIVACY("Privacy", Icons.Filled.Policy),
    TERMS("Terms", Icons.Filled.Description),
    COPYRIGHT("IP Notice", Icons.Filled.VerifiedUser)
}

/**
 * In-app Legal, Privacy Policy, Terms & Conditions, and Copyright Clearance dialog
 * designed for Poly Clash web release, Google Play, and AdSense compliance.
 */
@Composable
fun LegalComplianceDialog(onDismiss: () -> Unit) {
    var selectedTab by remember { mutableStateOf(LegalTab.PRIVACY) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Color(0xFF0E172E),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(2.dp, Color(0xFF00E5FF)),
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 580.dp)
                .heightIn(max = 500.dp)
                .padding(vertical = 12.dp)
                .testTag("legal_compliance_dialog")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "POLY CLASH • LEGAL",
                            fontFamily = TitanOneFont,
                            fontSize = 18.sp,
                            color = Color(0xFF00E5FF)
                        )
                        Text(
                            text = "Effective Date: December 2026  •  sureshsumi0382@gmail.com",
                            fontFamily = FredokaFont,
                            fontSize = 11.sp,
                            color = Color(0xFF9FB2CC)
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("legal_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close legal notice",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Tab bar (minimum 48.dp height for accessible touch targets)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LegalTab.entries.forEach { tab ->
                        val active = tab == selectedTab
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) Color(0xFF00B2E1) else Color(0xFF17233F))
                                .border(
                                    1.5.dp,
                                    if (active) Color(0xFF9DF6FF) else Color(0xFF2B3D66),
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { selectedTab = tab }
                                .testTag("legal_tab_${tab.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = if (active) Color(0xFF071120) else Color(0xFF9FB2CC),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.size(5.dp))
                            Text(
                                text = tab.label,
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (active) Color(0xFF071120) else Color.White
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Scrollable body
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF091022))
                        .border(1.dp, Color(0xFF243456), RoundedCornerShape(10.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (selectedTab) {
                        LegalTab.PRIVACY -> {
                            LegalSection(
                                title = "1. Data We Collect",
                                body = "Poly Clash stores your player name, graphics/control preferences, high scores, and unlocked badges locally on your device. Optional multiplayer squads and cloud backups process your display nickname, generated UID, and match telemetry strictly to provide real-time gameplay and anti-cheat integrity."
                            )
                            LegalSection(
                                title = "2. Cookies & Web Advertising (AdSense)",
                                body = "When hosted on the web, Poly Clash may display advertisements served by third-party vendors such as Google AdSense. Google uses cookies to serve ads based on prior visits to this site or other websites. You can manage or opt out of personalized advertising anytime at Google Ads Settings (adssettings.google.com)."
                            )
                            LegalSection(
                                title = "3. Children's Privacy & Data Safety",
                                body = "We do not knowingly collect personal contact details such as physical addresses, phone numbers, or sensitive financial credentials inside gameplay. Player-generated names and chat inputs are sanitized before storage or display."
                            )
                            LegalSection(
                                title = "4. Your Rights & Contact",
                                body = "You may clear local game data anytime via app/browser storage settings. For privacy inquiries, data deletion requests, or legal notices, email S.Akilamuthan at sureshsumi0382@gmail.com."
                            )
                        }
                        LegalTab.TERMS -> {
                            LegalSection(
                                title = "1. Acceptance of Terms",
                                body = "By launching or playing Poly Clash on Android or the web, you agree to these Terms & Conditions. If you do not agree, please discontinue use of the game and related services."
                            )
                            LegalSection(
                                title = "2. Fair Play & Anti-Cheat",
                                body = "Automated scripts, packet tampering, memory editing, abusive usernames, and exploits that disrupt multiplayer rooms or leaderboards are prohibited. Poly Clash reserves the right to suspend offending UIDs or rooms."
                            )
                            LegalSection(
                                title = "3. Virtual Progress & Availability",
                                body = "In-game levels, tank evolutions, badges, and cosmetic presets are virtual items with no monetary value. Features, balance tuning, and multiplayer servers may be updated, paused, or modified without prior notice."
                            )
                            LegalSection(
                                title = "4. Limitation of Liability",
                                body = "Poly Clash is provided \"as is\" without warranties of uninterrupted uptime or error-free operation. To the fullest extent permitted by law, the creator is not liable for indirect damages arising from use of the software."
                            )
                        }
                        LegalTab.COPYRIGHT -> {
                            LegalSection(
                                title = "1. Original Brand & Ownership",
                                body = "Poly Clash, its custom geometric logo, launcher icon, Aegis Citadel Level 60 defense architecture, source code, and UI layout are owned and operated by S.Akilamuthan (sureshsumi0382@gmail.com)."
                            )
                            LegalSection(
                                title = "2. Non-Affiliation Notice",
                                body = "Poly Clash is an independent tactical geometric arena shooter. It is NOT affiliated with, sponsored by, or endorsed by diep.io, Addicting Games, or any other third-party studio. All trademarks belong to their respective owners."
                            )
                            LegalSection(
                                title = "3. Assets & Fonts",
                                body = "Gameplay shapes, turrets, drone interception math, and UI artwork are programmatically generated or created specifically for Poly Clash. Open-source font families and Android Jetpack libraries remain governed by their respective Apache 2.0 / SIL OFL licenses."
                            )
                            LegalSection(
                                title = "4. DMCA & Clearance Inquiries",
                                body = "If you believe any content in Poly Clash raises a copyright or trademark concern, contact sureshsumi0382@gmail.com with specific details for prompt review and resolution."
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF00B2E1),
                        contentColor = Color(0xFF071120)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("legal_accept_button")
                ) {
                    Text(
                        text = "GOT IT",
                        fontFamily = TitanOneFont,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun LegalSection(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = title,
            fontFamily = FredokaFont,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = Color(0xFF00E5FF)
        )
        Text(
            text = body,
            fontFamily = FredokaFont,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            color = Color(0xFFE0ECFF)
        )
    }
}
