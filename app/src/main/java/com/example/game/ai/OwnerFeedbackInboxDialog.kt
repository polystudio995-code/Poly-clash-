package com.example.game.ai

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.game.security.OWNER_DISPLAY_NAME
import com.example.ui.theme.FredokaFont
import com.example.ui.theme.TitanOneFont

@Composable
fun OwnerFeedbackInboxDialog(
    isVerifiedOwner: Boolean,
    items: List<PlayerFeedbackItem>,
    onToggleReviewed: (String, Boolean) -> Unit,
    onDeleteItem: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var pinConfigured by remember { mutableStateOf(OwnerPinStore.isPinConfigured(context)) }
    var unlocked by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var pinConfirm by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    var selectedCategory by remember { mutableStateOf<FeedbackCategory?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var toastMsg by remember { mutableStateOf<String?>(null) }

    BackHandler { onDismiss() }

    val filtered = remember(items, selectedCategory, searchQuery) {
        val q = searchQuery.trim().lowercase()
        items.filter { item ->
            (selectedCategory == null || item.categoryEnum() == selectedCategory) &&
                (q.isEmpty() ||
                    item.rawMessage.lowercase().contains(q) ||
                    item.summary.lowercase().contains(q) ||
                    item.playerName.lowercase().contains(q) ||
                    item.language.lowercase().contains(q))
        }
    }

    fun shareExport(title: String, body: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        runCatching {
            context.startActivity(Intent.createChooser(sendIntent, title))
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Color(0xFF0C1528),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(2.dp, Color(0xFF00E5FF)),
            shadowElevation = 18.dp,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 680.dp)
                .heightIn(min = 280.dp, max = 560.dp)
                .padding(vertical = 8.dp)
                .testTag("owner_feedback_inbox_dialog")
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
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
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = Color(0xFF00E5FF),
                            modifier = Modifier.size(24.dp)
                        )
                        Column {
                            Text(
                                text = "OWNER FEEDBACK INBOX",
                                fontFamily = TitanOneFont,
                                fontSize = 15.sp,
                                color = Color(0xFF00E5FF)
                            )
                            Text(
                                text = "Private to $OWNER_DISPLAY_NAME • Players cannot read this",
                                fontFamily = FredokaFont,
                                fontSize = 10.sp,
                                color = Color(0xFF9FB4C8),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("owner_inbox_close")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close owner inbox",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                if (!isVerifiedOwner) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF1A1220))
                            .border(1.dp, Color(0xFFFF6B6B), RoundedCornerShape(14.dp))
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Locked",
                            tint = Color(0xFFFF6B6B),
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "Owner Access Only",
                            fontFamily = TitanOneFont,
                            fontSize = 16.sp,
                            color = Color.White
                        )
                        Text(
                            text = "This inbox is restricted strictly to the verified game owner account.",
                            fontFamily = FredokaFont,
                            fontSize = 12.sp,
                            color = Color(0xFFFFD5D5)
                        )
                    }
                } else if (!unlocked) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0A1224))
                            .border(1.dp, Color(0xFF28426E), RoundedCornerShape(14.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (pinConfigured) "Enter Owner PIN / Passcode" else "Create Your Private Owner PIN",
                            fontFamily = TitanOneFont,
                            fontSize = 14.sp,
                            color = Color.White
                        )
                        Text(
                            text = if (pinConfigured) {
                                "Unlock your private feedback and tank ideas inbox."
                            } else {
                                "First-time setup: choose a 4+ character passcode (stored securely hashed on this device)."
                            },
                            fontFamily = FredokaFont,
                            fontSize = 11.sp,
                            color = Color(0xFF9FB4C8)
                        )
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { pinInput = it.take(24); pinError = null },
                            label = { Text(if (pinConfigured) "Passcode" else "New Passcode (4+ chars)") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color(0xFF00E5FF),
                                unfocusedBorderColor = Color(0xFF2E4873)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("owner_pin_input")
                        )
                        if (!pinConfigured) {
                            OutlinedTextField(
                                value = pinConfirm,
                                onValueChange = { pinConfirm = it.take(24); pinError = null },
                                label = { Text("Confirm Passcode") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = Color(0xFF00E5FF),
                                    unfocusedBorderColor = Color(0xFF2E4873)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (pinError != null) {
                            Text(
                                text = pinError.orEmpty(),
                                fontFamily = FredokaFont,
                                fontSize = 11.sp,
                                color = Color(0xFFFF6B6B)
                            )
                        }
                        Button(
                            onClick = {
                                if (!pinConfigured) {
                                    if (pinInput.trim().length < 4) {
                                        pinError = "Use at least 4 characters."
                                    } else if (pinInput != pinConfirm) {
                                        pinError = "Passcodes do not match."
                                    } else if (OwnerPinStore.setPin(context, pinInput)) {
                                        pinConfigured = true
                                        unlocked = true
                                        pinInput = ""
                                        pinConfirm = ""
                                    }
                                } else {
                                    if (OwnerPinStore.verifyPin(context, pinInput)) {
                                        unlocked = true
                                        pinInput = ""
                                        pinError = null
                                    } else {
                                        pinError = "Incorrect passcode."
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF), contentColor = Color(0xFF071120)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("owner_pin_submit")
                        ) {
                            Text(
                                text = if (pinConfigured) "Unlock Inbox" else "Save PIN & Open Inbox",
                                fontFamily = TitanOneFont,
                                fontSize = 13.sp
                            )
                        }
                    }
                } else {
                    // Unlocked Owner Inbox UI
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search tank ideas, bugs, player...", fontSize = 11.sp) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color(0xFF00E5FF),
                                unfocusedBorderColor = Color(0xFF28426E)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("owner_inbox_search")
                        )
                        OutlinedButton(
                            onClick = {
                                shareExport("Poly Clash Feedback JSON", FeedbackExporter.toJson(filtered))
                                toastMsg = "Prepared JSON export (${filtered.size} items)."
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("JSON", fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                shareExport("Poly Clash Feedback CSV", FeedbackExporter.toCsv(filtered))
                                toastMsg = "Prepared CSV export (${filtered.size} items)."
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("CSV", fontSize = 11.sp)
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    // Category filter chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        InboxFilterChip("All (${items.size})", selectedCategory == null) {
                            selectedCategory = null
                        }
                        FeedbackCategory.entries.forEach { cat ->
                            val count = items.count { it.categoryEnum() == cat }
                            InboxFilterChip("${cat.label} ($count)", selectedCategory == cat) {
                                selectedCategory = cat
                            }
                        }
                    }

                    if (toastMsg != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = toastMsg.orEmpty(),
                            fontFamily = FredokaFont,
                            fontSize = 11.sp,
                            color = Color(0xFF43FF91)
                        )
                    }

                    Spacer(Modifier.height(6.dp))

                    if (filtered.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF091022))
                                .border(1.dp, Color(0xFF243456), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No feedback submissions match yet.",
                                fontFamily = FredokaFont,
                                fontSize = 12.sp,
                                color = Color(0xFF9FB4C8)
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF091022))
                                .border(1.dp, Color(0xFF243456), RoundedCornerShape(12.dp))
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filtered, key = { it.id.ifBlank { "${it.submitterUid}_${it.rawMessage.hashCode()}" } }) { item ->
                                FeedbackCard(
                                    item = item,
                                    onToggleReviewed = { onToggleReviewed(item.id, !item.reviewed) },
                                    onCopyPrompt = {
                                        clipboard.setText(AnnotatedString(item.toAiStudioPrompt()))
                                        toastMsg = "Copied idea prompt to clipboard!"
                                    },
                                    onDelete = { onDeleteItem(item.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InboxFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (selected) Color(0xFF00E5FF) else Color(0xFF13223E),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, if (selected) Color(0xFFE0FAFF) else Color(0xFF2E4873)),
        modifier = Modifier.height(48.dp)
    ) {
        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontFamily = FredokaFont,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color(0xFF071120) else Color(0xFFCBD5E1),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun FeedbackCard(
    item: PlayerFeedbackItem,
    onToggleReviewed: () -> Unit,
    onCopyPrompt: () -> Unit,
    onDelete: () -> Unit
) {
    val badgeColor = when (item.categoryEnum()) {
        FeedbackCategory.NEW_TANK_IDEA -> Color(0xFF00E5FF)
        FeedbackCategory.BUG_REPORT -> Color(0xFFFF6B6B)
        FeedbackCategory.BALANCE_GAMEPLAY -> Color(0xFFFFD54F)
        FeedbackCategory.OTHER -> Color(0xFF9FB4C8)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (item.reviewed) Color(0xFF0E1D28) else Color(0xFF13223E))
            .border(1.dp, if (item.reviewed) Color(0xFF43FF91) else Color(0xFF2B456B), RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${item.categoryEnum().label.uppercase()} • ${item.language.uppercase()}",
                fontFamily = FredokaFont,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = badgeColor
            )
            Text(
                text = "${item.playerName} • ${item.formattedDate()}",
                fontFamily = FredokaFont,
                fontSize = 10.sp,
                color = Color(0xFF9FB4C8)
            )
        }
        Text(
            text = item.summary,
            fontFamily = FredokaFont,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = Color.White
        )
        Text(
            text = "\"${item.rawMessage}\"",
            fontFamily = FredokaFont,
            fontSize = 11.sp,
            color = Color(0xFFCDE0F7)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleReviewed) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = if (item.reviewed) "Mark unreviewed" else "Mark as reviewed",
                    tint = if (item.reviewed) Color(0xFF43FF91) else Color(0xFF94A3B8),
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onCopyPrompt) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = "Copy idea prompt",
                    tint = Color(0xFF00E5FF),
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "Delete feedback",
                    tint = Color(0xFFFF6B6B),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
