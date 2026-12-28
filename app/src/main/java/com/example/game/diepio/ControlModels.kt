package com.example.game.diepio

import android.view.KeyEvent

const val SAVE_SCHEMA_VERSION = 2
const val ROOM_PROTOCOL_VERSION = 1

enum class TvControlMethod(val label: String, val shortLabel: String, val subtitle: String) {
    MOUSE("Mouse", "MOUSE", "Pointer aim & click"),
    KEYBOARD("Keyboard", "KB", "WASD / Arrows + keys"),
    MOUSE_KEYBOARD("Mouse + KB", "MOUSE+KB", "Aim w/ mouse, move w/ keys"),
    REMOTE("Remote", "REMOTE", "TV D-Pad + OK button")
}

enum class InputMode(val label: String, val shortLabel: String, val subtitle: String) {
    AUTO("Auto", "AUTO", "Match connected device"),
    TOUCH("Mobile", "TOUCH", "Touch joysticks"),
    TV_REMOTE("TV", "TV", "Mouse / KB / Remote"),
    KEYBOARD_MOUSE("PC / Laptop", "PC", "Mouse & Keyboard"),
    GAMEPAD("Controller", "PAD", "Gamepad / Console")
}

enum class ControlAction(val label: String) {
    MOVE_UP("Move Up"),
    MOVE_DOWN("Move Down"),
    MOVE_LEFT("Move Left"),
    MOVE_RIGHT("Move Right"),
    SHOOT("Shoot / Fire"),
    DASH_ABILITY("Dash / Boost"),
    TOGGLE_AUTO_FIRE("Toggle Auto-Fire"),
    UPGRADE_TREE("Open / Close Tier"),
    SPIN_SPECIAL("Spin / Special"),
    PET_SKILL("Pet Ability"),
    UPGRADE_1("Upgrade Stat 1"),
    UPGRADE_2("Upgrade Stat 2"),
    UPGRADE_3("Upgrade Stat 3"),
    UPGRADE_4("Upgrade Stat 4"),
    PAUSE("Pause / Menu")
}

data class ControlBindings(
    val keyMap: Map<ControlAction, Int> = defaultKeyBindings(),
    val gamepadMap: Map<ControlAction, Int> = defaultGamepadBindings()
) {
    fun keyFor(action: ControlAction): Int = keyMap[action] ?: defaultKeyBindings()[action] ?: KeyEvent.KEYCODE_UNKNOWN
    fun gamepadFor(action: ControlAction): Int = gamepadMap[action] ?: defaultGamepadBindings()[action] ?: KeyEvent.KEYCODE_UNKNOWN

    fun withKey(action: ControlAction, keyCode: Int): ControlBindings =
        copy(keyMap = keyMap + (action to keyCode))

    fun withGamepad(action: ControlAction, keyCode: Int): ControlBindings =
        copy(gamepadMap = gamepadMap + (action to keyCode))

    fun findDuplicateKeys(targetAction: ControlAction, keyCode: Int): List<ControlAction> {
        if (keyCode == KeyEvent.KEYCODE_UNKNOWN) return emptyList()
        return keyMap.entries
            .filter { it.key != targetAction && it.value == keyCode }
            .map { it.key }
    }

    fun findDuplicateGamepad(targetAction: ControlAction, keyCode: Int): List<ControlAction> {
        if (keyCode == KeyEvent.KEYCODE_UNKNOWN) return emptyList()
        return gamepadMap.entries
            .filter { it.key != targetAction && it.value == keyCode }
            .map { it.key }
    }

    fun allDuplicateKeys(): Set<ControlAction> {
        val counts = keyMap.values.groupingBy { it }.eachCount()
        return keyMap.filter { (counts[it.value] ?: 0) > 1 }.keys
    }

    companion object {
        fun defaultKeyBindings(): Map<ControlAction, Int> = mapOf(
            ControlAction.MOVE_UP to KeyEvent.KEYCODE_W,
            ControlAction.MOVE_DOWN to KeyEvent.KEYCODE_S,
            ControlAction.MOVE_LEFT to KeyEvent.KEYCODE_A,
            ControlAction.MOVE_RIGHT to KeyEvent.KEYCODE_D,
            ControlAction.SHOOT to KeyEvent.KEYCODE_SPACE,
            ControlAction.DASH_ABILITY to KeyEvent.KEYCODE_SHIFT_LEFT,
            ControlAction.TOGGLE_AUTO_FIRE to KeyEvent.KEYCODE_E,
            ControlAction.UPGRADE_TREE to KeyEvent.KEYCODE_T,
            ControlAction.SPIN_SPECIAL to KeyEvent.KEYCODE_C,
            ControlAction.PET_SKILL to KeyEvent.KEYCODE_Q,
            ControlAction.UPGRADE_1 to KeyEvent.KEYCODE_1,
            ControlAction.UPGRADE_2 to KeyEvent.KEYCODE_2,
            ControlAction.UPGRADE_3 to KeyEvent.KEYCODE_3,
            ControlAction.UPGRADE_4 to KeyEvent.KEYCODE_4,
            ControlAction.PAUSE to KeyEvent.KEYCODE_P
        )

        fun defaultGamepadBindings(): Map<ControlAction, Int> = mapOf(
            ControlAction.SHOOT to KeyEvent.KEYCODE_BUTTON_R2,
            ControlAction.DASH_ABILITY to KeyEvent.KEYCODE_BUTTON_A,
            ControlAction.PET_SKILL to KeyEvent.KEYCODE_BUTTON_R1,
            ControlAction.UPGRADE_1 to KeyEvent.KEYCODE_DPAD_UP,
            ControlAction.UPGRADE_2 to KeyEvent.KEYCODE_DPAD_RIGHT,
            ControlAction.UPGRADE_3 to KeyEvent.KEYCODE_DPAD_DOWN,
            ControlAction.UPGRADE_4 to KeyEvent.KEYCODE_DPAD_LEFT,
            ControlAction.PAUSE to KeyEvent.KEYCODE_BUTTON_START
        )

        fun keyLabel(keyCode: Int): String = when (keyCode) {
            KeyEvent.KEYCODE_UNKNOWN -> "NONE"
            KeyEvent.KEYCODE_SPACE -> "SPACE"
            KeyEvent.KEYCODE_SHIFT_LEFT -> "L-SHIFT"
            KeyEvent.KEYCODE_SHIFT_RIGHT -> "R-SHIFT"
            KeyEvent.KEYCODE_CTRL_LEFT -> "L-CTRL"
            KeyEvent.KEYCODE_ENTER -> "ENTER"
            KeyEvent.KEYCODE_ESCAPE -> "ESC"
            KeyEvent.KEYCODE_DPAD_UP -> "D-UP"
            KeyEvent.KEYCODE_DPAD_DOWN -> "D-DOWN"
            KeyEvent.KEYCODE_DPAD_LEFT -> "D-LEFT"
            KeyEvent.KEYCODE_DPAD_RIGHT -> "D-RIGHT"
            KeyEvent.KEYCODE_DPAD_CENTER -> "OK/CTR"
            KeyEvent.KEYCODE_BUTTON_A -> "A / ×"
            KeyEvent.KEYCODE_BUTTON_B -> "B / ○"
            KeyEvent.KEYCODE_BUTTON_X -> "X / □"
            KeyEvent.KEYCODE_BUTTON_Y -> "Y / △"
            KeyEvent.KEYCODE_BUTTON_L1 -> "LB / L1"
            KeyEvent.KEYCODE_BUTTON_R1 -> "RB / R1"
            KeyEvent.KEYCODE_BUTTON_L2 -> "LT / L2"
            KeyEvent.KEYCODE_BUTTON_R2 -> "RT / R2"
            KeyEvent.KEYCODE_BUTTON_START -> "START"
            KeyEvent.KEYCODE_BUTTON_SELECT -> "SELECT"
            else -> KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_").take(10)
        }
    }
}

data class ControlConfig(
    val inputMode: InputMode = InputMode.AUTO,
    val tvControlMethod: TvControlMethod = TvControlMethod.MOUSE_KEYBOARD,
    val sensitivity: Float = 1.0f,
    val deadzone: Float = 0.14f,
    val autoFireEnabled: Boolean = false,
    val joystickScale: Float = 1.0f,
    val joystickOpacity: Float = 0.85f,
    val repositionTouchMode: Boolean = false,
    val moveJoyOffsetX: Float = 0f,
    val moveJoyOffsetY: Float = 0f,
    val aimJoyOffsetX: Float = 0f,
    val aimJoyOffsetY: Float = 0f,
    val compatibilityMode: Boolean = false,
    val tvLargeUi: Boolean = false,
    val bindings: ControlBindings = ControlBindings()
) {
    fun resolvedMode(detected: InputMode): InputMode =
        if (inputMode == InputMode.AUTO) detected else inputMode

    fun usesTouch(detected: InputMode): Boolean =
        resolvedMode(detected) == InputMode.TOUCH

    fun usesMouse(detected: InputMode): Boolean = when (resolvedMode(detected)) {
        InputMode.KEYBOARD_MOUSE -> true
        InputMode.TV_REMOTE -> tvControlMethod == TvControlMethod.MOUSE || tvControlMethod == TvControlMethod.MOUSE_KEYBOARD
        else -> false
    }

    fun usesKeyboard(detected: InputMode): Boolean = when (resolvedMode(detected)) {
        InputMode.KEYBOARD_MOUSE -> true
        InputMode.TV_REMOTE -> tvControlMethod == TvControlMethod.KEYBOARD || tvControlMethod == TvControlMethod.MOUSE_KEYBOARD
        else -> false
    }

    fun usesRemoteDpad(detected: InputMode): Boolean =
        resolvedMode(detected) == InputMode.TV_REMOTE && tvControlMethod == TvControlMethod.REMOTE

    fun usesGamepad(detected: InputMode): Boolean =
        resolvedMode(detected) == InputMode.GAMEPAD

    fun isLargeTvHud(detected: InputMode): Boolean {
        val eff = resolvedMode(detected)
        return tvLargeUi || eff == InputMode.TV_REMOTE || eff == InputMode.GAMEPAD
    }

    fun badgeLabel(detected: InputMode): String = when (resolvedMode(detected)) {
        InputMode.TOUCH -> "MOBILE · TOUCH"
        InputMode.TV_REMOTE -> "TV · ${tvControlMethod.shortLabel}"
        InputMode.KEYBOARD_MOUSE -> "PC · MOUSE + KB"
        InputMode.GAMEPAD -> "CONTROLLER"
        InputMode.AUTO -> "AUTO"
    }

    fun hintText(detected: InputMode): String = when (resolvedMode(detected)) {
        InputMode.TOUCH -> "Mobile Touch: Drag joysticks • Auto-Fire ${if (autoFireEnabled) "ON" else "OFF"}"
        InputMode.KEYBOARD_MOUSE -> {
            val k = bindings
            "PC: ${ControlBindings.keyLabel(k.keyFor(ControlAction.MOVE_UP))}${ControlBindings.keyLabel(k.keyFor(ControlAction.MOVE_LEFT))}${ControlBindings.keyLabel(k.keyFor(ControlAction.MOVE_DOWN))}${ControlBindings.keyLabel(k.keyFor(ControlAction.MOVE_RIGHT))} Move • Mouse Aim • LMB/${ControlBindings.keyLabel(k.keyFor(ControlAction.SHOOT))} Shoot • RMB/${ControlBindings.keyLabel(k.keyFor(ControlAction.DASH_ABILITY))} Dash • ${ControlBindings.keyLabel(k.keyFor(ControlAction.TOGGLE_AUTO_FIRE))} Auto-Fire • ${ControlBindings.keyLabel(k.keyFor(ControlAction.UPGRADE_TREE))} Tier • ${ControlBindings.keyLabel(k.keyFor(ControlAction.SPIN_SPECIAL))} Spin"
        }
        InputMode.GAMEPAD -> "Controller: LS Move • RS Aim/Fire • RT Shoot • A/LT Dash • RB Pet • D-Pad Stats"
        InputMode.TV_REMOTE -> when (tvControlMethod) {
            TvControlMethod.MOUSE -> "TV Mouse: Move pointer to aim • Left-Click Shoot • Right-Click Dash"
            TvControlMethod.KEYBOARD -> {
                val k = bindings
                "TV Keyboard: ${ControlBindings.keyLabel(k.keyFor(ControlAction.MOVE_UP))}${ControlBindings.keyLabel(k.keyFor(ControlAction.MOVE_LEFT))}${ControlBindings.keyLabel(k.keyFor(ControlAction.MOVE_DOWN))}${ControlBindings.keyLabel(k.keyFor(ControlAction.MOVE_RIGHT))}/Arrows Move • ${ControlBindings.keyLabel(k.keyFor(ControlAction.SHOOT))} Shoot • ${ControlBindings.keyLabel(k.keyFor(ControlAction.DASH_ABILITY))} Dash • 1-4 Stats"
            }
            TvControlMethod.MOUSE_KEYBOARD -> "TV Mouse+KB: Move/Arrows • Mouse Aim • Click/Space Shoot • RMB/Shift Dash"
            TvControlMethod.REMOTE -> "TV Remote: Arrows Move/Focus • OK/Enter Shoot • Back Menu"
        }
        InputMode.AUTO -> "Auto Input Active"
    }
}

data class ConnectedInputStatus(
    val detectedMode: InputMode = InputMode.TOUCH,
    val gamepadName: String? = null,
    val isTvDevice: Boolean = false,
    val hasHardwareKeyboard: Boolean = false,
    val hasMouse: Boolean = false,
    val isPcOrDesktop: Boolean = false,
    val suggestedTvMethod: TvControlMethod = TvControlMethod.REMOTE
) {
    val isGamepadConnected: Boolean get() = gamepadName != null
}
