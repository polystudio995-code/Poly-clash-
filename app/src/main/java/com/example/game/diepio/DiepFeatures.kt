package com.example.game.diepio

import kotlin.math.PI

// ==================== DYNAMIC ARENA HAZARDS & DESTRUCTIBLES ====================

class HazardBarrel(
    var id: Int = 0,
    var x: Float = 0f,
    var y: Float = 0f,
    var hp: Float = 45f,
    var maxHp: Float = 45f,
    var radius: Float = 24f,
    var hitFlash: Float = 0f,
    var alive: Boolean = true
) {
    fun reset(id: Int, x: Float, y: Float, hp: Float = 45f, radius: Float = 24f) {
        this.id = id
        this.x = x
        this.y = y
        this.hp = hp
        this.maxHp = hp
        this.radius = radius
        this.hitFlash = 0f
        this.alive = true
    }
}

class BoostPad(
    val x: Float,
    val y: Float,
    val angleRad: Float,
    val radius: Float = 54f
)

class PortalPair(
    val ax: Float,
    val ay: Float,
    val bx: Float,
    val by: Float,
    val radius: Float = 42f,
    val colorA: Int = 0xFFBF7FF5.toInt(),
    val colorB: Int = 0xFF00E5FF.toInt()
)

class StealthBush(
    val x: Float,
    val y: Float,
    val radius: Float = 78f,
    val isNebula: Boolean = false
)

class DestructibleWall(
    val id: Int,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    var hp: Float = 180f,
    val maxHp: Float = 180f,
    var hitFlash: Float = 0f,
    var alive: Boolean = true
) {
    val cx: Float get() = (left + right) * 0.5f
    val cy: Float get() = (top + bottom) * 0.5f
    fun containsCircle(x: Float, y: Float, r: Float): Boolean =
        alive && x + r > left && x - r < right && y + r > top && y - r < bottom
}

enum class PowerUpKind(val label: String, val durationSec: Float, val colorInt: Int) {
    TRIPLE_DAMAGE("DMG BOOST", 9f, 0xFFF14E54.toInt()),
    MAGNET_XP("MAGNET", 11f, 0xFF00E5FF.toInt()),
    GIANT_SIZE("GIANT", 9f, 0xFFFFD54F.toInt()),
    SPEED_SURGE("TURBO", 8f, 0xFF43FF91.toInt())
}

class SupplyDrop(
    var id: Int = 0,
    var x: Float = 0f,
    var y: Float = 0f,
    var powerUp: PowerUpKind = PowerUpKind.TRIPLE_DAMAGE,
    var fallTimer: Float = 1.6f,
    var hp: Float = 60f,
    var alive: Boolean = true
) {
    val radius: Float = 26f
    val landed: Boolean get() = fallTimer <= 0f

    fun reset(
        id: Int,
        x: Float,
        y: Float,
        powerUp: PowerUpKind,
        fallTimer: Float = 1.6f,
        hp: Float = 60f
    ) {
        this.id = id
        this.x = x
        this.y = y
        this.powerUp = powerUp
        this.fallTimer = fallTimer
        this.hp = hp
        this.alive = true
    }
}

class LightningArc(
    var x1: Float = 0f,
    var y1: Float = 0f,
    var x2: Float = 0f,
    var y2: Float = 0f,
    var life: Float = 0.2f,
    var maxLife: Float = 0.2f,
    var colorInt: Int = 0xFF6CF0EC.toInt()
) {
    fun reset(
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        life: Float = 0.2f,
        maxLife: Float = life,
        colorInt: Int = 0xFF6CF0EC.toInt()
    ) {
        this.x1 = x1
        this.y1 = y1
        this.x2 = x2
        this.y2 = y2
        this.life = life
        this.maxLife = maxLife.coerceAtLeast(0.05f)
        this.colorInt = colorInt
    }
}

class ProximityMine(
    var id: Int = 0,
    var ownerId: Int = 0,
    var team: TeamColor? = null,
    var x: Float = 0f,
    var y: Float = 0f,
    var life: Float = 24f,
    var radius: Float = 20f,
    var armTimer: Float = 0.7f,
    var alive: Boolean = true
) {
    fun reset(
        id: Int,
        ownerId: Int,
        team: TeamColor?,
        x: Float,
        y: Float,
        life: Float = 24f,
        radius: Float = 20f,
        armTimer: Float = 0.7f
    ) {
        this.id = id
        this.ownerId = ownerId
        this.team = team
        this.x = x
        this.y = y
        this.life = life
        this.radius = radius
        this.armTimer = armTimer
        this.alive = true
    }
}

class HealingBeacon(
    var id: Int = 0,
    var ownerId: Int = 0,
    var team: TeamColor? = null,
    var x: Float = 0f,
    var y: Float = 0f,
    var life: Float = 10f,
    var radius: Float = 165f
) {
    fun reset(
        id: Int,
        ownerId: Int,
        team: TeamColor?,
        x: Float,
        y: Float,
        life: Float = 10f,
        radius: Float = 165f
    ) {
        this.id = id
        this.ownerId = ownerId
        this.team = team
        this.x = x
        this.y = y
        this.life = life
        this.radius = radius
    }
}

class BossLaserSweep(
    var active: Boolean = false,
    var warningTimer: Float = 0f,
    var fireTimer: Float = 0f,
    var angleRad: Float = 0f,
    var sweepDir: Float = 1f,
    val length: Float = 1400f
)

// ==================== ROGUELIKE AMMO & ELEMENT MODIFIERS ====================

enum class AmmoModifier(
    val title: String,
    val shortTag: String,
    val desc: String,
    val colorInt: Int
) {
    RICOCHET(
        "Ricochet Rounds",
        "BOUNCE",
        "Bullets bounce off walls +2 times",
        0xFFFFD54F.toInt()
    ),
    CHAIN_LIGHTNING(
        "Chain Lightning",
        "ZAP",
        "Hits arc electricity to nearby foes",
        0xFF6CF0EC.toInt()
    ),
    PIERCING_LASER(
        "Piercing Laser",
        "PIERCE",
        "+80% penetration & beam trails",
        0xFFFF4D94.toInt()
    ),
    SPLIT_SHOT(
        "Split Shot",
        "SPLIT",
        "Bullets split into 3 shards on hit",
        0xFFFF9F1C.toInt()
    ),
    VAMPIRIC_HULL(
        "Vampiric Hull",
        "LEECH",
        "Heal 22% HP per tank KO + siphon",
        0xFFF14E54.toInt()
    ),
    FROST_ROUNDS(
        "Frost Rounds",
        "FROST",
        "Hits slow enemies 30% for 2s",
        0xFF56CCF2.toInt()
    ),
    CRIT_OVERLOAD(
        "Crit Overload",
        "CRIT",
        "28% chance for 2× golden crit hit",
        0xFF43FF91.toInt()
    )
}

// ==================== SQUAD ROLES (BOSS RAID & TEAMS) ====================

enum class SquadRole(
    val label: String,
    val perk: String,
    val colorInt: Int
) {
    DPS("DPS", "Standard offense role", 0xFFF14E54.toInt()),
    TANK("Tank", "Standard frontline role", 0xFF00B2E1.toInt()),
    HEALER("Healer", "Standard support role", 0xFF43FF91.toInt())
}

// ==================== META-PROGRESSION: GARAGE, LEAGUES, CLANS ====================

enum class GarageChassis(
    val label: String,
    val desc: String,
    val cost: Int,
    val hpMult: Float,
    val speedMult: Float,
    val armorBonus: Float,
    val colorInt: Int
) {
    STANDARD("Classic", "Balanced hull style", 0, 1.0f, 1.0f, 0f, 0xFF90A4AE.toInt()),
    AEGIS("Aegis Heavy", "Heavy hull style (balanced)", 120, 1.0f, 1.0f, 0f, 0xFF42A5F5.toInt()),
    ZEPHYR("Zephyr Light", "Aero hull style (balanced)", 150, 1.0f, 1.0f, 0f, 0xFF26C6DA.toInt()),
    VANGUARD("Vanguard Mk2", "Custom hull style (balanced)", 280, 1.0f, 1.0f, 0f, 0xFFFFD54F.toInt())
}

enum class GarageTurret(
    val label: String,
    val desc: String,
    val cost: Int,
    val starterClass: TankClass,
    val colorInt: Int
) {
    CLASSIC("Standard", "Start with basic Tank", 0, TankClass.TANK, 0xFF90A4AE.toInt()),
    RAPID("Rapid Twin", "Turret style (balanced)", 140, TankClass.TANK, 0xFFFF9F1C.toInt()),
    LONG_BARREL("Rail Barrel", "Turret style (balanced)", 180, TankClass.TANK, 0xFFAB47BC.toInt()),
    HEAVY_BORE("Heavy Bore", "Turret style (balanced)", 240, TankClass.TANK, 0xFFF14E54.toInt())
}

enum class GarageGadget(
    val label: String,
    val desc: String,
    val cost: Int,
    val mappedSkill: ActiveSkill,
    val colorInt: Int
) {
    THRUSTER("Dash Jet", "Cosmetic trim (no skill power)", 0, ActiveSkill.DASH, 0xFF6CF0EC.toInt()),
    BUBBLE("Shield Dome", "Cosmetic trim (no skill power)", 100, ActiveSkill.SHIELD, 0xFF43FF91.toInt()),
    EMP_COIL("EMP Pulse", "Cosmetic trim (no skill power)", 160, ActiveSkill.EMP, 0xFFFFE869.toInt()),
    MINE_POD("Mine Pod", "Cosmetic trim (no skill power)", 200, ActiveSkill.EMP, 0xFFFF7043.toInt())
}

enum class LeagueTier(
    val label: String,
    val minTrophies: Int,
    val colorInt: Int
) {
    BRONZE("Bronze", 0, 0xFFCD7F32.toInt()),
    SILVER("Silver", 100, 0xFFB0BEC5.toInt()),
    GOLD("Gold", 250, 0xFFFFD54F.toInt()),
    PLATINUM("Platinum", 500, 0xFF4DD0E1.toInt()),
    DIAMOND("Diamond", 850, 0xFF7C4DFF.toInt()),
    LEGEND("Legend", 1300, 0xFFFF4D94.toInt());

    companion object {
        fun forTrophies(trophies: Int): LeagueTier =
            entries.lastOrNull { trophies >= it.minTrophies } ?: BRONZE
    }
}

enum class ClanId(val label: String, val tag: String, val colorInt: Int) {
    NOVA("Nova Corps", "[NVA]", 0xFF00B2E1.toInt()),
    IRON("Iron Wolves", "[IRN]", 0xFFF14E54.toInt()),
    APEX("Apex Swarm", "[APX]", 0xFF00E16E.toInt()),
    VOID("Void Order", "[VOD]", 0xFFBF7FF5.toInt())
}

// ==================== KILL-CAM 3-SECOND REPLAY BUFFER ====================

data class ReplayEntity(
    val x: Float,
    val y: Float,
    val radius: Float,
    val angleRad: Float,
    val colorInt: Int,
    val strokeInt: Int,
    val isPlayer: Boolean,
    val isBoss: Boolean,
    val isShape: Boolean = false,
    val sides: Int = 0
)

data class ReplayBullet(
    val x: Float,
    val y: Float,
    val radius: Float,
    val colorInt: Int
)

data class ReplayFrame(
    val camX: Float,
    val camY: Float,
    val entities: List<ReplayEntity>,
    val bullets: List<ReplayBullet>
)

internal fun wrapAngle(a: Float): Float {
    var r = a
    val twoPi = (PI * 2.0).toFloat()
    while (r > PI) r -= twoPi
    while (r < -PI) r += twoPi
    return r
}
