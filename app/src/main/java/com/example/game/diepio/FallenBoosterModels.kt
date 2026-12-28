package com.example.game.diepio

const val BOSS_RESPAWN_INTERVAL_SEC = 1800f
const val BOSS_RESPAWN_INTERVAL_MS = 30L * 60L * 1000L
const val BOSS_ACTIVE_DURATION_SEC = 300f
const val BOSS_ACTIVE_DURATION_MS = 5L * 60L * 1000L

enum class FallenBoosterVariant(
    val displayName: String,
    val abilityLabel: String,
    val bodyColorHex: Long,
    val strokeColorHex: Long,
    val accentColorHex: Long,
    val hpMult: Float,
    val speedMult: Float,
    val specialIntervalSec: Float,
    val damageMult: Float
) {
    CLASSIC(
        displayName = "Fallen Booster",
        abilityLabel = "Rammer + Flank Bursts",
        bodyColorHex = 0xFFC0C0C0,
        strokeColorHex = 0xFF6E6E6E,
        accentColorHex = 0xFFFFE869,
        hpMult = 1.00f,
        speedMult = 1.15f,
        specialIntervalSec = 4.5f,
        damageMult = 1.00f
    ),
    VOLT(
        displayName = "Volt Booster",
        abilityLabel = "Chain Lightning Slow",
        bodyColorHex = 0xFF3A4A8A,
        strokeColorHex = 0xFF1E2754,
        accentColorHex = 0xFF00E5FF,
        hpMult = 0.96f,
        speedMult = 1.08f,
        specialIntervalSec = 3.2f,
        damageMult = 0.95f
    ),
    FROST(
        displayName = "Frost Booster",
        abilityLabel = "Chill Rings & Ice Shards",
        bodyColorHex = 0xFF7BD3EA,
        strokeColorHex = 0xFF2E6F88,
        accentColorHex = 0xFFE0F7FA,
        hpMult = 1.02f,
        speedMult = 0.98f,
        specialIntervalSec = 4.0f,
        damageMult = 0.95f
    ),
    RICOCHET(
        displayName = "Ricochet Booster",
        abilityLabel = "Wall-Bouncing Rounds",
        bodyColorHex = 0xFFD9822B,
        strokeColorHex = 0xFF7A410E,
        accentColorHex = 0xFFFFD54F,
        hpMult = 0.95f,
        speedMult = 1.05f,
        specialIntervalSec = 5.0f,
        damageMult = 1.00f
    ),
    SWARM(
        displayName = "Swarm Booster",
        abilityLabel = "Drone Interceptors",
        bodyColorHex = 0xFF7B4BAF,
        strokeColorHex = 0xFF422169,
        accentColorHex = 0xFFE040FB,
        hpMult = 0.95f,
        speedMult = 0.95f,
        specialIntervalSec = 5.5f,
        damageMult = 0.90f
    ),
    SIEGE(
        displayName = "Siege Booster",
        abilityLabel = "Heavy Knockback",
        bodyColorHex = 0xFFB0413E,
        strokeColorHex = 0xFF5D1F1D,
        accentColorHex = 0xFFFFAB91,
        hpMult = 1.15f,
        speedMult = 0.88f,
        specialIntervalSec = 4.2f,
        damageMult = 1.25f
    ),
    PHANTOM(
        displayName = "Phantom Booster",
        abilityLabel = "Stealth Ambush Dash",
        bodyColorHex = 0xFF2E6F6D,
        strokeColorHex = 0xFF133A38,
        accentColorHex = 0xFF64FFDA,
        hpMult = 0.92f,
        speedMult = 1.22f,
        specialIntervalSec = 6.0f,
        damageMult = 1.05f
    ),
    NOVA(
        displayName = "Nova Booster",
        abilityLabel = "Low-HP Bullet Nova",
        bodyColorHex = 0xFFD9534F,
        strokeColorHex = 0xFF7D2421,
        accentColorHex = 0xFFFFEA00,
        hpMult = 1.00f,
        speedMult = 1.02f,
        specialIntervalSec = 4.5f,
        damageMult = 1.00f
    ),
    MAGNET(
        displayName = "Magnet Booster",
        abilityLabel = "Scrap & Shot Vortex",
        bodyColorHex = 0xFF9C3D7A,
        strokeColorHex = 0xFF4F183B,
        accentColorHex = 0xFFFF80AB,
        hpMult = 1.05f,
        speedMult = 0.94f,
        specialIntervalSec = 5.0f,
        damageMult = 0.95f
    ),
    TITAN(
        displayName = "Titan Booster",
        abilityLabel = "Armored Shockwave Slam",
        bodyColorHex = 0xFF455A64,
        strokeColorHex = 0xFF1C2830,
        accentColorHex = 0xFFFFD54F,
        hpMult = 1.45f,
        speedMult = 0.78f,
        specialIntervalSec = 4.8f,
        damageMult = 1.20f
    );

    companion object {
        fun byIndex(idx: Int): FallenBoosterVariant {
            val size = entries.size
            val safe = ((idx % size) + size) % size
            return entries[safe]
        }
    }
}

data class BossScheduleState(
    val nextSpawnEpochMs: Long = 0L,
    val activeUntilEpochMs: Long = 0L,
    val variantIndex: Int = 0
)

fun formatBossTimer(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "%02d:%02d".format(mins, secs)
}
