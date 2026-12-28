package com.example.game.diepio

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Crash-proof SharedPreferences wrapper with hardware-backed Android Keystore
 * AES/GCM encryption for sensitive progress/profile blobs, automatic in-memory
 * fallback (for restricted TVs / storage errors), and schema migration.
 */
class SafePreferencesStore(context: Context, prefsName: String = "diep_arena_prefs") {
    private val memoryFallback = ConcurrentHashMap<String, Any>()
    private val prefs: SharedPreferences? = try {
        context.applicationContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
    } catch (_: Throwable) {
        null
    }

    @Volatile
    var usingMemoryFallback: Boolean = prefs == null
        private set

    @Volatile
    var encryptionAvailable: Boolean = true
        private set

    var lastMigrationMessage: String? = null
        private set

    private fun getOrCreateSecretKey(): SecretKey? {
        return try {
            val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing
            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGen.init(spec)
            keyGen.generateKey()
        } catch (_: Throwable) {
            encryptionAvailable = false
            null
        }
    }

    private fun encryptValue(plainText: String): String? {
        val key = getOrCreateSecretKey() ?: return null
        return try {
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORM)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
            val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
            val ctB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
            "$ENC_PREFIX$ivB64:$ctB64"
        } catch (_: Throwable) {
            encryptionAvailable = false
            null
        }
    }

    private fun decryptValue(stored: String): String? {
        if (!stored.startsWith(ENC_PREFIX)) return stored
        val key = getOrCreateSecretKey() ?: return null
        val payload = stored.removePrefix(ENC_PREFIX)
        val sep = payload.indexOf(':')
        if (sep <= 0 || sep >= payload.lastIndex) return null
        return try {
            val iv = Base64.decode(payload.substring(0, sep), Base64.NO_WRAP)
            val cipherBytes = Base64.decode(payload.substring(sep + 1), Base64.NO_WRAP)
            if (iv.size !in 12..16 || cipherBytes.size <= 16) return null
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORM)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8)
        } catch (_: Throwable) {
            null
        }
    }

    fun putEncryptedString(key: String, value: String?) {
        if (value == null) {
            edit().remove(key).apply()
            return
        }
        val encrypted = encryptValue(value)
        if (encrypted != null) {
            // Keep encrypted ciphertext in SharedPreferences; never log plaintext or keys.
            memoryFallback[key] = encrypted
            edit().putString(key, encrypted).apply()
        } else {
            // Restricted environment fallback: keep in-memory copy safely without crashing.
            memoryFallback[key] = value
            usingMemoryFallback = true
        }
    }

    fun getEncryptedString(key: String, defaultValue: String? = null): String? {
        val raw = getString(key, null) ?: return defaultValue
        if (!raw.startsWith(ENC_PREFIX)) {
            // Seamlessly migrate legacy plain value into encrypted storage without wiping data.
            if (encryptionAvailable) {
                putEncryptedString(key, raw)
            }
            return raw
        }
        return decryptValue(raw) ?: defaultValue
    }

    fun saveAiOrbFraction(xFrac: Float, yFrac: Float) {
        val cx = xFrac.coerceIn(0f, 1f)
        val cy = yFrac.coerceIn(0f, 1f)
        memoryFallback["ai_orb_x_frac"] = cx
        memoryFallback["ai_orb_y_frac"] = cy
        memoryFallback["ai_orb_pos_saved"] = true
        val p = prefs ?: run {
            usingMemoryFallback = true
            return
        }
        try {
            p.edit()
                .putFloat("ai_orb_x_frac", cx)
                .putFloat("ai_orb_y_frac", cy)
                .putBoolean("ai_orb_pos_saved", true)
                .commit()
        } catch (_: Throwable) {
            usingMemoryFallback = true
        }
    }

    fun loadAiOrbFraction(): Pair<Float, Float>? {
        if (!getBoolean("ai_orb_pos_saved", false)) return null
        val x = getFloat("ai_orb_x_frac", 1f).coerceIn(0f, 1f)
        val y = getFloat("ai_orb_y_frac", 0.84f).coerceIn(0f, 1f)
        return x to y
    }

    private companion object {
        const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        const val KEY_ALIAS = "poly_clash_local_store_v1"
        const val AES_GCM_TRANSFORM = "AES/GCM/NoPadding"
        const val GCM_TAG_BITS = 128
        const val ENC_PREFIX = "ENCv1:"
    }

    fun getInt(key: String, defaultValue: Int): Int {
        val p = prefs ?: return (memoryFallback[key] as? Int) ?: defaultValue
        return try {
            p.getInt(key, defaultValue)
        } catch (_: Throwable) {
            usingMemoryFallback = true
            (memoryFallback[key] as? Int) ?: defaultValue
        }
    }

    fun getLong(key: String, defaultValue: Long): Long {
        val p = prefs ?: return (memoryFallback[key] as? Long) ?: defaultValue
        return try {
            p.getLong(key, defaultValue)
        } catch (_: Throwable) {
            usingMemoryFallback = true
            (memoryFallback[key] as? Long) ?: defaultValue
        }
    }

    fun getFloat(key: String, defaultValue: Float): Float {
        val p = prefs ?: return (memoryFallback[key] as? Float) ?: defaultValue
        return try {
            p.getFloat(key, defaultValue)
        } catch (_: Throwable) {
            usingMemoryFallback = true
            (memoryFallback[key] as? Float) ?: defaultValue
        }
    }

    fun getBoolean(key: String, defaultValue: Boolean): Boolean {
        val p = prefs ?: return (memoryFallback[key] as? Boolean) ?: defaultValue
        return try {
            p.getBoolean(key, defaultValue)
        } catch (_: Throwable) {
            usingMemoryFallback = true
            (memoryFallback[key] as? Boolean) ?: defaultValue
        }
    }

    fun getString(key: String, defaultValue: String?): String? {
        val p = prefs ?: return (memoryFallback[key] as? String) ?: defaultValue
        return try {
            p.getString(key, defaultValue)
        } catch (_: Throwable) {
            usingMemoryFallback = true
            (memoryFallback[key] as? String) ?: defaultValue
        }
    }

    fun getStringSet(key: String, defaultValue: Set<String>): Set<String> {
        val p = prefs ?: return ((memoryFallback[key] as? Set<*>)?.mapNotNull { it as? String }?.toSet()) ?: defaultValue
        return try {
            p.getStringSet(key, defaultValue)?.toSet() ?: defaultValue
        } catch (_: Throwable) {
            usingMemoryFallback = true
            ((memoryFallback[key] as? Set<*>)?.mapNotNull { it as? String }?.toSet()) ?: defaultValue
        }
    }

    fun edit(): SafeEditor = SafeEditor(prefs, memoryFallback) { usingMemoryFallback = true }

    fun edit(block: SafeEditor.() -> Unit) {
        val editor = edit()
        editor.block()
        editor.apply()
    }

    /**
     * Safely migrates older save schemas to SAVE_SCHEMA_VERSION without wiping
     * user progress, pets, level passes, or achievements.
     */
    fun migrateIfNeeded() {
        val currentVer = getInt("schema_version", 0)
        if (currentVer >= SAVE_SCHEMA_VERSION) return
        edit {
            if (currentVer < 1) {
                // v0 -> v1: clamp numeric progress defensively
                val scrap = getInt("scrap_coins", 150).coerceIn(0, 999_999)
                val trophies = getInt("trophies", 60).coerceIn(0, 999_999)
                putInt("scrap_coins", scrap)
                putInt("trophies", trophies)
            }
            if (currentVer < 2) {
                // v1 -> v2: ensure cross-platform control defaults exist without clearing pets/passes
                if (getString("ctrl_input_mode", null) == null) {
                    putString("ctrl_input_mode", InputMode.AUTO.name)
                }
                putFloat("ctrl_sensitivity", getFloat("ctrl_sensitivity", 1.0f).coerceIn(0.5f, 2.0f))
                putFloat("ctrl_deadzone", getFloat("ctrl_deadzone", 0.14f).coerceIn(0.05f, 0.35f))
                putFloat("ctrl_joy_scale", getFloat("ctrl_joy_scale", 1.0f).coerceIn(0.75f, 1.45f))
                putFloat("ctrl_joy_opacity", getFloat("ctrl_joy_opacity", 0.85f).coerceIn(0.35f, 1.0f))
            }
            putInt("schema_version", SAVE_SCHEMA_VERSION)
        }
        lastMigrationMessage = "Save migrated v$currentVer → v$SAVE_SCHEMA_VERSION"
    }

    fun loadControlConfig(): ControlConfig {
        val mode = InputMode.entries.firstOrNull {
            it.name == getString("ctrl_input_mode", InputMode.AUTO.name)
        } ?: InputMode.AUTO
        val keyMap = ControlBindings.defaultKeyBindings().toMutableMap()
        val padMap = ControlBindings.defaultGamepadBindings().toMutableMap()
        try {
            val rawKeys = getString("ctrl_key_bindings_json", null)
            if (!rawKeys.isNullOrBlank()) {
                val obj = JSONObject(rawKeys)
                for (action in ControlAction.entries) {
                    if (obj.has(action.name)) keyMap[action] = obj.optInt(action.name, keyMap[action] ?: 0)
                }
            }
            val rawPad = getString("ctrl_pad_bindings_json", null)
            if (!rawPad.isNullOrBlank()) {
                val obj = JSONObject(rawPad)
                for (action in ControlAction.entries) {
                    if (obj.has(action.name)) padMap[action] = obj.optInt(action.name, padMap[action] ?: 0)
                }
            }
        } catch (_: Throwable) {
            // Keep default bindings on malformed JSON
        }
        val tvMethod = TvControlMethod.entries.firstOrNull {
            it.name == getString("ctrl_tv_method", TvControlMethod.MOUSE_KEYBOARD.name)
        } ?: TvControlMethod.MOUSE_KEYBOARD
        return ControlConfig(
            inputMode = mode,
            tvControlMethod = tvMethod,
            sensitivity = getFloat("ctrl_sensitivity", 1.0f).coerceIn(0.5f, 2.0f),
            deadzone = getFloat("ctrl_deadzone", 0.14f).coerceIn(0.05f, 0.35f),
            autoFireEnabled = getBoolean("ctrl_auto_fire", false),
            joystickScale = getFloat("ctrl_joy_scale", 1.0f).coerceIn(0.75f, 1.45f),
            joystickOpacity = getFloat("ctrl_joy_opacity", 0.85f).coerceIn(0.35f, 1.0f),
            repositionTouchMode = false,
            moveJoyOffsetX = getFloat("ctrl_move_ox", 0f).coerceIn(-120f, 180f),
            moveJoyOffsetY = getFloat("ctrl_move_oy", 0f).coerceIn(-180f, 60f),
            aimJoyOffsetX = getFloat("ctrl_aim_ox", 0f).coerceIn(-180f, 120f),
            aimJoyOffsetY = getFloat("ctrl_aim_oy", 0f).coerceIn(-180f, 60f),
            compatibilityMode = getBoolean("ctrl_compat_mode", false),
            tvLargeUi = getBoolean("ctrl_tv_large_ui", false),
            bindings = ControlBindings(keyMap = keyMap, gamepadMap = padMap)
        )
    }

    fun saveControlConfig(cfg: ControlConfig) {
        val keyJson = JSONObject().apply {
            cfg.bindings.keyMap.forEach { (action, code) -> put(action.name, code) }
        }.toString()
        val padJson = JSONObject().apply {
            cfg.bindings.gamepadMap.forEach { (action, code) -> put(action.name, code) }
        }.toString()
        edit {
            putInt("schema_version", SAVE_SCHEMA_VERSION)
            putString("ctrl_input_mode", cfg.inputMode.name)
            putString("ctrl_tv_method", cfg.tvControlMethod.name)
            putFloat("ctrl_sensitivity", cfg.sensitivity)
            putFloat("ctrl_deadzone", cfg.deadzone)
            putBoolean("ctrl_auto_fire", cfg.autoFireEnabled)
            putFloat("ctrl_joy_scale", cfg.joystickScale)
            putFloat("ctrl_joy_opacity", cfg.joystickOpacity)
            putFloat("ctrl_move_ox", cfg.moveJoyOffsetX)
            putFloat("ctrl_move_oy", cfg.moveJoyOffsetY)
            putFloat("ctrl_aim_ox", cfg.aimJoyOffsetX)
            putFloat("ctrl_aim_oy", cfg.aimJoyOffsetY)
            putBoolean("ctrl_compat_mode", cfg.compatibilityMode)
            putBoolean("ctrl_tv_large_ui", cfg.tvLargeUi)
            putString("ctrl_key_bindings_json", keyJson)
            putString("ctrl_pad_bindings_json", padJson)
        }
    }

    class SafeEditor(
        private val prefs: SharedPreferences? = null,
        private val fallback: ConcurrentHashMap<String, Any>? = null,
        private val onFallback: (() -> Unit)? = null
    ) {
        private val ops = ArrayList<Pair<String, Any?>>()
        fun putInt(k: String, v: Int): SafeEditor = also { ops.add(k to v) }
        fun putLong(k: String, v: Long): SafeEditor = also { ops.add(k to v) }
        fun putFloat(k: String, v: Float): SafeEditor = also { ops.add(k to v) }
        fun putBoolean(k: String, v: Boolean): SafeEditor = also { ops.add(k to v) }
        fun putString(k: String, v: String?): SafeEditor = also { ops.add(k to v) }
        fun putStringSet(k: String, v: Set<String>): SafeEditor = also { ops.add(k to v) }
        fun remove(k: String): SafeEditor = also { ops.add(k to null) }

        fun apply() {
            val fb = fallback ?: return
            commitTo(prefs, fb) { onFallback?.invoke() }
        }

        fun commitTo(
            prefs: SharedPreferences?,
            fallback: ConcurrentHashMap<String, Any>,
            onFallback: () -> Unit
        ) {
            for ((k, v) in ops) {
                if (v == null) fallback.remove(k) else fallback[k] = v
            }
            if (prefs == null) {
                onFallback()
                return
            }
            try {
                val ed = prefs.edit()
                for ((k, v) in ops) {
                    when (v) {
                        null -> ed.remove(k)
                        is Int -> ed.putInt(k, v)
                        is Long -> ed.putLong(k, v)
                        is Float -> ed.putFloat(k, v)
                        is Boolean -> ed.putBoolean(k, v)
                        is String -> ed.putString(k, v)
                        is Set<*> -> @Suppress("UNCHECKED_CAST") ed.putStringSet(k, v as Set<String>)
                    }
                }
                ed.apply()
            } catch (_: Throwable) {
                onFallback()
            }
        }
    }
}
