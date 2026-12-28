package com.example.game.diepio

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.FredokaFont
import com.example.ui.theme.TitanOneFont

@Composable
fun GraphicsSettingsDialog(
    config: GraphicsConfig,
    hardwareInfo: DeviceHardwareInfo?,
    effectiveQualityLabel: String,
    liveFps: Int,
    onSelectQuality: (GraphicsQuality) -> Unit,
    onSelectFps: (FpsTarget) -> Unit,
    onSelectClarity: (RenderClarity) -> Unit,
    onToggleShowFps: () -> Unit,
    onAutoTune: () -> Unit,
    onDismiss: () -> Unit,
    controlConfig: ControlConfig = ControlConfig(),
    inputStatus: ConnectedInputStatus = ConnectedInputStatus(),
    usingMemoryFallback: Boolean = false,
    migrationMessage: String? = null,
    onSelectInputMode: (InputMode) -> Unit = {},
    onSelectTvControlMethod: (TvControlMethod) -> Unit = {},
    onSensitivityChange: (Float) -> Unit = {},
    onDeadzoneChange: (Float) -> Unit = {},
    onJoystickScaleChange: (Float) -> Unit = {},
    onJoystickOpacityChange: (Float) -> Unit = {},
    onToggleControlAutoFire: () -> Unit = {},
    onToggleRepositionTouch: () -> Unit = {},
    onResetJoystickPositions: () -> Unit = {},
    onToggleTvLargeUi: () -> Unit = {},
    onRebindKey: (ControlAction, Int) -> Unit = { _, _ -> },
    onRebindGamepad: (ControlAction, Int) -> Unit = { _, _ -> },
    onResetControlDefaults: () -> Unit = {},
    onToggleCompatibilityMode: () -> Unit = {},
    onReloadLatestState: () -> Unit = {},
    onRebindingStateChanged: (Boolean) -> Unit = {}
) {
    val selectedTab = remember { androidx.compose.runtime.mutableIntStateOf(0) }
    BackHandler {
        onRebindingStateChanged(false)
        onDismiss()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xAA000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    onRebindingStateChanged(false)
                    onDismiss()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color(0xF7182030),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(2.5.dp, Color(0xFF00E5FF)),
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth(0.94f)
                .heightIn(max = 370.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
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
                            imageVector = Icons.Filled.Tune,
                            contentDescription = "Settings",
                            tint = Color(0xFF00E5FF),
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "SETTINGS",
                                fontFamily = TitanOneFont,
                                fontSize = 18.sp,
                                color = Color.White
                            )
                            Text(
                                text = buildString {
                                    if (hardwareInfo != null) {
                                        append(hardwareInfo.summaryLabel)
                                    } else {
                                        append("Adaptive Device Mode")
                                    }
                                    if (liveFps > 0) append("  ·  ${liveFps} FPS")
                                },
                                fontFamily = FredokaFont,
                                fontSize = 10.5.sp,
                                color = Color(0xFF8CEEFF)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (selectedTab.intValue == 0) {
                            Surface(
                                color = Color(0xFF23304A),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.5.dp, Color(0xFF43FF91)),
                                modifier = Modifier
                                    .height(48.dp)
                                    .tvFocusGlow(Color(0xFF43FF91))
                                    .clickable(onClick = onAutoTune)
                                    .testTag("auto_tune_graphics_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = "Auto-tune",
                                        tint = Color(0xFF43FF91),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "AUTO-TUNE",
                                        fontFamily = FredokaFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.5.sp,
                                        color = Color(0xFF43FF91)
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = {
                                onRebindingStateChanged(false)
                                onDismiss()
                            },
                            modifier = Modifier.tvFocusGlow().testTag("close_graphics_button")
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

                // Tabs: GRAPHICS | CONTROLS | COMPAT
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsChoiceChip("GRAPHICS", selectedTab.intValue == 0, Color(0xFF00E5FF), "settings_tab_graphics") {
                        onRebindingStateChanged(false)
                        selectedTab.intValue = 0
                    }
                    SettingsChoiceChip("CONTROLS", selectedTab.intValue == 1, Color(0xFF43FF91), "settings_tab_controls") {
                        selectedTab.intValue = 1
                    }
                    SettingsChoiceChip("COMPAT", selectedTab.intValue == 2, Color(0xFFFFD54F), "settings_tab_compat") {
                        onRebindingStateChanged(false)
                        selectedTab.intValue = 2
                    }
                }

                if (selectedTab.intValue == 1) {
                    ControlSettingsTabContent(
                        config = controlConfig,
                        inputStatus = inputStatus,
                        onSelectInputMode = onSelectInputMode,
                        onSelectTvControlMethod = onSelectTvControlMethod,
                        onSensitivityChange = onSensitivityChange,
                        onDeadzoneChange = onDeadzoneChange,
                        onJoystickScaleChange = onJoystickScaleChange,
                        onJoystickOpacityChange = onJoystickOpacityChange,
                        onToggleAutoFire = onToggleControlAutoFire,
                        onToggleRepositionTouch = onToggleRepositionTouch,
                        onResetJoystickPositions = onResetJoystickPositions,
                        onToggleTvLargeUi = onToggleTvLargeUi,
                        onRebindKey = onRebindKey,
                        onRebindGamepad = onRebindGamepad,
                        onResetDefaults = onResetControlDefaults,
                        onRebindingStateChanged = onRebindingStateChanged
                    )
                } else if (selectedTab.intValue == 2) {
                    CompatibilitySettingsTabContent(
                        compatibilityMode = controlConfig.compatibilityMode,
                        usingMemoryFallback = usingMemoryFallback,
                        migrationMessage = migrationMessage,
                        onToggleCompatibilityMode = onToggleCompatibilityMode,
                        onReloadLatestState = onReloadLatestState
                    )
                } else {

                // 1. Quality Tier Row
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "QUALITY",
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = Color(0xFFCCCCCC)
                        )
                        val activeDesc = if (config.quality == GraphicsQuality.AUTO) {
                            "Active: $effectiveQualityLabel · ${config.quality.description}"
                        } else {
                            config.quality.description
                        }
                        Text(
                            text = activeDesc,
                            fontFamily = FredokaFont,
                            fontSize = 10.sp,
                            color = Color(0xFFFFD54F)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        for (q in GraphicsQuality.entries) {
                            SettingsChoiceChip(
                                label = q.label,
                                selected = config.quality == q,
                                accentColor = if (q == GraphicsQuality.AUTO) Color(0xFF43FF91) else Color(0xFF00E5FF),
                                testTag = "gfx_quality_${q.name.lowercase()}",
                                onClick = { onSelectQuality(q) }
                            )
                        }
                    }
                }

                // 2. FPS Target Row
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.Speed, contentDescription = null, tint = Color(0xFFCCCCCC), modifier = Modifier.size(14.dp))
                            Text(
                                text = "FRAME RATE (FPS)",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = Color(0xFFCCCCCC)
                            )
                        }
                        Text(
                            text = config.fpsTarget.description,
                            fontFamily = FredokaFont,
                            fontSize = 10.sp,
                            color = Color(0xFF6CF0EC)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        for (f in FpsTarget.entries) {
                            SettingsChoiceChip(
                                label = f.label,
                                selected = config.fpsTarget == f,
                                accentColor = Color(0xFFFFD54F),
                                testTag = "gfx_fps_${f.name.lowercase()}",
                                onClick = { onSelectFps(f) }
                            )
                        }
                    }
                }

                // 3. Clarity & Sharpness + Live FPS Counter
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color(0xFFCCCCCC), modifier = Modifier.size(14.dp))
                            Text(
                                text = "CLARITY",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = Color(0xFFCCCCCC)
                            )
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            for (c in RenderClarity.entries) {
                                SettingsChoiceChip(
                                    label = c.label,
                                    selected = config.clarity == c,
                                    accentColor = Color(0xFFBF7FF5),
                                    testTag = "gfx_clarity_${c.name.lowercase()}",
                                    onClick = { onSelectClarity(c) }
                                )
                            }
                        }
                    }

                    Surface(
                        color = Color(0xFF232C42),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.5.dp, if (config.showFps) Color(0xFF43FF91) else Color(0xFF4D5870))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "FPS HUD",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                color = Color.White
                            )
                            Switch(
                                checked = config.showFps,
                                onCheckedChange = { onToggleShowFps() },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFF142030),
                                    checkedTrackColor = Color(0xFF43FF91)
                                ),
                                modifier = Modifier.testTag("toggle_show_fps_switch")
                            )
                        }
                    }
                }

                } // end GRAPHICS tab

                // Done button
                Button(
                    onClick = {
                        onRebindingStateChanged(false)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00B2E1)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .tvFocusGlow(Color.White)
                        .testTag("graphics_done_button")
                ) {
                    Text(
                        text = "DONE",
                        fontFamily = TitanOneFont,
                        fontSize = 15.sp,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsChoiceChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) accentColor else Color(0xFF263044),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) Color.White else Color(0xFF4A5873)),
        modifier = Modifier
            .height(48.dp)
            .tvFocusGlow(accentColor)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontFamily = FredokaFont,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                color = if (selected) Color(0xFF121824) else Color.White
            )
        }
    }
}
