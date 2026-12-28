package com.example.game.model

import com.example.game.data.ChampionType

enum class WildMobKind {
    SPRIG_CUB,
    CRYSTAL_MITE,
    ALPHA_TITAN
}

enum class AiPersona {
    HUNTER,
    GATHERER,
    AMBUSHER,
    GOAL_RUNNER
}

enum class ObstacleKind {
    STONE_PILLAR,
    PINE_TREE,
    CRYSTAL_ROCK
}

class ChampionEntity(
    val id: Int,
    val name: String,
    val type: ChampionType,
    val isPlayer: Boolean,
    var x: Float,
    var z: Float,
    var facingAngle: Float = 0f,
    val persona: AiPersona = AiPersona.HUNTER
) {
    var vx: Float = 0f
    var vz: Float = 0f
    var hp: Float = type.baseHp
    var maxHp: Float = type.baseHp
    var shield: Float = 0f
    var alive: Boolean = true
    var level: Int = 1
    var xp: Int = 0
    var heldOrbs: Int = 0
    var orbsBanked: Int = 0
    var kos: Int = 0
    var damageDealt: Float = 0f

    var attackTimer: Float = 0f
    var dashTimer: Float = 0f
    var dashActiveTimer: Float = 0f
    var dashDirX: Float = 0f
    var dashDirZ: Float = 0f
    var ultTimer: Float = 0f
    var hurtFlash: Float = 0f
    var evolveFlash: Float = 0f
    var attackRecoil: Float = 0f
    var walkCycle: Float = 0f
    var inBush: Boolean = false
    var revealedTimer: Float = 0f
    var inWater: Boolean = false
    var boostTimer: Float = 0f
    var bankingGoalId: Int = -1
    var bankingProgress: Float = 0f

    // AI brain fields
    var aiThinkTimer: Float = 0f
    var aiMoveX: Float = 0f
    var aiMoveZ: Float = 0f
    var aiStrafeSign: Float = 1f

    val scale: Float
        get() = when (level) {
            1 -> 0.92f
            2 -> 1.04f
            3 -> 1.16f
            else -> 1.32f
        }

    val radius: Float
        get() = 0.85f * scale

    val isApex: Boolean
        get() = level >= 4

    val isStealthed: Boolean
        get() = inBush && revealedTimer <= 0f
}

class WildMob(
    val id: Int,
    val kind: WildMobKind,
    var x: Float,
    var z: Float,
    val homeX: Float,
    val homeZ: Float
) {
    val maxHp: Float = when (kind) {
        WildMobKind.SPRIG_CUB -> 440f
        WildMobKind.CRYSTAL_MITE -> 600f
        WildMobKind.ALPHA_TITAN -> 2600f
    }
    var hp: Float = maxHp
    var alive: Boolean = true
    var facingAngle: Float = 0f
    var animTime: Float = 0f
    var hurtFlash: Float = 0f
    var attackCooldown: Float = 0f
    var targetChampionId: Int = -1
    val radius: Float = when (kind) {
        WildMobKind.SPRIG_CUB -> 0.72f
        WildMobKind.CRYSTAL_MITE -> 0.82f
        WildMobKind.ALPHA_TITAN -> 1.65f
    }
    val orbDrop: Int = when (kind) {
        WildMobKind.SPRIG_CUB -> 2
        WildMobKind.CRYSTAL_MITE -> 3
        WildMobKind.ALPHA_TITAN -> 8
    }
}

class Crate(
    val id: Int,
    val x: Float,
    val z: Float,
    var hp: Float = 320f,
    val maxHp: Float = 320f
) {
    var alive: Boolean = true
    var hurtFlash: Float = 0f
    val radius: Float = 0.95f
}

class Bush(
    val x: Float,
    val z: Float,
    val radius: Float,
    val phaseOffset: Float
)

class Obstacle(
    val x: Float,
    val z: Float,
    val radius: Float,
    val height: Float,
    val kind: ObstacleKind,
    val yaw: Float
)

class RuneGoal(
    val id: Int,
    val x: Float,
    val z: Float,
    val radius: Float = 3.1f
) {
    var cooldown: Float = 0f
    var pulsePhase: Float = 0f
    var occupyingChampId: Int = -1
}

class EnergyOrb(
    val id: Int,
    var x: Float,
    var z: Float,
    var y: Float = 0.65f,
    var vy: Float = 0f,
    val value: Int = 1,
    val isGolden: Boolean = false
) {
    var age: Float = 0f
    var collected: Boolean = false
}

class HealthBerry(
    val id: Int,
    val x: Float,
    val z: Float
) {
    var active: Boolean = true
    var respawnTimer: Float = 0f
    var phase: Float = 0f
}

class SpeedPad(
    val x: Float,
    val z: Float,
    val radius: Float = 1.9f
) {
    var phase: Float = 0f
}

class Projectile(
    val id: Int,
    val ownerId: Int,
    val type: ChampionType?,
    var x: Float,
    var z: Float,
    val dirX: Float,
    val dirZ: Float,
    val speed: Float,
    val damage: Float,
    val maxDist: Float,
    val radius: Float,
    val r: Float,
    val g: Float,
    val b: Float,
    val isUlt: Boolean = false,
    val isFromMob: Boolean = false
) {
    var traveled: Float = 0f
    var alive: Boolean = true
}

class Particle(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    var size: Float,
    var life: Float,
    val maxLife: Float,
    val r: Float,
    val g: Float,
    val b: Float,
    val gravity: Float = 10f
)

class Shockwave(
    val x: Float,
    val z: Float,
    var radius: Float,
    val maxRadius: Float,
    var life: Float,
    val maxLife: Float,
    val r: Float,
    val g: Float,
    val b: Float,
    val yOffset: Float = 0.14f
)

class SkyBeam(
    val x: Float,
    val z: Float,
    var life: Float,
    val maxLife: Float,
    val radius: Float,
    val height: Float,
    val r: Float,
    val g: Float,
    val b: Float
)

class FloatingText(
    val id: Int,
    val text: String,
    var x: Float,
    var y: Float,
    var z: Float,
    var life: Float,
    val maxLife: Float,
    val argb: Long,
    val isLarge: Boolean = false
)

data class ProjectedBar(
    val id: Int,
    val screenX: Float,
    val screenY: Float,
    val hpFraction: Float,
    val shieldFraction: Float,
    val level: Int,
    val heldOrbs: Int,
    val label: String,
    val isPlayer: Boolean,
    val isMob: Boolean,
    val isBoss: Boolean,
    val isApex: Boolean
)

data class ProjectedText(
    val id: Int,
    val text: String,
    val screenX: Float,
    val screenY: Float,
    val alpha: Float,
    val argb: Long,
    val isLarge: Boolean
)

data class MinimapDot(
    val normX: Float,
    val normZ: Float,
    val kind: MinimapDotKind
)

enum class MinimapDotKind {
    PLAYER,
    ENEMY,
    GOAL,
    BOSS,
    BERRY
}

data class KillFeedEntry(
    val id: Int,
    val killer: String,
    val victim: String,
    val isPlayerInvolved: Boolean,
    val remainingLife: Float
)

data class HudSnapshot(
    val aliveCount: Int = 10,
    val totalCount: Int = 10,
    val playerHp: Float = 1000f,
    val playerMaxHp: Float = 1000f,
    val playerShield: Float = 0f,
    val playerLevel: Int = 1,
    val playerXpProgress: Float = 0f,
    val playerHeldOrbs: Int = 0,
    val playerBankedOrbs: Int = 0,
    val playerKos: Int = 0,
    val comboCount: Int = 0,
    val comboBannerText: String = "",
    val comboBannerTimer: Float = 0f,
    val dashCooldownFraction: Float = 0f,
    val ultCooldownFraction: Float = 0f,
    val playerInBush: Boolean = false,
    val playerStealthed: Boolean = false,
    val playerInStorm: Boolean = false,
    val playerIsApex: Boolean = false,
    val bankingProgress: Float = 0f,
    val stormRadiusNorm: Float = 1f,
    val stormWarning: Boolean = false,
    val bossAlertTimer: Float = 0f,
    val evolveBannerTimer: Float = 0f,
    val matchTimeSeconds: Int = 0,
    val stormPhaseLabel: String = "PHASE 1",
    val bars: List<ProjectedBar> = emptyList(),
    val floatingTexts: List<ProjectedText> = emptyList(),
    val minimapDots: List<MinimapDot> = emptyList(),
    val killFeed: List<KillFeedEntry> = emptyList(),
    val isAiming: Boolean = false
)
