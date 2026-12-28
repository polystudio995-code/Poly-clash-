package com.example.game.diepio

import androidx.compose.ui.graphics.Color

/**
 * Evolutionary lineages in Poly Clash:
 * Starter + Classic (52 classic/Apex tanks) + 5 completely original lineages (20 new tanks) = 73 total.
 */
enum class TankLineage(val label: String, val accentHex: Int, val isOriginal: Boolean = false) {
    STARTER("Starter", 0xFF00B2E1.toInt()),
    CLASSIC("Classic", 0xFF546E7A.toInt()),
    GRAVITY("Gravity", 0xFF7C4DFF.toInt(), isOriginal = true),
    CHRONO("Chrono", 0xFFFFB300.toInt(), isOriginal = true),
    PHASE("Phase", 0xFFE040FB.toInt(), isOriginal = true),
    CONSTRUCTOR("Hive", 0xFF00E676.toInt(), isOriginal = true),
    ANCHOR("Anchor", 0xFF00E5FF.toInt(), isOriginal = true)
}

/**
 * Distinct hull geometry rendered identically in-arena, in the Upgrade Wheel, and in the Tree viewer.
 */
enum class HullShape {
    CIRCLE,
    HORSESHOE,
    OCTAGON,
    CALIPER,
    RING_ACCRETION,
    PENDULUM,
    HOURGLASS,
    GEAR_TRI,
    SUNDIAL,
    MIRAGE_DIAMOND,
    PRISM_TRI,
    SCYTHE_WING,
    ECLIPSE_HALO,
    HEX_BAY,
    HONEYCOMB,
    CARRIER_CROSS,
    CITADEL_RING,
    TRAPEZOID_BASE,
    PENTAGON_SHIELD,
    TECTONIC_DIAMOND,
    OCTA_FORTRESS
}

enum class WeaponType(val label: String) {
    BULLET("Pulse"),
    DRONE("Swarm"),
    TRAP("Anchor"),
    MELEE("Kinetic"),
    MISSILE("Harpoon"),
    MINION("Construct"),
    BEAM("Rift Lance")
}

enum class BarrelShape {
    RECTANGLE,
    TRAPEZOID,
    FLARED,
    INVERTED_TRAP,
    MICRO,
    CANNON,
    THRUSTER,
    LASER
}

enum class MovementPhysicsType(val label: String) {
    STANDARD("Balanced Glide"),
    MAGNETIC_TETHER("Magnetic Tether"),
    SLINGSHOT_DRIFT("Slingshot Drift"),
    GRAPPLE_SNAP("Grapple Snap"),
    WARP_ORBIT("Warp Orbit"),
    CADENCE_GLIDE("Cadence Glide"),
    PHASE_STEP("Phase Step"),
    CHRONO_RECOIL("Chrono Recoil"),
    REWIND_BLINK("Rewind Blink"),
    PHASE_GLIDE("Phase Glide"),
    BLINK_STEP("Blink Step"),
    SHADOW_SURGE("Shadow Surge"),
    ASTRAL_DRIFT("Astral Drift"),
    TETHER_THRUSTER("Tether Thruster"),
    CARRIER_HOVER("Carrier Hover"),
    GYRO_DRIFT("Gyro Drift"),
    ANCHORED_LEVITATION("Anchored Levitation"),
    DIRECTIONAL_RECOIL("Directional Recoil"),
    IMPULSE_PROPULSION("Impulse Propulsion"),
    PISTON_DASH("Piston Dash"),
    RECOIL_VECTORED("Recoil Vectored")
}

enum class SecondaryMechanicKind {
    NONE,
    REPULSE_PULSE,
    WELL_DETONATE,
    POLARITY_FLIP,
    SINGULARITY_COLLAPSE,
    CHIME_FIELD,
    TIME_BUBBLE,
    TEMPORAL_SNARE,
    ZERO_TIME_SURGE,
    FADE_FLICKER,
    GHOST_VEIL,
    DECOY_PULSE,
    DIMENSIONAL_SLIP,
    RALLY_PING,
    REPAIR_PYLON,
    OVERCLOCK_PULSE,
    HIVE_CONVERGENCE,
    SHOCK_PING,
    KINETIC_RAM,
    SHOCKWAVE_ANCHOR,
    DOMAIN_FORTRESS
}

data class BarrelDef(
    val angle: Float = 0f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val width: Float = 0.72f,
    val length: Float = 1.72f,
    val delay: Float = 0f,
    val recoil: Float = 0.9f,
    val shape: BarrelShape = BarrelShape.RECTANGLE,
    val endWidth: Float = -1f,
    val weaponType: WeaponType? = null,
    val damageMult: Float = 1.0f,
    val speedMult: Float = 1.0f,
    val reloadMult: Float = 1.0f,
    val rangeMult: Float = 1.0f,
    val spreadDeg: Float = 2.5f,
    val bulletSizeMult: Float = 1.0f,
    val missileKind: MissileKind = MissileKind.NONE,
    val isPiercing: Boolean = false,
    val isClusterShell: Boolean = false,
    val isBeamBurst: Boolean = false,
    val isDecorative: Boolean = false
) {
    val angleDeg: Float get() = angle

    val resolvedEndWidth: Float
        get() = when {
            endWidth > 0f -> endWidth
            shape == BarrelShape.FLARED -> width * 1.56f
            shape == BarrelShape.TRAPEZOID -> width * 1.44f
            shape == BarrelShape.INVERTED_TRAP -> width * 0.66f
            shape == BarrelShape.LASER -> width * 0.80f
            else -> width
        }

    fun effectiveWeapon(ownerWeapon: WeaponType): WeaponType = weaponType ?: ownerWeapon

    val isDroneSpawner: Boolean
        get() = weaponType == WeaponType.DRONE || weaponType == WeaponType.MINION

    val isTrapLauncher: Boolean
        get() = weaponType == WeaponType.TRAP
}

data class TankStats(
    val bulletDamage: Float = 1.0f,
    val bulletSpeed: Float = 1.0f,
    val bulletRange: Float = 1.0f,
    val reloadRatio: Float = 1.0f,
    val penetration: Float = 1.0f,
    val fovMultiplier: Float = 1.0f,
    val moveSpeed: Float = 1.0f,
    val maxHealth: Float = 1.0f,
    val bodyDamage: Float = 1.0f,
    val spreadDeg: Float = 2.5f,
    val droneSpeed: Float = 1.0f,
    val droneDamage: Float = 1.0f,
    val trapLifeSec: Float = 11.0f,
    val trapHealth: Float = 1.2f
)

data class TankAbilitySpec(
    val kind: SecondaryMechanicKind = SecondaryMechanicKind.NONE,
    val label: String = "",
    val summary: String = "",
    val cooldownSec: Float = 0f,
    val effectRadiusPx: Float = 0f,
    val durationSec: Float = 0f,
    val dashDistancePx: Float = 0f,
    val phaseBlinkDrones: Boolean = false,
    val plasmaDash: Boolean = false,
    val clusterShrapnelCount: Int = 0,
    val electricTrapShockRangePx: Float = 0f,
    val orbitalLaserSatellites: Int = 0,
    val spawnsGravityWell: Boolean = false,
    val spawnsTimeDilation: Boolean = false,
    val hasEchoVolley: Boolean = false,
    val hasCadenceBurst: Boolean = false
)

data class TankDefinition(
    val id: String,
    val name: String,
    val tier: Int, // 1, 15, 30, 45, 60
    val lineage: TankLineage,
    val hullShape: HullShape,
    val branchParentId: String?,
    val secondaryParentIds: List<String> = emptyList(),
    val weaponType: WeaponType,
    val movementPhysics: MovementPhysicsType,
    val roleTag: String,
    val primarySummary: String,
    val secondarySummary: String,
    val movementSummary: String,
    val cardColor: Int,
    val accentColor: Int,
    val barrels: List<BarrelDef>,
    val stats: TankStats,
    val maxDrones: Int = 0,
    val canInvis: Boolean = false,
    val autoTurretCount: Int = 0,
    val isHexShell: Boolean = false,
    val isSpikeShell: Boolean = false,
    val isSquareShell: Boolean = false,
    val scopePeek: Float = 0f,
    val maxOrbitTraps: Int = 0,
    val ability: TankAbilitySpec = TankAbilitySpec()
) {
    val allParentIds: List<String>
        get() = buildList {
            branchParentId?.let { add(it) }
            addAll(secondaryParentIds)
        }
}

/**
 * Snapshot of a tank's complete evolution lineage computed cleanly from the DAG.
 * Used by the interactive Upgrade Tree to highlight active paths and dim unrelated branches.
 */
data class EvolutionPathInfo(
    val selectedId: String,
    val ancestorIds: Set<String>,
    val directParentIds: Set<String>,
    val directChildIds: Set<String>,
    val descendantIds: Set<String>
) {
    val allHighlightedIds: Set<String> = ancestorIds + selectedId + descendantIds

    fun contains(id: String): Boolean = id in allHighlightedIds

    fun isEdgeHighlighted(fromId: String, toId: String): Boolean =
        (fromId == selectedId && toId in directChildIds) ||
            (toId == selectedId && fromId in directParentIds) ||
            (fromId in ancestorIds && toId in ancestorIds) ||
            (fromId in descendantIds && toId in descendantIds)
}

/**
 * Directed parent -> child link in the evolution tree DAG.
 */
data class TankBranchEdge(val fromId: String, val toId: String, val isPrimary: Boolean)

/**
 * Unified single-source-of-truth tank registry combining:
 * - 53 Classic & Classic Apex tanks ([CLASSIC_TANK_DEFS])
 * - 20 Original Poly Clash tanks ([ORIGINAL_TANK_DEFS])
 * Total: 73 strictly-layered DAG tanks across Lv 1, 15, 30, 45, and 60.
 */
object TankRegistry {
    val ALL_TIERS: List<Int> = listOf(1, 15, 30, 45, 60)

    val definitions: List<TankDefinition> = CLASSIC_TANK_DEFS + ORIGINAL_TANK_DEFS

    val byId: Map<String, TankDefinition> = definitions.associateBy { it.id }

    /** Precomputed direct children map for O(1) tree traversal & Upgrade Wheel queries. */
    private val childrenByParent: Map<String, List<TankDefinition>> = buildMap {
        val buckets = mutableMapOf<String, MutableList<TankDefinition>>()
        for (def in definitions) {
            for (parentId in def.allParentIds) {
                buckets.getOrPut(parentId) { mutableListOf() }.add(def)
            }
        }
        for ((k, v) in buckets) put(k, v.distinctBy { it.id })
    }

    /** Precomputed directed branch edges for drawing connector lines in the Upgrade Tree. */
    val allEdges: List<TankBranchEdge> = buildList {
        for (def in definitions) {
            def.branchParentId?.let { if (it in byId) add(TankBranchEdge(it, def.id, isPrimary = true)) }
            for (sec in def.secondaryParentIds) {
                if (sec in byId && sec != def.branchParentId) add(TankBranchEdge(sec, def.id, isPrimary = false))
            }
        }
    }

    fun get(id: String): TankDefinition = byId[id] ?: definitions.first()

    fun getByTier(tier: Int): List<TankDefinition> = definitions.filter { it.tier == tier }

    fun getParents(id: String): List<TankDefinition> =
        get(id).allParentIds.mapNotNull { byId[it] }

    /** Returns ALL direct next-tier upgrades from [id], regardless of current player level. */
    fun getDirectChildren(id: String): List<TankDefinition> =
        childrenByParent[id].orEmpty()

    /** Recursively collects all ancestors leading up to the Lv 1 base starter. */
    fun getAncestors(id: String): Set<String> {
        val visited = mutableSetOf<String>()
        val queue = ArrayDeque<String>()
        get(id).allParentIds.forEach { if (it in byId) queue.add(it) }
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            if (visited.add(cur)) {
                byId[cur]?.allParentIds?.forEach { p -> if (p in byId && p !in visited) queue.add(p) }
            }
        }
        return visited
    }

    /** Recursively collects all future evolutions reachable from [id]. */
    fun getDescendants(id: String): Set<String> {
        val visited = mutableSetOf<String>()
        val queue = ArrayDeque<String>()
        getDirectChildren(id).forEach { queue.add(it.id) }
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            if (visited.add(cur)) {
                getDirectChildren(cur).forEach { c -> if (c.id !in visited) queue.add(c.id) }
            }
        }
        return visited
    }

    /** Computes the full highlighted path (base -> selected -> future evolutions). */
    fun getEvolutionPath(id: String): EvolutionPathInfo {
        val def = get(id)
        return EvolutionPathInfo(
            selectedId = def.id,
            ancestorIds = getAncestors(def.id),
            directParentIds = def.allParentIds.filter { it in byId }.toSet(),
            directChildIds = getDirectChildren(def.id).map { it.id }.toSet(),
            descendantIds = getDescendants(def.id)
        )
    }

    fun getNextTier(currentTier: Int): Int? = when {
        currentTier < 15 -> 15
        currentTier < 30 -> 30
        currentTier < 45 -> 45
        currentTier < 60 -> 60
        else -> null
    }

    /** Upgrade Wheel query: direct next-tier evolutions unlocked at [playerLevel]. */
    fun getAvailableUpgrades(currentId: String, playerLevel: Int): List<TankDefinition> {
        val current = get(currentId)
        val nextTier = getNextTier(current.tier) ?: return emptyList()
        if (playerLevel < nextTier) return emptyList()
        val direct = getDirectChildren(current.id).filter { it.tier == nextTier }
        return if (direct.isNotEmpty()) direct
        else definitions.filter { it.tier == nextTier && it.lineage == current.lineage }
    }
}

/**
 * Unified 73-tank enum adapter (53 classic/Apex + 20 original Poly Clash classes).
 */
enum class TankClass(val id: String) {
    // Level 1 Starter
    TANK("TANK"),

    // Level 15 — 4 Classic + 5 Original
    TWIN("TWIN"),
    SNIPER("SNIPER"),
    MACHINE_GUN("MACHINE_GUN"),
    FLANK_GUARD("FLANK_GUARD"),
    MAGNETRON("MAGNETRON"),
    PENDULUM("PENDULUM"),
    MIRAGE("MIRAGE"),
    FABRICATOR("FABRICATOR"),
    PYLON("PYLON"),

    // Level 30 — 12 Classic + 5 Original
    TRIPLE_SHOT("TRIPLE_SHOT"),
    QUAD_TANK("QUAD_TANK"),
    TWIN_FLANK("TWIN_FLANK"),
    ASSASSIN("ASSASSIN"),
    OVERSEER("OVERSEER"),
    HUNTER("HUNTER"),
    TRAPPER("TRAPPER"),
    DESTROYER("DESTROYER"),
    GUNNER("GUNNER"),
    TRI_ANGLE("TRI_ANGLE"),
    AUTO_3("AUTO_3"),
    SMASHER("SMASHER"),
    VORTEX_LOOM("VORTEX_LOOM"),
    HOURGLASS("HOURGLASS"),
    PRISM_WRAITH("PRISM_WRAITH"),
    HIVE_ARCHITECT("HIVE_ARCHITECT"),
    VECTOR_BASTION("VECTOR_BASTION"),

    // Level 45 — 30 Classic + 5 Original
    TRIPLET("TRIPLET"),
    PENTA_SHOT("PENTA_SHOT"),
    SPREAD_SHOT("SPREAD_SHOT"),
    OCTO_TANK("OCTO_TANK"),
    TRIPLE_TWIN("TRIPLE_TWIN"),
    BATTLESHIP("BATTLESHIP"),
    RANGER("RANGER"),
    STALKER("STALKER"),
    OVERLORD("OVERLORD"),
    NECROMANCER("NECROMANCER"),
    MANAGER("MANAGER"),
    FACTORY("FACTORY"),
    PREDATOR("PREDATOR"),
    STREAMLINER("STREAMLINER"),
    TRI_TRAPPER("TRI_TRAPPER"),
    GUNNER_TRAPPER("GUNNER_TRAPPER"),
    OVERTRAPPER("OVERTRAPPER"),
    MEGA_TRAPPER("MEGA_TRAPPER"),
    AUTO_TRAPPER("AUTO_TRAPPER"),
    HYBRID("HYBRID"),
    ANNIHILATOR("ANNIHILATOR"),
    SKIMMER("SKIMMER"),
    ROCKETEER("ROCKETEER"),
    AUTO_GUNNER("AUTO_GUNNER"),
    SPRAYER("SPRAYER"),
    BOOSTER("BOOSTER"),
    FIGHTER("FIGHTER"),
    AUTO_5("AUTO_5"),
    SPIKE("SPIKE"),
    LANDMINE("LANDMINE"),
    TETHER_WEAVER("TETHER_WEAVER"),
    PARADOX_ENGINE("PARADOX_ENGINE"),
    RIFT_STALKER("RIFT_STALKER"),
    FOUNDRY_SOVEREIGN("FOUNDRY_SOVEREIGN"),
    TECTONIC_RIG("TECTONIC_RIG"),

    // Level 60 Apex — 6 Classic + 5 Original
    APEX_HYDRA("APEX_HYDRA"),
    QUANTUM_OVERLORD("QUANTUM_OVERLORD"),
    CITADEL("CITADEL"),
    TITAN_CANNON("TITAN_CANNON"),
    PHANTOM_BLADE("PHANTOM_BLADE"),
    ORBITAL_CORE("ORBITAL_CORE"),
    EVENT_HORIZON("EVENT_HORIZON"),
    CHRONOS_SOVEREIGN("CHRONOS_SOVEREIGN"),
    VOID_PHANTOM("VOID_PHANTOM"),
    NEXUS_HIVE("NEXUS_HIVE"),
    ASTRAL_CITADEL("ASTRAL_CITADEL");

    val def: TankDefinition get() = TankRegistry.get(id)
    val displayName: String get() = def.name
    val tier: Int get() = def.tier
    val lineage: TankLineage get() = def.lineage
    val hullShape: HullShape get() = def.hullShape
    val branchParentId: String? get() = def.branchParentId
    val weaponType: WeaponType get() = def.weaponType
    val movementPhysics: MovementPhysicsType get() = def.movementPhysics
    val roleTag: String get() = def.roleTag
    val primarySummary: String get() = def.primarySummary
    val secondarySummary: String get() = def.secondarySummary
    val movementSummary: String get() = def.movementSummary
    val cardColor: Int get() = def.cardColor
    val accentColor: Int get() = def.accentColor
    val stats: TankStats get() = def.stats
    val fovZoom: Float get() = 1f / def.stats.fovMultiplier.coerceAtLeast(0.5f)
    val maxDrones: Int get() = def.maxDrones
    val barrels: List<BarrelDef> get() = def.barrels
    val canInvis: Boolean get() = def.canInvis
    val autoTurretCount: Int get() = def.autoTurretCount
    val hasAutoTurret: Boolean get() = def.autoTurretCount > 0
    val isHexShell: Boolean get() = def.isHexShell
    val isSpikeShell: Boolean get() = def.isSpikeShell
    val isSquareShell: Boolean get() = def.isSquareShell
    val scopePeek: Float get() = def.scopePeek
    val maxOrbitTraps: Int get() = def.maxOrbitTraps
    val ability: TankAbilitySpec get() = def.ability

    val upgrades: List<String>
        get() = TankRegistry.getAvailableUpgrades(id, 60).map { it.id }

    fun availableUpgrades(playerLevel: Int = 60): List<TankClass> =
        TankRegistry.getAvailableUpgrades(id, playerLevel).mapNotNull { findByName(it.id) }

    fun directChildren(): List<TankClass> =
        TankRegistry.getDirectChildren(id).mapNotNull { findByName(it.id) }

    fun parents(): List<TankClass> =
        TankRegistry.getParents(id).mapNotNull { findByName(it.id) }

    companion object {
        private val byName: Map<String, TankClass> by lazy {
            entries.associateBy { it.name }
        }

        fun findByName(name: String): TankClass? =
            if (name == "VECTOR_CORE") TANK else byName[name]
    }
}

enum class StatKind(val label: String, val color: Color, val colorInt: Int) {
    HEALTH_REGEN("Health Regen", Color(0xFFEEB690), 0xFFEEB690.toInt()),
    MAX_HEALTH("Max Health", Color(0xFFEC6CF0), 0xFFEC6CF0.toInt()),
    BODY_DAMAGE("Body Damage", Color(0xFF9A6CF0), 0xFF9A6CF0.toInt()),
    BULLET_SPEED("Bullet Speed", Color(0xFF6C96F0), 0xFF6C96F0.toInt()),
    BULLET_PENETRATION("Bullet Pen.", Color(0xFFF0D96C), 0xFFF0D96C.toInt()),
    BULLET_DAMAGE("Bullet Damage", Color(0xFFF06C6C), 0xFFF06C6C.toInt()),
    RELOAD("Reload", Color(0xFF98F06C), 0xFF98F06C.toInt()),
    MOVEMENT_SPEED("Move Speed", Color(0xFF6CF0EC), 0xFF6CF0EC.toInt())
}
