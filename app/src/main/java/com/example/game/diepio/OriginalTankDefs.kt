package com.example.game.diepio

/**
 * The 20 completely original Poly Clash tank definitions across Levels 15, 30, 45, and 60
 * (5 unique lineages: Gravity, Chrono, Phase, Hive, Anchor).
 * Seamlessly connected to the classic Level 1 Tank starter and classic branches via cross-links.
 */
internal val ORIGINAL_TANK_DEFS: List<TankDefinition> = listOf(
    // ══════════════════════════════════════════════════════════════════
    // LEVEL 15 — 5 ORIGINAL CORE ARCHETYPES
    // ══════════════════════════════════════════════════════════════════
    TankDefinition(
        id = "MAGNETRON",
        name = "Magnetron",
        tier = 15,
        lineage = TankLineage.GRAVITY,
        hullShape = HullShape.HORSESHOE,
        branchParentId = "TANK",
        weaponType = WeaponType.BULLET,
        movementPhysics = MovementPhysicsType.MAGNETIC_TETHER,
        roleTag = "POLARITY",
        primarySummary = "Twin coil yoke firing curved magnetic slugs.",
        secondarySummary = "Repulse Pulse knocks shots and foes back (5s CD).",
        movementSummary = "Magnetic Tether gently boosts speed toward nearby targets.",
        cardColor = 0xFFE5DCFF.toInt(),
        accentColor = 0xFF7C4DFF.toInt(),
        barrels = listOf(
            BarrelDef(angle = -8f, offsetX = -0.34f, width = 0.44f, length = 1.62f, delay = 0f, recoil = 0.5f, shape = BarrelShape.LASER),
            BarrelDef(angle = 8f, offsetX = 0.34f, width = 0.44f, length = 1.62f, delay = 0.5f, recoil = 0.5f, shape = BarrelShape.LASER)
        ),
        stats = TankStats(
            bulletDamage = 0.72f, bulletSpeed = 1.08f, bulletRange = 1.05f,
            reloadRatio = 1.15f, penetration = 1.05f, fovMultiplier = 1.08f,
            moveSpeed = 1.06f, maxHealth = 1.08f, bodyDamage = 1.05f
        ),
        ability = TankAbilitySpec(
            kind = SecondaryMechanicKind.REPULSE_PULSE,
            label = "Repulse",
            summary = "Emits a magnetic wave pushing bullets and foes away.",
            cooldownSec = 5.0f,
            effectRadiusPx = 155f
        )
    ),
    TankDefinition(
        id = "PENDULUM",
        name = "Pendulum",
        tier = 15,
        lineage = TankLineage.CHRONO,
        hullShape = HullShape.PENDULUM,
        branchParentId = "TANK",
        weaponType = WeaponType.BULLET,
        movementPhysics = MovementPhysicsType.CADENCE_GLIDE,
        roleTag = "CADENCE",
        primarySummary = "Rhythmic Tick Bolts; every 3rd shot deals 1.45x resonance.",
        secondarySummary = "Chime Field briefly slows nearby foes (6s CD).",
        movementSummary = "Cadence Glide pulses forward momentum on each firing beat.",
        cardColor = 0xFFFFF0C7.toInt(),
        accentColor = 0xFFFFB300.toInt(),
        barrels = listOf(
            BarrelDef(width = 0.54f, length = 1.90f, recoil = 0.7f, shape = BarrelShape.INVERTED_TRAP, damageMult = 1.0f),
            BarrelDef(angle = 180f, width = 0.42f, length = 1.10f, isDecorative = true, shape = BarrelShape.THRUSTER)
        ),
        stats = TankStats(
            bulletDamage = 1.02f, bulletSpeed = 1.18f, bulletRange = 1.22f,
            reloadRatio = 1.02f, penetration = 1.06f, fovMultiplier = 1.12f,
            moveSpeed = 1.05f, maxHealth = 1.0f, bodyDamage = 0.95f
        ),
        ability = TankAbilitySpec(
            kind = SecondaryMechanicKind.CHIME_FIELD,
            label = "Chime",
            summary = "Slows enemies and bullets in a golden bubble.",
            cooldownSec = 6.0f,
            effectRadiusPx = 145f,
            durationSec = 2.4f,
            spawnsTimeDilation = true,
            hasCadenceBurst = true
        )
    ),
    TankDefinition(
        id = "MIRAGE",
        name = "Mirage",
        tier = 15,
        lineage = TankLineage.PHASE,
        hullShape = HullShape.MIRAGE_DIAMOND,
        branchParentId = "TANK",
        weaponType = WeaponType.BEAM,
        movementPhysics = MovementPhysicsType.PHASE_GLIDE,
        roleTag = "SPECTRAL",
        primarySummary = "Diamond slit emitter firing piercing Phase Needles.",
        secondarySummary = "Fade Flicker grants brief cloak and speed burst (5.5s CD).",
        movementSummary = "Low-drag Phase Glide with snappy lateral strafing.",
        cardColor = 0xFFF7DCFF.toInt(),
        accentColor = 0xFFE040FB.toInt(),
        barrels = listOf(
            BarrelDef(width = 0.36f, length = 2.02f, recoil = 0.45f, shape = BarrelShape.LASER, isPiercing = true, isBeamBurst = true)
        ),
        stats = TankStats(
            bulletDamage = 0.94f, bulletSpeed = 1.42f, bulletRange = 1.28f,
            reloadRatio = 1.08f, penetration = 1.32f, fovMultiplier = 1.18f,
            moveSpeed = 1.14f, maxHealth = 0.94f, bodyDamage = 0.9f
        ),
        canInvis = true,
        ability = TankAbilitySpec(
            kind = SecondaryMechanicKind.FADE_FLICKER,
            label = "Flicker",
            summary = "Turns briefly translucent with a speed surge.",
            cooldownSec = 5.5f,
            durationSec = 1.6f
        )
    ),
    TankDefinition(
        id = "FABRICATOR",
        name = "Fabricator",
        tier = 15,
        lineage = TankLineage.CONSTRUCTOR,
        hullShape = HullShape.HEX_BAY,
        branchParentId = "TANK",
        weaponType = WeaponType.DRONE,
        movementPhysics = MovementPhysicsType.TETHER_THRUSTER,
        roleTag = "SWARM BAY",
        primarySummary = "Hex bay assembling 4 autonomous harvesting micro-drones.",
        secondarySummary = "Rally Ping snaps drones into a defensive guard ring (5s CD).",
        movementSummary = "Steady armored glide assisted by rear bay vents.",
        cardColor = 0xFFD2FCE6.toInt(),
        accentColor = 0xFF00E676.toInt(),
        barrels = listOf(
            BarrelDef(width = 0.84f, length = 1.44f, shape = BarrelShape.TRAPEZOID, weaponType = WeaponType.DRONE),
            BarrelDef(angle = 155f, width = 0.34f, length = 1.06f, isDecorative = true, shape = BarrelShape.THRUSTER),
            BarrelDef(angle = -155f, width = 0.34f, length = 1.06f, isDecorative = true, shape = BarrelShape.THRUSTER)
        ),
        stats = TankStats(
            bulletDamage = 0.8f, bulletSpeed = 1.0f, bulletRange = 1.0f,
            reloadRatio = 1.1f, penetration = 1.0f, fovMultiplier = 1.12f,
            moveSpeed = 1.04f, maxHealth = 1.14f, bodyDamage = 1.05f,
            droneSpeed = 1.16f, droneDamage = 1.05f
        ),
        maxDrones = 4,
        isHexShell = true,
        ability = TankAbilitySpec(
            kind = SecondaryMechanicKind.RALLY_PING,
            label = "Rally",
            summary = "Snaps active drones into a tight guard orbit.",
            cooldownSec = 5.0f,
            effectRadiusPx = 150f
        )
    ),
    TankDefinition(
        id = "PYLON",
        name = "Pylon",
        tier = 15,
        lineage = TankLineage.ANCHOR,
        hullShape = HullShape.TRAPEZOID_BASE,
        branchParentId = "TANK",
        weaponType = WeaponType.TRAP,
        movementPhysics = MovementPhysicsType.DIRECTIONAL_RECOIL,
        roleTag = "ANCHOR",
        primarySummary = "Twin-rail chute placing sturdy spatial anchor stakes (11s).",
        secondarySummary = "Shock Ping triggers a small blast pulse around self (5s CD).",
        movementSummary = "Sharp opposite-vector recoil kickback for snappy juking.",
        cardColor = 0xFFD0FAFF.toInt(),
        accentColor = 0xFF00E5FF.toInt(),
        barrels = listOf(
            BarrelDef(width = 0.62f, length = 1.56f, recoil = 1.65f, shape = BarrelShape.FLARED, weaponType = WeaponType.TRAP),
            BarrelDef(angle = 0f, width = 0.90f, length = 1.12f, isDecorative = true, shape = BarrelShape.RECTANGLE)
        ),
        stats = TankStats(
            bulletDamage = 1.15f, bulletSpeed = 0.92f, bulletRange = 0.72f,
            reloadRatio = 0.92f, penetration = 1.35f, fovMultiplier = 1.06f,
            moveSpeed = 1.0f, maxHealth = 1.24f, bodyDamage = 1.28f,
            trapLifeSec = 11.0f, trapHealth = 1.85f
        ),
        ability = TankAbilitySpec(
            kind = SecondaryMechanicKind.SHOCK_PING,
            label = "Ping",
            summary = "Pulses kinetic shock around nearby anchors.",
            cooldownSec = 5.0f,
            effectRadiusPx = 135f
        )
    ),

    // ══════════════════════════════════════════════════════════════════
    // LEVEL 30 — 5 ORIGINAL SPECIALIZATIONS (with classic bridges!)
    // ══════════════════════════════════════════════════════════════════
    TankDefinition(
        id = "VORTEX_LOOM",
        name = "Vortex Loom",
        tier = 30,
        lineage = TankLineage.GRAVITY,
        hullShape = HullShape.OCTAGON,
        branchParentId = "MAGNETRON",
        secondaryParentIds = listOf("TWIN"),
        weaponType = WeaponType.BULLET,
        movementPhysics = MovementPhysicsType.SLINGSHOT_DRIFT,
        roleTag = "GRAV WELL",
        primarySummary = "3 scoop vanes launching dense Gravity Orbs that pull foes inward.",
        secondarySummary = "Well Detonate collapses your active well for AoE damage (5.5s CD).",
        movementSummary = "Low-friction Slingshot Drift curving momentum around fights.",
        cardColor = 0xFFD9CCFF.toInt(),
        accentColor = 0xFF651FFF.toInt(),
        barrels = listOf(
            BarrelDef(angle = 0f, width = 0.64f, length = 1.66f, delay = 0f, recoil = 0.95f, shape = BarrelShape.FLARED, bulletSizeMult = 1.35f),
            BarrelDef(angle = 120f, width = 0.44f, length = 1.38f, delay = 0.33f, recoil = 0.45f, shape = BarrelShape.INVERTED_TRAP),
            BarrelDef(angle = -120f, width = 0.44f, length = 1.38f, delay = 0.66f, recoil = 0.45f, shape = BarrelShape.INVERTED_TRAP)
        ),
        stats = TankStats(
            bulletDamage = 1.26f, bulletSpeed = 0.95f, bulletRange = 1.25f,
            reloadRatio = 0.88f, penetration = 1.42f, fovMultiplier = 1.18f,
            moveSpeed = 1.10f, maxHealth = 1.18f, bodyDamage = 1.12f
        ),
        ability = TankAbilitySpec(
            kind = SecondaryMechanicKind.WELL_DETONATE,
            label = "Grav Well",
            summary = "Drops a suction gravity well and blasts trapped foes.",
            cooldownSec = 5.5f,
            effectRadiusPx = 185f,
            durationSec = 3.0f,
            spawnsGravityWell = true
        )
    ),
    TankDefinition(
        id = "HOURGLASS",
        name = "Hourglass",
        tier = 30,
        lineage = TankLineage.CHRONO,
        hullShape = HullShape.HOURGLASS,
        branchParentId = "PENDULUM",
        secondaryParentIds = listOf("MACHINE_GUN"),
        weaponType = WeaponType.BEAM,
        movementPhysics = MovementPhysicsType.PHASE_STEP,
        roleTag = "TIME FIELD",
        primarySummary = "Pinch-waist twin cones firing sand-gold Stasis Shards.",
        secondarySummary = "Time Bubble slows hostile projectiles & movement (5.5s CD).",
        movementSummary = "Phase Step grants crisp temporal drift on ability trigger.",
        cardColor = 0xFFFFE6A3.toInt(),
        accentColor = 0xFFFFA000.toInt(),
        barrels = listOf(
            BarrelDef(angle = 0f, width = 0.56f, length = 1.92f, delay = 0f, recoil = 0.55f, shape = BarrelShape.TRAPEZOID, isBeamBurst = true),
            BarrelDef(angle = 180f, width = 0.56f, length = 1.50f, delay = 0.5f, recoil = 0.55f, shape = BarrelShape.INVERTED_TRAP)
        ),
        stats = TankStats(
            bulletDamage = 1.10f, bulletSpeed = 1.32f, bulletRange = 1.35f,
            reloadRatio = 1.12f, penetration = 1.24f, fovMultiplier = 1.24f,
            moveSpeed = 1.09f, maxHealth = 1.10f, bodyDamage = 1.0f
        ),
        ability = TankAbilitySpec(
            kind = SecondaryMechanicKind.TIME_BUBBLE,
            label = "Time Bubble",
            summary = "Creates a circular dilation field slowing foes & shots.",
            cooldownSec = 5.5f,
            effectRadiusPx = 175f,
            durationSec = 3.2f,
            spawnsTimeDilation = true
        )
    ),
    TankDefinition(
        id = "PRISM_WRAITH",
        name = "Prism Wraith",
        tier = 30,
        lineage = TankLineage.PHASE,
        hullShape = HullShape.PRISM_TRI,
        branchParentId = "MIRAGE",
        secondaryParentIds = listOf("SNIPER"),
        weaponType = WeaponType.BEAM,
        movementPhysics = MovementPhysicsType.BLINK_STEP,
        roleTag = "REFRACT",
        primarySummary = "3 crystal edge emitters firing Refract Bolts that split on hit.",
        secondarySummary = "Ghost Veil blinks forward & cuts incoming damage by 50% (4.8s CD).",
        movementSummary = "Blink Step lets you hop cleanly across bullet curtains.",
        cardColor = 0xFFF2C9FF.toInt(),
        accentColor = 0xFFD500F9.toInt(),
        barrels = listOf(
            BarrelDef(angle = -18f, width = 0.34f, length = 1.78f, delay = 0f, recoil = 0.35f, shape = BarrelShape.LASER, isPiercing = true, isBeamBurst = true),
            BarrelDef(angle = 0f, width = 0.42f, length = 2.08f, delay = 0.33f, recoil = 0.45f, shape = BarrelShape.LASER, isPiercing = true, isBeamBurst = true),
            BarrelDef(angle = 18f, width = 0.34f, length = 1.78f, delay = 0.66f, recoil = 0.35f, shape = BarrelShape.LASER, isPiercing = true, isBeamBurst = true)
        ),
        stats = TankStats(
            bulletDamage = 0.86f, bulletSpeed = 1.50f, bulletRange = 1.32f,
            reloadRatio = 1.26f, penetration = 1.38f, fovMultiplier = 1.26f,
            moveSpeed = 1.20f, maxHealth = 1.0f, bodyDamage = 0.96f
        ),
        canInvis = true,
        ability = TankAbilitySpec(
            kind = SecondaryMechanicKind.GHOST_VEIL,
            label = "Blink Veil",
            summary = "Blinks toward aim while briefly reducing hit damage.",
            cooldownSec = 4.8f,
            durationSec = 1.8f,
            dashDistancePx = 155f,
            clusterShrapnelCount = 2
        )
    ),
    TankDefinition(
        id = "HIVE_ARCHITECT",
        name = "Hive Architect",
        tier = 30,
        lineage = TankLineage.CONSTRUCTOR,
        hullShape = HullShape.HONEYCOMB,
        branchParentId = "FABRICATOR",
        secondaryParentIds = listOf("FLANK_GUARD"),
        weaponType = WeaponType.DRONE,
        movementPhysics = MovementPhysicsType.CARRIER_HOVER,
        roleTag = "SWARM HIVE",
        primarySummary = "Twin side hangars assembling 8 interceptor swarm cells.",
        secondarySummary = "Repair Pylon drops an emerald healing beacon (6s CD).",
        movementSummary = "Heavy smooth Carrier Hover with reliable cruising speed.",
        cardColor = 0xFFB8F8D8.toInt(),
        accentColor = 0xFF00C853.toInt(),
        barrels = listOf(
            BarrelDef(angle = 40f, width = 0.72f, length = 1.48f, delay = 0f, recoil = 0.2f, shape = BarrelShape.TRAPEZOID, weaponType = WeaponType.DRONE),
            BarrelDef(angle = -40f, width = 0.72f, length = 1.48f, delay = 0.5f, recoil = 0.2f, shape = BarrelShape.TRAPEZOID, weaponType = WeaponType.DRONE),
            BarrelDef(angle = 180f, width = 0.58f, length = 1.28f, delay = 0.25f, recoil = 0.4f, shape = BarrelShape.FLARED, weaponType = WeaponType.TRAP)
        ),
        stats = TankStats(
            bulletDamage = 0.90f, bulletSpeed = 1.0f, bulletRange = 1.0f,
            reloadRatio = 1.25f, penetration = 1.1f, fovMultiplier = 1.22f,
            moveSpeed = 1.05f, maxHealth = 1.26f, bodyDamage = 1.15f,
            droneSpeed = 1.26f, droneDamage = 1.16f, trapLifeSec = 10f, trapHealth = 1.7f
        ),
        maxDrones = 8,
        ability = TankAbilitySpec(
            kind = SecondaryMechanicKind.REPAIR_PYLON,
            label = "Heal Pylon",
            summary = "Drops a beacon that restores nearby HP for 4.5s.",
            cooldownSec = 6.0f,
            effectRadiusPx = 155f,
            durationSec = 4.5f
        )
    ),
    TankDefinition(
        id = "VECTOR_BASTION",
        name = "Vector Bastion",
        tier = 30,
        lineage = TankLineage.ANCHOR,
        hullShape = HullShape.PENTAGON_SHIELD,
        branchParentId = "PYLON",
        secondaryParentIds = listOf("FLANK_GUARD"),
        weaponType = WeaponType.TRAP,
        movementPhysics = MovementPhysicsType.IMPULSE_PROPULSION,
        roleTag = "IMPULSE",
        primarySummary = "Pentagonal shield launching interlocking prism barrier anchors.",
        secondarySummary = "Kinetic Ram blasts self forward on recoil thrust (4.5s CD).",
        movementSummary = "Strong Impulse Propulsion lets you surf cannon recoil.",
        cardColor = 0xFFB8F5FF.toInt(),
        accentColor = 0xFF00B8D4.toInt(),
        barrels = listOf(
            BarrelDef(angle = -14f, width = 0.56f, length = 1.62f, delay = 0f, recoil = 1.8f, shape = BarrelShape.FLARED, weaponType = WeaponType.TRAP),
            BarrelDef(angle = 14f, width = 0.56f, length = 1.62f, delay = 0.5f, recoil = 1.8f, shape = BarrelShape.FLARED, weaponType = WeaponType.TRAP),
            BarrelDef(angle = 180f, width = 0.64f, length = 1.32f, isDecorative = true, shape = BarrelShape.THRUSTER)
        ),
        stats = TankStats(
            bulletDamage = 1.32f, bulletSpeed = 1.0f, bulletRange = 0.80f,
            reloadRatio = 1.12f, penetration = 1.65f, fovMultiplier = 1.15f,
            moveSpeed = 1.14f, maxHealth = 1.38f, bodyDamage = 1.55f,
            trapLifeSec = 13.0f, trapHealth = 2.35f
        ),
        ability = TankAbilitySpec(
            kind = SecondaryMechanicKind.KINETIC_RAM,
            label = "Impulse Ram",
            summary = "Rockets forward with knockback impact force.",
            cooldownSec = 4.5f,
            durationSec = 0.38f,
            plasmaDash = true
        )
    ),

    // ══════════════════════════════════════════════════════════════════
    // LEVEL 45 — 5 ORIGINAL MASTER CLASSES
    // ══════════════════════════════════════════════════════════════════
    TankDefinition(
        id = "TETHER_WEAVER",
        name = "Tether Weaver",
        tier = 45,
        lineage = TankLineage.GRAVITY,
        hullShape = HullShape.CALIPER,
        branchParentId = "VORTEX_LOOM",
        secondaryParentIds = listOf("QUAD_TANK"),
        weaponType = WeaponType.MISSILE,
        movementPhysics = MovementPhysicsType.GRAPPLE_SNAP,
        roleTag = "HARPOON",
        primarySummary = "Twin caliper rails launching heavy tethered gravity harpoons.",
        secondarySummary = "Polarity Flip violently flings nearby shots & foes outward (4.5s CD).",
        movementSummary = "Grapple Snap surges briskly toward your aim vector.",
        cardColor = 0xFFCDBAFF.toInt(),
        accentColor = 0xFF6200EA.toInt(),
        barrels = listOf(
            BarrelDef(angle = -10f, offsetX = -0.44f, width = 0.48f, length = 2.08f, delay = 0f, recoil = 1.1f, shape = BarrelShape.CANNON, missileKind = MissileKind.ROCKETEER),
            BarrelDef(angle = 10f, offsetX = 0.44f, width = 0.48f, length = 2.08f, delay = 0.5f, recoil = 1.1f, shape = BarrelShape.CANNON, missileKind = MissileKind.ROCKETEER),
            BarrelDef(angle = 0f, width = 0.56f, length = 1.48f, delay = 0.25f, recoil = 0.6f, shape = BarrelShape.LASER, isPiercing = true)
        ),
        stats = TankStats(
            bulletDamage = 1.48f, bulletSpeed = 1.38f, bulletRange = 1.42f,
            reloadRatio = 1.18f, penetration = 1.65f, fovMultiplier = 1.32f,
            moveSpeed = 1.18f, maxHealth = 1.28f, bodyDamage = 1.24f
        ),
        ability = TankAbilitySpec(
            kind = SecondaryMechanicKind.POLARITY_FLIP,
            label = "Polarity Flip",
            summary = "Snaps forward while blasting enemies away.",
            cooldownSec = 4.5f,
            effectRadiusPx = 195f,
            dashDistancePx = 135f,
            spawnsGravityWell = true,
            durationSec = 2.8f
        )
    ),
    TankDefinition(
        id = "PARADOX_ENGINE",
        name = "Paradox Engine",
        tier = 45,
        lineage = TankLineage.CHRONO,
        hullShape = HullShape.GEAR_TRI,
        branchParentId = "HOURGLASS",
        secondaryParentIds = listOf("HUNTER"),
        weaponType = WeaponType.BULLET,
        movementPhysics = MovementPhysicsType.CHRONO_RECOIL,
        roleTag = "ECHO VOLLEY",
        primarySummary = "3 clock-hand barrels firing rounds that duplicate as delayed Echoes.",
        secondarySummary = "Temporal Snare freezes area speed inside 200px (5.5s CD).",
        movementSummary = "Chrono Recoil slips around incoming fire and cuts knockback.",
        cardColor = 0xFFFFDC7A.toInt(),
        accentColor = 0xFFFF8F00.toInt(),
        barrels = listOf(
            BarrelDef(angle = 0f, width = 0.48f, length = 2.02f, delay = 0f, recoil = 0.5f, shape = BarrelShape.LASER, isBeamBurst = true),
            BarrelDef(angle = 120f, width = 0.44f, length = 1.66f, delay = 0.33f, recoil = 0.45f, shape = BarrelShape.RECTANGLE),
            BarrelDef(angle = -120f, width = 0.44f, length = 1.66f, delay = 0.66f, recoil = 0.45f, shape = BarrelShape.RECTANGLE)
        ),
        stats = TankStats(
            bulletDamage = 1.18f, bulletSpeed = 1.36f, bulletRange = 1.44f,
            reloadRatio = 1.32f, penetration = 1.38f, fovMultiplier = 1.34f,
            moveSpeed = 1.16f, maxHealth = 1.22f, bodyDamage = 1.10f
        ),
        autoTurretCount = 1,
        ability = TankAbilitySpec(
            kind = SecondaryMechanicKind.TEMPORAL_SNARE,
            label = "Time Snare",
            summary = "Wide dilation bubble slowing foes & hostile fire.",
            cooldownSec = 5.5f,
            effectRadiusPx = 200f,
            durationSec = 3.5f,
            spawnsTimeDilation = true,
            hasEchoVolley = true
        )
    ),
    TankDefinition(
        id = "RIFT_STALKER",
        name = "Rift Stalker",
        tier = 45,
        lineage = TankLineage.PHASE,
        hullShape = HullShape.SCYTHE_WING,
        branchParentId = "PRISM_WRAITH",
        secondaryParentIds = listOf("ASSASSIN"),
        weaponType = WeaponType.BEAM,
        movementPhysics = MovementPhysicsType.SHADOW_SURGE,
        roleTag = "INTANGIBLE",
        primarySummary = "Swept scythe wings launching piercing spectral blades.",
        secondarySummary = "Shadow Surge dashes with phased intangibility + cloak (4s CD).",
        movementSummary = "Glides cleanly through dense projectile curtains.",
        cardColor = 0xFFECAFFF.toInt(),
        accentColor = 0xFFAA00FF.toInt(),
        barrels = listOf(
            BarrelDef(angle = -12f, offsetX = -0.46f, width = 0.36f, length = 2.08f, delay = 0f, recoil = 0.35f, shape = BarrelShape.LASER, isPiercing = true, isBeamBurst = true),
            BarrelDef(angle = 12f, offsetX = 0.46f, width = 0.36f, length = 2.08f, delay = 0.5f, recoil = 0.35f, shape = BarrelShape.LASER, isPiercing = true, isBeamBurst = true),
            BarrelDef(angle = 152f, width = 0.36f, length = 1.48f, delay = 0.25f, recoil = 1.25f, shape = BarrelShape.THRUSTER),
            BarrelDef(angle = -152f, width = 0.36f, length = 1.48f, delay = 0.75f, recoil = 1.25f, shape = BarrelShape.THRUSTER)
        ),
        stats = TankStats(
            bulletDamage = 1.12f, bulletSpeed = 1.62f, bulletRange = 1.42f,
            reloadRatio = 1.38f, penetration = 1.58f, fovMultiplier = 1.36f,
            moveSpeed = 1.32f, maxHealth = 1.16f, bodyDamage = 1.45f
        ),
        canInvis = true,
        ability = TankAbilitySpec(
            kind = SecondaryMechanicKind.DECOY_PULSE,
            label = "Shadow Surge",
            summary = "High-speed phased dash granting brief intangibility.",
            cooldownSec = 4.0f,
            durationSec = 1.4f,
            plasmaDash = true,
            dashDistancePx = 180f
        )
    ),
    TankDefinition(
        id = "FOUNDRY_SOVEREIGN",
        name = "Foundry Sovereign",
        tier = 45,
        lineage = TankLineage.CONSTRUCTOR,
        hullShape = HullShape.CARRIER_CROSS,
        branchParentId = "HIVE_ARCHITECT",
        secondaryParentIds = listOf("OVERSEER"),
        weaponType = WeaponType.MINION,
        movementPhysics = MovementPhysicsType.GYRO_DRIFT,
        roleTag = "CONSTRUCTS",
        primarySummary = "Cross-deck carrier deploying 6 armed autonomous mini-constructs.",
        secondarySummary = "Overclock Pulse supercharges construct speed & fire rate (5.5s CD).",
        movementSummary = "Gyro-Stabilized Drift resists knockback while commanding fleets.",
        cardColor = 0xFF9DF5C6.toInt(),
        accentColor = 0xFF00B248.toInt(),
        barrels = listOf(
            BarrelDef(angle = 0f, width = 0.86f, length = 1.58f, delay = 0f, recoil = 0.25f, shape = BarrelShape.TRAPEZOID, weaponType = WeaponType.MINION),
            BarrelDef(angle = 90f, width = 0.62f, length = 1.36f, delay = 0.25f, recoil = 0.15f, shape = BarrelShape.TRAPEZOID, weaponType = WeaponType.DRONE),
            BarrelDef(angle = -90f, width = 0.62f, length = 1.36f, delay = 0.75f, recoil = 0.15f, shape = BarrelShape.TRAPEZOID, weaponType = WeaponType.DRONE),
            BarrelDef(angle = 180f, width = 0.64f, length = 1.34f, isDecorative = true, shape = BarrelShape.RECTANGLE)
        ),
        stats = TankStats(
            bulletDamage = 1.05f, bulletSpeed = 1.15f, bulletRange = 1.15f,
            reloadRatio = 1.32f, penetration = 1.25f, fovMultiplier = 1.34f,
            moveSpeed = 1.08f, maxHealth = 1.36f, bodyDamage = 1.22f,
            droneSpeed = 1.36f, droneDamage = 1.30f
        ),
        maxDrones = 6,
        isSquareShell = true,
        ability = TankAbilitySpec(
            kind = SecondaryMechanicKind.OVERCLOCK_PULSE,
            label = "Overclock",
            summary = "Boosts fire rate & construct speed for 3.2s.",
            cooldownSec = 5.5f,
            durationSec = 3.2f,
            effectRadiusPx = 220f
        )
    ),
    TankDefinition(
        id = "TECTONIC_RIG",
        name = "Tectonic Rig",
        tier = 45,
        lineage = TankLineage.ANCHOR,
        hullShape = HullShape.TECTONIC_DIAMOND,
        branchParentId = "VECTOR_BASTION",
        secondaryParentIds = listOf("TRAPPER"),
        weaponType = WeaponType.TRAP,
        movementPhysics = MovementPhysicsType.PISTON_DASH,
        roleTag = "SEISMIC",
        primarySummary = "Heavy pile-driver firing seismic shells splitting into 4 shards.",
        secondarySummary = "Shockwave Anchor blasts radially around self & anchors (5s CD).",
        movementSummary = "Piston Dash delivers explosive recoil momentum & high hull impact.",
        cardColor = 0xFF9CEEFF.toInt(),
        accentColor = 0xFF0091EA.toInt(),
        barrels = listOf(
            BarrelDef(angle = 0f, width = 1.12f, length = 1.90f, delay = 0f, recoil = 2.1f, shape = BarrelShape.CANNON, weaponType = WeaponType.BULLET, isClusterShell = true, damageMult = 1.75f, bulletSizeMult = 1.45f),
            BarrelDef(angle = 135f, width = 0.56f, length = 1.46f, delay = 0.5f, recoil = 0.9f, shape = BarrelShape.FLARED, weaponType = WeaponType.TRAP),
            BarrelDef(angle = -135f, width = 0.56f, length = 1.46f, delay = 0.5f, recoil = 0.9f, shape = BarrelShape.FLARED, weaponType = WeaponType.TRAP)
        ),
        stats = TankStats(
            bulletDamage = 1.72f, bulletSpeed = 1.14f, bulletRange = 1.16f,
            reloadRatio = 0.90f, penetration = 2.15f, fovMultiplier = 1.24f,
            moveSpeed = 1.14f, maxHealth = 1.56f, bodyDamage = 1.95f,
            trapLifeSec = 14.0f, trapHealth = 2.65f
        ),
        ability = TankAbilitySpec(
            kind = SecondaryMechanicKind.SHOCKWAVE_ANCHOR,
            label = "Shockwave",
            summary = "Slams forward and triggers seismic blasts.",
            cooldownSec = 5.0f,
            effectRadiusPx = 195f,
            plasmaDash = true,
            clusterShrapnelCount = 4
        )
    ),

    // ══════════════════════════════════════════════════════════════════
    // LEVEL 60 — 5 ORIGINAL APEX EVOLUTIONS (strictly Lv 45 parents)
    // ══════════════════════════════════════════════════════════════════
    TankDefinition(
        id = "EVENT_HORIZON",
        name = "Event Horizon",
        tier = 60,
        lineage = TankLineage.GRAVITY,
        hullShape = HullShape.RING_ACCRETION,
        branchParentId = "TETHER_WEAVER",
        secondaryParentIds = listOf("PARADOX_ENGINE"),
        weaponType = WeaponType.BEAM,
        movementPhysics = MovementPhysicsType.WARP_ORBIT,
        roleTag = "APEX · WELL",
        primarySummary = "Accretion ring firing dark-matter cores & 4 orbital laser pylons.",
        secondarySummary = "Singularity Collapse implodes nearby foes & pulls a black hole (4.5s CD).",
        movementSummary = "Warp Orbit glides rapidly with zero drag & micro-warp evasion.",
        cardColor = 0xFFBFA2FF.toInt(),
        accentColor = 0xFF7C4DFF.toInt(),
        barrels = (0 until 4).map { i ->
            BarrelDef(angle = i * 90f, offsetY = 0.54f, width = 0.52f, length = 1.62f, delay = i * 0.25f, recoil = 0.2f, shape = BarrelShape.LASER, weaponType = WeaponType.BEAM, isBeamBurst = true)
        },
        stats = TankStats(
            bulletDamage = 1.42f, bulletSpeed = 1.56f, bulletRange = 1.48f,
            reloadRatio = 1.52f, penetration = 1.92f, fovMultiplier = 1.52f,
            moveSpeed = 1.28f, maxHealth = 1.58f, bodyDamage = 1.48f
        ),
        ability = TankAbilitySpec(
            kind = SecondaryMechanicKind.SINGULARITY_COLLAPSE,
            label = "Singularity",
            summary = "Summons a collapsing gravity well within 220px.",
            cooldownSec = 4.5f,
            effectRadiusPx = 220f,
            durationSec = 3.6f,
            orbitalLaserSatellites = 4,
            spawnsGravityWell = true
        )
    ),
    TankDefinition(
        id = "CHRONOS_SOVEREIGN",
        name = "Chronos Sovereign",
        tier = 60,
        lineage = TankLineage.CHRONO,
        hullShape = HullShape.SUNDIAL,
        branchParentId = "PARADOX_ENGINE",
        secondaryParentIds = listOf("RIFT_STALKER"),
        weaponType = WeaponType.BEAM,
        movementPhysics = MovementPhysicsType.REWIND_BLINK,
        roleTag = "APEX · TIME",
        primarySummary = "Starburst sundial firing piercing Rift Lances + delayed Echoes.",
        secondarySummary = "Zero-Time Surge freezes hostile space & boosts fire rate (5.2s CD).",
        movementSummary = "Rewind Blink dashes sharply through time with instant turnaround.",
        cardColor = 0xFFFFD159.toInt(),
        accentColor = 0xFFFFAB00.toInt(),
        barrels = listOf(
            BarrelDef(angle = 0f, width = 0.56f, length = 2.24f, delay = 0f, recoil = 0.45f, shape = BarrelShape.LASER, isPiercing = true, isBeamBurst = true),
            BarrelDef(angle = -26f, width = 0.40f, length = 1.88f, delay = 0.25f, recoil = 0.35f, shape = BarrelShape.LASER, isBeamBurst = true),
            BarrelDef(angle = 26f, width = 0.40f, length = 1.88f, delay = 0.50f, recoil = 0.35f, shape = BarrelShape.LASER, isBeamBurst = true),
            BarrelDef(angle = 180f, width = 0.50f, length = 1.48f, delay = 0.75f, recoil = 0.9f, shape = BarrelShape.THRUSTER)
        ),
        stats = TankStats(
            bulletDamage = 1.38f, bulletSpeed = 1.72f, bulletRange = 1.62f,
            reloadRatio = 1.62f, penetration = 1.86f, fovMultiplier = 1.56f,
            moveSpeed = 1.32f, maxHealth = 1.48f, bodyDamage = 1.36f
        ),
        autoTurretCount = 1,
        ability = TankAbilitySpec(
            kind = SecondaryMechanicKind.ZERO_TIME_SURGE,
            label = "Zero-Time",
            summary = "Time dilation bubble + fire-rate overdrive for 3s.",
            cooldownSec = 5.2f,
            effectRadiusPx = 235f,
            durationSec = 3.2f,
            dashDistancePx = 140f,
            spawnsTimeDilation = true,
            hasEchoVolley = true
        )
    ),
    TankDefinition(
        id = "VOID_PHANTOM",
        name = "Void Phantom",
        tier = 60,
        lineage = TankLineage.PHASE,
        hullShape = HullShape.ECLIPSE_HALO,
        branchParentId = "RIFT_STALKER",
        secondaryParentIds = listOf("FOUNDRY_SOVEREIGN"),
        weaponType = WeaponType.BEAM,
        movementPhysics = MovementPhysicsType.ASTRAL_DRIFT,
        roleTag = "APEX · PHASE",
        primarySummary = "Eclipse halo launching 4 phase-shifted spectral bolts.",
        secondarySummary = "Dimensional Slip blinks forward in full intangibility (3.5s CD).",
        movementSummary = "Astral Drift offers ultra-snappy zero-lag omnidirectional speed.",
        cardColor = 0xFFE599FF.toInt(),
        accentColor = 0xFFE040FB.toInt(),
        barrels = listOf(
            BarrelDef(angle = -14f, offsetX = -0.44f, width = 0.42f, length = 2.18f, delay = 0f, recoil = 0.3f, shape = BarrelShape.LASER, isPiercing = true, isBeamBurst = true),
            BarrelDef(angle = 14f, offsetX = 0.44f, width = 0.42f, length = 2.18f, delay = 0.25f, recoil = 0.3f, shape = BarrelShape.LASER, isPiercing = true, isBeamBurst = true),
            BarrelDef(angle = -38f, width = 0.32f, length = 1.72f, delay = 0.50f, recoil = 0.2f, shape = BarrelShape.LASER, isPiercing = true),
            BarrelDef(angle = 38f, width = 0.32f, length = 1.72f, delay = 0.75f, recoil = 0.2f, shape = BarrelShape.LASER, isPiercing = true)
        ),
        stats = TankStats(
            bulletDamage = 1.24f, bulletSpeed = 1.82f, bulletRange = 1.56f,
            reloadRatio = 1.58f, penetration = 1.90f, fovMultiplier = 1.54f,
            moveSpeed = 1.48f, maxHealth = 1.42f, bodyDamage = 2.25f
        ),
        canInvis = true,
        isSpikeShell = true,
        ability = TankAbilitySpec(
            kind = SecondaryMechanicKind.DIMENSIONAL_SLIP,
            label = "Void Slip",
            summary = "Phased blink dash with high-speed plasma impact.",
            cooldownSec = 3.5f,
            durationSec = 1.8f,
            dashDistancePx = 220f,
            plasmaDash = true
        )
    ),
    TankDefinition(
        id = "NEXUS_HIVE",
        name = "Nexus Hive",
        tier = 60,
        lineage = TankLineage.CONSTRUCTOR,
        hullShape = HullShape.CITADEL_RING,
        branchParentId = "FOUNDRY_SOVEREIGN",
        secondaryParentIds = listOf("TECTONIC_RIG"),
        weaponType = WeaponType.DRONE,
        movementPhysics = MovementPhysicsType.ANCHORED_LEVITATION,
        roleTag = "APEX · HIVE",
        primarySummary = "Citadel carrier commanding 12 phase-linked swarm constructs.",
        secondarySummary = "Hive Convergence teleports all drones onto target + heals (4.8s CD).",
        movementSummary = "Anchored Levitation combines smooth hover & strong knockback resist.",
        cardColor = 0xFF80F2B6.toInt(),
        accentColor = 0xFF00E676.toInt(),
        barrels = listOf(
            BarrelDef(angle = 35f, width = 0.76f, length = 1.54f, delay = 0f, recoil = 0.2f, shape = BarrelShape.TRAPEZOID, weaponType = WeaponType.DRONE),
            BarrelDef(angle = -35f, width = 0.76f, length = 1.54f, delay = 0.25f, recoil = 0.2f, shape = BarrelShape.TRAPEZOID, weaponType = WeaponType.DRONE),
            BarrelDef(angle = 145f, width = 0.76f, length = 1.54f, delay = 0.50f, recoil = 0.2f, shape = BarrelShape.TRAPEZOID, weaponType = WeaponType.MINION),
            BarrelDef(angle = -145f, width = 0.76f, length = 1.54f, delay = 0.75f, recoil = 0.2f, shape = BarrelShape.TRAPEZOID, weaponType = WeaponType.MINION)
        ),
        stats = TankStats(
            bulletDamage = 1.26f, bulletSpeed = 1.22f, bulletRange = 1.22f,
            reloadRatio = 1.55f, penetration = 1.48f, fovMultiplier = 1.48f,
            moveSpeed = 1.18f, maxHealth = 1.72f, bodyDamage = 1.42f,
            droneSpeed = 1.52f, droneDamage = 1.48f
        ),
        maxDrones = 12,
        isHexShell = true,
        ability = TankAbilitySpec(
            kind = SecondaryMechanicKind.HIVE_CONVERGENCE,
            label = "Hive Blink",
            summary = "Blinks all 12 drones to aim + overclock surge.",
            cooldownSec = 4.8f,
            durationSec = 3.0f,
            phaseBlinkDrones = true,
            effectRadiusPx = 220f
        )
    ),
    TankDefinition(
        id = "ASTRAL_CITADEL",
        name = "Astral Citadel",
        tier = 60,
        lineage = TankLineage.ANCHOR,
        hullShape = HullShape.OCTA_FORTRESS,
        branchParentId = "TECTONIC_RIG",
        secondaryParentIds = listOf("TETHER_WEAVER"),
        weaponType = WeaponType.TRAP,
        movementPhysics = MovementPhysicsType.RECOIL_VECTORED,
        roleTag = "APEX · FORT",
        primarySummary = "Octagonal fortress firing splitting prism shells & 8 electric anchors.",
        secondarySummary = "Domain Fortress unleashes electrified 185px shock ring + blast (5.2s CD).",
        movementSummary = "Recoil Vectored Glide boosts speed when firing heavy anchors.",
        cardColor = 0xFF80EEFF.toInt(),
        accentColor = 0xFF00E5FF.toInt(),
        barrels = listOf(
            BarrelDef(angle = 0f, width = 1.16f, length = 1.98f, delay = 0f, recoil = 2.0f, shape = BarrelShape.CANNON, weaponType = WeaponType.BULLET, isClusterShell = true, damageMult = 1.85f, bulletSizeMult = 1.48f),
            BarrelDef(angle = 120f, width = 0.66f, length = 1.58f, delay = 0.33f, recoil = 0.5f, shape = BarrelShape.FLARED, weaponType = WeaponType.TRAP),
            BarrelDef(angle = -120f, width = 0.66f, length = 1.58f, delay = 0.66f, recoil = 0.5f, shape = BarrelShape.FLARED, weaponType = WeaponType.TRAP)
        ),
        stats = TankStats(
            bulletDamage = 1.86f, bulletSpeed = 1.24f, bulletRange = 1.28f,
            reloadRatio = 1.15f, penetration = 2.45f, fovMultiplier = 1.44f,
            moveSpeed = 1.18f, maxHealth = 2.05f, bodyDamage = 2.15f,
            trapLifeSec = 16.0f, trapHealth = 3.2f
        ),
        isHexShell = true,
        maxOrbitTraps = 8,
        ability = TankAbilitySpec(
            kind = SecondaryMechanicKind.DOMAIN_FORTRESS,
            label = "Fortress Shock",
            summary = "Electrifies orbiting anchors and blasts foes within 185px.",
            cooldownSec = 5.2f,
            effectRadiusPx = 185f,
            electricTrapShockRangePx = 185f,
            clusterShrapnelCount = 6
        )
    )
)
