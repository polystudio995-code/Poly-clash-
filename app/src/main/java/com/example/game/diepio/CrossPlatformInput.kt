package com.example.game.diepio

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.view.InputDevice
import android.view.MotionEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.FredokaFont
import com.example.ui.theme.TitanOneFont

fun detectInputDevices(context: Context): ConnectedInputStatus {
    return try {
        val pm = context.packageManager
        val uiModeMgr = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        val modeType = uiModeMgr?.currentModeType ?: Configuration.UI_MODE_TYPE_NORMAL
        val isTv = modeType == Configuration.UI_MODE_TYPE_TELEVISION ||
            pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
            @Suppress("DEPRECATION")
            pm.hasSystemFeature(PackageManager.FEATURE_TELEVISION)
        val isDeskMode = modeType == Configuration.UI_MODE_TYPE_DESK
        val isChromeOs = pm.hasSystemFeature("org.chromium.arc") ||
            pm.hasSystemFeature("org.chromium.arc.device_management")
        val isPcFeature = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            pm.hasSystemFeature(PackageManager.FEATURE_PC)
        } else {
            false
        }
        val isTouchScreen = pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
        val isPcOrDesktop = !isTv && (isDeskMode || isChromeOs || isPcFeature)

        var gamepadName: String? = null
        var hasExternalMouse = false
        var hasExternalKeyboard = false
        val ids = InputDevice.getDeviceIds()
        for (id in ids) {
            val dev = InputDevice.getDevice(id) ?: continue
            if (dev.isVirtual) continue
            val src = dev.sources
            val lowerName = dev.name.orEmpty().lowercase()
            // Skip Android emulator virtual/bridge input devices so mobile emulators stay on Mobile Touch
            val isEmulatorHostBridge = lowerName.contains("virtio") ||
                lowerName.contains("goldfish") ||
                lowerName.contains("qemu") ||
                lowerName.contains("ranchu") ||
                lowerName.contains("android_input") ||
                lowerName.contains("virtual")

            val isGamepad = (src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
            val isJoystick = (src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK &&
                dev.getMotionRange(MotionEvent.AXIS_X) != null &&
                dev.getMotionRange(MotionEvent.AXIS_Y) != null
            if ((isGamepad || isJoystick) && !isEmulatorHostBridge && gamepadName == null) {
                gamepadName = dev.name ?: "Controller"
            }

            if ((src and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE && !isEmulatorHostBridge) {
                hasExternalMouse = true
            }
            if ((src and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD &&
                dev.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC &&
                !isEmulatorHostBridge &&
                !lowerName.contains("gpio") &&
                !lowerName.contains("power") &&
                !lowerName.contains("button")
            ) {
                hasExternalKeyboard = true
            }
        }

        val suggestedTvMethod = when {
            hasExternalMouse && hasExternalKeyboard -> TvControlMethod.MOUSE_KEYBOARD
            hasExternalMouse -> TvControlMethod.MOUSE
            hasExternalKeyboard -> TvControlMethod.KEYBOARD
            else -> TvControlMethod.REMOTE
        }

        val hasFullQwerty = context.resources.configuration.keyboard == Configuration.KEYBOARD_QWERTY &&
            context.resources.configuration.hardKeyboardHidden == Configuration.HARDKEYBOARDHIDDEN_NO
        // Priority: real Smart TV -> real Controller -> PC/Laptop/Desktop (even w/ touchscreen) -> Mobile Touch
        val detected = when {
            isTv -> InputMode.TV_REMOTE
            gamepadName != null -> InputMode.GAMEPAD
            isPcOrDesktop -> InputMode.KEYBOARD_MOUSE
            !isTouchScreen && (hasExternalMouse || hasExternalKeyboard || hasFullQwerty) -> InputMode.KEYBOARD_MOUSE
            hasExternalMouse && (hasExternalKeyboard || hasFullQwerty) -> InputMode.KEYBOARD_MOUSE
            else -> InputMode.TOUCH
        }
        ConnectedInputStatus(
            detectedMode = detected,
            gamepadName = gamepadName,
            isTvDevice = isTv,
            hasHardwareKeyboard = hasExternalKeyboard,
            hasMouse = hasExternalMouse,
            isPcOrDesktop = isPcOrDesktop,
            suggestedTvMethod = suggestedTvMethod
        )
    } catch (_: Throwable) {
        ConnectedInputStatus()
    }
}

/**
 * Adds a high-visibility glowing focus ring for Smart TV D-pad remotes and Keyboard navigation.
 */
fun Modifier.tvFocusGlow(accentColor: Color = Color(0xFF00E5FF)): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    this
        .onFocusChanged { focused = it.isFocused }
        .then(
            if (focused) Modifier.border(3.dp, accentColor, RoundedCornerShape(10.dp))
            else Modifier
        )
}

@Composable
fun ControlSettingsTabContent(
    config: ControlConfig,
    inputStatus: ConnectedInputStatus,
    onSelectInputMode: (InputMode) -> Unit,
    onSelectTvControlMethod: (TvControlMethod) -> Unit = {},
    onSensitivityChange: (Float) -> Unit,
    onDeadzoneChange: (Float) -> Unit,
    onJoystickScaleChange: (Float) -> Unit,
    onJoystickOpacityChange: (Float) -> Unit,
    onToggleAutoFire: () -> Unit,
    onToggleRepositionTouch: () -> Unit,
    onResetJoystickPositions: () -> Unit,
    onToggleTvLargeUi: () -> Unit,
    onRebindKey: (ControlAction, Int) -> Unit,
    onRebindGamepad: (ControlAction, Int) -> Unit,
    onResetDefaults: () -> Unit,
    onRebindingStateChanged: (Boolean) -> Unit = {}
) {
    var listeningAction by remember { mutableStateOf<ControlAction?>(null) }
    var listeningGamepad by remember { mutableStateOf(false) }
    var duplicateWarning by remember { mutableStateOf<String?>(null) }
    val resolved = config.resolvedMode(inputStatus.detectedMode)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .onKeyEvent { keyEvent ->
                val target = listeningAction
                if (target != null && keyEvent.type == KeyEventType.KeyDown) {
                    val nativeCode = keyEvent.nativeKeyEvent.keyCode
                    if (nativeCode != android.view.KeyEvent.KEYCODE_BACK &&
                        nativeCode != android.view.KeyEvent.KEYCODE_ESCAPE
                    ) {
                        val dups = if (listeningGamepad) {
                            config.bindings.findDuplicateGamepad(target, nativeCode)
                        } else {
                            config.bindings.findDuplicateKeys(target, nativeCode)
                        }
                        duplicateWarning = if (dups.isNotEmpty()) {
                            "Warning: ${ControlBindings.keyLabel(nativeCode)} is also bound to ${dups.joinToString { it.label }}"
                        } else null
                        if (listeningGamepad) onRebindGamepad(target, nativeCode)
                        else onRebindKey(target, nativeCode)
                    }
                    listeningAction = null
                    onRebindingStateChanged(false)
                    true
                } else {
                    false
                }
            },
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Live Device Status Banner + Auto Toggle
        Surface(
            color = if (inputStatus.isGamepadConnected) Color(0xFF163227) else Color(0xFF1B2738),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(
                1.5.dp,
                if (inputStatus.isGamepadConnected) Color(0xFF43FF91) else Color(0xFF3A4C66)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(if (inputStatus.isGamepadConnected) Color(0xFF43FF91) else Color(0xFF00E5FF))
                    )
                    Column {
                        Text(
                            text = "ACTIVE: ${config.badgeLabel(inputStatus.detectedMode)}",
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = Color.White
                        )
                        Text(
                            text = when {
                                inputStatus.isTvDevice -> "Auto-detected: Smart TV (${inputStatus.suggestedTvMethod.label})"
                                inputStatus.isGamepadConnected -> "Auto-detected: Controller (${inputStatus.gamepadName})"
                                inputStatus.isPcOrDesktop -> "Auto-detected: PC / Laptop"
                                inputStatus.hasMouse && inputStatus.hasHardwareKeyboard -> "Auto-detected: Mouse & Keyboard"
                                else -> "Auto-detected: Mobile Touchscreen"
                            },
                            fontFamily = FredokaFont,
                            fontSize = 9.5.sp,
                            color = Color(0xFF94A3B8)
                        )
                    }
                }
                val isAuto = config.inputMode == InputMode.AUTO
                Surface(
                    color = if (isAuto) Color(0xFF00E5FF) else Color(0xFF263349),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.5.dp, if (isAuto) Color.White else Color(0xFF4E607A)),
                    modifier = Modifier
                        .height(48.dp)
                        .tvFocusGlow()
                        .focusable()
                        .clickable { onSelectInputMode(InputMode.AUTO) }
                        .testTag("input_mode_auto")
                ) {
                    Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = if (isAuto) "AUTO ON" else "AUTO",
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = if (isAuto) Color(0xFF0F172A) else Color.White
                        )
                    }
                }
            }
        }

        // Device Control Mode Cards (Mobile / TV / PC / Controller)
        Text(
            text = "CHOOSE YOUR DEVICE CONTROLS",
            fontFamily = FredokaFont,
            fontWeight = FontWeight.Bold,
            fontSize = 10.5.sp,
            color = Color(0xFFCBD5E1)
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DeviceModeCard(
                title = "Mobile",
                subtitle = "Touch Controls",
                icon = Icons.Filled.TouchApp,
                accent = Color(0xFF43FF91),
                selected = config.inputMode == InputMode.TOUCH || (config.inputMode == InputMode.AUTO && resolved == InputMode.TOUCH),
                explicit = config.inputMode == InputMode.TOUCH,
                onClick = { onSelectInputMode(InputMode.TOUCH) },
                tag = "input_mode_touch",
                modifier = Modifier.weight(1f)
            )
            DeviceModeCard(
                title = "TV",
                subtitle = "Mouse / KB / Remote",
                icon = Icons.Filled.Tv,
                accent = Color(0xFFFFD54F),
                selected = config.inputMode == InputMode.TV_REMOTE || (config.inputMode == InputMode.AUTO && resolved == InputMode.TV_REMOTE),
                explicit = config.inputMode == InputMode.TV_REMOTE,
                onClick = { onSelectInputMode(InputMode.TV_REMOTE) },
                tag = "input_mode_tv_remote",
                modifier = Modifier.weight(1f)
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DeviceModeCard(
                title = "PC / Laptop",
                subtitle = "Mouse & Keyboard",
                icon = Icons.Filled.Keyboard,
                accent = Color(0xFF00E5FF),
                selected = config.inputMode == InputMode.KEYBOARD_MOUSE || (config.inputMode == InputMode.AUTO && resolved == InputMode.KEYBOARD_MOUSE),
                explicit = config.inputMode == InputMode.KEYBOARD_MOUSE,
                onClick = { onSelectInputMode(InputMode.KEYBOARD_MOUSE) },
                tag = "input_mode_keyboard_mouse",
                modifier = Modifier.weight(1f)
            )
            DeviceModeCard(
                title = "Controller",
                subtitle = "Gamepad / Console",
                icon = Icons.Filled.SportsEsports,
                accent = Color(0xFFBF7FF5),
                selected = config.inputMode == InputMode.GAMEPAD || (config.inputMode == InputMode.AUTO && resolved == InputMode.GAMEPAD),
                explicit = config.inputMode == InputMode.GAMEPAD,
                onClick = { onSelectInputMode(InputMode.GAMEPAD) },
                tag = "input_mode_gamepad",
                modifier = Modifier.weight(1f)
            )
        }

        // CUSTOMIZE KEYBINDS panel placed directly below the device selection cards
        if (duplicateWarning != null) {
            Surface(
                color = Color(0xFF332018),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, Color(0xFFFFB74D)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.Warning, contentDescription = null, tint = Color(0xFFFFB74D), modifier = Modifier.size(16.dp))
                    Text(duplicateWarning!!, fontFamily = FredokaFont, fontSize = 10.sp, color = Color(0xFFFFE0B2))
                }
            }
        }

        if (listeningAction != null) {
            Surface(
                color = Color(0xFF291D3A),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.5.dp, Color(0xFFB388FF)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Press any ${if (listeningGamepad) "controller button" else "keyboard key"} for ${listeningAction!!.label} (Back/Esc cancels)...",
                    fontFamily = FredokaFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.5.sp,
                    color = Color(0xFFE1BEE7),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        val showKeyBinds = config.usesKeyboard(inputStatus.detectedMode) || resolved == InputMode.KEYBOARD_MOUSE
        val showPadBinds = config.usesGamepad(inputStatus.detectedMode)
        if (showKeyBinds || showPadBinds) {
            Text(
                text = when {
                    showKeyBinds && showPadBinds -> "CUSTOMIZE KEYBINDS (Keyboard & Gamepad)"
                    showPadBinds -> "CUSTOMIZE KEYBINDS (Controller)"
                    else -> "CUSTOMIZE KEYBINDS"
                },
                fontFamily = FredokaFont,
                fontWeight = FontWeight.Bold,
                fontSize = 10.5.sp,
                color = Color(0xFF00E5FF)
            )
            val dupsSet = config.bindings.allDuplicateKeys()
            val actionsToShow = if (showPadBinds && !showKeyBinds) {
                ControlAction.entries.filter { it in ControlBindings.defaultGamepadBindings().keys }
            } else {
                ControlAction.entries
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (action in actionsToShow) {
                    val isDup = showKeyBinds && action in dupsSet
                    val isKeyListening = listeningAction == action && !listeningGamepad
                    val isPadListening = listeningAction == action && listeningGamepad
                    Surface(
                        color = Color(0xFF1E293B),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (isDup) Color(0xFFFFB74D) else Color(0xFF334155)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isDup) "⚠ ${action.label}" else action.label,
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.5.sp,
                                color = if (isDup) Color(0xFFFFD54F) else Color.White,
                                modifier = Modifier.weight(1f)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (showKeyBinds) {
                                    BindPill(
                                        text = if (isKeyListening) "Press any key..." else ControlBindings.keyLabel(config.bindings.keyFor(action)),
                                        active = isKeyListening,
                                        accent = Color(0xFF00E5FF),
                                        onClick = {
                                            listeningGamepad = false
                                            listeningAction = action
                                            onRebindingStateChanged(true)
                                        }
                                    )
                                }
                                if (showPadBinds && action in ControlBindings.defaultGamepadBindings().keys) {
                                    BindPill(
                                        text = if (isPadListening) "Press any key..." else ControlBindings.keyLabel(config.bindings.gamepadFor(action)),
                                        active = isPadListening,
                                        accent = Color(0xFFBF7FF5),
                                        onClick = {
                                            listeningGamepad = true
                                            listeningAction = action
                                            onRebindingStateChanged(true)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Button(
                onClick = {
                    duplicateWarning = null
                    listeningAction = null
                    onRebindingStateChanged(false)
                    onResetDefaults()
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF334155)),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .tvFocusGlow(Color(0xFFFFB74D))
                    .testTag("reset_controls_defaults")
            ) {
                Icon(Icons.Filled.Restore, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("RESET TO DEFAULT", fontFamily = TitanOneFont, fontSize = 11.sp, color = Color.White)
            }
        }

        // TV Sub-Selector: Mouse / Keyboard / Mouse + KB / Remote
        if (resolved == InputMode.TV_REMOTE) {
            Surface(
                color = Color(0xFF232219),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.5.dp, Color(0xFFFFD54F)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "TV CONTROL METHOD (Choose how to play on TV)",
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        color = Color(0xFFFFE082)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        for (method in TvControlMethod.entries) {
                            val sel = config.tvControlMethod == method
                            Surface(
                                color = if (sel) Color(0xFFFFD54F) else Color(0xFF2A3140),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(if (sel) 2.dp else 1.dp, if (sel) Color.White else Color(0xFF5A657A)),
                                modifier = Modifier
                                    .height(48.dp)
                                    .tvFocusGlow(Color(0xFFFFD54F))
                                    .focusable()
                                    .clickable { onSelectTvControlMethod(method) }
                                    .testTag("tv_method_${method.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = method.label,
                                        fontFamily = FredokaFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = if (sel) Color(0xFF141820) else Color.White
                                    )
                                    Text(
                                        text = method.subtitle,
                                        fontFamily = FredokaFont,
                                        fontSize = 8.5.sp,
                                        color = if (sel) Color(0xFF262D38) else Color(0xFF94A3B8)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick Controls Summary Card for the Active Mode
        Surface(
            color = Color(0xFF172233),
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, Color(0xFF334663)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = config.hintText(inputStatus.detectedMode),
                fontFamily = FredokaFont,
                fontSize = 10.sp,
                color = Color(0xFFCBD5E1),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
            )
        }

        // Mode-Specific Tuning Sliders
        if (resolved == InputMode.TOUCH) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LabeledSlider(
                    label = "Stick Size: ${(config.joystickScale * 100).toInt()}%",
                    value = config.joystickScale,
                    range = 0.75f..1.45f,
                    accent = Color(0xFF43FF91),
                    onChange = onJoystickScaleChange,
                    modifier = Modifier.weight(1f)
                )
                LabeledSlider(
                    label = "Stick Opacity: ${(config.joystickOpacity * 100).toInt()}%",
                    value = config.joystickOpacity,
                    range = 0.35f..1.0f,
                    accent = Color(0xFFBF7FF5),
                    onChange = onJoystickOpacityChange,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LabeledSlider(
                label = "Sensitivity: ${String.format("%.2f", config.sensitivity)}×",
                value = config.sensitivity,
                range = 0.5f..2.0f,
                accent = Color(0xFF00E5FF),
                onChange = onSensitivityChange,
                modifier = Modifier.weight(1f)
            )
            if (resolved == InputMode.GAMEPAD || resolved == InputMode.TOUCH) {
                LabeledSlider(
                    label = "Deadzone: ${(config.deadzone * 100).toInt()}%",
                    value = config.deadzone,
                    range = 0.05f..0.35f,
                    accent = Color(0xFFFFD54F),
                    onChange = onDeadzoneChange,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Context-Sensitive Quick Toggles
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompactToggleChip("AUTO-FIRE", config.autoFireEnabled, Color(0xFFFF8A65), onToggleAutoFire, "ctrl_autofire_switch")
            if (resolved == InputMode.TV_REMOTE || resolved == InputMode.GAMEPAD || resolved == InputMode.KEYBOARD_MOUSE) {
                CompactToggleChip("LARGE HUD", config.tvLargeUi, Color(0xFF00E5FF), onToggleTvLargeUi, "ctrl_tv_scale_switch")
            }
            if (resolved == InputMode.TOUCH) {
                CompactToggleChip("DRAG STICKS", config.repositionTouchMode, Color(0xFF43FF91), onToggleRepositionTouch, "ctrl_drag_sticks_switch")
                Surface(
                    color = Color(0xFF28344A),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, Color(0xFF64748B)),
                    modifier = Modifier
                        .height(48.dp)
                        .clickable(onClick = onResetJoystickPositions)
                        .testTag("reset_joystick_pos")
                ) {
                    Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                        Text("RESET POS", fontFamily = FredokaFont, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = Color.White)
                    }
                }
            }
        }

        if (!(showKeyBinds || showPadBinds)) {
            Button(
                onClick = {
                    duplicateWarning = null
                    listeningAction = null
                    onRebindingStateChanged(false)
                    onResetDefaults()
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF334155)),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .tvFocusGlow(Color(0xFFFFB74D))
                    .testTag("reset_controls_defaults")
            ) {
                Icon(Icons.Filled.Restore, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("RESET TO DEFAULT", fontFamily = TitanOneFont, fontSize = 11.sp, color = Color.White)
            }
        }
    }
}

@Composable
private fun DeviceModeCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    selected: Boolean,
    explicit: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (selected) accent.copy(alpha = 0.22f) else Color(0xFF1F2A3C),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) accent else Color(0xFF3E4F69)),
        modifier = modifier
            .height(58.dp)
            .tvFocusGlow(accent)
            .focusable()
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) accent else Color(0xFF2B3950)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (selected) Color(0xFF0F172A) else Color(0xFFCBD5E1),
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (explicit) "$title ✓" else title,
                    fontFamily = FredokaFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    color = if (selected) Color.White else Color(0xFFE2E8F0)
                )
                Text(
                    text = subtitle,
                    fontFamily = FredokaFont,
                    fontSize = 9.sp,
                    color = if (selected) accent else Color(0xFF94A3B8)
                )
            }
        }
    }
}

@Composable
fun CompatibilitySettingsTabContent(
    compatibilityMode: Boolean,
    usingMemoryFallback: Boolean,
    migrationMessage: String?,
    onToggleCompatibilityMode: () -> Unit,
    onReloadLatestState: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Surface(
            color = Color(0xFF1A2535),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.5.dp, Color(0xFF43FF91)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Color(0xFF43FF91), modifier = Modifier.size(18.dp))
                    Text("Save Schema v$SAVE_SCHEMA_VERSION • Room Protocol v$ROOM_PROTOCOL_VERSION", fontFamily = FredokaFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.White)
                }
                Text(
                    text = "Android API ${Build.VERSION.SDK_INT} • Storage: ${if (usingMemoryFallback) "In-Memory Fallback" else "Persistent Local"} • Frame delta clamped ≤ 0.05s for 30/60/120/144Hz fairness.",
                    fontFamily = FredokaFont,
                    fontSize = 10.sp,
                    color = Color(0xFFB2C4D6)
                )
                if (!migrationMessage.isNullOrBlank()) {
                    Text(
                        text = migrationMessage,
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 9.5.sp,
                        color = Color(0xFFFFD54F)
                    )
                }
            }
        }

        CompactToggleChip(
            label = "COMPATIBILITY MODE (Safe Solo / Restricted Networks)",
            checked = compatibilityMode,
            accent = Color(0xFFFFD54F),
            onToggle = onToggleCompatibilityMode,
            tag = "ctrl_compat_mode_switch"
        )

        Button(
            onClick = onReloadLatestState,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00838F)),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .tvFocusGlow()
                .testTag("reload_latest_build_button")
        ) {
            Icon(Icons.Filled.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("RELOAD LATEST STATE", fontFamily = TitanOneFont, fontSize = 11.5.sp, color = Color.White)
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(label, fontFamily = FredokaFont, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = Color(0xFFE2E8F0))
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = Color(0xFF334155))
        )
    }
}

@Composable
private fun CompactToggleChip(
    label: String,
    checked: Boolean,
    accent: Color,
    onToggle: () -> Unit,
    tag: String
) {
    Surface(
        color = Color(0xFF232C42),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.5.dp, if (checked) accent else Color(0xFF4D5870))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(label, fontFamily = FredokaFont, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = Color.White)
            Switch(
                checked = checked,
                onCheckedChange = { onToggle() },
                colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF142030), checkedTrackColor = accent),
                modifier = Modifier.testTag(tag)
            )
        }
    }
}

@Composable
private fun BindPill(text: String, active: Boolean, accent: Color, onClick: () -> Unit) {
    Surface(
        color = if (active) accent else Color(0xFF0F172A),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.5.dp, accent),
        modifier = Modifier
            .height(48.dp)
            .tvFocusGlow(accent)
            .focusable()
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
            Text(
                text = text,
                fontFamily = FredokaFont,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp,
                color = if (active) Color(0xFF0F172A) else Color.White
            )
        }
    }
}
