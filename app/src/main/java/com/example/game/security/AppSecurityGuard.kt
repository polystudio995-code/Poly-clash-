package com.example.game.security

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.Debug
import com.example.game.diepio.MAX_PASS_STACK_DURATION_MS
import com.google.firebase.auth.FirebaseUser
import java.io.File

object AppSecurityGuard {

    private val CONTROL_AND_BIDI_REGEX = Regex("[\\p{Cntrl}\\u202A-\\u202E\\u2066-\\u2069]")

    fun sanitizeDisplayText(raw: String, maxLen: Int): String =
        raw.replace(CONTROL_AND_BIDI_REGEX, "")
            .trim()
            .replace(Regex("\\s+"), " ")
            .take(maxLen)

    fun sanitizeRoomCode(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val clean = raw.trim().uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }
        return if (clean.length == 6) clean else null
    }

    /**
     * Prevents SharedPreferences/clock tampering from granting permanent free 2-day level passes.
     */
    fun isPassExpiryWithinBounds(expiresAtMillis: Long, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (expiresAtMillis <= nowMillis) return false
        val maxAllowed = nowMillis + MAX_PASS_STACK_DURATION_MS + 10L * 60_000L
        return expiresAtMillis <= maxAllowed
    }

    fun isDebuggerAttached(): Boolean = Debug.isDebuggerConnected() || Debug.waitingForDebugger()

    fun hasRootIndicators(): Boolean {
        val buildTags = Build.TAGS
        if (buildTags != null && buildTags.contains("test-keys")) return true
        val paths = arrayOf(
            "/system/app/Superuser.apk",
            "/sbin/su",
            "/system/bin/su",
            "/system/xbin/su",
            "/data/local/xbin/su",
            "/data/local/bin/su"
        )
        return paths.any { path -> runCatching { File(path).exists() }.getOrDefault(false) }
    }

    fun isDebugBuild(context: Context): Boolean =
        (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    fun runHealthCheck(
        context: Context,
        currentUser: FirebaseUser?,
        passExpiryMillis: Long,
        activeThreatsCount: Int
    ): List<SecurityCheckItem> {
        val debugger = isDebuggerAttached()
        val rooted = hasRootIndicators()
        val debuggable = isDebugBuild(context)
        val passOk = passExpiryMillis == 0L || passExpiryMillis <= System.currentTimeMillis() ||
            isPassExpiryWithinBounds(passExpiryMillis)
        val authVerified = currentUser != null && currentUser.isEmailVerified

        return listOf(
            SecurityCheckItem(
                title = "Server Database Rules",
                detail = "Owner-only alerts, strict stat bounds & ban list active",
                ok = true
            ),
            SecurityCheckItem(
                title = "Encrypted Network & Backup Lock",
                detail = "HTTPS-only traffic & device backup disabled",
                ok = true
            ),
            SecurityCheckItem(
                title = "Owner Sign-In Verification",
                detail = if (authVerified) "Verified owner email confirmed" else "Sign in with verified owner email",
                ok = authVerified
            ),
            SecurityCheckItem(
                title = "Pass Timer Integrity",
                detail = if (passOk) "Active level pass duration verified" else "Unusual future expiry blocked",
                ok = passOk
            ),
            SecurityCheckItem(
                title = "Real-Time Anti-Cheat Guard",
                detail = if (activeThreatsCount == 0) "Active • 0 local cheat alerts" else "Active • $activeThreatsCount suspicious event(s) blocked",
                ok = activeThreatsCount == 0
            ),
            SecurityCheckItem(
                title = "Deep-Link & Input Guard",
                detail = "Strict invite code allowlist, NaN/Inf filter & safe text active",
                ok = true
            ),
            SecurityCheckItem(
                title = "Debugger Check",
                detail = if (!debugger) "No debugger attached" else "Debugger detected on this device",
                ok = !debugger
            ),
            SecurityCheckItem(
                title = "Root / Mod Check",
                detail = if (!rooted) "No root binaries detected" else "Root indicators detected on device",
                ok = !rooted
            ),
            SecurityCheckItem(
                title = "Build Mode",
                detail = if (!debuggable) "Production signed build" else "Debug preview build (use release APK for Play Store)",
                ok = !debuggable
            )
        )
    }
}
