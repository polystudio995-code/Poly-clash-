package com.example.game.diepio

/**
 * The 53 classic Poly Clash (diep.io-style) tank definitions across Levels 1, 15, 30, 45, and 60 Apex.
 * All 20 original Poly Clash classes live in [ORIGINAL_TANK_DEFS] and merge seamlessly into this tree.
 */
internal val CLASSIC_TANK_DEFS: List<TankDefinition> = listOf(
    // ══════════════════════════════════════════════════════════════════
    // LEVEL 1 — STARTER (1 TANK)
    // ══════════════════════════════════════════════════════════════════
    TankDefinition(
        id = "TANK",
        name = "Tank",
        tier = 1,
        lineage = TankLineage.STARTER,
        hullShape = HullShape.CIRCLE,
        branchParentId = null,
        weaponType = WeaponType.BULLET,
        movementPhysics = MovementPhysicsType.STANDARD,
        roleTag = "STARTER",
        primarySummary = "Balanced kinetic cannon baseline.",
        secondarySummary = "Branches into 9 Core & Lineage archetypes at Level 15.",
        movementSummary = "Clean omnidirectional baseline glide.",
        cardColor = 0xFFD9F4FC.toInt(),
        accentColor = 0xFF00B2E1.toInt(),
        barrels = listOf(BarrelDef(width = 0.72f, length = 1.72f)),
        stats = TankStats()
    ),

    // ══════════════════════════════════════════════════════════════════
    // LEVEL 15 — 4 CLASSIC CORE CLASSES
    // ══════════════════════════════════════════════════════════════════
    TankDefinition(
        id = "TWIN", name = "Twin", tier = 15, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "TANK",
        weaponType = WeaponType.BULLET, movementPhysics = MovementPhysicsType.STANDARD,
        roleTag = "DUAL FIRE",
        primarySummary = "2 parallel front barrels with alternating rapid fire.",
        secondarySummary = "Unlocks Triple Shot, Quad, Twin Flank, and Vortex Loom.",
        movementSummary = "Balanced frontline strafe.",
        cardColor = 0xFFBAE8FF.toInt(), accentColor = 0xFF00B2E1.toInt(),
        barrels = listOf(
            BarrelDef(offsetX = -0.34f, width = 0.56f, length = 1.70f, delay = 0f),
            BarrelDef(offsetX = 0.34f, width = 0.56f, length = 1.70f, delay = 0.5f)
        ),
        stats = TankStats(bulletDamage = 0.65f, bulletRange = 0.95f, reloadRatio = 1.0f)
    ),
    TankDefinition(
        id = "SNIPER", name = "Sniper", tier = 15, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "TANK",
        weaponType = WeaponType.BULLET, movementPhysics = MovementPhysicsType.STANDARD,
        roleTag = "LONGSHOT",
        primarySummary = "Extended barrel with high bullet speed, damage & FOV.",
        secondarySummary = "Unlocks Assassin, Overseer, Hunter, Trapper & Prism Wraith.",
        movementSummary = "Precision positioning glide.",
        cardColor = 0xFFD4ECFF.toInt(), accentColor = 0xFF2196F3.toInt(),
        barrels = listOf(BarrelDef(width = 0.62f, length = 2.08f, recoil = 1.1f)),
        stats = TankStats(bulletDamage = 1.25f, bulletSpeed = 1.50f, bulletRange = 1.50f, fovMultiplier = 1.25f, reloadRatio = 0.70f, spreadDeg = 0.8f)
    ),
    TankDefinition(
        id = "MACHINE_GUN", name = "Machine Gun", tier = 15, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "TANK",
        weaponType = WeaponType.BULLET, movementPhysics = MovementPhysicsType.STANDARD,
        roleTag = "RAPID",
        primarySummary = "Flared barrel spraying high-rate suppressing fire.",
        secondarySummary = "Unlocks Destroyer, Gunner & Hourglass.",
        movementSummary = "Slight recoil boost while firing.",
        cardColor = 0xFFFFE5B8.toInt(), accentColor = 0xFFFF9800.toInt(),
        barrels = listOf(BarrelDef(width = 0.70f, length = 1.66f, shape = BarrelShape.FLARED, spreadDeg = 14f)),
        stats = TankStats(bulletDamage = 0.60f, bulletRange = 0.85f, reloadRatio = 2.0f, spreadDeg = 14f)
    ),
    TankDefinition(
        id = "FLANK_GUARD", name = "Flank Guard", tier = 15, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "TANK",
        weaponType = WeaponType.BULLET, movementPhysics = MovementPhysicsType.DIRECTIONAL_RECOIL,
        roleTag = "360° GUARD",
        primarySummary = "1 front + 1 rear barrel covering both flanks.",
        secondarySummary = "Unlocks Quad, Twin Flank, Tri-Angle, Auto 3, Hive & Bastion.",
        movementSummary = "Zero-recoil balanced thrust.",
        cardColor = 0xFFD9F7E4.toInt(), accentColor = 0xFF26A69A.toInt(),
        barrels = listOf(
            BarrelDef(angle = 0f, width = 0.68f, length = 1.68f, recoil = 0.4f),
            BarrelDef(angle = 180f, width = 0.68f, length = 1.46f, recoil = 0.4f)
        ),
        stats = TankStats(bulletDamage = 1.0f, reloadRatio = 1.0f)
    ),

    // ══════════════════════════════════════════════════════════════════
    // LEVEL 30 — 12 CLASSIC SPECIALIZATIONS
    // ══════════════════════════════════════════════════════════════════
    TankDefinition(
        id = "TRIPLE_SHOT", name = "Triple Shot", tier = 30, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "TWIN",
        weaponType = WeaponType.BULLET, movementPhysics = MovementPhysicsType.STANDARD,
        roleTag = "SPREAD", primarySummary = "3-way fan covering wide corridors.",
        secondarySummary = "Unlocks Triplet, Penta Shot & Spread Shot.",
        movementSummary = "Steady spread suppression glide.",
        cardColor = 0xFFAEE2FF.toInt(), accentColor = 0xFF00B2E1.toInt(),
        barrels = listOf(
            BarrelDef(angle = -35f, width = 0.56f, length = 1.62f),
            BarrelDef(angle = 0f, width = 0.56f, length = 1.68f),
            BarrelDef(angle = 35f, width = 0.56f, length = 1.62f)
        ),
        stats = TankStats(bulletDamage = 0.70f, reloadRatio = 0.90f, fovMultiplier = 1.06f)
    ),
    TankDefinition(
        id = "QUAD_TANK", name = "Quad Tank", tier = 30, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "TWIN",
        secondaryParentIds = listOf("FLANK_GUARD", "MAGNETRON"),
        weaponType = WeaponType.BULLET, movementPhysics = MovementPhysicsType.GYRO_DRIFT,
        roleTag = "4-WAY", primarySummary = "Cross-pattern 4-directional cannon defense.",
        secondarySummary = "Unlocks Octo Tank & Tether Weaver.",
        movementSummary = "Stable 360° drift.",
        cardColor = 0xFFC2EEFF.toInt(), accentColor = 0xFF00ACC1.toInt(),
        barrels = (0 until 4).map { BarrelDef(angle = it * 90f, width = 0.60f, length = 1.62f, recoil = 0.1f) },
        stats = TankStats(bulletDamage = 0.85f, reloadRatio = 0.85f, fovMultiplier = 1.08f)
    ),
    TankDefinition(
        id = "TWIN_FLANK", name = "Twin Flank", tier = 30, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "TWIN",
        secondaryParentIds = listOf("FLANK_GUARD"),
        weaponType = WeaponType.BULLET, movementPhysics = MovementPhysicsType.GYRO_DRIFT,
        roleTag = "DUAL FLANK", primarySummary = "2 front + 2 rear parallel barrels.",
        secondarySummary = "Unlocks Triple Twin & Battleship.",
        movementSummary = "Recoil-canceling hover.",
        cardColor = 0xFFB8EAFA.toInt(), accentColor = 0xFF0097A7.toInt(),
        barrels = listOf(
            BarrelDef(offsetX = -0.34f, angle = 0f, width = 0.52f, length = 1.66f, delay = 0f),
            BarrelDef(offsetX = 0.34f, angle = 0f, width = 0.52f, length = 1.66f, delay = 0.5f),
            BarrelDef(offsetX = -0.34f, angle = 180f, width = 0.52f, length = 1.66f, delay = 0f),
            BarrelDef(offsetX = 0.34f, angle = 180f, width = 0.52f, length = 1.66f, delay = 0.5f)
        ),
        stats = TankStats(bulletDamage = 0.65f, reloadRatio = 0.95f, fovMultiplier = 1.08f)
    ),
    TankDefinition(
        id = "ASSASSIN", name = "Assassin", tier = 30, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "SNIPER",
        secondaryParentIds = listOf("MIRAGE"),
        weaponType = WeaponType.BULLET, movementPhysics = MovementPhysicsType.STANDARD,
        roleTag = "PRECISION", primarySummary = "Long sniper cannon with massive FOV & bullet velocity.",
        secondarySummary = "Unlocks Ranger, Stalker & Rift Stalker.",
        movementSummary = "Stealthy flanking stride.",
        cardColor = 0xFFBFDFFF.toInt(), accentColor = 0xFF1E88E5.toInt(),
        barrels = listOf(BarrelDef(width = 0.58f, length = 2.38f, recoil = 1.2f)),
        stats = TankStats(bulletDamage = 1.40f, bulletSpeed = 1.80f, bulletRange = 1.80f, fovMultiplier = 1.45f, reloadRatio = 0.66f, spreadDeg = 0.5f)
    ),
    TankDefinition(
        id = "OVERSEER", name = "Overseer", tier = 30, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "SNIPER",
        secondaryParentIds = listOf("FABRICATOR"),
        weaponType = WeaponType.DRONE, movementPhysics = MovementPhysicsType.CARRIER_HOVER,
        roleTag = "8 DRONES", primarySummary = "2 drone spawners controlling 8 autonomous hunter drones.",
        secondarySummary = "Unlocks Overlord, Necromancer, Manager, Factory, Battleship & Foundry.",
        movementSummary = "Smooth drone-commander hover.",
        cardColor = 0xFFCCF5DE.toInt(), accentColor = 0xFF43A047.toInt(),
        barrels = listOf(
            BarrelDef(angle = 90f, width = 0.78f, length = 1.46f, shape = BarrelShape.TRAPEZOID, weaponType = WeaponType.DRONE),
            BarrelDef(angle = -90f, width = 0.78f, length = 1.46f, shape = BarrelShape.TRAPEZOID, weaponType = WeaponType.DRONE)
        ),
        stats = TankStats(fovMultiplier = 1.22f, droneSpeed = 1.20f, droneDamage = 1.10f, reloadRatio = 0.85f),
        maxDrones = 8
    ),
    TankDefinition(
        id = "HUNTER", name = "Hunter", tier = 30, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "SNIPER",
        secondaryParentIds = listOf("PENDULUM"),
        weaponType = WeaponType.BULLET, movementPhysics = MovementPhysicsType.STANDARD,
        roleTag = "BURST", primarySummary = "Fires 2 staggered shots (fast small + heavy slug).",
        secondarySummary = "Unlocks Predator, Streamliner & Paradox Engine.",
        movementSummary = "Precision strafe.",
        cardColor = 0xFFCADBFF.toInt(), accentColor = 0xFF3949AB.toInt(),
        barrels = listOf(
            BarrelDef(width = 0.68f, length = 2.12f, delay = 0f, damageMult = 0.8f, speedMult = 1.12f, bulletSizeMult = 0.85f),
            BarrelDef(width = 0.82f, length = 1.66f, delay = 0.22f, damageMult = 1.15f, speedMult = 0.96f, bulletSizeMult = 1.18f)
        ),
        stats = TankStats(bulletDamage = 1.0f, bulletSpeed = 1.38f, bulletRange = 1.40f, fovMultiplier = 1.25f, reloadRatio = 0.78f)
    ),
    TankDefinition(
        id = "TRAPPER", name = "Trapper", tier = 30, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "SNIPER",
        secondaryParentIds = listOf("PYLON"),
        weaponType = WeaponType.TRAP, movementPhysics = MovementPhysicsType.STANDARD,
        roleTag = "TRAPS", primarySummary = "Lays sturdy polygon defensive traps (12s).",
        secondarySummary = "Unlocks Tri-Trapper, Gunner/Over/Mega/Auto Trapper & Tectonic Rig.",
        movementSummary = "Defensive area control.",
        cardColor = 0xFFC7F2F5.toInt(), accentColor = 0xFF00ACC1.toInt(),
        barrels = listOf(BarrelDef(width = 0.66f, length = 1.54f, shape = BarrelShape.FLARED, weaponType = WeaponType.TRAP)),
        stats = TankStats(bulletRange = 0.60f, trapLifeSec = 12.0f, trapHealth = 2.0f, fovMultiplier = 1.12f)
    ),
    TankDefinition(
        id = "DESTROYER", name = "Destroyer", tier = 30, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "MACHINE_GUN",
        weaponType = WeaponType.BULLET, movementPhysics = MovementPhysicsType.DIRECTIONAL_RECOIL,
        roleTag = "CANNON", primarySummary = "Massive slow shell with devastating damage & recoil.",
        secondarySummary = "Unlocks Hybrid, Annihilator, Skimmer & Rocketeer.",
        movementSummary = "Heavy cannon recoil boost.",
        cardColor = 0xFFFFD4C2.toInt(), accentColor = 0xFFF4511E.toInt(),
        barrels = listOf(BarrelDef(width = 1.18f, length = 1.72f, recoil = 2.2f, shape = BarrelShape.CANNON, bulletSizeMult = 1.65f)),
        stats = TankStats(bulletDamage = 3.5f, penetration = 3.0f, reloadRatio = 0.35f, bulletRange = 1.2f, bulletSpeed = 0.90f, fovMultiplier = 1.10f)
    ),
    TankDefinition(
        id = "GUNNER", name = "Gunner", tier = 30, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "MACHINE_GUN",
        weaponType = WeaponType.BULLET, movementPhysics = MovementPhysicsType.STANDARD,
        roleTag = "MICRO-FIRE", primarySummary = "4 rapid micro-barrels shredding weak projectiles.",
        secondarySummary = "Unlocks Auto Gunner & Sprayer.",
        movementSummary = "Agile suppression strafe.",
        cardColor = 0xFFFFEAB5.toInt(), accentColor = 0xFFFFB300.toInt(),
        barrels = listOf(
            BarrelDef(offsetX = -0.56f, width = 0.28f, length = 1.48f, delay = 0f, shape = BarrelShape.MICRO),
            BarrelDef(offsetX = 0.56f, width = 0.28f, length = 1.48f, delay = 0.25f, shape = BarrelShape.MICRO),
            BarrelDef(offsetX = -0.24f, width = 0.28f, length = 1.72f, delay = 0.5f, shape = BarrelShape.MICRO),
            BarrelDef(offsetX = 0.24f, width = 0.28f, length = 1.72f, delay = 0.75f, shape = BarrelShape.MICRO)
        ),
        stats = TankStats(bulletDamage = 0.40f, bulletSpeed = 1.10f, reloadRatio = 2.5f)
    ),
    TankDefinition(
        id = "TRI_ANGLE", name = "Tri-Angle", tier = 30, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "FLANK_GUARD",
        weaponType = WeaponType.BULLET, movementPhysics = MovementPhysicsType.IMPULSE_PROPULSION,
        roleTag = "SPEEDSTER", primarySummary = "1 front gun + 2 angled rear thrusters for blazing speed.",
        secondarySummary = "Unlocks Booster & Fighter.",
        movementSummary = "High-momentum thruster boosting.",
        cardColor = 0xFFE3F5B8.toInt(), accentColor = 0xFF7CB342.toInt(),
        barrels = listOf(
            BarrelDef(angle = 0f, width = 0.68f, length = 1.66f, recoil = 0.5f),
            BarrelDef(angle = 150f, width = 0.60f, length = 1.48f, recoil = 1.4f, shape = BarrelShape.THRUSTER),
            BarrelDef(angle = -150f, width = 0.60f, length = 1.48f, recoil = 1.4f, shape = BarrelShape.THRUSTER)
        ),
        stats = TankStats(moveSpeed = 1.35f, reloadRatio = 1.15f, bulletDamage = 0.85f, fovMultiplier = 1.08f)
    ),
    TankDefinition(
        id = "AUTO_3", name = "Auto 3", tier = 30, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "FLANK_GUARD",
        weaponType = WeaponType.BULLET, movementPhysics = MovementPhysicsType.STANDARD,
        roleTag = "AI TURRETS", primarySummary = "3 independent auto-aimed turrets scanning all around.",
        secondarySummary = "Unlocks Auto 5.",
        movementSummary = "Hands-free 360° skirmishing.",
        cardColor = 0xFFD9E6EB.toInt(), accentColor = 0xFF607D8B.toInt(),
        barrels = listOf(BarrelDef(angle = 0f, width = 0.52f, length = 1.40f)),
        stats = TankStats(fovMultiplier = 1.15f, bulletDamage = 0.78f, reloadRatio = 1.25f),
        autoTurretCount = 3
    ),
    TankDefinition(
        id = "SMASHER", name = "Smasher", tier = 30, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.HEX_BAY, branchParentId = "TANK",
        secondaryParentIds = listOf("FLANK_GUARD"),
        weaponType = WeaponType.MELEE, movementPhysics = MovementPhysicsType.IMPULSE_PROPULSION,
        roleTag = "RAMMER", primarySummary = "Hexagonal armored body built purely for high-speed ramming.",
        secondarySummary = "Unlocks Spike & Landmine.",
        movementSummary = "Fast armored collision charge.",
        cardColor = 0xFFE2E2E2.toInt(), accentColor = 0xFF546E7A.toInt(),
        barrels = emptyList(),
        stats = TankStats(maxHealth = 1.40f, bodyDamage = 1.80f, moveSpeed = 1.15f, fovMultiplier = 1.08f),
        isHexShell = true
    ),

    // ══════════════════════════════════════════════════════════════════
    // LEVEL 45 — 30 CLASSIC MASTER CLASSES
    // ══════════════════════════════════════════════════════════════════
    TankDefinition(
        id = "TRIPLET", name = "Triplet", tier = 45, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "TRIPLE_SHOT",
        weaponType = WeaponType.BULLET, movementPhysics = MovementPhysicsType.STANDARD,
        roleTag = "TRIPLE DPS", primarySummary = "3 tight parallel high-DPS barrels.",
        secondarySummary = "Evolves into Apex Hydra (Lv 60).",
        movementSummary = "Focused lane pressure.",
        cardColor = 0xFF9CD8FF.toInt(), accentColor = 0xFF00B2E1.toInt(),
        barrels = listOf(
            BarrelDef(offsetX = -0.38f, width = 0.48f, length = 1.62f, delay = 0.5f),
            BarrelDef(offsetX = 0.38f, width = 0.48f, length = 1.62f, delay = 0.5f),
            BarrelDef(offsetX = 0f, width = 0.48f, length = 1.84f, delay = 0f)
        ),
        stats = TankStats(bulletDamage = 0.72f, reloadRatio = 1.25f, fovMultiplier = 1.12f)
    ),
    TankDefinition(
        id = "PENTA_SHOT", name = "Penta Shot", tier = 45, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "TRIPLE_SHOT",
        weaponType = WeaponType.BULLET, movementPhysics = MovementPhysicsType.DIRECTIONAL_RECOIL,
        roleTag = "5-WAY FAN", primarySummary = "5-barrel sweeping fan dominating open fights.",
        secondarySummary = "Evolves into Apex Hydra (Lv 60).",
        movementSummary = "High backward recoil surfing.",
        cardColor = 0xFF9CD8FF.toInt(), accentColor = 0xFF0288D1.toInt(),
        barrels = listOf(
            BarrelDef(angle = -45f, width = 0.48f, length = 1.50f, delay = 0.4f),
            BarrelDef(angle = 45f, width = 0.48f, length = 1.50f, delay = 0.4f),
            BarrelDef(angle = -22f, width = 0.48f, length = 1.72f, delay = 0.2f),
            BarrelDef(angle = 22f, width = 0.48f, length = 1.72f, delay = 0.2f),
            BarrelDef(angle = 0f, width = 0.48f, length = 1.94f, delay = 0f)
        ),
        stats = TankStats(bulletDamage = 0.72f, reloadRatio = 1.20f, fovMultiplier = 1.15f)
    ),
    TankDefinition(
        id = "SPREAD_SHOT", name = "Spread Shot", tier = 45, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "TRIPLE_SHOT",
        weaponType = WeaponType.BULLET, movementPhysics = MovementPhysicsType.STANDARD,
        roleTag = "11-ARC", primarySummary = "11-barrel sweeping arc clearing entire screens.",
        secondarySummary = "Evolves into Apex Hydra (Lv 60).",
        movementSummary = "Wide suppression drift.",
        cardColor = 0xFFA4DBFF.toInt(), accentColor = 0xFF039BE5.toInt(),
        barrels = buildList {
            for (k in 5 downTo 1) {
                add(BarrelDef(angle = -k * 15f, width = 0.28f, length = 1.82f - k * 0.11f, delay = k * 0.08f, damageMult = 0.65f))
                add(BarrelDef(angle = k * 15f, width = 0.28f, length = 1.82f - k * 0.11f, delay = k * 0.08f, damageMult = 0.65f))
            }
            add(BarrelDef(angle = 0f, width = 0.56f, length = 1.90f, delay = 0f))
        },
        stats = TankStats(bulletDamage = 0.68f, reloadRatio = 1.15f, fovMultiplier = 1.14f)
    ),
    TankDefinition(
        id = "OCTO_TANK", name = "Octo Tank", tier = 45, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "QUAD_TANK",
        weaponType = WeaponType.BULLET, movementPhysics = MovementPhysicsType.GYRO_DRIFT,
        roleTag = "8-WAY RING", primarySummary = "8-directional bullet storm dominating mid-arena.",
        secondarySummary = "Evolves into Orbital Core (Lv 60).",
        movementSummary = "Zero-recoil steady hover.",
        cardColor = 0xFFAAE8F5.toInt(), accentColor = 0xFF00ACC1.toInt(),
        barrels = (0 until 8).map { BarrelDef(angle = it * 45f, width = 0.52f, length = 1.62f, recoil = 0.05f, delay = if (it % 2 == 0) 0f else 0.5f) },
        stats = TankStats(bulletDamage = 0.78f, reloadRatio = 1.10f, fovMultiplier = 1.16f)
    ),
    TankDefinition(
        id = "TRIPLE_TWIN", name = "Triple Twin", tier = 45, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "TWIN_FLANK",
        weaponType = WeaponType.BULLET, movementPhysics = MovementPhysicsType.GYRO_DRIFT,
        roleTag = "6-BARREL", primarySummary = "3 twin-barrel pairs angled 120° apart.",
        secondarySummary = "Evolves into Orbital Core (Lv 60).",
        movementSummary = "Balanced omni-turret drift.",
        cardColor = 0xFFA4E4F2.toInt(), accentColor = 0xFF0097A7.toInt(),
        barrels = listOf(0f, 120f, 240f).flatMap { a ->
            listOf(
                BarrelDef(angle = a, offsetX = -0.30f, width = 0.46f, length = 1.62f, delay = 0f, recoil = 0.1f),
                BarrelDef(angle = a, offsetX = 0.30f, width = 0.46f, length = 1.62f, delay = 0.5f, recoil = 0.1f)
            )
        },
        stats = TankStats(bulletDamage = 0.70f, reloadRatio = 1.10f, fovMultiplier = 1.15f)
    ),
    TankDefinition(
        id = "BATTLESHIP", name = "Battleship", tier = 45, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "TWIN_FLANK",
        secondaryParentIds = listOf("OVERSEER"),
        weaponType = WeaponType.DRONE, movementPhysics = MovementPhysicsType.CARRIER_HOVER,
        roleTag = "SWARM", primarySummary = "Continuous miniature hunter-drone swarms.",
        secondarySummary = "Evolves into Quantum Overlord (Lv 60).",
        movementSummary = "Smooth flanking cruiser.",
        cardColor = 0xFFB8F0DB.toInt(), accentColor = 0xFF00897B.toInt(),
        barrels = listOf(
            BarrelDef(angle = 90f, offsetX = -0.28f, width = 0.46f, length = 1.44f, shape = BarrelShape.TRAPEZOID, weaponType = WeaponType.DRONE),
            BarrelDef(angle = 90f, offsetX = 0.28f, width = 0.46f, length = 1.44f, delay = 0.5f, shape = BarrelShape.TRAPEZOID, weaponType = WeaponType.DRONE),
            BarrelDef(angle = -90f, offsetX = -0.28f, width = 0.46f, length = 1.44f, shape = BarrelShape.TRAPEZOID, weaponType = WeaponType.DRONE),
            BarrelDef(angle = -90f, offsetX = 0.28f, width = 0.46f, length = 1.44f, delay = 0.5f, shape = BarrelShape.TRAPEZOID, weaponType = WeaponType.DRONE)
        ),
        stats = TankStats(fovMultiplier = 1.25f, droneSpeed = 1.38f, droneDamage = 0.65f, reloadRatio = 1.85f),
        maxDrones = 12
    ),
    TankDefinition(
        id = "RANGER", name = "Ranger", tier = 45, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "ASSASSIN",
        weaponType = WeaponType.BULLET, movementPhysics = MovementPhysicsType.STANDARD,
        roleTag = "MAX FOV", primarySummary = "Longest vision & bullet reach of classic tanks.",
        secondarySummary = "Evolves into Orbital Core (Lv 60).",
        movementSummary = "Overwatch kite glide.",
        cardColor = 0xFFB5D6FF.toInt(), accentColor = 0xFF1565C0.toInt(),
        barrels = listOf(
            BarrelDef(width = 0.58f, length = 2.58f, recoil = 1.25f),
            BarrelDef(width = 0.78f, length = 1.36f, shape = BarrelShape.INVERTED_TRAP, isDecorative = true)
        ),
        stats = TankStats(bulletDamage = 1.48f, bulletSpeed = 1.95f, bulletRange = 2.0f, fovMultiplier = 1.65f, reloadRatio = 0.68f, spreadDeg = 0.3f)
    ),
    TankDefinition(
        id = "STALKER", name = "Stalker", tier = 45, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "ASSASSIN",
        weaponType = WeaponType.BULLET, movementPhysics = MovementPhysicsType.PHASE_GLIDE,
        roleTag = "STEALTH", primarySummary = "Turns invisible when stationary for deadly ambushes.",
        secondarySummary = "Evolves into Phantom Blade (Lv 60).",
        movementSummary = "Silent ambush repositioning.",
        cardColor = 0xFFC5CCFF.toInt(), accentColor = 0xFF5E35B1.toInt(),
        barrels = listOf(BarrelDef(width = 0.66f, length = 2.38f, shape = BarrelShape.INVERTED_TRAP, recoil = 1.15f)),
        stats = TankStats(bulletDamage = 1.45f, bulletSpeed = 1.85f, bulletRange = 1.85f, fovMultiplier = 1.48f, reloadRatio = 0.68f),
        canInvis = true
    ),
    TankDefinition(
        id = "OVERLORD", name = "Overlord", tier = 45, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "OVERSEER",
        weaponType = WeaponType.DRONE, movementPhysics = MovementPhysicsType.CARRIER_HOVER,
        roleTag = "APEX DRONE", primarySummary = "4 drone spawners replenishing 8 deadly drones rapidly.",
        secondarySummary = "Evolves into Quantum Overlord (Lv 60).",
        movementSummary = "Agile duel commander.",
        cardColor = 0xFFB0F2CE.toInt(), accentColor = 0xFF2E7D32.toInt(),
        barrels = (0 until 4).map { BarrelDef(angle = it * 90f, width = 0.78f, length = 1.46f, shape = BarrelShape.TRAPEZOID, weaponType = WeaponType.DRONE) },
        stats = TankStats(fovMultiplier = 1.28f, droneSpeed = 1.32f, droneDamage = 1.28f, reloadRatio = 1.35f),
        maxDrones = 8
    ),
    TankDefinition(
        id = "NECROMANCER", name = "Necromancer", tier = 45, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "OVERSEER",
        weaponType = WeaponType.DRONE, movementPhysics = MovementPhysicsType.CARRIER_HOVER,
        roleTag = "24 SQUARES", primarySummary = "Converts crushed shapes into up to 24 square drones.",
        secondarySummary = "Evolves into Quantum Overlord (Lv 60).",
        movementSummary = "Square-armada hover.",
        cardColor = 0xFFFFEEAD.toInt(), accentColor = 0xFFF9A825.toInt(),
        barrels = listOf(
            BarrelDef(angle = 90f, width = 0.84f, length = 1.40f, shape = BarrelShape.TRAPEZOID, isDecorative = true),
            BarrelDef(angle = -90f, width = 0.84f, length = 1.40f, shape = BarrelShape.TRAPEZOID, isDecorative = true)
        ),
        stats = TankStats(fovMultiplier = 1.30f, droneSpeed = 1.25f, droneDamage = 1.25f),
        maxDrones = 24, isSquareShell = true
    ),
    TankDefinition(
        id = "MANAGER", name = "Manager", tier = 45, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "OVERSEER",
        weaponType = WeaponType.DRONE, movementPhysics = MovementPhysicsType.PHASE_GLIDE,
        roleTag = "CLOAK DRONE", primarySummary = "Stealth drone spawner ambushing with invisible traps.",
        secondarySummary = "Evolves into Quantum Overlord (Lv 60).",
        movementSummary = "Silent flanker.",
        cardColor = 0xFFC2EBDB.toInt(), accentColor = 0xFF388E3C.toInt(),
        barrels = listOf(BarrelDef(width = 0.80f, length = 1.50f, shape = BarrelShape.TRAPEZOID, weaponType = WeaponType.DRONE)),
        stats = TankStats(fovMultiplier = 1.28f, droneSpeed = 1.30f, droneDamage = 1.22f, reloadRatio = 1.15f),
        maxDrones = 8, canInvis = true
    ),
    TankDefinition(
        id = "FACTORY", name = "Factory", tier = 45, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "OVERSEER",
        weaponType = WeaponType.MINION, movementPhysics = MovementPhysicsType.GYRO_DRIFT,
        roleTag = "6 MINIONS", primarySummary = "Spawns 6 AI mini-tanks that fire real bullets.",
        secondarySummary = "Evolves into Quantum Overlord (Lv 60).",
        movementSummary = "Fortified command hover.",
        cardColor = 0xFFAEE8C8.toInt(), accentColor = 0xFF00A152.toInt(),
        barrels = listOf(BarrelDef(width = 0.90f, length = 1.54f, shape = BarrelShape.TRAPEZOID, weaponType = WeaponType.MINION)),
        stats = TankStats(fovMultiplier = 1.30f, droneSpeed = 1.32f, droneDamage = 1.22f, reloadRatio = 1.05f),
        maxDrones = 6, isSquareShell = true
    ),
    TankDefinition(
        id = "PREDATOR", name = "Predator", tier = 45, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "HUNTER",
        weaponType = WeaponType.BULLET, movementPhysics = MovementPhysicsType.STANDARD,
        roleTag = "3-STACK", primarySummary = "3-bullet stacked volley with long camera zoom.",
        secondarySummary = "Evolves into Orbital Core (Lv 60).",
        movementSummary = "Long-range hunter stride.",
        cardColor = 0xFFBCCBFF.toInt(), accentColor = 0xFF303F9F.toInt(),
        barrels = listOf(
            BarrelDef(width = 0.62f, length = 2.28f, delay = 0f, damageMult = 0.85f, speedMult = 1.15f, bulletSizeMult = 0.85f),
            BarrelDef(width = 0.78f, length = 1.94f, delay = 0.16f, damageMult = 1.0f, bulletSizeMult = 1.05f),
            BarrelDef(width = 0.94f, length = 1.62f, delay = 0.32f, damageMult = 1.2f, bulletSizeMult = 1.22f)
        ),
        stats = TankStats(bulletSpeed = 1.55f, bulletRange = 1.65f, fovMultiplier = 1.48f, reloadRatio = 0.82f),
        scopePeek = 240f
    ),
    TankDefinition(
        id = "STREAMLINER", name = "Streamliner", tier = 45, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "HUNTER",
        weaponType = WeaponType.BULLET, movementPhysics = MovementPhysicsType.STANDARD,
        roleTag = "5-MICRO", primarySummary = "5 stacked rapid barrels firing a steady laser-like stream.",
        secondarySummary = "Evolves into Orbital Core (Lv 60).",
        movementSummary = "Precise continuous tracking.",
        cardColor = 0xFFBCE2FF.toInt(), accentColor = 0xFF1976D2.toInt(),
        barrels = (0 until 5).map { i -> BarrelDef(width = 0.42f, length = 2.18f - i * 0.14f, delay = i * 0.2f, shape = BarrelShape.MICRO) },
        stats = TankStats(bulletDamage = 0.48f, bulletSpeed = 1.45f, bulletRange = 1.45f, fovMultiplier = 1.32f, reloadRatio = 2.6f)
    ),
    TankDefinition(
        id = "TRI_TRAPPER", name = "Tri-Trapper", tier = 45, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "TRAPPER",
        weaponType = WeaponType.TRAP, movementPhysics = MovementPhysicsType.GYRO_DRIFT,
        roleTag = "FORTRESS", primarySummary = "3-way trap ring erecting impenetrable bases.",
        secondarySummary = "Evolves into Citadel (Lv 60).",
        movementSummary = "Anchored bunker hold.",
        cardColor = 0xFFB0EDF2.toInt(), accentColor = 0xFF00838F.toInt(),
        barrels = (0 until 3).map { BarrelDef(angle = it * 120f, width = 0.64f, length = 1.56f, shape = BarrelShape.FLARED, weaponType = WeaponType.TRAP) },
        stats = TankStats(trapLifeSec = 14f, trapHealth = 2.3f, reloadRatio = 1.15f, fovMultiplier = 1.18f)
    ),
    TankDefinition(
        id = "GUNNER_TRAPPER", name = "Gunner Trapper", tier = 45, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "TRAPPER",
        weaponType = WeaponType.TRAP, movementPhysics = MovementPhysicsType.DIRECTIONAL_RECOIL,
        roleTag = "HYBRID TRAP", primarySummary = "2 rapid front guns + rear trap defense.",
        secondarySummary = "Evolves into Citadel (Lv 60).",
        movementSummary = "Kite-and-trap retreat.",
        cardColor = 0xFFC2ECE8.toInt(), accentColor = 0xFF009688.toInt(),
        barrels = listOf(
            BarrelDef(offsetX = -0.34f, angle = 0f, width = 0.34f, length = 1.72f, delay = 0f, shape = BarrelShape.MICRO, weaponType = WeaponType.BULLET),
            BarrelDef(offsetX = 0.34f, angle = 0f, width = 0.34f, length = 1.72f, delay = 0.5f, shape = BarrelShape.MICRO, weaponType = WeaponType.BULLET),
            BarrelDef(angle = 180f, width = 0.66f, length = 1.54f, shape = BarrelShape.FLARED, weaponType = WeaponType.TRAP)
        ),
        stats = TankStats(trapLifeSec = 13f, trapHealth = 2.1f, reloadRatio = 1.35f, fovMultiplier = 1.24f)
    ),
    TankDefinition(
        id = "OVERTRAPPER", name = "Overtrapper", tier = 45, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "TRAPPER",
        weaponType = WeaponType.TRAP, movementPhysics = MovementPhysicsType.CARRIER_HOVER,
        roleTag = "TRAP+DRONE", primarySummary = "Polygon traps paired with 2 autonomous guard drones.",
        secondarySummary = "Evolves into Citadel (Lv 60).",
        movementSummary = "Protected siege hover.",
        cardColor = 0xFFB8EBD9.toInt(), accentColor = 0xFF26A69A.toInt(),
        barrels = listOf(
            BarrelDef(angle = 0f, width = 0.68f, length = 1.58f, shape = BarrelShape.FLARED, weaponType = WeaponType.TRAP),
            BarrelDef(angle = 120f, width = 0.66f, length = 1.38f, shape = BarrelShape.TRAPEZOID, weaponType = WeaponType.DRONE),
            BarrelDef(angle = -120f, width = 0.66f, length = 1.38f, shape = BarrelShape.TRAPEZOID, weaponType = WeaponType.DRONE)
        ),
        stats = TankStats(trapLifeSec = 13f, trapHealth = 2.1f, fovMultiplier = 1.18f),
        maxDrones = 2
    ),
    TankDefinition(
        id = "MEGA_TRAPPER", name = "Mega Trapper", tier = 45, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "TRAPPER",
        weaponType = WeaponType.TRAP, movementPhysics = MovementPhysicsType.DIRECTIONAL_RECOIL,
        roleTag = "MEGA TRAP", primarySummary = "Massive high-HP traps stopping heavy shells cold.",
        secondarySummary = "Evolves into Citadel (Lv 60).",
        movementSummary = "Heavy shield-wall pacing.",
        cardColor = 0xFFA4E0E5.toInt(), accentColor = 0xFF006064.toInt(),
        barrels = listOf(BarrelDef(width = 1.02f, length = 1.68f, recoil = 1.35f, shape = BarrelShape.FLARED, weaponType = WeaponType.TRAP, bulletSizeMult = 1.55f, damageMult = 2.2f)),
        stats = TankStats(trapLifeSec = 16f, trapHealth = 3.2f, bulletDamage = 1.65f, reloadRatio = 0.65f, fovMultiplier = 1.18f)
    ),
    TankDefinition(
        id = "AUTO_TRAPPER", name = "Auto Trapper", tier = 45, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "TRAPPER",
        weaponType = WeaponType.TRAP, movementPhysics = MovementPhysicsType.STANDARD,
        roleTag = "TURRET TRAP", primarySummary = "Trap defense topped with an AI tracking turret.",
        secondarySummary = "Evolves into Citadel (Lv 60).",
        movementSummary = "Hands-free fortress hold.",
        cardColor = 0xFFBDE8EC.toInt(), accentColor = 0xFF455A64.toInt(),
        barrels = listOf(BarrelDef(width = 0.66f, length = 1.56f, shape = BarrelShape.FLARED, weaponType = WeaponType.TRAP)),
        stats = TankStats(trapLifeSec = 13f, trapHealth = 2.2f, fovMultiplier = 1.22f),
        autoTurretCount = 1
    ),
    TankDefinition(
        id = "HYBRID", name = "Hybrid", tier = 45, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "DESTROYER",
        weaponType = WeaponType.BULLET, movementPhysics = MovementPhysicsType.DIRECTIONAL_RECOIL,
        roleTag = "CANNON+DRONE", primarySummary = "Destroyer cannon plus 2 autonomous guard drones.",
        secondarySummary = "Evolves into Titan Cannon (Lv 60).",
        movementSummary = "Recoil-boost ambush strikes.",
        cardColor = 0xFFFFC8B8.toInt(), accentColor = 0xFFE64A19.toInt(),
        barrels = listOf(
            BarrelDef(angle = 0f, width = 1.18f, length = 1.76f, recoil = 2.2f, shape = BarrelShape.CANNON, bulletSizeMult = 1.65f),
            BarrelDef(angle = 180f, width = 0.72f, length = 1.38f, shape = BarrelShape.TRAPEZOID, weaponType = WeaponType.DRONE)
        ),
        stats = TankStats(bulletDamage = 3.5f, penetration = 3.0f, reloadRatio = 0.36f, fovMultiplier = 1.16f),
        maxDrones = 2
    ),
    TankDefinition(
        id = "ANNIHILATOR", name = "Annihilator", tier = 45, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "DESTROYER",
        weaponType = WeaponType.BULLET, movementPhysics = MovementPhysicsType.PISTON_DASH,
        roleTag = "MAX BORE", primarySummary = "Largest cannon & recoil — 4.5x one-shot shell.",
        secondarySummary = "Evolves into Titan Cannon (Lv 60).",
        movementSummary = "Explosive recoil propulsion.",
        cardColor = 0xFFFFBCB0.toInt(), accentColor = 0xFFD84315.toInt(),
        barrels = listOf(BarrelDef(width = 1.48f, length = 1.80f, recoil = 2.8f, shape = BarrelShape.CANNON, bulletSizeMult = 2.0f)),
        stats = TankStats(bulletDamage = 4.5f, penetration = 3.5f, reloadRatio = 0.35f, bulletRange = 1.25f, fovMultiplier = 1.16f)
    ),
    TankDefinition(
        id = "SKIMMER", name = "Skimmer", tier = 45, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "DESTROYER",
        weaponType = WeaponType.MISSILE, movementPhysics = MovementPhysicsType.DIRECTIONAL_RECOIL,
        roleTag = "SPIN SHELL", primarySummary = "Launches spinning missile shells spraying side bullets.",
        secondarySummary = "Evolves into Titan Cannon (Lv 60).",
        movementSummary = "Heavy missile recoil.",
        cardColor = 0xFFFFCEB0.toInt(), accentColor = 0xFFEF6C00.toInt(),
        barrels = listOf(BarrelDef(width = 1.16f, length = 1.80f, recoil = 1.8f, shape = BarrelShape.CANNON, missileKind = MissileKind.SKIMMER)),
        stats = TankStats(bulletDamage = 2.6f, penetration = 2.5f, reloadRatio = 0.48f, fovMultiplier = 1.18f)
    ),
    TankDefinition(
        id = "ROCKETEER", name = "Rocketeer", tier = 45, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "DESTROYER",
        weaponType = WeaponType.MISSILE, movementPhysics = MovementPhysicsType.DIRECTIONAL_RECOIL,
        roleTag = "THRUST MISSILE", primarySummary = "Accelerating rear-thruster missiles chasing targets.",
        secondarySummary = "Evolves into Titan Cannon (Lv 60).",
        movementSummary = "Recoil-launch pacing.",
        cardColor = 0xFFFFC7A0.toInt(), accentColor = 0xFFFB8C00.toInt(),
        barrels = listOf(BarrelDef(width = 1.12f, length = 1.82f, recoil = 1.7f, shape = BarrelShape.CANNON, missileKind = MissileKind.ROCKETEER)),
        stats = TankStats(bulletDamage = 2.8f, penetration = 2.4f, reloadRatio = 0.45f, fovMultiplier = 1.22f)
    ),
    TankDefinition(
        id = "AUTO_GUNNER", name = "Auto Gunner", tier = 45, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "GUNNER",
        weaponType = WeaponType.BULLET, movementPhysics = MovementPhysicsType.STANDARD,
        roleTag = "GUN+TURRET", primarySummary = "4 rapid micro-barrels plus AI roof turret.",
        secondarySummary = "Evolves into Orbital Core (Lv 60).",
        movementSummary = "Agile strafing skirmisher.",
        cardColor = 0xFFFFE4A0.toInt(), accentColor = 0xFFFBC02D.toInt(),
        barrels = listOf(
            BarrelDef(offsetX = -0.56f, width = 0.28f, length = 1.48f, delay = 0f, shape = BarrelShape.MICRO),
            BarrelDef(offsetX = 0.56f, width = 0.28f, length = 1.48f, delay = 0.25f, shape = BarrelShape.MICRO),
            BarrelDef(offsetX = -0.24f, width = 0.28f, length = 1.72f, delay = 0.5f, shape = BarrelShape.MICRO),
            BarrelDef(offsetX = 0.24f, width = 0.28f, length = 1.72f, delay = 0.75f, shape = BarrelShape.MICRO)
        ),
        stats = TankStats(bulletDamage = 0.42f, bulletSpeed = 1.18f, reloadRatio = 2.6f, fovMultiplier = 1.20f),
        autoTurretCount = 1
    ),
    TankDefinition(
        id = "SPRAYER", name = "Sprayer", tier = 45, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "GUNNER",
        weaponType = WeaponType.BULLET, movementPhysics = MovementPhysicsType.STANDARD,
        roleTag = "CHAOS STREAM", primarySummary = "Dense alternating chaotic wall of bullets.",
        secondarySummary = "Evolves into Titan Cannon (Lv 60).",
        movementSummary = "Aggressive forward push.",
        cardColor = 0xFFFFD8A0.toInt(), accentColor = 0xFFF57C00.toInt(),
        barrels = listOf(
            BarrelDef(width = 0.42f, length = 1.98f, delay = 0f, shape = BarrelShape.MICRO, spreadDeg = 10f),
            BarrelDef(width = 0.76f, length = 1.66f, delay = 0.5f, shape = BarrelShape.FLARED, spreadDeg = 18f)
        ),
        stats = TankStats(bulletDamage = 0.58f, reloadRatio = 2.7f, spreadDeg = 16f, fovMultiplier = 1.12f)
    ),
    TankDefinition(
        id = "BOOSTER", name = "Booster", tier = 45, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "TRI_ANGLE",
        weaponType = WeaponType.BULLET, movementPhysics = MovementPhysicsType.IMPULSE_PROPULSION,
        roleTag = "MAX SPEED", primarySummary = "4 rear thrusters pushing top speed to 1.55x.",
        secondarySummary = "Evolves into Phantom Blade (Lv 60).",
        movementSummary = "Fastest sustained classic thruster.",
        cardColor = 0xFFD9F2A8.toInt(), accentColor = 0xFF689F38.toInt(),
        barrels = listOf(
            BarrelDef(angle = 0f, width = 0.66f, length = 1.68f, recoil = 0.4f),
            BarrelDef(angle = 135f, width = 0.50f, length = 1.44f, recoil = 1.6f, shape = BarrelShape.THRUSTER),
            BarrelDef(angle = -135f, width = 0.50f, length = 1.44f, recoil = 1.6f, shape = BarrelShape.THRUSTER),
            BarrelDef(angle = 158f, width = 0.50f, length = 1.56f, recoil = 1.7f, shape = BarrelShape.THRUSTER),
            BarrelDef(angle = -158f, width = 0.50f, length = 1.56f, recoil = 1.7f, shape = BarrelShape.THRUSTER)
        ),
        stats = TankStats(moveSpeed = 1.55f, reloadRatio = 1.25f, bodyDamage = 1.25f, fovMultiplier = 1.14f)
    ),
    TankDefinition(
        id = "FIGHTER", name = "Fighter", tier = 45, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "TRI_ANGLE",
        weaponType = WeaponType.BULLET, movementPhysics = MovementPhysicsType.IMPULSE_PROPULSION,
        roleTag = "SIDE RACER", primarySummary = "High-speed racer with lethal side cannons.",
        secondarySummary = "Evolves into Phantom Blade (Lv 60).",
        movementSummary = "Agile strafing dogfighter.",
        cardColor = 0xFFD2F0A0.toInt(), accentColor = 0xFF558B2F.toInt(),
        barrels = listOf(
            BarrelDef(angle = 0f, width = 0.66f, length = 1.72f, recoil = 0.4f),
            BarrelDef(angle = 90f, width = 0.56f, length = 1.54f, recoil = 0.1f, delay = 0.25f),
            BarrelDef(angle = -90f, width = 0.56f, length = 1.54f, recoil = 0.1f, delay = 0.25f),
            BarrelDef(angle = 150f, width = 0.56f, length = 1.48f, recoil = 1.5f, shape = BarrelShape.THRUSTER),
            BarrelDef(angle = -150f, width = 0.56f, length = 1.48f, recoil = 1.5f, shape = BarrelShape.THRUSTER)
        ),
        stats = TankStats(moveSpeed = 1.42f, reloadRatio = 1.25f, bulletDamage = 0.90f, fovMultiplier = 1.16f)
    ),
    TankDefinition(
        id = "AUTO_5", name = "Auto 5", tier = 45, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CIRCLE, branchParentId = "AUTO_3",
        weaponType = WeaponType.BULLET, movementPhysics = MovementPhysicsType.GYRO_DRIFT,
        roleTag = "5 TURRETS", primarySummary = "5 independent AI turrets engaging from every angle.",
        secondarySummary = "Evolves into Orbital Core (Lv 60).",
        movementSummary = "Autonomous 360° skirmisher.",
        cardColor = 0xFFCFDDE3.toInt(), accentColor = 0xFF546E7A.toInt(),
        barrels = listOf(BarrelDef(angle = 0f, width = 0.52f, length = 1.40f)),
        stats = TankStats(fovMultiplier = 1.28f, bulletDamage = 0.85f, reloadRatio = 1.38f),
        autoTurretCount = 5
    ),
    TankDefinition(
        id = "SPIKE", name = "Spike", tier = 45, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.OCTA_FORTRESS, branchParentId = "SMASHER",
        weaponType = WeaponType.MELEE, movementPhysics = MovementPhysicsType.IMPULSE_PROPULSION,
        roleTag = "SAW RAM", primarySummary = "Razor-spiked hull dealing crushing 2.3x body damage.",
        secondarySummary = "Evolves into Phantom Blade (Lv 60).",
        movementSummary = "Relentless collision chase.",
        cardColor = 0xFFD0D5DA.toInt(), accentColor = 0xFF37474F.toInt(),
        barrels = emptyList(),
        stats = TankStats(maxHealth = 1.55f, bodyDamage = 2.30f, moveSpeed = 1.22f, fovMultiplier = 1.12f),
        isSpikeShell = true
    ),
    TankDefinition(
        id = "LANDMINE", name = "Landmine", tier = 45, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.HEX_BAY, branchParentId = "SMASHER",
        weaponType = WeaponType.MELEE, movementPhysics = MovementPhysicsType.PHASE_GLIDE,
        roleTag = "CLOAK RAM", primarySummary = "Invisible armored rammer ambushing unwary foes.",
        secondarySummary = "Evolves into Phantom Blade (Lv 60).",
        movementSummary = "Silent trapper rammer.",
        cardColor = 0xFFD4D8DC.toInt(), accentColor = 0xFF455A64.toInt(),
        barrels = emptyList(),
        stats = TankStats(maxHealth = 1.60f, bodyDamage = 2.15f, moveSpeed = 1.18f, fovMultiplier = 1.12f),
        isHexShell = true, canInvis = true
    ),

    // ══════════════════════════════════════════════════════════════════
    // LEVEL 60 — 6 CLASSIC APEX EVOLUTIONS
    // ══════════════════════════════════════════════════════════════════
    TankDefinition(
        id = "APEX_HYDRA", name = "Apex Hydra", tier = 60, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.OCTAGON, branchParentId = "TRIPLET",
        secondaryParentIds = listOf("PENTA_SHOT", "SPREAD_SHOT"),
        weaponType = WeaponType.BULLET, movementPhysics = MovementPhysicsType.STANDARD,
        roleTag = "APEX · HYDRA", primarySummary = "5-barrel rhythmic energy cannon firing piercing bolts.",
        secondarySummary = "Overclock Burst boosts fire rate (5s CD).",
        movementSummary = "Heavy apex assault stride.",
        cardColor = 0xFF9EE0FF.toInt(), accentColor = 0xFF00B0FF.toInt(),
        barrels = listOf(-32f, -16f, 0f, 16f, 32f).mapIndexed { i, a ->
            BarrelDef(angle = a, width = 0.44f, length = 2.02f - kotlin.math.abs(a) * 0.01f, delay = i * 0.2f, shape = BarrelShape.LASER, isPiercing = true)
        },
        stats = TankStats(bulletDamage = 1.10f, bulletRange = 1.35f, reloadRatio = 1.40f, fovMultiplier = 1.38f, maxHealth = 1.35f),
        ability = TankAbilitySpec(kind = SecondaryMechanicKind.OVERCLOCK_PULSE, label = "Overdrive", summary = "Boosts Hydra fire rate briefly.", cooldownSec = 5.0f, durationSec = 2.6f)
    ),
    TankDefinition(
        id = "QUANTUM_OVERLORD", name = "Quantum Overlord", tier = 60, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.CITADEL_RING, branchParentId = "OVERLORD",
        secondaryParentIds = listOf("FACTORY", "NECROMANCER", "MANAGER", "BATTLESHIP"),
        weaponType = WeaponType.DRONE, movementPhysics = MovementPhysicsType.ANCHORED_LEVITATION,
        roleTag = "APEX · BLINK", primarySummary = "Controls 10 phase-shifting drones teleporting on ability.",
        secondarySummary = "Quantum Blink warps all 10 drones to cursor (5s CD).",
        movementSummary = "Precision drone hover.",
        cardColor = 0xFF9EF5C8.toInt(), accentColor = 0xFF00C853.toInt(),
        barrels = (0 until 4).map { BarrelDef(angle = it * 90f, width = 0.80f, length = 1.54f, shape = BarrelShape.TRAPEZOID, weaponType = WeaponType.DRONE) },
        stats = TankStats(droneSpeed = 1.42f, droneDamage = 1.38f, reloadRatio = 1.45f, fovMultiplier = 1.42f, maxHealth = 1.40f),
        maxDrones = 10,
        ability = TankAbilitySpec(kind = SecondaryMechanicKind.HIVE_CONVERGENCE, label = "Phase Blink", summary = "Teleports drones toward your aim.", cooldownSec = 5.0f, phaseBlinkDrones = true, durationSec = 2.2f)
    ),
    TankDefinition(
        id = "CITADEL", name = "Citadel", tier = 60, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.OCTA_FORTRESS, branchParentId = "MEGA_TRAPPER",
        secondaryParentIds = listOf("TRI_TRAPPER", "OVERTRAPPER", "AUTO_TRAPPER", "GUNNER_TRAPPER"),
        weaponType = WeaponType.TRAP, movementPhysics = MovementPhysicsType.GYRO_DRIFT,
        roleTag = "APEX · SHOCK", primarySummary = "Orbiting ring of electrified traps zapping foes (180px).",
        secondarySummary = "Domain Shock electrifies surrounding anchors (5.2s CD).",
        movementSummary = "Immovable bastion hover.",
        cardColor = 0xFF90EEF5.toInt(), accentColor = 0xFF00BCD4.toInt(),
        barrels = (0 until 3).map { BarrelDef(angle = it * 120f, width = 0.72f, length = 1.62f, shape = BarrelShape.FLARED, weaponType = WeaponType.TRAP) },
        stats = TankStats(trapHealth = 3.0f, trapLifeSec = 16f, maxHealth = 1.75f, fovMultiplier = 1.38f),
        maxOrbitTraps = 8,
        ability = TankAbilitySpec(kind = SecondaryMechanicKind.DOMAIN_FORTRESS, label = "Shock Ring", summary = "Zaps enemies inside 180px.", cooldownSec = 5.2f, effectRadiusPx = 180f, electricTrapShockRangePx = 180f)
    ),
    TankDefinition(
        id = "TITAN_CANNON", name = "Titan Cannon", tier = 60, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.TECTONIC_DIAMOND, branchParentId = "ANNIHILATOR",
        secondaryParentIds = listOf("SKIMMER", "HYBRID", "ROCKETEER", "SPRAYER"),
        weaponType = WeaponType.BULLET, movementPhysics = MovementPhysicsType.PISTON_DASH,
        roleTag = "APEX · CLUSTER", primarySummary = "Colossal 5.0x cluster shell splitting into 6 shrapnel rounds.",
        secondarySummary = "Shockwave blast slams nearby targets back (5s CD).",
        movementSummary = "Extreme recoil boost.",
        cardColor = 0xFFFFBFA0.toInt(), accentColor = 0xFFFF5722.toInt(),
        barrels = listOf(BarrelDef(width = 1.54f, length = 1.98f, recoil = 3.0f, shape = BarrelShape.CANNON, bulletSizeMult = 2.1f, isClusterShell = true)),
        stats = TankStats(bulletDamage = 5.0f, penetration = 3.8f, reloadRatio = 0.36f, fovMultiplier = 1.35f, maxHealth = 1.60f),
        ability = TankAbilitySpec(kind = SecondaryMechanicKind.SHOCKWAVE_ANCHOR, label = "Titan Slam", summary = "Launches a shockwave cluster blast.", cooldownSec = 5.0f, effectRadiusPx = 185f, clusterShrapnelCount = 6, plasmaDash = true)
    ),
    TankDefinition(
        id = "PHANTOM_BLADE", name = "Phantom Blade", tier = 60, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.SCYTHE_WING, branchParentId = "SPIKE",
        secondaryParentIds = listOf("LANDMINE", "BOOSTER", "FIGHTER", "STALKER"),
        weaponType = WeaponType.MELEE, movementPhysics = MovementPhysicsType.SHADOW_SURGE,
        roleTag = "APEX · DASH", primarySummary = "Cloaked high-speed rammer with devastating 2.8x body damage.",
        secondarySummary = "Plasma Dash slices invisibly through enemies (4s CD).",
        movementSummary = "Supersonic stealth glide.",
        cardColor = 0xFFD9C7FF.toInt(), accentColor = 0xFF7E57C2.toInt(),
        barrels = emptyList(),
        stats = TankStats(bodyDamage = 2.80f, maxHealth = 1.70f, moveSpeed = 1.48f, fovMultiplier = 1.32f),
        canInvis = true, isSpikeShell = true,
        ability = TankAbilitySpec(kind = SecondaryMechanicKind.DECOY_PULSE, label = "Plasma Dash", summary = "Short-range cloaked plasma dash.", cooldownSec = 4.0f, durationSec = 1.2f, dashDistancePx = 200f, plasmaDash = true)
    ),
    TankDefinition(
        id = "ORBITAL_CORE", name = "Orbital Core", tier = 60, lineage = TankLineage.CLASSIC,
        hullShape = HullShape.RING_ACCRETION, branchParentId = "AUTO_5",
        secondaryParentIds = listOf("OCTO_TANK", "AUTO_GUNNER", "TRIPLE_TWIN", "RANGER", "PREDATOR", "STREAMLINER"),
        weaponType = WeaponType.BEAM, movementPhysics = MovementPhysicsType.WARP_ORBIT,
        roleTag = "APEX · BEAM", primarySummary = "4 orbiting laser-turret satellites firing continuous beams.",
        secondarySummary = "Overclock Surge accelerates satellite fire (5.2s CD).",
        movementSummary = "Orbiting zero-drag hover.",
        cardColor = 0xFFB8F2FF.toInt(), accentColor = 0xFF00E5FF.toInt(),
        barrels = (0 until 4).map { BarrelDef(angle = it * 90f, width = 0.44f, length = 1.56f, shape = BarrelShape.LASER, weaponType = WeaponType.BEAM, isBeamBurst = true) },
        stats = TankStats(bulletDamage = 1.25f, reloadRatio = 1.45f, fovMultiplier = 1.50f, maxHealth = 1.45f),
        ability = TankAbilitySpec(kind = SecondaryMechanicKind.OVERCLOCK_PULSE, label = "Laser Surge", summary = "Overclocks orbital satellite beams.", cooldownSec = 5.2f, durationSec = 2.8f, orbitalLaserSatellites = 4)
    )
)
