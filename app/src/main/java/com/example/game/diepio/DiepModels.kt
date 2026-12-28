package com.example.game.diepio

import com.example.game.session.BotArchetype
import com.example.game.session.BotBehavior
import kotlin.math.pow

enum class DiepPhase {
    TITLE,
    PLAYING,
    PAUSED,
    DEAD
}

enum class GameMode(val label: String, val teamCount: Int, val accentColor: Int) {
    WORLD_MATCH("WORLD MATCH", 0, 0xFFFFC107.toInt()),
    FFA("FFA", 0, 0xFF43FF91.toInt()),
    BATTLE_ROYALE("ROYALE", 0, 0xFFFF7043.toInt()),
    BOSS_RAID("RAID 5P", 1, 0xFFFF4D94.toInt()),
    TEAMS_2("2 TEAMS", 2, 0xFF00B2E1.toInt()),
    TEAMS_3("3 TEAMS", 3, 0xFF00E16E.toInt()),
    TEAMS_4("4 TEAMS", 4, 0xFFBF7FF5.toInt()),
    MAZE("MAZE", 0, 0xFFB0BEC5.toInt()),
    DOMINATION("DOMINATION", 2, 0xFFFFD54F.toInt()),
    TAG("TAG", 4, 0xFFFF8A65.toInt()),
    CTF("CTF", 2, 0xFF26C6DA.toInt()),
    SANDBOX("SANDBOX", 0, 0xFFFFE869.toInt());

    fun activeTeams(): List<TeamColor> = when (this) {
        WORLD_MATCH, FFA, BATTLE_ROYALE, MAZE, SANDBOX -> emptyList()
        BOSS_RAID -> listOf(TeamColor.BLUE)
        TEAMS_2, DOMINATION, CTF -> listOf(TeamColor.BLUE, TeamColor.RED)
        TEAMS_3 -> listOf(TeamColor.BLUE, TeamColor.RED, TeamColor.GREEN)
        TEAMS_4, TAG -> listOf(TeamColor.BLUE, TeamColor.RED, TeamColor.GREEN, TeamColor.PURPLE)
    }
}

enum class TeamColor(
    val label: String,
    val fillColor: Int,
    val strokeColor: Int,
    val baseFillColor: Int,
    val baseStrokeColor: Int
) {
    BLUE("Blue", 0xFF00B2E1.toInt(), 0xFF0085A8.toInt(), 0x3300B2E1, 0xAA00B2E1.toInt()),
    RED("Red", 0xFFF14E54.toInt(), 0xFFB43A3F.toInt(), 0x33F14E54, 0xAAF14E54.toInt()),
    GREEN("Green", 0xFF00E16E.toInt(), 0xFF00A852.toInt(), 0x3300E16E, 0xAA00E16E.toInt()),
    PURPLE("Purple", 0xFFBF7FF5.toInt(), 0xFF8E5DB8.toInt(), 0x33BF7FF5, 0xAABF7FF5.toInt())
}

enum class BodyUpgrade(val label: String, val desc: String, val colorInt: Int) {
    NONE("Standard", "Classic hull", 0xFF9E9E9E.toInt()),
    ARMOR_PLATE("Armor Plate", "Hex bevel hull (+14% HP)", 0xFF78909C.toInt()),
    RECOIL_FINS("Aero Fins", "Wing stabilizers (+10% Move)", 0xFF29B6F6.toInt()),
    DUAL_SCOPES("Optic Collar", "Barrel optics (+10% B.Speed)", 0xFFFFCA28.toInt()),
    TWIN_THRUST("Twin Jets", "Dual rear jets (+8% Move)", 0xFFFF7043.toInt()),
    HEAL_AURA("Medic Ring", "Green trim & steady regen", 0xFF43FF91.toInt()),
    DAMAGE_AURA("Heat Coil", "Warm coil ring (chip dmg)", 0xFFF14E54.toInt()),
    AUTO_TURRET("Mini Turret", "Compact top auto gun", 0xFFFFB24D.toInt()),
    SPIKE_SAW("Rim Guard", "Spinning tooth bumper", 0xFFBF7FF5.toInt())
}

enum class ActiveSkill(val label: String, val cooldownSec: Float, val colorInt: Int) {
    DASH("DASH", 4.0f, 0xFF6CF0EC.toInt()),
    SHIELD("SHIELD", 8.0f, 0xFF43FF91.toInt()),
    EMP("EMP", 6.5f, 0xFFFFE869.toInt())
}

enum class ArenaTheme(
    val label: String,
    val outerBg: Int,
    val arenaBg: Int,
    val gridColor: Int,
    val borderColor: Int,
    val wallFill: Int,
    val wallStroke: Int,
    val neonTrails: Boolean = false
) {
    CLASSIC("Classic", 0xFFBDBDBD.toInt(), 0xFFCDCDCD.toInt(), 0xFFBFC1C2.toInt(), 0xFF8C8C8C.toInt(), 0xFFB0B0B0.toInt(), 0xFF707070.toInt(), false),
    NEON("Neon", 0xFF070A12.toInt(), 0xFF0E1424.toInt(), 0xFF1A2847.toInt(), 0xFF00E5FF.toInt(), 0xFF1E2D4D.toInt(), 0xFF00B2E1.toInt(), true),
    DARK_GRID("Dark", 0xFF14161A.toInt(), 0xFF1E2126.toInt(), 0xFF2B3038.toInt(), 0xFF555E6B.toInt(), 0xFF333942.toInt(), 0xFF15181C.toInt(), false),
    RETRO("Retro", 0xFFD0C3A8.toInt(), 0xFFE8DCC4.toInt(), 0xFFD7C8AA.toInt(), 0xFF7A6848.toInt(), 0xFFA3906E.toInt(), 0xFF5C4E34.toInt(), false)
}

class FloatingText(
    var x: Float = 0f,
    var y: Float = 0f,
    var text: String = "",
    var colorInt: Int = 0xFFFFFFFF.toInt(),
    var life: Float = 0.9f,
    var maxLife: Float = 0.9f,
    var size: Float = 20f
) {
    fun reset(
        x: Float,
        y: Float,
        text: String,
        colorInt: Int,
        life: Float = 0.9f,
        maxLife: Float = life,
        size: Float = 20f
    ) {
        this.x = x
        this.y = y
        this.text = text
        this.colorInt = colorInt
        this.life = life
        this.maxLife = maxLife.coerceAtLeast(0.05f)
        this.size = size
    }
}

class ShockwaveRing(
    var x: Float = 0f,
    var y: Float = 0f,
    var maxRadius: Float = 100f,
    var colorInt: Int = 0xFFFFFFFF.toInt(),
    var life: Float = 0.45f,
    var maxLife: Float = 0.45f
) {
    fun reset(
        x: Float,
        y: Float,
        maxRadius: Float,
        colorInt: Int,
        life: Float = 0.45f,
        maxLife: Float = life
    ) {
        this.x = x
        this.y = y
        this.maxRadius = maxRadius
        this.colorInt = colorInt
        this.life = life
        this.maxLife = maxLife.coerceAtLeast(0.05f)
    }
}

enum class AchievementDef(val title: String, val desc: String) {
    FIRST_KILL("First Blood", "Destroy an enemy tank"),
    LEVEL_15("Rookie Upgrader", "Reach Level 15"),
    LEVEL_30("Veteran Tank", "Reach Level 30"),
    LEVEL_45("Apex Tank", "Reach Level 45"),
    CELESTIAL("Celestial Ascent", "Evolve into Level 60 Celestial"),
    ALPHA_HUNTER("Alpha Hunter", "Destroy an Alpha Pentagon"),
    BOSS_SLAYER("Boss Slayer", "Defeat the Fallen Booster"),
    DOMINATOR_FLIP("Territory Control", "Capture a Dominator turret"),
    FLAG_RUNNER("Flag Runner", "Capture an enemy flag in CTF"),
    SANDBOX_PRO("Tinkerer", "Try 5 different tanks in Sandbox"),
    TEAM_CONVERT("Tag! You're It", "Convert a tank in Tag mode")
}

data class BaseZone(
    val team: TeamColor,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val centerX: Float get() = (left + right) * 0.5f
    val centerY: Float get() = (top + bottom) * 0.5f
    fun contains(x: Float, y: Float, margin: Float = 0f): Boolean =
        x >= left - margin && x <= right + margin && y >= top - margin && y <= bottom + margin
}

data class WallRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    fun containsCircle(x: Float, y: Float, r: Float): Boolean =
        x + r > left && x - r < right && y + r > top && y - r < bottom
}

class DominatorEntity(
    val id: Int,
    val x: Float,
    val y: Float,
    var owner: TeamColor? = null
) {
    val radius: Float = 72f
    val maxHp: Float = 1800f
    var hp: Float = maxHp
    var angleRad: Float = 0f
    var cooldown: Float = 0f
    var hitFlash: Float = 0f
    var lastAttackerTeam: TeamColor? = null
    var lastAttackerIsPlayer: Boolean = false
}

class FlagEntity(
    val team: TeamColor,
    val homeX: Float,
    val homeY: Float
) {
    var x: Float = homeX
    var y: Float = homeY
    var carrierId: Int = -1
    var isHome: Boolean = true
    var droppedTimer: Float = 0f
}

class BaseDroneEntity(
    var id: Int = 0,
    var team: TeamColor = TeamColor.BLUE,
    var base: BaseZone = EMPTY_BASE_ZONE,
    var x: Float = 0f,
    var y: Float = 0f
) {
    var vx: Float = 0f
    var vy: Float = 0f
    var angleRad: Float = 0f

    fun reset(
        id: Int,
        team: TeamColor,
        base: BaseZone,
        x: Float,
        y: Float
    ) {
        this.id = id
        this.team = team
        this.base = base
        this.x = x
        this.y = y
        this.vx = 0f
        this.vy = 0f
        this.angleRad = 0f
    }
}

private val EMPTY_BASE_ZONE = BaseZone(TeamColor.BLUE, 0f, 0f, 0f, 0f)

enum class ShapeKind(
    val sides: Int,
    val radius: Float,
    val maxHp: Float,
    val bodyDamage: Float,
    val xpReward: Int,
    val fillColor: Int,
    val strokeColor: Int
) {
    SQUARE(4, 19.5f, 10f, 8f, 10, 0xFFFFE869.toInt(), 0xFFBFAD4F.toInt()),
    TRIANGLE(3, 22.5f, 30f, 8f, 25, 0xFFFC7677.toInt(), 0xFFBD5859.toInt()),
    PENTAGON(5, 30f, 100f, 12f, 130, 0xFF768DFC.toInt(), 0xFF5869BD.toInt()),
    ALPHA_PENTAGON(5, 75f, 2800f, 22f, 3000, 0xFF768DFC.toInt(), 0xFF5869BD.toInt()),
    CRASHER(3, 13.5f, 22f, 10f, 25, 0xFFF177DD.toInt(), 0xFFB559A6.toInt())
}

class TankEntity(
    var id: Int = 0,
    var name: String = "",
    var isPlayer: Boolean = false,
    var x: Float = 0f,
    var y: Float = 0f,
    var tankClass: TankClass = TankClass.TANK,
    var team: TeamColor? = null,
    var fillColor: Int = team?.fillColor ?: (if (isPlayer) 0xFF00B2E1.toInt() else 0xFFF14E54.toInt()),
    var strokeColor: Int = team?.strokeColor ?: (if (isPlayer) 0xFF0085A8.toInt() else 0xFFB43A3F.toInt()),
    var isBoss: Boolean = false,
    var isArenaCloser: Boolean = false
) {
    var vx: Float = 0f
    var vy: Float = 0f
    var angleRad: Float = 0f
    var autoTurretAngle: Float = 0f
    var autoTurretCooldown: Float = 0f
    val autoTurretAngles: FloatArray = FloatArray(5)
    val autoTurretCooldowns: FloatArray = FloatArray(5)
    val satelliteAngles: FloatArray = FloatArray(4) { it * (kotlin.math.PI.toFloat() * 0.5f) }
    val satelliteCooldowns: FloatArray = FloatArray(4)
    var classAbilityCooldown: Float = 0f
    var plasmaDashTimer: Float = 0f
    var phaseVeilTimer: Float = 0f
    var overclockTimer: Float = 0f
    var timeSlowTimer: Float = 0f
    var gravityWellTimer: Float = 0f
    var gravityWellX: Float = x
    var gravityWellY: Float = y
    var gravityWellRadius: Float = 175f
    var timeBubbleTimer: Float = 0f
    var timeBubbleX: Float = x
    var timeBubbleY: Float = y
    var timeBubbleRadius: Float = 175f
    var repairPylonTimer: Float = 0f
    var repairPylonX: Float = x
    var repairPylonY: Float = y
    var echoShotPending: Int = 0
    var echoShotTimer: Float = 0f
    var echoShotAngle: Float = 0f
    var cadenceCounter: Int = 0
    var miniTrapperAngle: Float = 0f
    var miniTrapperCooldown: Float = 0f
    var level: Int = 1
    var score: Int = 0
    var statPoints: Int = 0
    val stats: IntArray = IntArray(StatKind.entries.size)

    var hp: Float = 100f
    var lastDamageTime: Float = -10f
    var hitFlash: Float = 0f
    var alive: Boolean = true
    var deathTimer: Float = 0f
    var kills: Int = 0
    var levelUpPulse: Float = 0f
    var spawnShieldTimer: Float = 2.0f
    var skillShieldTimer: Float = 0f
    var dashTimer: Float = 0f
    var bodyUpgrade: BodyUpgrade = BodyUpgrade.NONE
    var squadRole: SquadRole = SquadRole.DPS
    var isCelestial: Boolean = false
    var isRaidBoss: Boolean = false
    var raidPhase: Int = 1
    var invisAlpha: Float = 1f
    var inBush: Boolean = false
    var carryingFlagTeam: TeamColor? = null
    var frostTimer: Float = 0f
    var portalCooldown: Float = 0f
    var activePowerUp: PowerUpKind? = null
    var powerUpTimer: Float = 0f
    var chassisHpMult: Float = 1f
    var chassisSpeedMult: Float = 1f
    var chassisArmor: Float = 0f
    var turretReloadMult: Float = 1f
    var turretSpeedMult: Float = 1f
    var turretDamageMult: Float = 1f

    var barrelCooldowns: FloatArray = FloatArray(tankClass.barrels.size)
    var barrelRecoils: FloatArray = FloatArray(tankClass.barrels.size)

    var aiTimer: Float = 0f
    var aiDirX: Float = 0f
    var aiDirY: Float = 0f
    var aiWantFire: Boolean = false
    var wasFiring: Boolean = false

    // Real-time multiplayer interpolation state for remote human players
    var isRemotePlayer: Boolean = false
    var remoteUid: String = ""
    var netTargetX: Float = x
    var netTargetY: Float = y
    var netTargetAngle: Float = 0f
    var netFiring: Boolean = false

    var isEasyBot: Boolean = false
    var botArchetype: BotArchetype = BotArchetype.NORMAL
    var botBehavior: BotBehavior = BotBehavior.AGGRESSIVE
    var sandboxSpeedMult: Float = 1f
    var sandboxBulletPowerMult: Float = 1f
    var bossVariant: FallenBoosterVariant = FallenBoosterVariant.CLASSIC
    var bossSpecialTimer: Float = 2.5f
    var bossStealthTimer: Float = 0f
    var bossPatrolX: Float = x
    var bossPatrolY: Float = y
    var bossPatrolTimer: Float = 0f
    var bossDashBurstTimer: Float = 0f

    init {
        hp = maxHp()
    }

    val radius: Float
        get() {
            val base = when {
                isRaidBoss -> 96f
                isBoss -> 64f
                isArenaCloser -> 44f
                isCelestial -> 37.18f + ((level.coerceIn(45, 60) - 45) * 0.25f)
                else -> 24f * 1.01f.pow((level.coerceIn(1, 45) - 1))
            }
            return if (activePowerUp == PowerUpKind.GIANT_SIZE) base * 1.38f else base
        }

    fun maxHp(): Float = when {
        isRaidBoss -> 9500f
        isBoss -> 3200f * bossVariant.hpMult
        isArenaCloser -> 99999f
        else -> {
            val base = (55f + (level.coerceAtLeast(1) - 1) * 2f + stats[StatKind.MAX_HEALTH.ordinal] * 18f) *
                tankClass.stats.maxHealth.coerceAtLeast(0.5f)
            val bodyBonus = if (bodyUpgrade == BodyUpgrade.SPIKE_SAW) 20f else 0f
            val armorMult = if (bodyUpgrade == BodyUpgrade.ARMOR_PLATE) 1.14f else 1f
            val giantBonus = if (activePowerUp == PowerUpKind.GIANT_SIZE) 65f else 0f
            val botMult = if (isEasyBot) 0.72f else 1f
            (base + bodyBonus + giantBonus) * chassisHpMult * armorMult * botMult
        }
    }

    fun regenRate(): Float = maxHp() * (0.004f + stats[StatKind.HEALTH_REGEN.ordinal] * 0.006f)

    fun bodyDamage(): Float = when {
        isRaidBoss -> 55f
        isBoss -> 45f
        isArenaCloser -> 180f
        else -> {
            val base = (16f + stats[StatKind.BODY_DAMAGE.ordinal] * 5.2f) *
                tankClass.stats.bodyDamage.coerceAtLeast(0.5f)
            val sawBonus = if (bodyUpgrade == BodyUpgrade.SPIKE_SAW) 10f else 0f
            val giantMult = if (activePowerUp == PowerUpKind.GIANT_SIZE) 1.25f else 1f
            val botMult = if (isEasyBot) 0.65f else 1f
            (base + sawBonus) * giantMult * botMult
        }
    }

    fun moveSpeed(): Float = when {
        isRaidBoss -> 125f
        isBoss -> 195f * bossVariant.speedMult * (if (frostTimer > 0f) 0.72f else 1f) * (if (bossDashBurstTimer > 0f) 1.55f else 1f)
        isArenaCloser -> 340f
        else -> {
            val base = (232f - (level.coerceIn(1, 45) - 1) * 0.75f) *
                (1f + stats[StatKind.MOVEMENT_SPEED.ordinal] * 0.075f) *
                tankClass.stats.moveSpeed.coerceAtLeast(0.6f)
            var s = base * chassisSpeedMult
            if (bodyUpgrade == BodyUpgrade.RECOIL_FINS) s *= 1.10f
            if (bodyUpgrade == BodyUpgrade.TWIN_THRUST) s *= 1.08f
            if (isEasyBot) s *= 0.82f
            if (dashTimer > 0f) s *= 1.85f
            if (plasmaDashTimer > 0f) s *= 2.45f
            if (activePowerUp == PowerUpKind.SPEED_SURGE) s *= 1.26f
            if (frostTimer > 0f) s *= 0.76f
            if (timeSlowTimer > 0f) s *= 0.52f
            if (phaseVeilTimer > 0f) s *= 1.24f
            if (overclockTimer > 0f) s *= 1.15f
            s * sandboxSpeedMult
        }
    }

    fun bulletSpeed(): Float = when {
        isArenaCloser -> 760f
        isRaidBoss -> 380f
        else -> 460f * (1f + stats[StatKind.BULLET_SPEED.ordinal] * 0.11f) *
            tankClass.stats.bulletSpeed.coerceAtLeast(0.4f) *
            turretSpeedMult *
            (if (bodyUpgrade == BodyUpgrade.DUAL_SCOPES) 1.10f else 1f) *
            (if (isEasyBot) 0.78f else 1f)
    }

    fun bulletPenetration(): Float = when {
        isArenaCloser -> 999f
        isRaidBoss -> 42f
        isBoss -> 38f
        else -> (9f + stats[StatKind.BULLET_PENETRATION.ordinal] * 5.2f) *
            tankClass.stats.penetration.coerceAtLeast(0.25f) *
            (if (isEasyBot) 0.68f else 1f)
    }

    fun bulletDamage(): Float = when {
        isArenaCloser -> 240f
        isRaidBoss -> 24f
        isBoss -> 26f
        else -> {
            val pwrMult = if (activePowerUp == PowerUpKind.TRIPLE_DAMAGE) 1.45f else 1f
            val botMult = if (isEasyBot) 0.58f else 1f
            (7.0f + stats[StatKind.BULLET_DAMAGE.ordinal] * 2.8f) *
                tankClass.stats.bulletDamage.coerceAtLeast(0.2f) *
                turretDamageMult * pwrMult * botMult * sandboxBulletPowerMult
        }
    }

    fun reloadInterval(): Float = when {
        isArenaCloser -> 0.24f
        else -> {
            val botMult = if (isEasyBot) 1.45f else 1f
            val rateRatio = tankClass.stats.reloadRatio.coerceAtLeast(0.22f)
            val ocMult = if (overclockTimer > 0f) 0.62f else 1f
            ((0.60f - stats[StatKind.RELOAD.ordinal] * 0.036f) / rateRatio *
                turretReloadMult * botMult * ocMult).coerceAtLeast(0.06f)
        }
    }

    fun reset(
        id: Int,
        name: String,
        isPlayer: Boolean,
        x: Float,
        y: Float,
        tankClass: TankClass = TankClass.TANK,
        team: TeamColor? = null,
        fillColor: Int = team?.fillColor ?: (if (isPlayer) 0xFF00B2E1.toInt() else 0xFFF14E54.toInt()),
        strokeColor: Int = team?.strokeColor ?: (if (isPlayer) 0xFF0085A8.toInt() else 0xFFB43A3F.toInt()),
        isBoss: Boolean = false,
        isArenaCloser: Boolean = false
    ) {
        this.id = id
        this.name = name
        this.isPlayer = isPlayer
        this.x = x
        this.y = y
        this.tankClass = tankClass
        this.team = team
        this.fillColor = fillColor
        this.strokeColor = strokeColor
        this.isBoss = isBoss
        this.isArenaCloser = isArenaCloser

        vx = 0f
        vy = 0f
        angleRad = 0f
        autoTurretAngle = 0f
        autoTurretCooldown = 0f
        autoTurretAngles.fill(0f)
        autoTurretCooldowns.fill(0f)
        for (i in satelliteAngles.indices) {
            satelliteAngles[i] = i * (kotlin.math.PI.toFloat() * 0.5f)
        }
        satelliteCooldowns.fill(0f)
        classAbilityCooldown = 0f
        plasmaDashTimer = 0f
        phaseVeilTimer = 0f
        overclockTimer = 0f
        timeSlowTimer = 0f
        gravityWellTimer = 0f
        gravityWellX = x
        gravityWellY = y
        gravityWellRadius = 175f
        timeBubbleTimer = 0f
        timeBubbleX = x
        timeBubbleY = y
        timeBubbleRadius = 175f
        repairPylonTimer = 0f
        repairPylonX = x
        repairPylonY = y
        echoShotPending = 0
        echoShotTimer = 0f
        echoShotAngle = 0f
        cadenceCounter = 0
        miniTrapperAngle = 0f
        miniTrapperCooldown = 0f
        level = 1
        score = 0
        statPoints = 0
        stats.fill(0)

        lastDamageTime = -10f
        hitFlash = 0f
        alive = true
        deathTimer = 0f
        kills = 0
        levelUpPulse = 0f
        spawnShieldTimer = 2.0f
        skillShieldTimer = 0f
        dashTimer = 0f
        bodyUpgrade = BodyUpgrade.NONE
        squadRole = SquadRole.DPS
        isCelestial = false
        isRaidBoss = false
        raidPhase = 1
        invisAlpha = 1f
        inBush = false
        carryingFlagTeam = null
        frostTimer = 0f
        portalCooldown = 0f
        activePowerUp = null
        powerUpTimer = 0f
        chassisHpMult = 1f
        chassisSpeedMult = 1f
        chassisArmor = 0f
        turretReloadMult = 1f
        turretSpeedMult = 1f
        turretDamageMult = 1f

        val barrelCount = tankClass.barrels.size
        if (barrelCooldowns.size != barrelCount) {
            barrelCooldowns = FloatArray(barrelCount)
            barrelRecoils = FloatArray(barrelCount)
        } else {
            barrelCooldowns.fill(0f)
            barrelRecoils.fill(0f)
        }

        aiTimer = 0f
        aiDirX = 0f
        aiDirY = 0f
        aiWantFire = false
        wasFiring = false

        isRemotePlayer = false
        remoteUid = ""
        netTargetX = x
        netTargetY = y
        netTargetAngle = 0f
        netFiring = false

        isEasyBot = false
        botArchetype = BotArchetype.NORMAL
        botBehavior = BotBehavior.AGGRESSIVE
        sandboxSpeedMult = 1f
        sandboxBulletPowerMult = 1f
        bossVariant = FallenBoosterVariant.CLASSIC
        bossSpecialTimer = 2.5f
        bossStealthTimer = 0f
        bossPatrolX = x
        bossPatrolY = y
        bossPatrolTimer = 0f
        bossDashBurstTimer = 0f

        hp = maxHp()
    }

    fun switchClass(newClass: TankClass) {
        tankClass = newClass
        val barrelCount = newClass.barrels.size
        if (barrelCooldowns.size != barrelCount) {
            barrelCooldowns = FloatArray(barrelCount)
            barrelRecoils = FloatArray(barrelCount)
        } else {
            barrelCooldowns.fill(0f)
            barrelRecoils.fill(0f)
        }
        autoTurretCooldowns.fill(0f)
        satelliteCooldowns.fill(0f)
        classAbilityCooldown = 0f
        plasmaDashTimer = 0f
        phaseVeilTimer = 0f
        overclockTimer = 0f
        timeSlowTimer = 0f
        gravityWellTimer = 0f
        timeBubbleTimer = 0f
        repairPylonTimer = 0f
        echoShotPending = 0
        cadenceCounter = 0
        invisAlpha = 1f
        hp = hp.coerceAtMost(maxHp())
    }

    fun xpToNextLevel(): Int = when {
        level >= 60 -> 0
        level < 10 -> 4 + level * 7
        level < 20 -> 40 + (level - 10) * 22
        level < 30 -> 260 + (level - 20) * 45
        level < 45 -> 720 + (level - 30) * 90
        else -> 1850
    }

    fun currentLevelFloorScore(): Int {
        val idx = level.coerceIn(0, LEVEL_FLOOR_SCORES.lastIndex)
        return LEVEL_FLOOR_SCORES[idx]
    }
}

private val LEVEL_FLOOR_SCORES: IntArray = IntArray(61).also { table ->
    var total = 0
    for (l in 0..60) {
        table[l] = total
        total += when {
            l < 10 -> 4 + l * 7
            l < 20 -> 40 + (l - 10) * 22
            l < 30 -> 260 + (l - 20) * 45
            l < 45 -> 720 + (l - 30) * 90
            else -> 1850
        }
    }
}

class PolygonShape(
    var id: Int = 0,
    var kind: ShapeKind = ShapeKind.SQUARE,
    var x: Float = 0f,
    var y: Float = 0f,
    var angleRad: Float = 0f
) {
    var vx: Float = 0f
    var vy: Float = 0f
    var rotSpeed: Float = 0.25f
    var hp: Float = kind.maxHp
    var hitFlash: Float = 0f
    var alive: Boolean = true
    var deathTimer: Float = 0f
    var lastHitByTankId: Int = -1

    fun reset(
        id: Int,
        kind: ShapeKind,
        x: Float,
        y: Float,
        angleRad: Float,
        rotSpeed: Float = 0.25f
    ) {
        this.id = id
        this.kind = kind
        this.x = x
        this.y = y
        this.angleRad = angleRad
        this.vx = 0f
        this.vy = 0f
        this.rotSpeed = rotSpeed
        this.hp = kind.maxHp
        this.hitFlash = 0f
        this.alive = true
        this.deathTimer = 0f
        this.lastHitByTankId = -1
    }
}

enum class MissileKind {
    NONE,
    SKIMMER,
    ROCKETEER
}

class BulletEntity(
    var id: Int = 0,
    var ownerId: Int = 0,
    var team: TeamColor? = null,
    var x: Float = 0f,
    var y: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var radius: Float = 10f,
    var hp: Float = 10f,
    var damage: Float = 10f,
    var fillColor: Int = 0xFF00B2E1.toInt(),
    var strokeColor: Int = 0xFF0085A8.toInt(),
    var life: Float = 2f,
    var maxLife: Float = 2f,
    var bouncesLeft: Int = 0,
    var isMiniShard: Boolean = false,
    var isCrit: Boolean = false,
    var isLaser: Boolean = false,
    var missileKind: MissileKind = MissileKind.NONE
) {
    var prevX: Float = x
    var prevY: Float = y
    var alive: Boolean = true
    var fadeTimer: Float = 0f
    var subFireTimer: Float = 0f
    var clusterSplitCount: Int = 0
    var hasSplit: Boolean = false

    fun reset(
        id: Int,
        ownerId: Int,
        team: TeamColor?,
        x: Float,
        y: Float,
        vx: Float,
        vy: Float,
        radius: Float,
        hp: Float,
        damage: Float,
        fillColor: Int,
        strokeColor: Int,
        life: Float,
        maxLife: Float = life,
        bouncesLeft: Int = 0,
        isMiniShard: Boolean = false,
        isCrit: Boolean = false,
        isLaser: Boolean = false,
        missileKind: MissileKind = MissileKind.NONE,
        clusterSplitCount: Int = 0
    ) {
        this.id = id
        this.ownerId = ownerId
        this.team = team
        this.x = x
        this.y = y
        this.prevX = x
        this.prevY = y
        this.vx = vx
        this.vy = vy
        this.radius = radius
        this.hp = hp
        this.damage = damage
        this.fillColor = fillColor
        this.strokeColor = strokeColor
        this.life = life
        this.maxLife = maxLife.coerceAtLeast(0.05f)
        this.bouncesLeft = bouncesLeft
        this.isMiniShard = isMiniShard
        this.isCrit = isCrit
        this.isLaser = isLaser
        this.missileKind = missileKind
        this.subFireTimer = when (missileKind) {
            MissileKind.SKIMMER -> 0.14f
            MissileKind.ROCKETEER -> 0.08f
            MissileKind.NONE -> 0f
        }
        this.clusterSplitCount = clusterSplitCount
        this.hasSplit = false
        this.alive = true
        this.fadeTimer = 0f
    }
}

class TrapEntity(
    var id: Int = 0,
    var ownerId: Int = 0,
    var team: TeamColor? = null,
    var x: Float = 0f,
    var y: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var angleRad: Float = 0f,
    var hp: Float = 10f,
    var damage: Float = 10f,
    var fillColor: Int = 0xFF00B2E1.toInt(),
    var strokeColor: Int = 0xFF0085A8.toInt(),
    var life: Float = 16f
) {
    val radius: Float = 20f
    var prevX: Float = x
    var prevY: Float = y
    var maxHp: Float = hp
    var alive: Boolean = true
    var isOrbitShield: Boolean = false
    var orbitSlot: Int = 0
    var isElectric: Boolean = false
    var shockTimer: Float = 0.25f
    var defenseState: DefenseState = DefenseState.IDLE_ORBIT
    var interceptX: Float = 0f
    var interceptY: Float = 0f
    var interceptBulletId: Int = -1

    fun reset(
        id: Int,
        ownerId: Int,
        team: TeamColor?,
        x: Float,
        y: Float,
        vx: Float,
        vy: Float,
        angleRad: Float,
        hp: Float,
        damage: Float,
        fillColor: Int,
        strokeColor: Int,
        life: Float = 16f,
        isOrbitShield: Boolean = false,
        orbitSlot: Int = 0,
        isElectric: Boolean = false,
        defenseState: DefenseState = DefenseState.IDLE_ORBIT
    ) {
        this.id = id
        this.ownerId = ownerId
        this.team = team
        this.x = x
        this.y = y
        this.prevX = x
        this.prevY = y
        this.vx = vx
        this.vy = vy
        this.angleRad = angleRad
        this.hp = hp
        this.maxHp = hp
        this.damage = damage
        this.fillColor = fillColor
        this.strokeColor = strokeColor
        this.life = life
        this.alive = true
        this.isOrbitShield = isOrbitShield
        this.orbitSlot = orbitSlot
        this.isElectric = isElectric
        this.shockTimer = 0.25f
        this.defenseState = defenseState
        this.interceptX = 0f
        this.interceptY = 0f
        this.interceptBulletId = -1
    }
}

enum class DroneKind {
    TRIANGLE,
    SQUARE,
    MINION
}

class DroneEntity(
    var id: Int = 0,
    var ownerId: Int = 0,
    var team: TeamColor? = null,
    var x: Float = 0f,
    var y: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var hp: Float = 10f,
    var damage: Float = 10f,
    var fillColor: Int = 0xFF00B2E1.toInt(),
    var strokeColor: Int = 0xFF0085A8.toInt()
) {
    var angleRad: Float = 0f
    var alive: Boolean = true
    var kind: DroneKind = DroneKind.TRIANGLE
    var isSwarm: Boolean = false
    var isPhaseShift: Boolean = false
    var life: Float = -1f
    var fireCooldown: Float = 0f
    var defenseState: DefenseState = DefenseState.IDLE_ORBIT
    var interceptX: Float = 0f
    var interceptY: Float = 0f
    var interceptBulletId: Int = -1

    fun reset(
        id: Int,
        ownerId: Int,
        team: TeamColor?,
        x: Float,
        y: Float,
        vx: Float,
        vy: Float,
        hp: Float,
        damage: Float,
        fillColor: Int,
        strokeColor: Int,
        kind: DroneKind = DroneKind.TRIANGLE,
        isSwarm: Boolean = false,
        life: Float = -1f,
        isPhaseShift: Boolean = false
    ) {
        this.id = id
        this.ownerId = ownerId
        this.team = team
        this.x = x
        this.y = y
        this.vx = vx
        this.vy = vy
        this.hp = hp
        this.damage = damage
        this.fillColor = fillColor
        this.strokeColor = strokeColor
        this.angleRad = 0f
        this.alive = true
        this.kind = kind
        this.isSwarm = isSwarm
        this.isPhaseShift = isPhaseShift
        this.life = life
        this.fireCooldown = 0.25f
        this.defenseState = DefenseState.IDLE_ORBIT
        this.interceptX = 0f
        this.interceptY = 0f
        this.interceptBulletId = -1
    }
}

data class LeaderboardEntry(
    val name: String,
    val score: Int,
    val isPlayer: Boolean,
    val tankClass: String,
    val barColor: Int,
    val rank: Int = 1
)

data class TeamScoreEntry(
    val team: TeamColor,
    val score: Int
)

data class MinimapBlip(
    val normX: Float,
    val normY: Float,
    val colorInt: Int,
    val isLeader: Boolean = false,
    val isSquare: Boolean = false
)

data class MinimapBase(
    val normLeft: Float,
    val normTop: Float,
    val normRight: Float,
    val normBottom: Float,
    val colorInt: Int
)

data class DominatorHudState(
    val owner: TeamColor?,
    val hpFrac: Float
)

data class DiepHudSnapshot(
    val playerName: String = "Player",
    val gameMode: GameMode = GameMode.FFA,
    val playerTeam: TeamColor? = null,
    val score: Int = 0,
    val level: Int = 1,
    val levelProgress: Float = 0f,
    val tankClass: TankClass = TankClass.TANK,
    val statPoints: Int = 0,
    val stats: List<Int> = List(8) { 0 },
    val queuedMaxStat: Int = -1,
    val classUpgrades: List<TankClass> = emptyList(),
    val kills: Int = 0,
    val autoFire: Boolean = false,
    val autoSpin: Boolean = false,
    val droneRepel: Boolean = false,
    val isSandbox: Boolean = false,
    val sandboxGodMode: Boolean = false,
    val bodyUpgrade: BodyUpgrade = BodyUpgrade.NONE,
    val squadRole: SquadRole = SquadRole.DPS,
    val isCelestial: Boolean = false,
    val activeSkill: ActiveSkill = ActiveSkill.DASH,
    val activeGadget: GarageGadget = GarageGadget.THRUSTER,
    val skillCooldownFrac: Float = 0f,
    val skillReady: Boolean = true,
    val activePowerUp: PowerUpKind? = null,
    val powerUpTimer: Float = 0f,
    val pendingModifiers: List<AmmoModifier> = emptyList(),
    val equippedModifiers: Map<AmmoModifier, Int> = emptyMap(),
    val inBushStealth: Boolean = false,
    val matchSeed: Int = 1024,
    val isMultiplayer: Boolean = false,
    val multiplayerRoomCode: String = "",
    val offlineFallbackActive: Boolean = false,
    val normalBotsCount: Int = 0,
    val hardBotsCount: Int = 0,
    val aliveTanksCount: Int = 0,
    val stormRadiusPct: Int = 100,
    val raidBossPhase: Int = 0,
    val playerFillColor: Int = 0xFF00B2E1.toInt(),
    val playerStrokeColor: Int = 0xFF0085A8.toInt(),
    val dummyCount: Int = 0,
    val dominators: List<DominatorHudState> = emptyList(),
    val tagCounts: List<TeamScoreEntry> = emptyList(),
    val flagScores: List<TeamScoreEntry> = emptyList(),
    val carryingFlagTeam: TeamColor? = null,
    val bossActive: Boolean = false,
    val bossName: String = "",
    val bossHpFrac: Float = 0f,
    val bossAbilityLabel: String = "",
    val bossAccentColor: Int = 0xFFFFE869.toInt(),
    val bossActiveRemainingSec: Int = 0,
    val bossRespawnRemainingSec: Int = 0,
    val nextBossName: String = "Fallen Booster",
    val showBossRespawnTimer: Boolean = false,
    val roundWinner: String = "",
    val arenaCloserActive: Boolean = false,
    val arenaShrinkPct: Int = 100,
    val leaderboard: List<LeaderboardEntry> = emptyList(),
    val teamScores: List<TeamScoreEntry> = emptyList(),
    val minimapBases: List<MinimapBase> = emptyList(),
    val minimapBlips: List<MinimapBlip> = emptyList(),
    val playerNormX: Float = 0.5f,
    val playerNormY: Float = 0.5f,
    val playerAngleRad: Float = 0f,
    val bannerText: String = "",
    val bannerTimer: Float = 0f,
    val diedKillerName: String = "",
    val bestScore: Int = 0,
    val survivalSeconds: Int = 0,
    val liveFps: Int = 60,
    val effectiveQualityLabel: String = "MED",
    val showFpsHud: Boolean = true,
    val countryCode: String = "IN",
    val countryFlag: String = "🇮🇳",
    val countryName: String = "India",
    val countryPlayingCount: Int = 101,
    val countryBotsActive: Int = 100,
    val countryBotsRespawning: Int = 0,
    val nextBotRespawnSec: Int = 0,
    val globalPlayersCount: Int = 24900,
    val isWorldMatch: Boolean = false,
    val worldCoins: Int = 0,
    val nextCoinProgressFrac: Float = 0f,
    val scoreToNextCoin: Int = WORLD_MATCH_COIN_SCORE_STEP,
    val worldMatchCoinsEarnedThisMatch: Int = 0,
    val activePetsInMatchCount: Int = 0,
    val selectedLv60Pet: PetTankType? = null,
    val petSkillReady: Boolean = true,
    val petSkillCooldownFrac: Float = 0f,
    val worldMatchEasyBots: Int = 0,
    val worldMatchNormalBots: Int = 0,
    val worldMatchHardBots: Int = 0,
    val worldMatchHumansCount: Int = 1,
    val isSeasonalMatch: Boolean = false,
    val lowNetworkMode: Boolean = false,
    val lowDataEnabled: Boolean = false,
    val creatorMode: Boolean = false,
    val creatorRecordingActive: Boolean = false,
    val creatorRecordedFrames: Int = 0,
    val creatorElapsedSec: Int = 0,
    val creatorVerified: Boolean = false,
    val creatorBadgeLabel: String = "",
    val squadTeammates: List<SquadMemberHudInfo> = emptyList()
)

data class SquadMemberHudInfo(
    val id: String,
    val name: String,
    val teamName: String,
    val level: Int,
    val isRemoteHuman: Boolean,
    val isAlive: Boolean = true
)
