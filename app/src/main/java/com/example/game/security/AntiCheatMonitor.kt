package com.example.game.security

import com.example.game.multiplayer.RoomPlayer
import kotlin.math.hypot

data class CheckedRemotePlayer(
    val player: RoomPlayer,
    val quarantined: Boolean,
    val threat: LocalThreatEvent? = null
)

private data class TrackedSnapshot(
    val x: Float,
    val y: Float,
    val level: Int,
    val score: Int,
    val kills: Int,
    val alive: Boolean,
    val timeMs: Long
)

class AntiCheatMonitor {
    private val tracked = HashMap<String, TrackedSnapshot>()
    private val reportCooldowns = HashMap<String, Long>()
    private val recentLocalThreats = ArrayDeque<LocalThreatEvent>()

    @Synchronized
    fun inspectRemotePlayer(
        rp: RoomPlayer,
        roomCode: String,
        isSandbox: Boolean,
        nowMs: Long = System.currentTimeMillis(),
        maxWorldWidth: Float = 24000f,
        maxWorldHeight: Float = 24000f
    ): CheckedRemotePlayer {
        val safeName = AppSecurityGuard.sanitizeDisplayText(rp.displayName, 20).ifEmpty { "Player" }
        val prev = tracked[rp.uid]

        var threatReason: String? = null
        var threatSeverity = SecuritySeverity.MEDIUM
        var threatDetail = ""
        var quarantine = false

        val rawHp = rp.hp.toFloat()
        val rawMaxHp = rp.maxHp.toFloat()
        val rawAngle = rp.angle
        val rawX = rp.x.toFloat()
        val rawY = rp.y.toFloat()
        val hasNonFinite = !rawX.isFinite() || !rawY.isFinite() ||
            !rawAngle.isFinite() || !rawHp.isFinite() || !rawMaxHp.isFinite()
        val hp = if (rawHp.isFinite()) rawHp else 0f
        val maxHp = if (rawMaxHp.isFinite()) rawMaxHp else 100f
        val level = rp.level.toInt()
        val score = rp.score.toInt()
        val kills = rp.kills.toInt()
        val x = if (rawX.isFinite()) rawX else 2500f
        val y = if (rawY.isFinite()) rawY else 2500f
        val safeAngle = if (rawAngle.isFinite()) rawAngle.coerceIn(-10.0, 10.0) else 0.0

        // 0. Non-finite coordinate/stat payload protection (prevents NaN.coerceIn corruption)
        if (hasNonFinite) {
            threatReason = "INVALID_NUMERIC_DATA"
            threatSeverity = SecuritySeverity.CRITICAL
            threatDetail = "Rejected non-finite remote player state (NaN/Infinity)"
            quarantine = true
        // 1. Stat / HP ceiling tampering
        } else if (!isSandbox && (maxHp > 2600f || hp > maxHp + 10f || hp < -1f)) {
            threatReason = "HP_MOD_DETECTED"
            threatSeverity = SecuritySeverity.CRITICAL
            threatDetail = "Reported HP ${hp.toInt()} / MaxHP ${maxHp.toInt()}"
            quarantine = true
        } else if (level < 0 || level > 60) {
            threatReason = "INVALID_LEVEL"
            threatSeverity = SecuritySeverity.CRITICAL
            threatDetail = "Reported level $level outside 0..60"
            quarantine = true
        } else if (score < 0 || score > 1_500_000 || kills < 0 || kills > 500) {
            threatReason = "STAT_TAMPERING"
            threatSeverity = SecuritySeverity.HIGH
            threatDetail = "Score=$score Kills=$kills exceeded server bounds"
            quarantine = true
        } else if (prev != null && !isSandbox && prev.alive && rp.alive) {
            val dtSec = ((nowMs - prev.timeMs).coerceAtLeast(80L)) / 1000f
            if (dtSec <= 4.0f) {
                val dist = hypot(x - prev.x, y - prev.y)
                val speed = dist / dtSec
                val levelJump = level - prev.level
                val scoreJump = score - prev.score
                val killsJump = kills - prev.kills

                when {
                    // Ignore legitimate base respawn teleports into corner bases if player was near death
                    speed > 1350f && dist > 650f -> {
                        threatReason = "SPEED_OR_TELEPORT"
                        threatSeverity = SecuritySeverity.HIGH
                        threatDetail = "Moved ${dist.toInt()}px in ${"%.2f".format(dtSec)}s (${speed.toInt()} px/s)"
                    }
                    levelJump > 12 -> {
                        threatReason = "LEVEL_JUMP_HACK"
                        threatSeverity = SecuritySeverity.CRITICAL
                        threatDetail = "Jumped Lv ${prev.level} -> $level in ${"%.2f".format(dtSec)}s"
                        quarantine = true
                    }
                    scoreJump > 120_000 -> {
                        threatReason = "SCORE_SPIKE_HACK"
                        threatSeverity = SecuritySeverity.HIGH
                        threatDetail = "Score +$scoreJump in ${"%.2f".format(dtSec)}s"
                    }
                    killsJump > 15 -> {
                        threatReason = "KILL_SPIKE_HACK"
                        threatSeverity = SecuritySeverity.HIGH
                        threatDetail = "Kills +$killsJump in ${"%.2f".format(dtSec)}s"
                    }
                }
            }
        }

        // Always clamp finite values before passing into local simulation so cheaters cannot crash or corrupt arena
        val safeMaxHp = maxHp.coerceIn(1f, 2600f)
        val clampedPlayer = rp.copy(
            displayName = safeName,
            x = x.coerceIn(20f, (maxWorldWidth - 20f).coerceAtLeast(100f)).toDouble(),
            y = y.coerceIn(20f, (maxWorldHeight - 20f).coerceAtLeast(100f)).toDouble(),
            angle = safeAngle,
            maxHp = safeMaxHp.toDouble(),
            hp = hp.coerceIn(0f, safeMaxHp).toDouble(),
            level = level.coerceIn(0, 60).toLong(),
            score = score.coerceIn(0, 1_500_000).toLong(),
            kills = kills.coerceIn(0, 500).toLong()
        )

        if (!quarantine) {
            if (tracked.size > 64 && !tracked.containsKey(rp.uid)) {
                tracked.entries.removeIf { nowMs - it.value.timeMs > 120_000L }
                if (tracked.size > 64) {
                    val oldestKey = tracked.minByOrNull { it.value.timeMs }?.key
                    if (oldestKey != null) tracked.remove(oldestKey)
                }
            }
            tracked[rp.uid] = TrackedSnapshot(
                x = clampedPlayer.x.toFloat(),
                y = clampedPlayer.y.toFloat(),
                level = clampedPlayer.level.toInt(),
                score = clampedPlayer.score.toInt(),
                kills = clampedPlayer.kills.toInt(),
                alive = clampedPlayer.alive,
                timeMs = nowMs
            )
        }

        val threat = if (threatReason != null) {
            val cooldownKey = "${rp.uid}:$threatReason"
            val lastSent = reportCooldowns[cooldownKey] ?: 0L
            if (nowMs - lastSent >= 60_000L) {
                if (reportCooldowns.size > 128) {
                    reportCooldowns.entries.removeIf { nowMs - it.value > 180_000L }
                }
                reportCooldowns[cooldownKey] = nowMs
                val evt = LocalThreatEvent(
                    reportedUid = rp.uid,
                    reportedName = safeName,
                    roomCode = roomCode.ifBlank { "GLOBAL" }.take(6),
                    reason = threatReason,
                    severity = threatSeverity,
                    details = threatDetail.take(240),
                    timestampMs = nowMs
                )
                recentLocalThreats.addFirst(evt)
                while (recentLocalThreats.size > 30) recentLocalThreats.removeLast()
                evt
            } else {
                null
            }
        } else null

        return CheckedRemotePlayer(
            player = clampedPlayer,
            quarantined = quarantine,
            threat = threat
        )
    }

    @Synchronized
    fun getRecentLocalThreats(): List<LocalThreatEvent> = recentLocalThreats.toList()

    @Synchronized
    fun reset() {
        tracked.clear()
    }
}
