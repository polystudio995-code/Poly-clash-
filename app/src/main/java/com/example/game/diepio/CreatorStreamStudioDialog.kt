package com.example.game.diepio

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.FredokaFont
import com.example.ui.theme.TitanOneFont

@Composable
fun CreatorStreamStudioDialog(
    config: CreatorStreamConfig,
    sessionState: CreatorStreamSessionState,
    creatorVerified: Boolean,
    onUpdateConfig: (CreatorStreamConfig) -> Unit,
    onStartOrStopStream: () -> Unit,
    onSaveClip: () -> Unit,
    onMicPermissionResult: (Boolean) -> Unit,
    onRefreshMics: () -> Unit,
    onRequestVerification: () -> Unit,
    onDismiss: () -> Unit
) {
    var showStreamKey by remember { mutableStateOf(false) }
    var oauthInfoBanner by remember(config.platform) { mutableStateOf<String?>(null) }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onMicPermissionResult(granted)
    }

    LaunchedEffect(Unit) {
        onRefreshMics()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Color(0xFF0B1326),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(
                2.dp,
                if (sessionState.isLive) Color(0xFFFF4D4D) else Color(0xFF00E5FF)
            ),
            shadowElevation = 18.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 680.dp)
                .heightIn(max = 560.dp)
                .padding(vertical = 8.dp)
                .testTag("creator_stream_studio_dialog")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (sessionState.isLive) Color(0xFF47111A) else Color(0xFF0E2A40)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LiveTv,
                                contentDescription = "Go Live Studio",
                                tint = if (sessionState.isLive) Color(0xFFFF5252) else Color(0xFF00E5FF),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "CREATOR GO LIVE",
                                    fontFamily = TitanOneFont,
                                    fontSize = 17.sp,
                                    color = if (sessionState.isLive) Color(0xFFFF6B6B) else Color(0xFF00E5FF)
                                )
                                if (sessionState.isLive) {
                                    Surface(
                                        color = Color(0xFFFF3D3D),
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = "LIVE ${sessionState.formattedElapsed}",
                                            fontFamily = FredokaFont,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            color = Color.White,
                                            style = TextStyle(fontFeatureSettings = "tnum"),
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "${config.outputDimensionsLabel} • ${config.aspectRatio.label} • ${config.bitrateMbps} Mbps",
                                fontFamily = FredokaFont,
                                fontSize = 11.sp,
                                color = Color(0xFF9FB2CC)
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("stream_studio_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close Go Live Studio",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Creator Verification Gate Banner
                if (!creatorVerified) {
                    Surface(
                        color = Color(0xFF2D220B),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.25.dp, Color(0xFFFFD54F)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Creator AI autopilot requires 100+ verified followers. You can configure stream presets now.",
                                fontFamily = FredokaFont,
                                fontSize = 11.sp,
                                color = Color(0xFFFFE082),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            )
                            OutlinedButton(
                                onClick = onRequestVerification,
                                border = BorderStroke(1.2.dp, Color(0xFFFFD54F)),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("stream_studio_verify_button")
                            ) {
                                Text(
                                    text = "VERIFY",
                                    fontFamily = FredokaFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = Color(0xFFFFD54F)
                                )
                            }
                        }
                    }
                }

                // ---- SECTION 1: PLATFORM & RTMP ----
                StudioSectionCard(title = "STREAM PLATFORM & RTMP") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StreamPlatform.entries.forEach { plat ->
                            val selected = plat == config.platform
                            val accent = Color(plat.accentHex)
                            Box(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) accent.copy(alpha = 0.22f) else Color(0xFF141F38))
                                    .border(
                                        1.5.dp,
                                        if (selected) accent else Color(0xFF283A61),
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        onUpdateConfig(
                                            config.copy(
                                                platform = plat,
                                                customRtmpUrl = plat.defaultRtmpUrl,
                                                bitrateMbps = plat.defaultBitrateMbps
                                            ).clamped()
                                        )
                                    }
                                    .padding(horizontal = 12.dp)
                                    .testTag("stream_platform_${plat.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(accent)
                                    )
                                    Text(
                                        text = plat.shortLabel,
                                        fontFamily = FredokaFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = if (selected) Color.White else Color(0xFFB5C7E0)
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = config.customRtmpUrl,
                        onValueChange = { onUpdateConfig(config.copy(customRtmpUrl = it.take(180))) },
                        singleLine = true,
                        label = { Text("${config.platform.shortLabel} RTMP / RTMPS Server URL", fontFamily = FredokaFont, fontSize = 11.5.sp) },
                        colors = studioFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("stream_rtmp_url_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = config.streamKey,
                            onValueChange = { onUpdateConfig(config.copy(streamKey = it.take(160))) },
                            singleLine = true,
                            visualTransformation = if (showStreamKey) VisualTransformation.None else PasswordVisualTransformation(),
                            label = { Text("Stream Key", fontFamily = FredokaFont, fontSize = 11.5.sp) },
                            placeholder = { Text("Paste key from ${config.platform.shortLabel} Studio", fontFamily = FredokaFont, fontSize = 11.5.sp) },
                            trailingIcon = {
                                IconButton(
                                    onClick = { showStreamKey = !showStreamKey },
                                    modifier = Modifier.testTag("stream_key_visibility_toggle")
                                ) {
                                    Icon(
                                        imageVector = if (showStreamKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = if (showStreamKey) "Hide stream key" else "Show stream key",
                                        tint = Color(0xFF9FB2CC),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            },
                            colors = studioFieldColors(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("stream_key_input")
                        )

                        OutlinedButton(
                            onClick = { oauthInfoBanner = config.platform.oauthNote },
                            border = BorderStroke(1.25.dp, Color(config.platform.accentHex)),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("stream_oauth_placeholder_button")
                        ) {
                            Text(
                                text = "OAUTH",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = Color(config.platform.accentHex)
                            )
                        }
                    }

                    if (!oauthInfoBanner.isNullOrBlank()) {
                        Text(
                            text = oauthInfoBanner.orEmpty(),
                            fontFamily = FredokaFont,
                            fontSize = 10.5.sp,
                            color = Color(0xFFFFE082)
                        )
                    }
                }

                // ---- SECTION 2: ASPECT RATIO & LAYOUT PRESETS ----
                StudioSectionCard(title = "ASPECT RATIO & LAYOUT PRESETS") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StreamAspectRatio.entries.forEach { preset ->
                            val selected = preset == config.aspectRatio
                            Surface(
                                color = if (selected) Color(0xFF10324B) else Color(0xFF141F38),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.75.dp,
                                    if (selected) Color(0xFF00E5FF) else Color(0xFF283A61)
                                ),
                                modifier = Modifier
                                    .width(126.dp)
                                    .heightIn(min = 66.dp)
                                    .clickable { onUpdateConfig(config.copy(aspectRatio = preset)) }
                                    .testTag("stream_aspect_${preset.label.replace(':', 'x')}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.size(26.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val boxMod = when (preset) {
                                            StreamAspectRatio.LANDSCAPE_16_9 -> Modifier.width(24.dp).aspectRatio(16f / 9f)
                                            StreamAspectRatio.VERTICAL_9_16 -> Modifier.height(24.dp).aspectRatio(9f / 16f)
                                            StreamAspectRatio.SQUARE_1_1 -> Modifier.size(20.dp)
                                            StreamAspectRatio.CLASSIC_4_3 -> Modifier.width(22.dp).aspectRatio(4f / 3f)
                                        }
                                        Box(
                                            modifier = boxMod
                                                .background(
                                                    if (selected) Color(0x5500E5FF) else Color(0x336E84A8),
                                                    RoundedCornerShape(3.dp)
                                                )
                                                .border(
                                                    1.5.dp,
                                                    if (selected) Color(0xFF00E5FF) else Color(0xFF8FA5C4),
                                                    RoundedCornerShape(3.dp)
                                                )
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = preset.label,
                                            fontFamily = TitanOneFont,
                                            fontSize = 13.sp,
                                            color = if (selected) Color(0xFF00E5FF) else Color.White
                                        )
                                        Text(
                                            text = preset.subtitle,
                                            fontFamily = FredokaFont,
                                            fontSize = 8.5.sp,
                                            lineHeight = 10.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            color = Color(0xFF9FB2CC)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Show Live Crop-Guide Frame",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = Color.White
                            )
                            Text(
                                text = "Displays translucent ${config.aspectRatio.label} framing brackets during gameplay",
                                fontFamily = FredokaFont,
                                fontSize = 10.sp,
                                color = Color(0xFF9FB2CC)
                            )
                        }
                        Switch(
                            checked = config.showAspectGuide,
                            onCheckedChange = { onUpdateConfig(config.copy(showAspectGuide = it)) },
                            colors = studioSwitchColors(),
                            modifier = Modifier.testTag("stream_aspect_guide_switch")
                        )
                    }
                }

                // ---- SECTION 3: HIGH-QUALITY VIDEO ENCODING ----
                StudioSectionCard(title = "VIDEO ENCODING • ${config.outputDimensionsLabel}") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StreamResolution.entries.forEach { res ->
                            val selected = res == config.resolution
                            ChoicePill(
                                label = res.label,
                                selected = selected,
                                accent = Color(0xFF43FF91),
                                onClick = {
                                    onUpdateConfig(
                                        config.copy(
                                            resolution = res,
                                            bitrateMbps = res.defaultBitrateMbps
                                        ).clamped()
                                    )
                                },
                                testTag = "stream_res_${res.label.lowercase()}"
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        StreamFrameRate.entries.forEach { fr ->
                            val selected = fr == config.frameRate
                            ChoicePill(
                                label = fr.label,
                                selected = selected,
                                accent = Color(0xFF00E5FF),
                                onClick = { onUpdateConfig(config.copy(frameRate = fr)) },
                                testTag = "stream_fps_${fr.fps}"
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val tier = when {
                            config.bitrateMbps >= 25 -> "Ultra 4K"
                            config.bitrateMbps >= 12 -> "Pro HD"
                            config.bitrateMbps >= 6 -> "Crisp HD"
                            else -> "Data Saver"
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Video Bitrate",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = Color.White
                            )
                            Text(
                                text = "${config.bitrateMbps} Mbps • $tier",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                color = Color(0xFF43FF91),
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                        Slider(
                            value = config.bitrateMbps.toFloat(),
                            onValueChange = { value ->
                                onUpdateConfig(config.copy(bitrateMbps = value.toInt()).clamped())
                            },
                            valueRange = config.resolution.minBitrateMbps.toFloat()..config.resolution.maxBitrateMbps.toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = Color(0xFF43FF91),
                                activeTrackColor = Color(0xFF43FF91),
                                inactiveTrackColor = Color(0xFF283A61)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("stream_bitrate_slider")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${config.resolution.minBitrateMbps} Mbps",
                                fontFamily = FredokaFont,
                                fontSize = 10.sp,
                                color = Color(0xFF8FA5C4)
                            )
                            Text(
                                text = "${config.resolution.maxBitrateMbps} Mbps",
                                fontFamily = FredokaFont,
                                fontSize = 10.sp,
                                color = Color(0xFF8FA5C4)
                            )
                        }
                    }
                }

                // ---- SECTION 4: AUDIO & MICROPHONE CONTROLS ----
                StudioSectionCard(title = "AUDIO & MICROPHONE MIXER") {
                    // Permission & External Mic Selector
                    if (!sessionState.hasMicPermission) {
                        Surface(
                            color = Color(0xFF261830),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.2.dp, Color(0xFFFF80AB)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Enable microphone access for live mic capture, external mics & VU metering.",
                                    fontFamily = FredokaFont,
                                    fontSize = 11.sp,
                                    color = Color(0xFFFFC1E3),
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp)
                                )
                                Button(
                                    onClick = { micPermLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFFF4081),
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("stream_mic_permission_button")
                                ) {
                                    Text("ALLOW MIC", fontFamily = FredokaFont, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "MIC INPUT SOURCE",
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            color = Color(0xFF9FB2CC)
                        )
                        IconButton(
                            onClick = onRefreshMics,
                            modifier = Modifier.testTag("stream_refresh_mics_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Rescan external microphones",
                                tint = Color(0xFF00E5FF),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        sessionState.availableMics.forEach { dev ->
                            val selected = dev.id == config.selectedMicDeviceId
                            ChoicePill(
                                label = if (dev.isExternal) "EXT • ${dev.label}" else dev.label,
                                selected = selected,
                                accent = if (dev.isExternal) Color(0xFFFFD54F) else Color(0xFF00E5FF),
                                onClick = { onUpdateConfig(config.copy(selectedMicDeviceId = dev.id)) },
                                testTag = "stream_mic_dev_${dev.id}"
                            )
                        }
                    }

                    // Live Mic VU Meter
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (config.micMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                            contentDescription = "Microphone level",
                            tint = when {
                                config.micMuted -> Color(0xFFFF5252)
                                sessionState.micActive -> Color(0xFF43FF91)
                                else -> Color(0xFF8FA5C4)
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(10.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xFF1A2847))
                        ) {
                            val level = if (config.micMuted) 0f else sessionState.micRmsNormalized
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(level.coerceIn(0f, 1f))
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        when {
                                            level > 0.82f -> Color(0xFFFF5252)
                                            level > 0.55f -> Color(0xFFFFD54F)
                                            else -> Color(0xFF43FF91)
                                        }
                                    )
                            )
                        }
                        OutlinedButton(
                            onClick = { onUpdateConfig(config.copy(micMuted = !config.micMuted)) },
                            border = BorderStroke(
                                1.25.dp,
                                if (config.micMuted) Color(0xFFFF5252) else Color(0xFF43FF91)
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("stream_studio_mic_mute_button")
                        ) {
                            Text(
                                text = if (config.micMuted) "UNMUTE" else "MUTE",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = if (config.micMuted) Color(0xFFFF8A80) else Color(0xFF43FF91)
                            )
                        }
                    }

                    // Mic Volume Slider
                    VolumeSliderRow(
                        label = "Mic Volume",
                        value = config.micVolume,
                        icon = if (config.micMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                        accent = if (config.micMuted) Color(0xFFFF8A80) else Color(0xFF00E5FF),
                        onValueChange = { onUpdateConfig(config.copy(micVolume = it).clamped()) },
                        testTag = "stream_mic_volume_slider"
                    )

                    // Game Audio Volume Slider
                    VolumeSliderRow(
                        label = "Game Audio",
                        value = config.gameVolume,
                        icon = Icons.Filled.VolumeUp,
                        accent = Color(0xFF43FF91),
                        onValueChange = { onUpdateConfig(config.copy(gameVolume = it).clamped()) },
                        testTag = "stream_game_volume_slider"
                    )

                    // Noise Suppression Toggle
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
                                imageVector = Icons.Filled.GraphicEq,
                                contentDescription = "Noise suppression",
                                tint = if (config.noiseSuppression) Color(0xFF00E5FF) else Color(0xFF8FA5C4),
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Noise Suppression",
                                    fontFamily = FredokaFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = Color.White
                                )
                                Text(
                                    text = when {
                                        !config.noiseSuppression -> "Raw microphone signal"
                                        sessionState.noiseSuppressorActive -> "Hardware NoiseSuppressor active"
                                        else -> "Software noise gate active"
                                    },
                                    fontFamily = FredokaFont,
                                    fontSize = 10.sp,
                                    color = if (config.noiseSuppression) Color(0xFF7CE8FF) else Color(0xFF8FA5C4)
                                )
                            }
                        }
                        Switch(
                            checked = config.noiseSuppression,
                            onCheckedChange = { onUpdateConfig(config.copy(noiseSuppression = it)) },
                            colors = studioSwitchColors(),
                            modifier = Modifier.testTag("stream_noise_suppression_switch")
                        )
                    }
                }

                // Status / Honest Transport Note
                Text(
                    text = sessionState.statusNotice
                        ?: "Note: Direct RTMP network encoding requires a native media publisher backend. Go Live activates the local Creator Studio session with real mic capture, game audio mix, aspect framing, floating gameplay bar, and highlight clip saving.",
                    fontFamily = FredokaFont,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    color = if (sessionState.isLive) Color(0xFF9DF6FF) else Color(0xFF8FA5C4)
                )

                if (!sessionState.lastClipMessage.isNullOrBlank()) {
                    Text(
                        text = sessionState.lastClipMessage,
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = Color(0xFF43FF91)
                    )
                }

                // Action Row: SAVE CLIP + GO LIVE / STOP STREAM
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onSaveClip,
                        border = BorderStroke(1.5.dp, Color(0xFF00E5FF)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("stream_studio_save_clip_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MovieCreation,
                            contentDescription = "Save highlight clip",
                            tint = Color(0xFF00E5FF),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "CLIP (${sessionState.savedClipsCount})",
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color(0xFF00E5FF)
                        )
                    }

                    Button(
                        onClick = onStartOrStopStream,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (sessionState.isLive) Color(0xFFFF3D3D) else Color(0xFF00E5FF),
                            contentColor = if (sessionState.isLive) Color.White else Color(0xFF071120)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("stream_go_live_primary_button")
                    ) {
                        Icon(
                            imageVector = if (sessionState.isLive) Icons.Filled.Stop else Icons.Filled.FiberManualRecord,
                            contentDescription = if (sessionState.isLive) "Stop stream" else "Start live stream",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (sessionState.isLive) "STOP STREAM" else "GO LIVE (${config.platform.shortLabel.uppercase()})",
                            fontFamily = TitanOneFont,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        color = Color(0xFF101A33),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Color(0xFF23345B)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                fontFamily = FredokaFont,
                fontWeight = FontWeight.Bold,
                fontSize = 10.5.sp,
                color = Color(0xFF7CE8FF)
            )
            content()
        }
    }
}

@Composable
private fun ChoicePill(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accent.copy(alpha = 0.22f) else Color(0xFF141F38))
            .border(1.5.dp, if (selected) accent else Color(0xFF283A61), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = FredokaFont,
            fontWeight = FontWeight.Bold,
            fontSize = 11.5.sp,
            maxLines = 1,
            color = if (selected) Color.White else Color(0xFFB5C7E0)
        )
    }
}

@Composable
private fun VolumeSliderRow(
    label: String,
    value: Float,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onValueChange: (Float) -> Unit,
    testTag: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(imageVector = icon, contentDescription = label, tint = accent, modifier = Modifier.size(16.dp))
                Text(
                    text = label,
                    fontFamily = FredokaFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    color = Color.White
                )
            }
            Text(
                text = "${(value * 100).toInt()}%",
                fontFamily = FredokaFont,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = accent,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = Color(0xFF283A61)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}

@Composable
private fun studioFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Color(0xFF00E5FF),
    unfocusedBorderColor = Color(0xFF283A61),
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedLabelColor = Color(0xFF00E5FF),
    unfocusedLabelColor = Color(0xFF9FB2CC),
    cursorColor = Color(0xFF00E5FF)
)

@Composable
private fun studioSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = Color(0xFF071120),
    checkedTrackColor = Color(0xFF43FF91),
    uncheckedThumbColor = Color(0xFF9FB2CC),
    uncheckedTrackColor = Color(0xFF23345B)
)
