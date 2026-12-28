package com.example.game.security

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.ui.theme.FredokaFont
import com.example.ui.theme.TitanOneFont

@Composable
fun OwnerSecurityCenterDialog(
    healthChecks: List<SecurityCheckItem>,
    reports: List<SecurityReport>,
    bannedPlayers: List<BannedPlayer>,
    statusMessage: String?,
    onBanAndKick: (uid: String, name: String, reason: String, roomCode: String?, reportId: String?) -> Unit,
    onDismissReport: (reportId: String) -> Unit,
    onUnbanPlayer: (uid: String) -> Unit,
    onDismiss: () -> Unit,
    aiAuditState: AiAuditUiState = AiAuditUiState.Idle,
    onRunAiAudit: () -> Unit = {}
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var manualUid by remember { mutableStateOf("") }
    var manualName by remember { mutableStateOf("") }
    var manualReason by remember { mutableStateOf("Cheating / Hack tool") }
    val openReports = remember(reports) { reports.filter { it.status == "OPEN" } }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xF7111824),
            border = BorderStroke(2.5.dp, Color(0xFF00E5FF)),
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth(0.94f)
                .padding(vertical = 10.dp)
                .testTag("owner_security_dialog")
        ) {
            Column(
                modifier = Modifier.padding(14.dp)
            ) {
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
                                .background(Color(0x3300E5FF)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = "Security Center",
                                tint = Color(0xFF00E5FF),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "OWNER SECURITY CENTER",
                                fontFamily = TitanOneFont,
                                fontSize = 16.sp,
                                color = Color(0xFF00E5FF)
                            )
                            Text(
                                text = "Owner: $OWNER_DISPLAY_NAME • Private to $OWNER_ADMIN_EMAIL",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                color = Color(0xFF9FB4C8)
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_security_dialog")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecurityTabPill("HEALTH", selectedTab == 0, Color(0xFF43FF91)) { selectedTab = 0 }
                    SecurityTabPill("AI CHECK", selectedTab == 1, Color(0xFFB388FF)) { selectedTab = 1 }
                    SecurityTabPill("ALERTS (${openReports.size})", selectedTab == 2, Color(0xFFFF8A65)) { selectedTab = 2 }
                    SecurityTabPill("BANNED (${bannedPlayers.size})", selectedTab == 3, Color(0xFFFF5252)) { selectedTab = 3 }
                }

                if (!statusMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = statusMessage,
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        color = Color(0xFF43FF91)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    when (selectedTab) {
                        0 -> {
                            for (item in healthChecks) {
                                Surface(
                                    color = Color(0xFF1A2535),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (item.ok) Color(0x5543FF91) else Color(0x88FFD54F)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (item.ok) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                            contentDescription = null,
                                            tint = if (item.ok) Color(0xFF43FF91) else Color(0xFFFFD54F),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                fontFamily = FredokaFont,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.5.sp,
                                                color = Color.White
                                            )
                                            Text(
                                                text = item.detail,
                                                fontFamily = FredokaFont,
                                                fontSize = 10.sp,
                                                color = Color(0xFFB2C4D6)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        1 -> {
                            AiSecurityAuditPanel(
                                state = aiAuditState,
                                onRunAiAudit = onRunAiAudit
                            )
                        }

                        2 -> {
                            if (openReports.isEmpty()) {
                                Surface(
                                    color = Color(0xFF182433),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(Icons.Filled.Shield, contentDescription = null, tint = Color(0xFF43FF91), modifier = Modifier.size(30.dp))
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text("No Active Hacker Alerts", fontFamily = FredokaFont, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                                        Text("Real-time anti-cheat is watching all multiplayer matches.", fontFamily = FredokaFont, fontSize = 10.5.sp, color = Color(0xFF9FB4C8), textAlign = TextAlign.Center)
                                    }
                                }
                            } else {
                                for (rep in openReports) {
                                    val sev = rep.severityEnum()
                                    Surface(
                                        color = Color(0xFF211C24),
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.5.dp, Color(sev.colorHex)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Surface(color = Color(sev.colorHex), shape = RoundedCornerShape(4.dp)) {
                                                        Text(
                                                            text = sev.label,
                                                            fontFamily = FredokaFont,
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 8.5.sp,
                                                            color = Color(0xFF121212),
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                    Text(
                                                        text = "${rep.reportedName} • ${rep.reason}",
                                                        fontFamily = FredokaFont,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 11.sp,
                                                        color = Color.White
                                                    )
                                                }
                                                Text(
                                                    text = "${rep.details} (Room: ${rep.roomCode})",
                                                    fontFamily = FredokaFont,
                                                    fontSize = 9.5.sp,
                                                    color = Color(0xFFD0C4CC)
                                                )
                                                Text(
                                                    text = "UID: ${rep.reportedUid.take(18)}",
                                                    fontFamily = FredokaFont,
                                                    fontSize = 8.5.sp,
                                                    color = Color(0xFF8C9AAD)
                                                )
                                            }
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Button(
                                                    onClick = {
                                                        onBanAndKick(
                                                            rep.reportedUid,
                                                            rep.reportedName,
                                                            rep.reason,
                                                            rep.roomCode.takeIf { it != "GLOBAL" },
                                                            rep.id
                                                        )
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935)),
                                                    shape = RoundedCornerShape(6.dp),
                                                    modifier = Modifier.height(48.dp).testTag("ban_report_${rep.id}")
                                                ) {
                                                    Text("BAN", fontFamily = TitanOneFont, fontSize = 10.sp, color = Color.White)
                                                }
                                                Surface(
                                                    color = Color(0xFF334155),
                                                    shape = RoundedCornerShape(6.dp),
                                                    modifier = Modifier
                                                        .clickable { onDismissReport(rep.id) }
                                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                                ) {
                                                    Text("DISMISS", fontFamily = FredokaFont, fontWeight = FontWeight.Bold, fontSize = 9.sp, color = Color.White)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        3 -> {
                            Surface(
                                color = Color(0xFF1A2535),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("MANUAL BAN PLAYER", fontFamily = FredokaFont, fontWeight = FontWeight.Bold, fontSize = 10.5.sp, color = Color(0xFFFF8A80))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        OutlinedTextField(
                                            value = manualUid,
                                            onValueChange = { manualUid = it.trim().take(128) },
                                            label = { Text("Player UID", fontSize = 10.sp) },
                                            singleLine = true,
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedTextColor = Color.White,
                                                unfocusedTextColor = Color.White,
                                                focusedBorderColor = Color(0xFFFF5252),
                                                unfocusedBorderColor = Color(0xFF475569)
                                            ),
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = manualName,
                                            onValueChange = { manualName = it.take(20) },
                                            label = { Text("Name", fontSize = 10.sp) },
                                            singleLine = true,
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedTextColor = Color.White,
                                                unfocusedTextColor = Color.White,
                                                focusedBorderColor = Color(0xFFFF5252),
                                                unfocusedBorderColor = Color(0xFF475569)
                                            ),
                                            modifier = Modifier.weight(0.7f)
                                        )
                                        Button(
                                            onClick = {
                                                if (manualUid.isNotBlank()) {
                                                    onBanAndKick(manualUid, manualName.ifBlank { "Banned Player" }, manualReason, null, null)
                                                    manualUid = ""
                                                    manualName = ""
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935)),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.height(48.dp).testTag("manual_ban_button")
                                        ) {
                                            Text("BAN", fontFamily = TitanOneFont, fontSize = 11.sp, color = Color.White)
                                        }
                                    }
                                }
                            }
                            if (bannedPlayers.isEmpty()) {
                                Text("No banned players yet.", fontFamily = FredokaFont, fontSize = 11.sp, color = Color(0xFF9FB4C8), modifier = Modifier.padding(8.dp))
                            } else {
                                for (bp in bannedPlayers) {
                                    Surface(
                                        color = Color(0xFF281A1D),
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, Color(0x88FF5252)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("${bp.displayName} (${bp.uid.take(12)}...)", fontFamily = FredokaFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.White)
                                                Text(bp.reason, fontFamily = FredokaFont, fontSize = 9.5.sp, color = Color(0xFFFFB4B4))
                                            }
                                            Button(
                                                onClick = { onUnbanPlayer(bp.uid) },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF334155)),
                                                shape = RoundedCornerShape(6.dp),
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Text("UNBAN", fontFamily = FredokaFont, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = Color.White)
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
    }
}

@Composable
private fun AiSecurityAuditPanel(
    state: AiAuditUiState,
    onRunAiAudit: () -> Unit
) {
    val isLoading = state is AiAuditUiState.Loading
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = onRunAiAudit,
            enabled = !isLoading,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF7C4DFF),
                disabledContainerColor = Color(0xFF4A3A7A)
            ),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("run_ai_security_scan")
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = "AI ENGINE SCANNING...",
                    fontFamily = TitanOneFont,
                    fontSize = 11.sp,
                    color = Color.White
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = "Run AI security check",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = if (state is AiAuditUiState.Success) "RE-RUN FULL AI CHECK" else "RUN FULL AI CHECK",
                    fontFamily = TitanOneFont,
                    fontSize = 11.5.sp,
                    color = Color.White
                )
            }
        }

        when (state) {
            is AiAuditUiState.Idle -> {
                Surface(
                    color = Color(0xFF182433),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Color(0x55B388FF)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = Color(0xFFB388FF),
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = "Private AI Security & Health Engine",
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            color = Color.White
                        )
                        Text(
                            text = "Scans device protections, anti-cheat alerts, banned players, passes, and match telemetry for you only.",
                            fontFamily = FredokaFont,
                            fontSize = 10.sp,
                            color = Color(0xFFB2C4D6),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            is AiAuditUiState.Loading -> {
                Surface(
                    color = Color(0xFF1D1B2E),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Color(0x77B388FF)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CircularProgressIndicator(
                            color = Color(0xFFB388FF),
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = "Analyzing security rules, alerts, and game health...",
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.5.sp,
                            color = Color(0xFFD9C7FF),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            is AiAuditUiState.Error -> {
                Surface(
                    color = Color(0xFF281A1D),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.5.dp, Color(0xFFFF5252)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = "Error",
                            tint = Color(0xFFFF5252),
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "AI Check Failed",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                color = Color(0xFFFF8A80)
                            )
                            Text(
                                text = state.message,
                                fontFamily = FredokaFont,
                                fontSize = 10.sp,
                                color = Color(0xFFFFD6D6)
                            )
                        }
                    }
                }
            }

            is AiAuditUiState.Success -> {
                val report = state.report
                val statusColor = when (report.overallStatus.uppercase()) {
                    "SAFE" -> Color(0xFF43FF91)
                    "ALERT" -> Color(0xFFFF5252)
                    else -> Color(0xFFFFD54F)
                }

                Surface(
                    color = Color(0xFF1A2535),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.5.dp, statusColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = statusColor,
                                    shape = RoundedCornerShape(5.dp)
                                ) {
                                    Text(
                                        text = report.overallStatus.uppercase(),
                                        fontFamily = TitanOneFont,
                                        fontSize = 9.5.sp,
                                        color = Color(0xFF0F172A),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = "RISK ${report.riskScore}/100",
                                    fontFamily = FredokaFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = statusColor
                                )
                            }
                            Text(
                                text = report.modelUsed,
                                fontFamily = FredokaFont,
                                fontSize = 9.sp,
                                color = Color(0xFF8C9AAD)
                            )
                        }
                        Text(
                            text = report.summary,
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = Color.White
                        )
                    }
                }

                if (report.flaggedPlayers.isNotEmpty()) {
                    AiAuditListCard(
                        title = "FLAGGED PLAYERS",
                        items = report.flaggedPlayers,
                        accent = Color(0xFFFF5252),
                        bg = Color(0xFF281A1D)
                    )
                }

                if (report.findings.isNotEmpty()) {
                    AiAuditListCard(
                        title = "KEY FINDINGS",
                        items = report.findings,
                        accent = Color(0xFFB388FF),
                        bg = Color(0xFF1D1B2E)
                    )
                }

                if (report.recommendations.isNotEmpty()) {
                    AiAuditListCard(
                        title = "RECOMMENDED ACTIONS",
                        items = report.recommendations,
                        accent = Color(0xFF00E5FF),
                        bg = Color(0xFF152530)
                    )
                }
            }
        }
    }
}

@Composable
private fun AiAuditListCard(
    title: String,
    items: List<String>,
    accent: Color,
    bg: Color
) {
    Surface(
        color = bg,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                fontFamily = FredokaFont,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = accent
            )
            for (item in items) {
                Text(
                    text = "• $item",
                    fontFamily = FredokaFont,
                    fontSize = 10.sp,
                    color = Color(0xFFE2E8F0)
                )
            }
        }
    }
}

@Composable
private fun SecurityTabPill(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    Surface(
        color = if (selected) accent else Color(0xFF1E293B),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.5.dp, if (selected) Color.White else Color(0xFF334155)),
        modifier = Modifier
            .height(48.dp)
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontFamily = FredokaFont,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = if (selected) Color(0xFF0F172A) else Color.White
            )
        }
    }
}

@Composable
fun AccountBannedOverlay(ban: BannedPlayer) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xEE12090B)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color(0xFF231317),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(2.5.dp, Color(0xFFFF5252)),
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(0.9f)
                .testTag("account_banned_overlay")
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Filled.Block, contentDescription = "Suspended", tint = Color(0xFFFF5252), modifier = Modifier.size(44.dp))
                Spacer(modifier = Modifier.height(10.dp))
                Text("ACCOUNT SUSPENDED", fontFamily = TitanOneFont, fontSize = 20.sp, color = Color(0xFFFF5252))
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Access to multiplayer has been blocked for this account.\nReason: ${ban.reason}",
                    fontFamily = FredokaFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = Color(0xFFFFD6D6),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
