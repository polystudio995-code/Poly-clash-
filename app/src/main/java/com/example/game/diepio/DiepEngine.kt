package com.example.game.diepio

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.example.game.audio.SoundEngine
import com.example.game.multiplayer.LocalSyncSnapshot
import com.example.game.multiplayer.MultiplayerRoom
import com.example.game.multiplayer.RoomPlayer
import com.example.game.security.AntiCheatMonitor
import com.example.game.security.LocalThreatEvent
import com.example.game.session.BotArchetype
import com.example.game.session.BotBehavior
import com.example.game.session.OfflineSandboxConfig
import com.example.game.session.SessionSnapshot
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Authentic horizontal diep.io tank battle simulation & Canvas 2D vector renderer.
 * Modes: FFA, 2/3/4 Teams, Maze, Domination, Tag (shrinking arena + team conversion), CTF, Sandbox.
 * Includes: 27 tanks, traps, drones, auto-turrets, invisibility, drone repel, scope peek,
 * Base Drones, Fallen Booster boss, Arena Closers, and auto-max stat queuing.
 */
class DiepEngine(
    private val sound: SoundEngine,
    private val onHudUpdate: (DiepHudSnapshot) -> Unit,
    private val onPlayerDied: (score: Int, level: Int, kills: Int, killer: String, seconds: Int) -> Unit,
    private val onAchievement: (AchievementDef) -> Unit = {},
    initialCountryCode: String = CountryDirectory.defaultCountryCode(),
    initialGameMode: GameMode = GameMode.FFA,
    deferInitialWorld: Boolean = false
) {
    val antiCheatMonitor = AntiCheatMonitor()
    @Volatile var onCheatDetected: ((LocalThreatEvent) -> Unit)? = null

    var worldWidth = 5000f
    var worldHeight = 5000f
    var nestRadius = 620f
    val gridSize = 46f

    @Volatile var phase: DiepPhase = DiepPhase.TITLE
    @Volatile var gameMode: GameMode = initialGameMode
    @Volatile var preferredTeam: TeamColor = TeamColor.BLUE
    @Volatile var arenaTheme: ArenaTheme = ArenaTheme.CLASSIC
    @Volatile var activeSkill: ActiveSkill = ActiveSkill.DASH
    @Volatile var squadRole: SquadRole = SquadRole.DPS
        private set
    @Volatile var equippedChassis: GarageChassis = GarageChassis.STANDARD
    @Volatile var equippedTurret: GarageTurret = GarageTurret.CLASSIC
    @Volatile var equippedGadget: GarageGadget = GarageGadget.THRUSTER
    @Volatile var matchSeed: Int = 1024
    @Volatile var isMultiplayerMatch: Boolean = false
    @Volatile var activeRoomCode: String = ""
    @Volatile var isOfflineFallbackSession: Boolean = false
    @Volatile var fallbackRoomCode: String = ""
    @Volatile var playerName: String = "Player"
    @Volatile var selectedCountryCode: String = CountryDirectory.findByCode(initialCountryCode).code
    val countryBotPool = CountryBotPool()
    @Volatile var bestScore: Int = 0
    @Volatile var autoFire: Boolean = false
    @Volatile var autoSpin: Boolean = false
    @Volatile var droneRepel: Boolean = false
    @Volatile var creatorMode: Boolean = false
        private set
    @Volatile var creatorRecordingActive: Boolean = false
        private set
    @Volatile var isCreatorVerified: Boolean = false
        private set
    @Volatile var creatorFollowerCount: Int = 0
        private set
    @Volatile var creatorPlatformLabel: String = ""
        private set
    @Volatile private var creatorRecordTimer: Float = 0f
    @Volatile private var creatorRecordedFramesCount: Int = 0
    @Volatile private var creatorAutoUpgradeTimer: Float = 0f
    @Volatile private var creatorRespawnTimer: Float = 0f
    @Volatile var sandboxGodMode: Boolean = true
    @Volatile var sandboxConfig: OfflineSandboxConfig = OfflineSandboxConfig()
        private set
    @Volatile var queuedMaxStat: Int = -1

    private fun isSandboxControlsActive(): Boolean =
        gameMode == GameMode.SANDBOX || isOfflineFallbackSession
    @Volatile var graphicsConfig: GraphicsConfig = GraphicsConfig()
        private set
    @Volatile private var deviceSuggestedQuality: GraphicsQuality = GraphicsQuality.MEDIUM
    @Volatile private var autoEffectiveQuality: GraphicsQuality = GraphicsQuality.MEDIUM
    @Volatile private var liveFps: Int = 60
    private var lowFpsStreak: Int = 0
    private var highFpsStreak: Int = 0
    private var activeClarityStroke: Float = 1.15f
    private var activeClarityTextStroke: Float = 1.15f
    private var activeProfile: QualityProfile = QualityProfiles.MEDIUM

    @Volatile var moveX: Float = 0f
    @Volatile var moveY: Float = 0f
    @Volatile var aimX: Float = 1f
    @Volatile var aimY: Float = 0f
    @Volatile var isFiringInput: Boolean = false

    private val tanks = ArrayList<TankEntity>()
    private val shapes = ArrayList<PolygonShape>()
    private val bullets = ArrayList<BulletEntity>()
    private val traps = ArrayList<TrapEntity>()
    private val drones = ArrayList<DroneEntity>()
    private val baseZones = ArrayList<BaseZone>()
    private val baseDrones = ArrayList<BaseDroneEntity>()
    private val walls = ArrayList<WallRect>()
    private val dominators = ArrayList<DominatorEntity>()
    private val flags = ArrayList<FlagEntity>()
    private val floatingTexts = ArrayList<FloatingText>()
    private val shockwaves = ArrayList<ShockwaveRing>()
    private val barrels = ArrayList<HazardBarrel>()
    private val boostPads = ArrayList<BoostPad>()
    private val bushes = ArrayList<StealthBush>()
    private val destructibleWalls = ArrayList<DestructibleWall>()
    private val supplyDrops = ArrayList<SupplyDrop>()
    private val lightningArcs = ArrayList<LightningArc>()
    private val particles = ArrayList<ParticleEntity>()
    private val mines = ArrayList<ProximityMine>()
    private val beacons = ArrayList<HealingBeacon>()
    private val playerModifiers = mutableMapOf<AmmoModifier, Int>()
    private var pendingModifiers: List<AmmoModifier> = emptyList()
    private val bossLaser = BossLaserSweep()

    // Zero-allocation reusable object pools for ALL spawned entities (eliminates GC stutter)
    private val tankPool = EntityPool(128) { TankEntity() }
    private val shapePool = EntityPool(256) { PolygonShape() }
    private val bulletPool = EntityPool(512) { BulletEntity() }
    private val trapPool = EntityPool(160) { TrapEntity() }
    private val dronePool = EntityPool(128) { DroneEntity() }
    private val baseDronePool = EntityPool(48) { BaseDroneEntity() }
    private val barrelPool = EntityPool(80) { HazardBarrel() }
    private val supplyDropPool = EntityPool(16) { SupplyDrop() }
    private val minePool = EntityPool(48) { ProximityMine() }
    private val beaconPool = EntityPool(24) { HealingBeacon() }
    private val floatTextPool = EntityPool(96) { FloatingText() }
    private val shockwavePool = EntityPool(64) { ShockwaveRing() }
    private val lightningPool = EntityPool(48) { LightningArc() }
    private val particlePool = EntityPool(256) { ParticleEntity() }

    // Uniform spatial hash grids for broad-phase collisions, AI queries, and camera-culled rendering
    private val shapeGrid = SpatialGrid<PolygonShape>(220f)
    private val tankGrid = SpatialGrid<TankEntity>(220f)
    private val bulletGrid = SpatialGrid<BulletEntity>(220f)
    private val trapGrid = SpatialGrid<TrapEntity>(220f)
    private val droneGrid = SpatialGrid<DroneEntity>(220f)
    private val barrelGrid = SpatialGrid<HazardBarrel>(220f)
    private val supplyDropGrid = SpatialGrid<SupplyDrop>(220f)
    private val mineGrid = SpatialGrid<ProximityMine>(220f)
    private val beaconGrid = SpatialGrid<HealingBeacon>(220f)
    private val tankById = HashMap<Int, TankEntity>(96)
    private val bulletById = HashMap<Int, BulletEntity>(192)
    private val tagTeamAliveBuf = BooleanArray(4)
    private val aegisTurretBuf = FloatArray(4)
    private val aegisOrbitBuf = FloatArray(2)
    private val aegisThreatBuf = FloatArray(4)
    private val aegisSlotUsed = BooleanArray(32)
    private var cachedGlobalActiveBots: Int = 0
    private var cachedGlobalBotsAtMs: Long = 0L

    // Last camera viewport bounds for off-screen simulation & particle culling
    private var lastCullLeft = 0f
    private var lastCullRight = 2400f
    private var lastCullTop = 0f
    private var lastCullBottom = 2400f
    @Volatile private var hasRenderBounds = false
    @Volatile var activePetTypes: List<PetTankType> = emptyList()
    @Volatile var level60Pet: PetTankType? = null
    @Volatile var worldCoins: Int = 0
    var onWorldCoinsChanged: (Int) -> Unit = {}
    private var lastAwardedCoinStep: Int = 0
    private var worldCoinsEarnedThisMatch: Int = 0
    private val maxPetSlots = MAX_EQUIPPED_PETS + 1
    private val petEntities = Array(maxPetSlots) { ActivePetEntity() }
    private val petFireTimers = FloatArray(maxPetSlots)
    private var petOrbitAngle = 0f
    private var petOverdriveTimer = 0f
    private var petSkillCooldownTimer = 0f

    @Volatile var isSeasonalMatch: Boolean = false
    @Volatile var lowNetworkMode: Boolean = false
    @Volatile var lowDataEnabled: Boolean = false
    var onRegularScoreEarned: (Int) -> Unit = {}
    var onSeasonalScoreUpdated: (Int, GameMode) -> Unit = { _, _ -> }
    private var pendingRegularScoreDelta: Int = 0
    private var lastReportedSeasonalScore: Int = 0

    fun isWorldMatchActive(): Boolean =
        (CountryDirectory.isWorld(selectedCountryCode) || gameMode == GameMode.WORLD_MATCH) &&
            !isOfflineFallbackSession &&
            !isSeasonalMatch &&
            gameMode != GameMode.SANDBOX

    private val replayBuffer = ArrayDeque<ReplayFrame>()
    private var replayAccum = 0f
    private val flagScoreMap = mutableMapOf<TeamColor, Int>()
    private val sandboxTriedClasses = mutableSetOf<TankClass>()

    private var nextId = 1
    private var simTime = 0f
    private var matchStartTime = 0f
    private var shapeSpawnTimer = 0f
    private var botRespawnTimer = 0f
    private var bossSpawnTimer = BOSS_RESPAWN_INTERVAL_SEC
    private var bossNextSpawnEpochMs = System.currentTimeMillis() + BOSS_RESPAWN_INTERVAL_MS
    private var bossActiveUntilEpochMs = 0L
    private var bossVariantIndex = 0
    var onBossStateChanged: (BossScheduleState) -> Unit = {}
    private var supplyDropTimer = 18f
    private var tagShrinkInset = 0f
    private var stormRadius = 2600f

    init {
        tankPool.prewarm(48)
        shapePool.prewarm(128)
        bulletPool.prewarm(160)
        trapPool.prewarm(48)
        dronePool.prewarm(32)
        baseDronePool.prewarm(16)
        barrelPool.prewarm(24)
        supplyDropPool.prewarm(6)
        minePool.prewarm(16)
        beaconPool.prewarm(8)
        floatTextPool.prewarm(24)
        shockwavePool.prewarm(20)
        lightningPool.prewarm(16)
        particlePool.prewarm(96)
        configureAllSpatialGrids()
    }

    private fun configureAllSpatialGrids() {
        shapeGrid.configure(worldWidth, worldHeight)
        tankGrid.configure(worldWidth, worldHeight)
        bulletGrid.configure(worldWidth, worldHeight)
        trapGrid.configure(worldWidth, worldHeight)
        droneGrid.configure(worldWidth, worldHeight)
        barrelGrid.configure(worldWidth, worldHeight)
        supplyDropGrid.configure(worldWidth, worldHeight)
        mineGrid.configure(worldWidth, worldHeight)
        beaconGrid.configure(worldWidth, worldHeight)
    }

    private fun rebuildAuxiliaryGrids() {
        trapGrid.clear()
        for (i in 0 until traps.size) {
            val tr = traps[i]
            if (tr.alive) trapGrid.insert(tr, tr.x, tr.y)
        }
        barrelGrid.clear()
        for (i in 0 until barrels.size) {
            val br = barrels[i]
            if (br.alive) barrelGrid.insert(br, br.x, br.y)
        }
        supplyDropGrid.clear()
        for (i in 0 until supplyDrops.size) {
            val sd = supplyDrops[i]
            if (sd.alive) supplyDropGrid.insert(sd, sd.x, sd.y)
        }
        mineGrid.clear()
        for (i in 0 until mines.size) {
            val m = mines[i]
            if (m.alive) mineGrid.insert(m, m.x, m.y)
        }
        beaconGrid.clear()
        for (i in 0 until beacons.size) {
            val bc = beacons[i]
            if (bc.life > 0f) beaconGrid.insert(bc, bc.x, bc.y)
        }
    }

    private fun refreshTankIdMap() {
        tankById.clear()
        for (i in 0 until tanks.size) {
            val t = tanks[i]
            tankById[t.id] = t
        }
    }

    private fun recycleOrphanedProjectiles() {
        refreshTankIdMap()
        compactAndRecycle(bullets, bulletPool) { tankById.containsKey(it.ownerId) }
        compactAndRecycle(drones, dronePool) { tankById.containsKey(it.ownerId) }
        compactAndRecycle(traps, trapPool) { tankById.containsKey(it.ownerId) }
    }

    private fun acquireTank(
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
    ): TankEntity {
        val t = tankPool.acquire()
        t.reset(id, name, isPlayer, x, y, tankClass, team, fillColor, strokeColor, isBoss, isArenaCloser)
        return t
    }

    private fun acquireShape(
        id: Int,
        kind: ShapeKind,
        x: Float,
        y: Float,
        angleRad: Float,
        rotSpeed: Float = 0.25f
    ): PolygonShape {
        val s = shapePool.acquire()
        s.reset(id, kind, x, y, angleRad, rotSpeed)
        return s
    }

    private fun acquireTrap(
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
    ): TrapEntity {
        val tr = trapPool.acquire()
        tr.reset(id, ownerId, team, x, y, vx, vy, angleRad, hp, damage, fillColor, strokeColor, life, isOrbitShield, orbitSlot, isElectric, defenseState)
        return tr
    }

    private fun spawnBullet(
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
        val b = bulletPool.acquire()
        b.reset(
            id = nextId++,
            ownerId = ownerId,
            team = team,
            x = x,
            y = y,
            vx = vx,
            vy = vy,
            radius = radius,
            hp = hp,
            damage = damage,
            fillColor = fillColor,
            strokeColor = strokeColor,
            life = life,
            maxLife = maxLife,
            bouncesLeft = bouncesLeft,
            isMiniShard = isMiniShard,
            isCrit = isCrit,
            isLaser = isLaser,
            missileKind = missileKind,
            clusterSplitCount = clusterSplitCount
        )
        bullets.add(b)
    }

    private fun spawnDroneEntity(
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
        val d = dronePool.acquire()
        d.reset(
            id = nextId++,
            ownerId = ownerId,
            team = team,
            x = x,
            y = y,
            vx = vx,
            vy = vy,
            hp = hp,
            damage = damage,
            fillColor = fillColor,
            strokeColor = strokeColor,
            kind = kind,
            isSwarm = isSwarm,
            life = life,
            isPhaseShift = isPhaseShift
        )
        drones.add(d)
    }

    private fun recycleOwnedDrones(ownerId: Int) {
        compactAndRecycle(drones, dronePool) { it.ownerId != ownerId }
    }

    private fun spawnShockwave(
        x: Float,
        y: Float,
        maxRadius: Float,
        colorInt: Int,
        life: Float = 0.45f,
        maxLife: Float = life
    ) {
        val cap = activeProfile.maxShockwaves
        if (shockwaves.size >= cap && shockwaves.isNotEmpty()) {
            shockwavePool.release(shockwaves.removeAt(0))
        }
        val sw = shockwavePool.acquire()
        sw.reset(x, y, maxRadius, colorInt, life, maxLife)
        shockwaves.add(sw)
    }

    private fun spawnLightningArc(
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        life: Float = 0.2f,
        maxLife: Float = life,
        colorInt: Int = 0xFF6CF0EC.toInt()
    ) {
        val cap = activeProfile.maxLightningArcs
        if (lightningArcs.size >= cap && lightningArcs.isNotEmpty()) {
            lightningPool.release(lightningArcs.removeAt(0))
        }
        val arc = lightningPool.acquire()
        arc.reset(x1, y1, x2, y2, life, maxLife, colorInt)
        lightningArcs.add(arc)
    }

    private fun spawnBurstParticles(x: Float, y: Float, colorInt: Int, count: Int, speed: Float = 190f, radius: Float = 4.5f) {
        if (hasRenderBounds && (x < lastCullLeft - 80f || x > lastCullRight + 80f || y < lastCullTop - 80f || y > lastCullBottom + 80f)) {
            return
        }
        val maxParticles = when (effectiveQuality()) {
            GraphicsQuality.LOW -> 80
            GraphicsQuality.MEDIUM -> 140
            GraphicsQuality.HIGH -> 200
            GraphicsQuality.ULTRA -> 240
            GraphicsQuality.AUTO -> 160
        }
        val scaledCount = if (effectiveQuality() == GraphicsQuality.LOW) (count / 2).coerceAtLeast(2) else count
        repeat(scaledCount) {
            if (particles.size >= maxParticles && particles.isNotEmpty()) {
                particlePool.release(particles.removeAt(0))
            }
            val a = Random.nextFloat() * 6.283185f
            val spd = speed * (0.45f + Random.nextFloat() * 0.75f)
            val life = 0.26f + Random.nextFloat() * 0.22f
            val p = particlePool.acquire()
            p.reset(
                x = x,
                y = y,
                vx = cos(a) * spd,
                vy = sin(a) * spd,
                radius = radius * (0.7f + Random.nextFloat() * 0.55f),
                colorInt = colorInt,
                maxLife = life
            )
            particles.add(p)
        }
    }

    /**
     * Decoupled HUD snapshot polling entry point called by DiepViewModel outside Canvas.onDraw().
     */
    fun pollHudSnapshot(): DiepHudSnapshot {
        synchronized(lock) {
            return buildHudSnapshot()
        }
    }
    private var stormMaxRadius = 2600f
    private var raidSpiralAngle = 0f
    private var raidPatternTimer = 0f
    private var roundWinner = ""
    private var arenaCloserActive = false
    private var roundEndTimer = 0f
    private var skillCooldownTimer = 0f
    private var screenShake = 0f

    private var camX = worldWidth * 0.5f
    private var camY = worldHeight * 0.5f
    private var camZoom = 1f

    private var bannerText = ""
    private var bannerTimer = 0f
    private var lastKillerName = ""
    private var lastDeathHandled = false
    var lastMatchVictory = false
        private set

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val textStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
    }
    private val gridPaint = Paint().apply {
        style = Paint.Style.STROKE
        isAntiAlias = false
    }
    private val gridLinesBuf = FloatArray(1024)
    private val polyPath = Path()
    private val barrelPath = Path()
    private val rectTmp = RectF()

    private val aiNames = listOf(
        "Spin2Team", "Sinbadx", "Corrupt X", "Pro Tank", "PentaKing",
        "Overlord", "ArenaBoss", "Viper", "Shadow", "Pixel",
        "Crusher", "Orbit", "Ghost", "Nova", "Storm", "Rex"
    )

    private val lock = Any()

    @Volatile private var initialWorldBuilt = false

    init {
        if (!deferInitialWorld) {
            rebuildModeWorld(gameMode, isTitlePreview = true)
            initialWorldBuilt = true
        }
    }

    fun buildInitialTitleWorld() {
        synchronized(lock) {
            if (!initialWorldBuilt && phase == DiepPhase.TITLE) {
                rebuildModeWorld(gameMode, isTitlePreview = true)
                camX = worldWidth * 0.5f
                camY = worldHeight * 0.5f
                camZoom = 0.72f
                initialWorldBuilt = true
            }
        }
    }

    fun setModePreview(mode: GameMode) {
        synchronized(lock) {
            if (gameMode == mode && phase == DiepPhase.TITLE && initialWorldBuilt) return
            gameMode = mode
            val active = mode.activeTeams()
            if (active.isNotEmpty() && preferredTeam !in active) {
                preferredTeam = active.first()
            }
            rebuildModeWorld(mode, isTitlePreview = true)
            initialWorldBuilt = true
        }
    }

    fun setCountry(countryCode: String) {
        synchronized(lock) {
            val info = CountryDirectory.findByCode(countryCode)
            val prevWorldMode = isWorldMatchActive()
            selectedCountryCode = info.code
            val nowWorldMode = isWorldMatchActive()
            val player = tanks.firstOrNull { it.isPlayer }
            lastAwardedCoinStep = (player?.score ?: 0) / WORLD_MATCH_COIN_SCORE_STEP
            if (phase == DiepPhase.TITLE) {
                if (prevWorldMode != nowWorldMode) {
                    rebuildModeWorld(gameMode, isTitlePreview = true)
                    initialWorldBuilt = true
                } else if (initialWorldBuilt) {
                    maintainAiPopulation()
                }
            } else if (!isSandboxControlsActive()) {
                maintainAiPopulation()
                bannerText = when {
                    nowWorldMode && !prevWorldMode -> "WORLD • +10 COINS/10K • 24000×24000 MAP NEXT MATCH"
                    nowWorldMode -> "WORLD • ${gameMode.label} • +10 COINS / 10K SCORE"
                    else -> "${info.flagEmoji} ${info.name.uppercase()} • ${gameMode.label}"
                }
                bannerTimer = 2.6f
            }
            onHudUpdate(buildHudSnapshot())
        }
    }

    fun setGraphicsConfig(config: GraphicsConfig) {
        graphicsConfig = config
        if (config.quality != GraphicsQuality.AUTO) {
            autoEffectiveQuality = config.quality
        }
        activeClarityStroke = config.clarity.strokeScale
        activeClarityTextStroke = config.clarity.textStrokeScale
        activeProfile = QualityProfiles.forQuality(effectiveQuality())
    }

    fun setDeviceSuggestedQuality(suggested: GraphicsQuality) {
        val safe = if (suggested == GraphicsQuality.AUTO) GraphicsQuality.MEDIUM else suggested
        deviceSuggestedQuality = safe
        autoEffectiveQuality = safe
        activeProfile = QualityProfiles.forQuality(effectiveQuality())
    }

    fun effectiveQuality(): GraphicsQuality {
        val q = graphicsConfig.quality
        return if (q == GraphicsQuality.AUTO) autoEffectiveQuality else q
    }

    fun reportFrameTiming(measuredFps: Int, referenceTargetHz: Int) {
        liveFps = measuredFps.coerceAtLeast(1)
        if (graphicsConfig.quality != GraphicsQuality.AUTO || phase != DiepPhase.PLAYING) {
            lowFpsStreak = 0
            highFpsStreak = 0
            return
        }
        val ref = referenceTargetHz.coerceAtLeast(30).toFloat()
        if (measuredFps < ref * 0.72f) {
            lowFpsStreak++
            highFpsStreak = 0
            if (lowFpsStreak >= 2) {
                lowFpsStreak = 0
                autoEffectiveQuality = when (autoEffectiveQuality) {
                    GraphicsQuality.ULTRA -> GraphicsQuality.HIGH
                    GraphicsQuality.HIGH -> GraphicsQuality.MEDIUM
                    else -> GraphicsQuality.LOW
                }
                activeProfile = QualityProfiles.forQuality(autoEffectiveQuality)
            }
        } else if (measuredFps >= ref * 0.93f) {
            highFpsStreak++
            lowFpsStreak = 0
            if (highFpsStreak >= 6 && autoEffectiveQuality.ordinal < deviceSuggestedQuality.ordinal) {
                highFpsStreak = 0
                autoEffectiveQuality = when (autoEffectiveQuality) {
                    GraphicsQuality.LOW -> GraphicsQuality.MEDIUM
                    GraphicsQuality.MEDIUM -> GraphicsQuality.HIGH
                    else -> GraphicsQuality.ULTRA
                }
                activeProfile = QualityProfiles.forQuality(autoEffectiveQuality)
            }
        } else {
            lowFpsStreak = 0
            highFpsStreak = 0
        }
    }

    private fun rebuildModeWorld(mode: GameMode, isTitlePreview: Boolean = false) {
        gameMode = mode
        val isMegaWorld = isWorldMatchActive()
        // Regional & Offline Sandbox use the full 5000x5000 arena; World Match scales to a diep.io-sized 24000x24000 mega-map!
        worldWidth = if (isMegaWorld) 24000f else 5000f
        worldHeight = if (isMegaWorld) 24000f else 5000f
        nestRadius = if (isMegaWorld) 2600f else 620f
        val sideBaseWidth = if (isMegaWorld) 3300f else 760f
        val cornerBase3 = if (isMegaWorld) 4400f else 1000f
        val cornerBase4 = if (isMegaWorld) 4200f else 960f
        val raidHalfHeight = if (isMegaWorld) 2500f else 540f
        baseZones.clear()
        baseDronePool.clearToPool(baseDrones)
        walls.clear()
        dominators.clear()
        flags.clear()
        flagScoreMap.clear()
        barrelPool.clearToPool(barrels)
        boostPads.clear()
        bushes.clear()
        destructibleWalls.clear()
        supplyDropPool.clearToPool(supplyDrops)
        lightningPool.clearToPool(lightningArcs)
        particlePool.clearToPool(particles)
        minePool.clearToPool(mines)
        beaconPool.clearToPool(beacons)
        bossLaser.active = false
        tagShrinkInset = 0f
        stormMaxRadius = worldWidth * 0.68f
        stormRadius = stormMaxRadius
        supplyDropTimer = 14f
        roundWinner = ""
        arenaCloserActive = false
        roundEndTimer = 0f
        bossSpawnTimer = BOSS_RESPAWN_INTERVAL_SEC
        bossSpawnTimer = bossSpawnTimer.coerceAtLeast(1f)
        lastMatchVictory = false

        when (mode) {
            GameMode.WORLD_MATCH, GameMode.FFA, GameMode.BATTLE_ROYALE, GameMode.SANDBOX -> Unit
            GameMode.BOSS_RAID -> {
                baseZones.add(BaseZone(TeamColor.BLUE, 0f, worldHeight * 0.5f - raidHalfHeight, sideBaseWidth, worldHeight * 0.5f + raidHalfHeight))
            }
            GameMode.MAZE -> buildMazeWalls()
            GameMode.TEAMS_2, GameMode.DOMINATION, GameMode.CTF -> {
                baseZones.add(BaseZone(TeamColor.BLUE, 0f, 0f, sideBaseWidth, worldHeight))
                baseZones.add(BaseZone(TeamColor.RED, worldWidth - sideBaseWidth, 0f, worldWidth, worldHeight))
            }
            GameMode.TEAMS_3 -> {
                val sz = cornerBase3
                baseZones.add(BaseZone(TeamColor.BLUE, 0f, 0f, sz, sz))
                baseZones.add(BaseZone(TeamColor.RED, worldWidth - sz, 0f, worldWidth, sz))
                baseZones.add(BaseZone(TeamColor.GREEN, worldWidth * 0.5f - sz * 0.62f, worldHeight - sideBaseWidth, worldWidth * 0.5f + sz * 0.62f, worldHeight))
            }
            GameMode.TEAMS_4, GameMode.TAG -> {
                val sz = cornerBase4
                baseZones.add(BaseZone(TeamColor.BLUE, 0f, 0f, sz, sz))
                baseZones.add(BaseZone(TeamColor.RED, worldWidth - sz, 0f, worldWidth, sz))
                baseZones.add(BaseZone(TeamColor.GREEN, 0f, worldHeight - sz, sz, worldHeight))
                baseZones.add(BaseZone(TeamColor.PURPLE, worldWidth - sz, worldHeight - sz, worldWidth, worldHeight))
            }
        }

        // Spawn invincible Base Guardian Drones inside every home base (10 per giant World Match base!)
        val dronesPerBase = if (isMegaWorld) 10 else 4
        val droneSpread = if (isMegaWorld) 860f else 240f
        if (mode != GameMode.TAG && mode != GameMode.BOSS_RAID) {
            for (b in baseZones) {
                repeat(dronesPerBase) {
                    val bd = baseDronePool.acquire()
                    bd.reset(
                        id = nextId++,
                        team = b.team,
                        base = b,
                        x = b.centerX + (Random.nextFloat() - 0.5f) * droneSpread,
                        y = b.centerY + (Random.nextFloat() - 0.5f) * droneSpread
                    )
                    baseDrones.add(bd)
                }
            }
        }

        // Mode-specific objectives
        if (mode == GameMode.DOMINATION) {
            val ox = worldWidth * 0.28f
            val oy = worldHeight * 0.28f
            dominators.add(DominatorEntity(nextId++, ox, oy))
            dominators.add(DominatorEntity(nextId++, worldWidth - ox, oy))
            dominators.add(DominatorEntity(nextId++, ox, worldHeight - oy))
            dominators.add(DominatorEntity(nextId++, worldWidth - ox, worldHeight - oy))
        }
        if (mode == GameMode.CTF) {
            val flagInset = sideBaseWidth * 0.5f
            flagScoreMap[TeamColor.BLUE] = 0
            flagScoreMap[TeamColor.RED] = 0
            flags.add(FlagEntity(TeamColor.BLUE, flagInset, worldHeight * 0.5f))
            flags.add(FlagEntity(TeamColor.RED, worldWidth - flagInset, worldHeight * 0.5f))
        }

        // Seeded Dynamic Arena Hazards, Boost Pads, Stealth Bushes & Destructible Cover
        populateDynamicHazards(mode, matchSeed)

        configureAllSpatialGrids()
        tankPool.clearToPool(tanks)
        shapePool.clearToPool(shapes)
        bulletPool.clearToPool(bullets)
        trapPool.clearToPool(traps)
        dronePool.clearToPool(drones)
        val initialShapes = when {
            isTitlePreview && isMegaWorld -> 420
            isTitlePreview -> 280
            isMegaWorld -> 810
            else -> 520
        }
        val initialAlphas = when {
            isTitlePreview && isMegaWorld -> 10
            isTitlePreview -> 8
            isMegaWorld -> 16
            else -> 12
        }
        val gridDiv = if (isTitlePreview) 4 else if (isMegaWorld) 9 else 4
        val seededPerCell = (initialShapes / (gridDiv * gridDiv)).coerceAtLeast(10)
        val cellW = (worldWidth - 240f) / gridDiv
        val cellH = (worldHeight - 240f) / gridDiv
        for (row in 0 until gridDiv) {
            for (col in 0 until gridDiv) {
                val minX = 120f + col * cellW
                val minY = 120f + row * cellH
                repeat(seededPerCell) {
                    spawnRandomShapeInBounds(minX, minY, minX + cellW, minY + cellH)
                }
            }
        }
        val remainingShapes = (initialShapes - seededPerCell * gridDiv * gridDiv).coerceAtLeast(0)
        repeat(remainingShapes) { spawnRandomShape() }
        for (i in 0 until initialAlphas) spawnAlphaPentagon()
        if (mode == GameMode.BOSS_RAID) {
            spawnOmegaRaidBoss()
        }
        maintainAiPopulation()
    }

    private fun populateDynamicHazards(mode: GameMode, seed: Int) {
        val rng = Random(seed)
        val isMegaWorld = worldWidth >= 10000f
        val pad = if (isMegaWorld) 1400f else 420f
        val barrelCount = if (isMegaWorld) 110 else 24
        repeat(barrelCount) {
            val bx = pad + rng.nextFloat() * (worldWidth - pad * 2f)
            val by = pad + rng.nextFloat() * (worldHeight - pad * 2f)
            if (walls.none { it.containsCircle(bx, by, 50f) } && baseZones.none { it.contains(bx, by, margin = 60f) }) {
                val br = barrelPool.acquire()
                br.reset(nextId++, bx, by)
                barrels.add(br)
            }
        }
        // Speed Boost Pads
        val boostCount = if (isMegaWorld) 36 else 10
        repeat(boostCount) { i ->
            val a = (2.0 * PI * i / boostCount).toFloat()
            val dist = worldWidth * 0.30f
            boostPads.add(BoostPad(worldWidth * 0.5f + cos(a) * dist, worldHeight * 0.5f + sin(a) * dist, a + 1.57f))
        }

        // Stealth Bushes / Nebula Clouds (Zooba-style cover)
        val bushCount = if (isMegaWorld) 84 else 18
        repeat(bushCount) { idx ->
            val bx = pad + rng.nextFloat() * (worldWidth - pad * 2f)
            val by = pad + rng.nextFloat() * (worldHeight - pad * 2f)
            bushes.add(StealthBush(bx, by, radius = 72f + rng.nextFloat() * 26f, isNebula = (idx % 3 == 0)))
        }
        // Destructible Cover Walls
        if (mode != GameMode.BOSS_RAID) {
            val coverCount = if (isMegaWorld) 64 else 14
            repeat(coverCount) { idx ->
                val cx = pad + 120f + rng.nextFloat() * (worldWidth - (pad + 120f) * 2f)
                val cy = pad + 120f + rng.nextFloat() * (worldHeight - (pad + 120f) * 2f)
                val horiz = idx % 2 == 0
                val hw = if (horiz) 76f else 22f
                val hh = if (horiz) 22f else 76f
                destructibleWalls.add(DestructibleWall(nextId++, cx - hw, cy - hh, cx + hw, cy + hh))
            }
        }
    }

    private fun spawnOmegaRaidBoss() {
        val boss = acquireTank(
            id = nextId++,
            name = "OMEGA CORE",
            isPlayer = false,
            x = worldWidth * 0.62f,
            y = worldHeight * 0.5f,
            tankClass = TankClass.EVENT_HORIZON,
            team = TeamColor.RED,
            fillColor = 0xFFFF2E63.toInt(),
            strokeColor = 0xFF8C0E34.toInt(),
            isBoss = true
        )
        boss.isRaidBoss = true
        boss.raidPhase = 1
        boss.hp = boss.maxHp()
        boss.spawnShieldTimer = 0f
        tanks.add(boss)
        bossLaser.active = false
        raidSpiralAngle = 0f
        raidPatternTimer = 0f
        bannerText = "5P RAID: DEFEAT THE OMEGA CORE!"
        bannerTimer = 3.2f
    }

    private fun buildMazeWalls() {
        val s = worldWidth / 3600f
        val t = 90f * s
        // Symmetrical outer ring + inner corridor blocks around the Pentagon Nest
        val blocks = listOf(
            // Top & bottom corridors
            WallRect(720f * s, 520f * s, 1280f * s, 520f * s + t),
            WallRect(2320f * s, 520f * s, 2880f * s, 520f * s + t),
            WallRect(720f * s, 2990f * s, 1280f * s, 2990f * s + t),
            WallRect(2320f * s, 2990f * s, 2880f * s, 2990f * s + t),
            // Left & right pillars
            WallRect(520f * s, 1080f * s, 520f * s + t, 1620f * s),
            WallRect(520f * s, 1980f * s, 520f * s + t, 2520f * s),
            WallRect(2990f * s, 1080f * s, 2990f * s + t, 1620f * s),
            WallRect(2990f * s, 1980f * s, 2990f * s + t, 2520f * s),
            // Inner nest cover walls (corners with wide doors!)
            WallRect(1220f * s, 1180f * s, 1520f * s, 1180f * s + t),
            WallRect(1220f * s, 1180f * s, 1220f * s + t, 1480f * s),
            WallRect(2080f * s, 1180f * s, 2380f * s, 1180f * s + t),
            WallRect(2380f * s - t, 1180f * s, 2380f * s, 1480f * s),
            WallRect(1220f * s, 2330f * s, 1520f * s, 2330f * s + t),
            WallRect(1220f * s, 2120f * s, 1220f * s + t, 2420f * s),
            WallRect(2080f * s, 2330f * s, 2380f * s, 2330f * s + t),
            WallRect(2380f * s - t, 2120f * s, 2380f * s, 2420f * s)
        )
        walls.addAll(blocks)
    }

    fun startNewMatch(
        name: String,
        mode: GameMode,
        chosenTeam: TeamColor,
        startLevel: Int = 1,
        chosenSkill: ActiveSkill = activeSkill,
        chosenTheme: ArenaTheme = arenaTheme,
        role: SquadRole = squadRole,
        chassis: GarageChassis = equippedChassis,
        turret: GarageTurret = equippedTurret,
        gadget: GarageGadget = equippedGadget,
        seed: Int = Random.nextInt(1000, 99999),
        isSeasonal: Boolean = false,
        friendLockedTeam: TeamColor? = null,
        friendUidTag: String? = null
    ) {
        synchronized(lock) {
            playerName = name.trim().ifEmpty { "Player" }.take(14)
            preferredTeam = chosenTeam
            activeSkill = gadget.mappedSkill.takeIf { gadget != GarageGadget.THRUSTER } ?: chosenSkill
            arenaTheme = chosenTheme
            squadRole = role
            equippedChassis = chassis
            equippedTurret = turret
            equippedGadget = gadget
            matchSeed = seed
            isSeasonalMatch = isSeasonal && mode != GameMode.SANDBOX && mode != GameMode.WORLD_MATCH
            if (!isMultiplayerMatch) {
                activeRoomCode = ""
            }
            playerModifiers.clear()
            pendingModifiers = emptyList()
            replayBuffer.clear()
            replayAccum = 0f

            rebuildModeWorld(mode, isTitlePreview = false)
            initialWorldBuilt = true
            phase = DiepPhase.PLAYING
            matchStartTime = simTime
            lastDeathHandled = false
            lastKillerName = ""
            bannerText = ""
            bannerTimer = 0f
            lastAwardedCoinStep = 0
            worldCoinsEarnedThisMatch = 0
            pendingRegularScoreDelta = 0
            lastReportedSeasonalScore = 0
            autoFire = false
            autoSpin = false
            droneRepel = false
            skillCooldownTimer = 0f
            screenShake = 0f
            floatTextPool.clearToPool(floatingTexts)
            shockwavePool.clearToPool(shockwaves)
            lightningPool.clearToPool(lightningArcs)
            particlePool.clearToPool(particles)
            moveX = 0f; moveY = 0f
            isFiringInput = false
            sandboxTriedClasses.clear()

            compactAndRecycle(tanks, tankPool) { !it.isPlayer }

            val activeTeams = mode.activeTeams()
            val playerTeam: TeamColor? = when {
                activeTeams.isEmpty() -> null
                mode == GameMode.BOSS_RAID -> TeamColor.BLUE
                mode == GameMode.SANDBOX -> if (chosenTeam in activeTeams) chosenTeam else activeTeams.first()
                friendLockedTeam != null && friendLockedTeam in activeTeams -> friendLockedTeam
                isMultiplayerMatch && chosenTeam in activeTeams -> chosenTeam
                else -> pickLowestCountTeam(activeTeams)
            }
            if (playerTeam != null && mode != GameMode.SANDBOX) {
                preferredTeam = playerTeam
            }
            val isSandbox = mode == GameMode.SANDBOX
            val (px, py) = if (isSandbox) {
                worldWidth * 0.5f to worldHeight * 0.5f
            } else {
                spawnPointForTeam(playerTeam)
            }
            val player = acquireTank(
                id = nextId++,
                name = playerName,
                isPlayer = true,
                x = px,
                y = py,
                tankClass = turret.starterClass,
                team = playerTeam,
                fillColor = if (isSandbox) chosenTeam.fillColor else (playerTeam?.fillColor ?: 0xFF00B2E1.toInt()),
                strokeColor = if (isSandbox) chosenTeam.strokeColor else (playerTeam?.strokeColor ?: 0xFF0085A8.toInt())
            )
            player.squadRole = role
            // Keep all tanks fair and balanced with no overpowered Garage/role stat buffs.
            player.chassisHpMult = 1f
            player.chassisSpeedMult = 1f
            player.chassisArmor = 0f
            player.turretReloadMult = 1f
            player.turretSpeedMult = 1f
            player.turretDamageMult = 1f
            player.bodyUpgrade = BodyUpgrade.NONE

            val displayLv: Int
            if (isSandbox) {
                sandboxGodMode = sandboxConfig.unlimitedHealth
                player.level = 45
                player.score = player.currentLevelFloorScore()
                player.statPoints = 33
                player.sandboxSpeedMult = sandboxConfig.speedMultiplier
                player.sandboxBulletPowerMult = sandboxConfig.bulletPowerMultiplier
                sandboxTriedClasses.add(TankClass.TANK)
                displayLv = 45
            } else {
                // Default Level 0; Level 15/30/45/60 when an active level pass is owned.
                val safeLv = startLevel.coerceIn(0, 60)
                player.level = safeLv
                player.isCelestial = safeLv >= 60
                level60Pet = if (safeLv >= 60) (level60Pet ?: PetTankType.SPARK_PUP) else null
                player.score = player.currentLevelFloorScore()
                player.statPoints = computeStatPointsForLevel(safeLv)
                player.sandboxSpeedMult = 1f
                player.sandboxBulletPowerMult = 1f
                displayLv = safeLv
            }
            player.hp = player.maxHp()
            tanks.add(0, player)
            camX = px
            camY = py
            camZoom = 1f

            bannerText = when {
                !friendUidTag.isNullOrBlank() && playerTeam != null -> "FRIEND PARTY ($friendUidTag) • ${playerTeam.label.uppercase()} TEAM"
                isSeasonalMatch -> "SEASONAL • ${mode.label} • RANKED REWARDS"
                isWorldMatchActive() -> "WORLD • ${mode.label} • +10 COINS / 10K SCORE"
                mode == GameMode.WORLD_MATCH -> "WORLD MATCH • +10 COINS / 10K SCORE"
                mode == GameMode.SANDBOX -> "SANDBOX (5000x5000) — SEED #$matchSeed"
                mode == GameMode.BATTLE_ROYALE -> "BATTLE ROYALE — LV $displayLv START!"
                mode == GameMode.BOSS_RAID -> "5P RAID — ${role.label.uppercase()} • LV $displayLv!"
                mode == GameMode.DOMINATION -> "AUTO-BALANCED: ${playerTeam?.label?.uppercase() ?: ""} TEAM • CAPTURE DOMINATORS!"
                mode == GameMode.TAG -> "AUTO-BALANCED: ${playerTeam?.label?.uppercase()} • LV $displayLv!"
                mode == GameMode.CTF -> "AUTO-BALANCED: ${playerTeam?.label?.uppercase() ?: ""} TEAM • CAPTURE 10 FLAGS!"
                mode == GameMode.MAZE -> "MAZE — LV $displayLv START!"
                else -> if (playerTeam != null) "AUTO-BALANCED: ${playerTeam.label.uppercase()} TEAM • LV $displayLv" else "LV $displayLv START • SEED #$matchSeed"
            }
            bannerTimer = 2.8f

            if (isSandbox) {
                syncSandboxBotsToConfig()
            } else {
                maintainAiPopulation()
            }
        }
    }

    private fun pickLowestCountTeam(activeTeams: List<TeamColor>): TeamColor {
        val counts = activeTeams.associateWith { tm ->
            tanks.count { it.alive && !it.isBoss && !it.isArenaCloser && it.team == tm }
        }
        val minCount = counts.values.minOrNull() ?: 0
        return activeTeams.filter { (counts[it] ?: 0) == minCount }.random()
    }

    private fun spawnPointForTeam(team: TeamColor?): Pair<Float, Float> {
        if (team != null) {
            val base = baseZones.firstOrNull { it.team == team }
            if (base != null) {
                val pad = 80f
                val sx = base.left + pad + Random.nextFloat() * (base.right - base.left - pad * 2f).coerceAtLeast(20f)
                val sy = base.top + pad + Random.nextFloat() * (base.bottom - base.top - pad * 2f).coerceAtLeast(20f)
                return sx to sy
            }
        }
        repeat(20) {
            val ang = Random.nextFloat() * 6.283f
            val dist = 850f + Random.nextFloat() * 520f
            val x = (worldWidth * 0.5f + cos(ang) * dist).coerceIn(200f, worldWidth - 200f)
            val y = (worldHeight * 0.5f + sin(ang) * dist).coerceIn(200f, worldHeight - 200f)
            if (walls.none { it.containsCircle(x, y, 50f) }) return x to y
        }
        return (worldWidth * 0.5f) to (worldHeight * 0.5f)
    }

    private fun worldMatchBotTargets(humanPlayers: Int): Triple<Int, Int, Int> {
        val extraPlayers = (humanPlayers - 1).coerceAtLeast(0)
        val totalBots = (WORLD_MATCH_TOTAL_BASE_BOTS - extraPlayers).coerceAtLeast(0)
        if (totalBots <= 0) return Triple(0, 0, 0)
        val ratio = totalBots.toFloat() / WORLD_MATCH_TOTAL_BASE_BOTS.toFloat()
        val easyTarget = kotlin.math.round(WORLD_MATCH_BASE_EASY_BOTS * ratio).toInt().coerceIn(0, totalBots)
        val remainingAfterEasy = (totalBots - easyTarget).coerceAtLeast(0)
        val normalTarget = kotlin.math.round(WORLD_MATCH_BASE_NORMAL_BOTS * ratio).toInt().coerceIn(0, remainingAfterEasy)
        val hardTarget = (remainingAfterEasy - normalTarget).coerceAtLeast(0)
        return Triple(easyTarget, normalTarget, hardTarget)
    }

    private fun isStandardAiBot(t: TankEntity): Boolean =
        !t.isPlayer && !t.isRemotePlayer && !t.isBoss && !t.isArenaCloser && t.alive

    private fun syncWorldMatchBots() {
        val humanPlayers = currentRealPlayersInMatch().coerceAtLeast(1)
        val (easyTarget, normalTarget, hardTarget) = worldMatchBotTargets(humanPlayers)
        val activeTeams = gameMode.activeTeams()
        val tierTargets = listOf(
            BotArchetype.EASY to easyTarget,
            BotArchetype.NORMAL to normalTarget,
            BotArchetype.HARD to hardTarget
        )
        var removedAny = false
        for ((archetype, target) in tierTargets) {
            val currentCount = tanks.count { isStandardAiBot(it) && it.botArchetype == archetype }
            if (currentCount > target) {
                var toRemove = currentCount - target
                val it = tanks.iterator()
                while (it.hasNext() && toRemove > 0) {
                    val t = it.next()
                    if (isStandardAiBot(t) && t.botArchetype == archetype) {
                        it.remove()
                        tankPool.release(t)
                        toRemove--
                        removedAny = true
                    }
                }
            } else if (currentCount < target) {
                repeat(target - currentCount) {
                    val team = if (activeTeams.isNotEmpty()) pickLowestCountTeam(activeTeams) else null
                    spawnArchetypeBot(team, archetype, BotBehavior.AGGRESSIVE)
                }
            }
        }
        if (removedAny) {
            recycleOrphanedProjectiles()
        }
    }

    private fun maintainAiPopulation() {
        if (isSandboxControlsActive() || arenaCloserActive) return
        if (isWorldMatchActive()) {
            if (gameMode == GameMode.BATTLE_ROYALE && phase == DiepPhase.PLAYING) return
            if (gameMode != GameMode.BOSS_RAID && gameMode != GameMode.TAG) {
                syncWorldMatchBots()
                return
            }
        }
        if (gameMode == GameMode.BATTLE_ROYALE && phase == DiepPhase.PLAYING) {
            // No respawns once a Battle Royale match is underway!
            return
        }
        if (gameMode == GameMode.BOSS_RAID) {
            val roles = listOf(SquadRole.TANK, SquadRole.DPS, SquadRole.HEALER, SquadRole.DPS)
            var idx = 0
            var allyCount = tanks.count { !it.isPlayer && !it.isBoss && it.team == TeamColor.BLUE && it.alive }
            while (allyCount < 4) {
                allyCount++
                val (px, py) = spawnPointForTeam(TeamColor.BLUE)
                val ally = acquireTank(
                    id = nextId++,
                    name = listOf("AegisBot", "ViperDPS", "MedicBot", "NovaDPS")[idx % 4],
                    isPlayer = false,
                    x = px,
                    y = py,
                    tankClass = listOf(TankClass.MAGNETRON, TankClass.PENDULUM, TankClass.MIRAGE, TankClass.VECTOR_BASTION)[idx % 4],
                    team = TeamColor.BLUE
                )
                ally.squadRole = roles[idx % roles.size]
                awardXp(ally, 3200)
                if (ally.squadRole == SquadRole.HEALER) ally.bodyUpgrade = BodyUpgrade.HEAL_AURA
                ally.hp = ally.maxHp()
                tanks.add(ally)
                idx++
            }
            return
        }
        if (gameMode == GameMode.TAG) {
            if (tanks.count { !it.isPlayer } == 0) {
                for (team in gameMode.activeTeams()) {
                    repeat(4) { spawnAiTank(team) }
                }
            }
            return
        }
        val realPlayers = currentRealPlayersInMatch()
        countryBotPool.setRealPlayers(selectedCountryCode, realPlayers)
        val poolStatus = countryBotPool.getStatus(selectedCountryCode)
        val botsRemovedForHumans = realPlayers / 2
        val arenaCap = when (effectiveQuality()) {
            GraphicsQuality.LOW -> 12
            GraphicsQuality.MEDIUM -> 16
            GraphicsQuality.HIGH -> 20
            else -> 24
        }
        val effectiveArenaCap = (arenaCap - botsRemovedForHumans).coerceAtLeast(0)
        val activeBotsBudget = minOf(poolStatus.activeBots, effectiveArenaCap)

        // When 2 real players enter, remove excess normal bots immediately!
        val currentNormalBots = tanks.filter { !it.isPlayer && !it.isRemotePlayer && !it.isBoss && !it.isArenaCloser && it.alive }
        if (currentNormalBots.size > activeBotsBudget) {
            var toRemove = currentNormalBots.size - activeBotsBudget
            val iterator = tanks.iterator()
            while (iterator.hasNext() && toRemove > 0) {
                val tk = iterator.next()
                if (!tk.isPlayer && !tk.isRemotePlayer && !tk.isBoss && !tk.isArenaCloser && tk.alive) {
                    iterator.remove()
                    toRemove--
                }
            }
        }

        val activeTeams = gameMode.activeTeams()
        if (activeTeams.isEmpty()) {
            val baseTarget = if (gameMode == GameMode.BATTLE_ROYALE) (15 - botsRemovedForHumans).coerceAtLeast(0) else activeBotsBudget
            val target = minOf(baseTarget, poolStatus.activeBots)
            var liveBots = tanks.count { !it.isPlayer && !it.isRemotePlayer && !it.isBoss && !it.isArenaCloser && it.alive }
            while (liveBots < target) {
                spawnAiTank(null)
                liveBots++
            }
        } else {
            val desiredPerTeam = when (gameMode) {
                GameMode.TEAMS_2, GameMode.DOMINATION, GameMode.CTF -> (activeBotsBudget / 2).coerceAtLeast(if (activeBotsBudget > 0) 1 else 0)
                GameMode.TEAMS_3 -> (activeBotsBudget / 3).coerceAtLeast(if (activeBotsBudget > 0) 1 else 0)
                GameMode.TEAMS_4 -> (activeBotsBudget / 4).coerceAtLeast(if (activeBotsBudget > 0) 1 else 0)
                else -> activeBotsBudget
            }
            var liveBots = tanks.count { !it.isPlayer && !it.isRemotePlayer && !it.isBoss && !it.isArenaCloser && it.alive }
            for (team in activeTeams) {
                var teamCount = tanks.count { !it.isBoss && !it.isArenaCloser && it.alive && it.team == team }
                while (teamCount < desiredPerTeam && liveBots < activeBotsBudget) {
                    spawnAiTank(team)
                    teamCount++
                    liveBots++
                }
            }
        }
    }

    private fun currentRealPlayersInMatch(): Int {
        val localCount = if (phase == DiepPhase.PLAYING || phase == DiepPhase.PAUSED) 1 else 0
        val remoteCount = tanks.count { it.isRemotePlayer }
        return localCount + remoteCount
    }

    fun upgradeStat(stat: StatKind) {
        synchronized(lock) {
            val player = tanks.firstOrNull { it.isPlayer && it.alive } ?: return
            val idx = stat.ordinal
            if (player.statPoints > 0 && player.stats[idx] < 7) {
                player.stats[idx]++
                player.statPoints--
                if (stat == StatKind.MAX_HEALTH) {
                    player.hp = (player.hp + 22f).coerceAtMost(player.maxHp())
                }
                sound.playOrbCollect(player.stats[idx])
            }
        }
    }

    fun toggleQueueMaxStat(stat: StatKind) {
        synchronized(lock) {
            val idx = stat.ordinal
            queuedMaxStat = if (queuedMaxStat == idx) -1 else idx
            val player = tanks.firstOrNull { it.isPlayer && it.alive }
            if (player != null && queuedMaxStat == idx) {
                while (player.statPoints > 0 && player.stats[idx] < 7) {
                    player.stats[idx]++
                    player.statPoints--
                }
                bannerText = "AUTO-MAX: ${stat.label.uppercase()}"
                bannerTimer = 1.6f
            }
            sound.playSelect()
        }
    }

    fun upgradeClass(newClass: TankClass) {
        synchronized(lock) {
            val player = tanks.firstOrNull { it.isPlayer && it.alive } ?: return
            player.switchClass(newClass)
            recycleOwnedDrones(player.id)
            player.levelUpPulse = 1.0f
            val isApex = newClass.tier == 60
            spawnShockwave(player.x, player.y, if (isApex) player.radius * 5.2f else player.radius * 3.6f, newClass.cardColor, if (isApex) 0.65f else 0.45f)
            spawnBurstParticles(player.x, player.y, newClass.cardColor, if (isApex) 26 else 16, if (isApex) 280f else 190f, if (isApex) 6.5f else 5f)
            if (isApex) {
                spawnShockwave(player.x, player.y, player.radius * 3.4f, 0xFFFFFFFF.toInt(), 0.42f)
                screenShake = screenShake.coerceAtLeast(10f)
            } else {
                screenShake = screenShake.coerceAtLeast(5.5f)
            }
            bannerText = if (isApex) "APEX EVOLUTION: ${newClass.displayName.uppercase()}!" else "EVOLVED: ${newClass.displayName.uppercase()}!"
            bannerTimer = if (isApex) 3.0f else 2.2f
            sound.playEvolve()
        }
    }

    fun toggleAutoFire() { autoFire = !autoFire; sound.playSelect() }
    fun toggleAutoSpin() { autoSpin = !autoSpin; sound.playSelect() }
    fun toggleDroneRepel() { droneRepel = !droneRepel; sound.playSelect() }

    fun setCreatorVerification(verified: Boolean, followerCount: Int, platformLabel: String) {
        synchronized(lock) {
            val eligible = verified && followerCount >= MIN_CREATOR_AUDIENCE
            isCreatorVerified = eligible
            creatorFollowerCount = followerCount.coerceAtLeast(0)
            creatorPlatformLabel = if (eligible) platformLabel else ""
            if (!eligible && creatorMode) {
                creatorMode = false
                creatorRecordingActive = false
                creatorRespawnTimer = 0f
                bannerText = "CREATOR MODE LOCKED (100+ REQUIRED)"
                bannerTimer = 2.4f
            }
        }
    }

    fun toggleCreatorMode(): Boolean = setCreatorMode(!creatorMode)

    fun setCreatorMode(enabled: Boolean): Boolean {
        synchronized(lock) {
            if (enabled && (!isCreatorVerified || creatorFollowerCount < MIN_CREATOR_AUDIENCE)) {
                creatorMode = false
                creatorRecordingActive = false
                bannerText = "CREATOR VERIFICATION REQUIRED (100+)"
                bannerTimer = 2.6f
                return false
            }
            creatorMode = enabled
            creatorRecordingActive = enabled
            creatorRespawnTimer = 0f
            creatorAutoUpgradeTimer = 0.6f
            moveX = 0f
            moveY = 0f
            isFiringInput = false
            if (enabled) {
                creatorRecordTimer = 0f
                creatorRecordedFramesCount = 0
                replayBuffer.clear()
                replayAccum = 0f
                bannerText = "CREATOR MODE • AI BOT RECORDING"
                bannerTimer = 2.6f
            } else {
                bannerText = "MANUAL CONTROL RESTORED"
                bannerTimer = 1.8f
            }
            sound.playSelect()
            return true
        }
    }

    private fun stepCreatorAutopilot(player: TankEntity, dt: Float) {
        creatorAutoUpgradeTimer -= dt
        if (creatorAutoUpgradeTimer > 0f) return
        creatorAutoUpgradeTimer = 0.45f
        // Spend stat points with a balanced combat build so the AI grows steadily
        if (player.statPoints > 0) {
            val priority = listOf(
                StatKind.BULLET_PENETRATION,
                StatKind.BULLET_DAMAGE,
                StatKind.RELOAD,
                StatKind.BULLET_SPEED,
                StatKind.MOVEMENT_SPEED,
                StatKind.MAX_HEALTH,
                StatKind.HEALTH_REGEN,
                StatKind.BODY_DAMAGE
            )
            val pick = priority.firstOrNull { player.stats[it.ordinal] < 7 }
            if (pick != null) {
                player.stats[pick.ordinal]++
                player.statPoints--
            }
        }
        // Automatically evolve tank class using the rebuilt TankRegistry tiers
        val nextChoices = player.tankClass.availableUpgrades(player.level)
        if (nextChoices.isNotEmpty()) {
            val chosen = nextChoices[Random.nextInt(nextChoices.size)]
            player.switchClass(chosen)
            recycleOwnedDrones(player.id)
            player.levelUpPulse = 1.0f
            spawnShockwave(player.x, player.y, player.radius * 3.4f, chosen.cardColor, 0.45f)
            spawnBurstParticles(player.x, player.y, chosen.cardColor, 14, 180f, 5f)
            bannerText = "CREATOR EVOLVED: ${chosen.displayName.uppercase()}"
            bannerTimer = 2.0f
        }
    }

    fun setTheme(theme: ArenaTheme) { arenaTheme = theme }
    fun setSkill(skill: ActiveSkill) { activeSkill = skill; skillCooldownTimer = 0f }

    fun selectBodyUpgrade(body: BodyUpgrade) {
        synchronized(lock) {
            val player = tanks.firstOrNull { it.isPlayer && it.alive } ?: return
            if (!isSandboxControlsActive() && player.level < 60) return
            player.bodyUpgrade = body
            player.hp = player.hp.coerceAtMost(player.maxHp())
            spawnShockwave(player.x, player.y, player.radius * 3.0f, body.colorInt)
            bannerText = "FITTING: ${body.label.uppercase()}"
            bannerTimer = 1.6f
            sound.playEvolve()
        }
    }

    fun activateCelestialSandbox() {
        synchronized(lock) {
            if (!isSandboxControlsActive()) return
            val player = tanks.firstOrNull { it.isPlayer && it.alive } ?: return
            player.isCelestial = !player.isCelestial
            if (player.isCelestial) {
                player.level = 60
                onAchievement(AchievementDef.CELESTIAL)
                screenShake = 14f
                spawnShockwave(player.x, player.y, 260f, 0xFFFFE869.toInt())
                bannerText = "★ CELESTIAL TITAN (LV 60)!"
            } else {
                player.level = 45
                bannerText = "STANDARD SIZE (LV 45)"
            }
            player.hp = player.maxHp()
            bannerTimer = 2.2f
            sound.playEvolve()
        }
    }

    fun pickAmmoModifier(mod: AmmoModifier) {
        synchronized(lock) {
            if (!isSandboxControlsActive()) {
                pendingModifiers = emptyList()
                return
            }
            playerModifiers[mod] = (playerModifiers[mod] ?: 0) + 1
            pendingModifiers = emptyList()
            val player = tanks.firstOrNull { it.isPlayer && it.alive }
            if (player != null) {
                spawnShockwave(player.x, player.y, 145f, mod.colorInt)
                spawnFloatText(player.x, player.y - player.radius - 14f, "+${mod.shortTag}!", mod.colorInt, 22f)
            }
            sound.playEvolve()
        }
    }

    fun openSandboxModifierRoll() {
        synchronized(lock) {
            if (!isSandboxControlsActive()) return
            pendingModifiers = AmmoModifier.entries.shuffled().take(3)
        }
    }

    fun setSquadRole(role: SquadRole) {
        synchronized(lock) {
            squadRole = role
            tanks.firstOrNull { it.isPlayer }?.let { p ->
                p.squadRole = role
                p.hp = p.hp.coerceAtMost(p.maxHp())
            }
        }
    }

    fun getReplayFrames(): List<ReplayFrame> = synchronized(lock) { replayBuffer.toList() }

    fun startMultiplayerMatch(
        name: String,
        room: MultiplayerRoom,
        chosenTeam: TeamColor,
        chosenTheme: ArenaTheme,
        chosenSkill: ActiveSkill,
        role: SquadRole,
        chassis: GarageChassis,
        turret: GarageTurret,
        gadget: GarageGadget,
        startLevel: Int = 0
    ) {
        val mode = GameMode.entries.firstOrNull { it.name == room.gameMode } ?: GameMode.TEAMS_4
        synchronized(lock) {
            isMultiplayerMatch = true
            activeRoomCode = room.roomCode
            applyMultiplayerBossSchedule(room.matchSeed)
        }
        startNewMatch(
            name = name,
            mode = mode,
            chosenTeam = chosenTeam,
            startLevel = startLevel,
            chosenSkill = chosenSkill,
            chosenTheme = chosenTheme,
            role = role,
            chassis = chassis,
            turret = turret,
            gadget = gadget,
            seed = room.matchSeed.toInt().coerceIn(1, 9999999)
        )
    }

    fun respawnAfterDeath(targetLevel: Int, labelSuffix: String = "") {
        synchronized(lock) {
            val prevPlayer = tanks.firstOrNull { it.isPlayer }
            val preservedTeam = prevPlayer?.team ?: preferredTeam.takeIf { gameMode.activeTeams().isNotEmpty() }
            val safeLv = targetLevel.coerceIn(0, 60)
            val isSandbox = gameMode == GameMode.SANDBOX
            val (px, py) = if (isSandbox) {
                worldWidth * 0.5f to worldHeight * 0.5f
            } else {
                spawnPointForTeam(preservedTeam)
            }

            compactAndRecycle(tanks, tankPool) { !it.isPlayer }
            for (i in 0 until maxPetSlots) {
                petEntities[i].initialized = false
                petFireTimers[i] = 0.25f + i * 0.08f
            }
            val player = acquireTank(
                id = nextId++,
                name = playerName,
                isPlayer = true,
                x = px,
                y = py,
                tankClass = equippedTurret.starterClass,
                team = preservedTeam,
                fillColor = if (isSandbox) preferredTeam.fillColor else (preservedTeam?.fillColor ?: 0xFF00B2E1.toInt()),
                strokeColor = if (isSandbox) preferredTeam.strokeColor else (preservedTeam?.strokeColor ?: 0xFF0085A8.toInt())
            )
            player.squadRole = squadRole
            player.chassisHpMult = 1f
            player.chassisSpeedMult = 1f
            player.chassisArmor = 0f
            player.turretReloadMult = 1f
            player.turretSpeedMult = 1f
            player.turretDamageMult = 1f
            player.bodyUpgrade = BodyUpgrade.NONE
            if (!isSandbox) {
                playerModifiers.clear()
                pendingModifiers = emptyList()
            }
            player.level = safeLv
            player.isCelestial = safeLv >= 60
            player.score = player.currentLevelFloorScore()
            lastAwardedCoinStep = player.score / WORLD_MATCH_COIN_SCORE_STEP
            player.statPoints = if (isSandbox) 33 else computeStatPointsForLevel(safeLv)
            player.spawnShieldTimer = 3.5f
            player.hp = player.maxHp()
            tanks.add(0, player)

            camX = px
            camY = py
            camZoom = 1f
            moveX = 0f
            moveY = 0f
            isFiringInput = false
            lastDeathHandled = false
            lastKillerName = ""
            skillCooldownTimer = 0f
            phase = DiepPhase.PLAYING
            bannerText = if (labelSuffix.isNotEmpty()) {
                "RESPAWNED LV $safeLv • $labelSuffix"
            } else {
                "RESPAWNED AT LV $safeLv!"
            }
            bannerTimer = 2.6f
            spawnShockwave(px, py, 110f, 0xFF43FF91.toInt())
        }
    }

    fun clearMultiplayerFlag() {
        synchronized(lock) {
            isMultiplayerMatch = false
            activeRoomCode = ""
            isOfflineFallbackSession = false
            fallbackRoomCode = ""
            antiCheatMonitor.reset()
            compactAndRecycle(tanks, tankPool) { !it.isRemotePlayer }
            countryBotPool.setRealPlayers(selectedCountryCode, currentRealPlayersInMatch())
            maintainAiPopulation()
        }
    }

    fun captureSessionSnapshot(): SessionSnapshot? {
        synchronized(lock) {
            val player = tanks.firstOrNull { it.isPlayer } ?: return null
            return SessionSnapshot(
                roomCode = activeRoomCode.ifEmpty { fallbackRoomCode },
                gameMode = gameMode,
                matchSeed = matchSeed,
                team = player.team,
                tankClass = player.tankClass,
                score = player.score,
                level = player.level,
                kills = player.kills,
                x = player.x,
                y = player.y,
                hp = player.hp
            )
        }
    }

    fun enterOnlineSimulationFromSnapshot(roomCode: String, snapshot: SessionSnapshot?) {
        synchronized(lock) {
            isMultiplayerMatch = true
            isOfflineFallbackSession = false
            activeRoomCode = roomCode
            fallbackRoomCode = ""
            // Clear temporary offline sandbox archetype bots when rejoining synced multiplayer
            compactAndRecycle(tanks, tankPool) { it.isPlayer || it.isRemotePlayer || it.isBoss || it.isArenaCloser }
            val player = tanks.firstOrNull { it.isPlayer && it.alive }
            if (player != null && snapshot != null && snapshot.roomCode == roomCode) {
                player.x = snapshot.x.coerceIn(80f, worldWidth - 80f)
                player.y = snapshot.y.coerceIn(80f, worldHeight - 80f)
                player.score = player.score.coerceAtLeast(snapshot.score)
                player.level = player.level.coerceAtLeast(snapshot.level)
                player.kills = player.kills.coerceAtLeast(snapshot.kills)
                player.hp = snapshot.hp.coerceIn(1f, player.maxHp())
                if (player.tankClass != snapshot.tankClass) {
                    player.tankClass = snapshot.tankClass
                    player.barrelCooldowns = FloatArray(player.tankClass.barrels.size)
                    player.barrelRecoils = FloatArray(player.tankClass.barrels.size)
                }
            }
            countryBotPool.setRealPlayers(selectedCountryCode, currentRealPlayersInMatch())
        }
    }

    fun enterOfflineSandboxFromSnapshot(
        snapshot: SessionSnapshot?,
        fallbackFromRoomCode: String
    ) {
        synchronized(lock) {
            isMultiplayerMatch = false
            isOfflineFallbackSession = fallbackFromRoomCode.isNotEmpty()
            fallbackRoomCode = fallbackFromRoomCode
            activeRoomCode = ""
            compactAndRecycle(tanks, tankPool) { !it.isRemotePlayer }

            val player = tanks.firstOrNull { it.isPlayer && it.alive }
            if (player != null && snapshot != null) {
                player.x = snapshot.x.coerceIn(80f, worldWidth - 80f)
                player.y = snapshot.y.coerceIn(80f, worldHeight - 80f)
                player.score = player.score.coerceAtLeast(snapshot.score)
                player.level = player.level.coerceAtLeast(snapshot.level)
                player.kills = player.kills.coerceAtLeast(snapshot.kills)
                player.hp = snapshot.hp.coerceIn(1f, player.maxHp())
            }

            if (isOfflineFallbackSession) {
                sandboxGodMode = sandboxConfig.unlimitedHealth
                if (player != null) {
                    player.sandboxSpeedMult = sandboxConfig.speedMultiplier
                    player.sandboxBulletPowerMult = sandboxConfig.bulletPowerMultiplier
                }
                if (phase == DiepPhase.PLAYING) {
                    syncSandboxBotsToConfig()
                }
            }
            countryBotPool.setRealPlayers(selectedCountryCode, currentRealPlayersInMatch())
        }
    }

    fun applySandboxConfig(config: OfflineSandboxConfig, resyncBots: Boolean = true) {
        val clean = config.clamped()
        synchronized(lock) {
            val prevDiff = sandboxConfig.botDifficulty
            val prevBehav = sandboxConfig.botBehavior
            sandboxConfig = clean
            if (isSandboxControlsActive()) {
                sandboxGodMode = clean.unlimitedHealth
                tanks.firstOrNull { it.isPlayer && it.alive }?.let { p ->
                    p.sandboxSpeedMult = clean.speedMultiplier
                    p.sandboxBulletPowerMult = clean.bulletPowerMultiplier
                    if (clean.unlimitedHealth) p.hp = p.maxHp()
                }
                if (resyncBots && phase == DiepPhase.PLAYING) {
                    syncSandboxBotsToConfig(
                        reapplyArchetype = prevDiff != clean.botDifficulty,
                        reapplyBehavior = prevBehav != clean.botBehavior
                    )
                }
            }
        }
    }

    private fun resolveEffectiveBehavior(configured: BotBehavior): BotBehavior = when (configured) {
        BotBehavior.RANDOM -> if (Random.nextBoolean()) BotBehavior.AGGRESSIVE else BotBehavior.PASSIVE
        else -> configured
    }

    private fun syncSandboxBotsToConfig(
        reapplyArchetype: Boolean = false,
        reapplyBehavior: Boolean = false
    ) {
        val targetCount = sandboxConfig.botCount.coerceIn(1, 50)
        val isCustomBot: (TankEntity) -> Boolean = {
            !it.isPlayer && !it.isRemotePlayer && !it.isBoss && !it.isArenaCloser && it.alive
        }
        val activeBots = tanks.filter(isCustomBot)
        if (reapplyArchetype || reapplyBehavior) {
            for (bot in activeBots) {
                if (reapplyArchetype) {
                    bot.botArchetype = sandboxConfig.botDifficulty
                    bot.isEasyBot = sandboxConfig.botDifficulty == BotArchetype.EASY
                }
                if (reapplyBehavior) {
                    bot.botBehavior = resolveEffectiveBehavior(sandboxConfig.botBehavior)
                }
            }
        }
        if (activeBots.size > targetCount) {
            var toRemove = activeBots.size - targetCount
            val it = tanks.iterator()
            while (it.hasNext() && toRemove > 0) {
                val t = it.next()
                if (isCustomBot(t)) {
                    it.remove()
                    tankPool.release(t)
                    toRemove--
                }
            }
            recycleOrphanedProjectiles()
        } else if (activeBots.size < targetCount) {
            val activeTeams = gameMode.activeTeams()
            val playerTeam = tanks.firstOrNull { it.isPlayer }?.team
            val enemyTeams = activeTeams.filter { it != playerTeam }.ifEmpty { activeTeams }
            val toAdd = targetCount - activeBots.size
            repeat(toAdd) { idx ->
                val team = if (enemyTeams.isNotEmpty()) enemyTeams[(activeBots.size + idx) % enemyTeams.size] else null
                spawnArchetypeBot(team, sandboxConfig.botDifficulty, sandboxConfig.botBehavior)
            }
        }
    }

    fun showTransientBanner(message: String, durationSec: Float = 3.0f) {
        synchronized(lock) {
            bannerText = message
            bannerTimer = durationSec
        }
    }

    fun applyRemotePlayers(remotePlayers: List<RoomPlayer>, localUid: String) {
        val detectedThreats = mutableListOf<LocalThreatEvent>()
        synchronized(lock) {
            if (!isMultiplayerMatch) return
            val activeRemoteUids = remotePlayers.filter { it.uid != localUid }.map { it.uid }.toSet()
            compactAndRecycle(tanks, tankPool) { !it.isRemotePlayer || it.remoteUid in activeRemoteUids }
            val isSandbox = gameMode == GameMode.SANDBOX
            for (rawRp in remotePlayers) {
                if (rawRp.uid == localUid) continue
                val checked = antiCheatMonitor.inspectRemotePlayer(rawRp, activeRoomCode, isSandbox, maxWorldWidth = worldWidth, maxWorldHeight = worldHeight)
                checked.threat?.let { detectedThreats.add(it) }
                if (checked.quarantined) {
                    compactAndRecycle(tanks, tankPool) { !(it.isRemotePlayer && it.remoteUid == rawRp.uid) }
                    continue
                }
                val rp = checked.player
                val existing = tanks.firstOrNull { it.isRemotePlayer && it.remoteUid == rp.uid }
                val rpTeam = TeamColor.entries.firstOrNull { it.name == rp.team }
                val rpClass = TankClass.findByName(rp.tankClass) ?: TankClass.TANK
                val rpRole = SquadRole.entries.firstOrNull { it.name == rp.squadRole } ?: SquadRole.DPS
                if (existing == null) {
                    val spawned = acquireTank(
                        id = nextId++,
                        name = rp.displayName.take(14),
                        isPlayer = false,
                        x = rp.x.toFloat().coerceIn(80f, worldWidth - 80f),
                        y = rp.y.toFloat().coerceIn(80f, worldHeight - 80f),
                        tankClass = rpClass,
                        team = rpTeam,
                        fillColor = rpTeam?.fillColor ?: 0xFF00E5FF.toInt(),
                        strokeColor = rpTeam?.strokeColor ?: 0xFF00838F.toInt()
                    ).apply {
                        isRemotePlayer = true
                        remoteUid = rp.uid
                        netTargetX = x
                        netTargetY = y
                        netTargetAngle = rp.angle.toFloat()
                        netFiring = rp.firing
                        angleRad = rp.angle.toFloat()
                        squadRole = rpRole
                        level = rp.level.toInt().coerceIn(0, 60)
                        score = rp.score.toInt().coerceAtLeast(0)
                        kills = rp.kills.toInt().coerceAtLeast(0)
                        hp = rp.hp.toFloat().coerceAtLeast(0f)
                        alive = rp.alive
                        spawnShieldTimer = 0f
                    }
                    tanks.add(spawned)
                } else {
                    existing.name = rp.displayName.take(14)
                    if (existing.tankClass != rpClass) {
                        existing.tankClass = rpClass
                        existing.barrelCooldowns = FloatArray(rpClass.barrels.size)
                        existing.barrelRecoils = FloatArray(rpClass.barrels.size)
                    }
                    existing.team = rpTeam
                    existing.fillColor = rpTeam?.fillColor ?: 0xFF00E5FF.toInt()
                    existing.strokeColor = rpTeam?.strokeColor ?: 0xFF00838F.toInt()
                    existing.squadRole = rpRole
                    existing.netTargetX = rp.x.toFloat().coerceIn(60f, worldWidth - 60f)
                    existing.netTargetY = rp.y.toFloat().coerceIn(60f, worldHeight - 60f)
                    existing.netTargetAngle = rp.angle.toFloat()
                    existing.netFiring = rp.firing
                    existing.level = rp.level.toInt().coerceIn(0, 60)
                    existing.score = rp.score.toInt().coerceAtLeast(0)
                    existing.kills = rp.kills.toInt().coerceAtLeast(0)
                    existing.hp = rp.hp.toFloat().coerceIn(0f, existing.maxHp())
                    existing.alive = rp.alive
                }
            }
            countryBotPool.setRealPlayers(selectedCountryCode, currentRealPlayersInMatch())
            maintainAiPopulation()
        }
        val callback = onCheatDetected
        if (callback != null) {
            for (t in detectedThreats) callback(t)
        }
    }

    fun exportLocalPlayerState(): LocalSyncSnapshot? = synchronized(lock) {
        val p = tanks.firstOrNull { it.isPlayer } ?: return null
        LocalSyncSnapshot(
            x = p.x,
            y = p.y,
            angle = p.angleRad,
            hp = p.hp,
            maxHp = p.maxHp(),
            score = p.score,
            level = p.level,
            kills = p.kills,
            tankClass = p.tankClass.name,
            firing = if (creatorMode) p.aiWantFire else (isFiringInput || autoFire),
            alive = p.alive
        )
    }

    fun triggerActiveSkill() {
        synchronized(lock) {
            val player = tanks.firstOrNull { it.isPlayer && it.alive } ?: return
            val ability = player.tankClass.ability
            if (ability.cooldownSec <= 0f || player.classAbilityCooldown > 0f) return
            val ax = cos(player.angleRad)
            val ay = sin(player.angleRad)
            when (ability.kind) {
                SecondaryMechanicKind.REPULSE_PULSE,
                SecondaryMechanicKind.POLARITY_FLIP -> {
                    val r = ability.effectRadiusPx.coerceAtLeast(150f)
                    val r2 = r * r
                    tankGrid.forEachInRadius(player.x, player.y, r + 40f) { foe ->
                        if (foe.alive && isEnemy(player.team, player.id, foe.team, foe.id)) {
                            val d2 = distSq(player.x, player.y, foe.x, foe.y)
                            if (d2 < r2) {
                                val d = sqrt(d2).coerceAtLeast(1f)
                                val force = if (ability.kind == SecondaryMechanicKind.POLARITY_FLIP) 620f else 420f
                                foe.vx += ((foe.x - player.x) / d) * force
                                foe.vy += ((foe.y - player.y) / d) * force
                            }
                        }
                    }
                    bulletGrid.forEachInRadius(player.x, player.y, r) { b ->
                        if (b.alive && isEnemy(player.team, player.id, b.team, b.ownerId)) {
                            val d2 = distSq(player.x, player.y, b.x, b.y)
                            if (d2 < r2) {
                                val d = sqrt(d2).coerceAtLeast(1f)
                                b.vx = ((b.x - player.x) / d) * 480f
                                b.vy = ((b.y - player.y) / d) * 480f
                            }
                        }
                    }
                    if (ability.dashDistancePx > 0f) {
                        player.vx = ax * 760f
                        player.vy = ay * 760f
                        player.dashTimer = 0.24f
                    }
                    spawnShockwave(player.x, player.y, r, 0xFF7C4DFF.toInt(), 0.42f)
                    spawnBurstParticles(player.x, player.y, 0xFFB388FF.toInt(), 14, 220f, 4.5f)
                    bannerText = "${ability.label.uppercase()}!"
                }
                SecondaryMechanicKind.WELL_DETONATE,
                SecondaryMechanicKind.SINGULARITY_COLLAPSE -> {
                    val range = if (ability.kind == SecondaryMechanicKind.SINGULARITY_COLLAPSE) 240f else 170f
                    val wx = (player.x + ax * range).coerceIn(80f, worldWidth - 80f)
                    val wy = (player.y + ay * range).coerceIn(80f, worldHeight - 80f)
                    player.gravityWellX = wx
                    player.gravityWellY = wy
                    player.gravityWellRadius = ability.effectRadiusPx.coerceAtLeast(185f)
                    player.gravityWellTimer = ability.durationSec.coerceAtLeast(3.0f)
                    spawnShockwave(wx, wy, player.gravityWellRadius, 0xFF7C4DFF.toInt(), 0.55f)
                    spawnBurstParticles(wx, wy, 0xFFD1C4E9.toInt(), 16, 200f, 4.8f)
                    if (ability.kind == SecondaryMechanicKind.SINGULARITY_COLLAPSE) {
                        val r2 = player.gravityWellRadius * player.gravityWellRadius
                        tankGrid.forEachInRadius(wx, wy, player.gravityWellRadius + 32f) { foe ->
                            if (foe.alive && isEnemy(player.team, player.id, foe.team, foe.id) && distSq(wx, wy, foe.x, foe.y) < r2) {
                                damageTank(foe, player.bulletDamage() * 2.1f, player)
                            }
                        }
                    }
                    bannerText = "${ability.label.uppercase()}!"
                }
                SecondaryMechanicKind.CHIME_FIELD,
                SecondaryMechanicKind.TIME_BUBBLE,
                SecondaryMechanicKind.TEMPORAL_SNARE,
                SecondaryMechanicKind.ZERO_TIME_SURGE -> {
                    val tx = if (ability.kind == SecondaryMechanicKind.CHIME_FIELD) player.x else (player.x + ax * 130f).coerceIn(80f, worldWidth - 80f)
                    val ty = if (ability.kind == SecondaryMechanicKind.CHIME_FIELD) player.y else (player.y + ay * 130f).coerceIn(80f, worldHeight - 80f)
                    player.timeBubbleX = tx
                    player.timeBubbleY = ty
                    player.timeBubbleRadius = ability.effectRadiusPx.coerceAtLeast(155f)
                    player.timeBubbleTimer = ability.durationSec.coerceAtLeast(2.6f)
                    if (ability.kind == SecondaryMechanicKind.ZERO_TIME_SURGE) {
                        player.overclockTimer = 3.0f
                        player.vx = ax * 680f
                        player.vy = ay * 680f
                        player.dashTimer = 0.22f
                    }
                    spawnShockwave(tx, ty, player.timeBubbleRadius, 0xFFFFB300.toInt(), 0.48f)
                    spawnBurstParticles(tx, ty, 0xFFFFE082.toInt(), 14, 180f, 4.2f)
                    bannerText = "${ability.label.uppercase()}!"
                }
                SecondaryMechanicKind.FADE_FLICKER,
                SecondaryMechanicKind.GHOST_VEIL,
                SecondaryMechanicKind.DECOY_PULSE,
                SecondaryMechanicKind.DIMENSIONAL_SLIP -> {
                    player.phaseVeilTimer = ability.durationSec.coerceAtLeast(1.6f)
                    player.invisAlpha = 0.22f
                    if (ability.dashDistancePx > 0f) {
                        spawnBurstParticles(player.x, player.y, 0xFFE040FB.toInt(), 10, 160f, 4f)
                        player.x = (player.x + ax * ability.dashDistancePx).coerceIn(48f, worldWidth - 48f)
                        player.y = (player.y + ay * ability.dashDistancePx).coerceIn(48f, worldHeight - 48f)
                        player.vx = ax * 560f
                        player.vy = ay * 560f
                    }
                    if (ability.plasmaDash) player.plasmaDashTimer = 0.30f
                    spawnShockwave(player.x, player.y, player.radius * 2.8f, 0xFFE040FB.toInt(), 0.38f)
                    spawnBurstParticles(player.x, player.y, 0xFFF3E5F5.toInt(), 14, 210f, 4.5f)
                    bannerText = "${ability.label.uppercase()}!"
                }
                SecondaryMechanicKind.RALLY_PING,
                SecondaryMechanicKind.HIVE_CONVERGENCE -> {
                    val isBlink = ability.phaseBlinkDrones
                    val anchorDist = if (isBlink) 300f else 0f
                    val tx = (player.x + ax * anchorDist).coerceIn(48f, worldWidth - 48f)
                    val ty = (player.y + ay * anchorDist).coerceIn(48f, worldHeight - 48f)
                    var count = 0
                    for (i in 0 until drones.size) {
                        val d = drones[i]
                        if (d.alive && d.ownerId == player.id) {
                            spawnBurstParticles(d.x, d.y, 0xFF00E676.toInt(), 4, 100f, 3.5f)
                            val ringAng = count * 0.523f + simTime
                            val rr = if (isBlink) 38f else 78f
                            d.x = (tx + cos(ringAng) * rr).coerceIn(24f, worldWidth - 24f)
                            d.y = (ty + sin(ringAng) * rr).coerceIn(24f, worldHeight - 24f)
                            count++
                        }
                    }
                    if (isBlink) player.overclockTimer = 2.6f
                    spawnShockwave(tx, ty, 110f, 0xFF00E676.toInt(), 0.42f)
                    bannerText = "${ability.label.uppercase()}!"
                }
                SecondaryMechanicKind.REPAIR_PYLON -> {
                    player.repairPylonX = player.x
                    player.repairPylonY = player.y
                    player.repairPylonTimer = ability.durationSec.coerceAtLeast(4.5f)
                    spawnShockwave(player.x, player.y, ability.effectRadiusPx.coerceAtLeast(155f), 0xFF00E676.toInt(), 0.45f)
                    bannerText = "REPAIR PYLON!"
                }
                SecondaryMechanicKind.OVERCLOCK_PULSE -> {
                    player.overclockTimer = ability.durationSec.coerceAtLeast(3.2f)
                    spawnShockwave(player.x, player.y, 165f, 0xFF00E676.toInt(), 0.42f)
                    spawnBurstParticles(player.x, player.y, 0xFFB9F6CA.toInt(), 14, 210f, 4.5f)
                    bannerText = "OVERCLOCK!"
                }
                SecondaryMechanicKind.SHOCK_PING,
                SecondaryMechanicKind.KINETIC_RAM,
                SecondaryMechanicKind.SHOCKWAVE_ANCHOR,
                SecondaryMechanicKind.DOMAIN_FORTRESS -> {
                    val r = ability.effectRadiusPx.coerceAtLeast(155f)
                    val r2 = r * r
                    if (ability.plasmaDash) {
                        player.vx = ax * 920f
                        player.vy = ay * 920f
                        player.plasmaDashTimer = 0.30f
                    }
                    val blastDmg = player.bulletDamage() * if (ability.kind == SecondaryMechanicKind.DOMAIN_FORTRESS) 2.2f else 1.45f
                    tankGrid.forEachInRadius(player.x, player.y, r + 40f) { foe ->
                        if (foe.alive && isEnemy(player.team, player.id, foe.team, foe.id) && distSq(player.x, player.y, foe.x, foe.y) < r2) {
                            damageTank(foe, blastDmg, player)
                            val d = sqrt(distSq(player.x, player.y, foe.x, foe.y)).coerceAtLeast(1f)
                            foe.vx += ((foe.x - player.x) / d) * 420f
                            foe.vy += ((foe.y - player.y) / d) * 420f
                        }
                    }
                    spawnShockwave(player.x, player.y, r, 0xFF00E5FF.toInt(), 0.48f)
                    spawnBurstParticles(player.x, player.y, 0xFF84FFFF.toInt(), 16, 240f, 5f)
                    screenShake = screenShake.coerceAtLeast(6.0f)
                    bannerText = "${ability.label.uppercase()}!"
                }
                SecondaryMechanicKind.NONE -> return
            }
            player.classAbilityCooldown = ability.cooldownSec
            bannerTimer = 1.0f
            sound.playEvolve()
        }
    }

    private fun damageTank(target: TankEntity, rawDamage: Float, attacker: TankEntity?) {
        if (!target.alive || target.spawnShieldTimer > 0f || isInvincible(target)) return
        val armorMult = (1f - target.chassisArmor).coerceIn(0.6f, 1f)
        val phaseMult = if (target.phaseVeilTimer > 0f) 0.5f else 1f
        target.hp -= rawDamage * armorMult * phaseMult
        target.hitFlash = 1f
        target.lastDamageTime = simTime
        if (target.hp <= 0f) killTank(target, attacker)
    }

    private fun spawnFloatText(x: Float, y: Float, text: String, colorInt: Int, size: Float = 19f) {
        if (hasRenderBounds && (x < lastCullLeft - 120f || x > lastCullRight + 120f || y < lastCullTop - 120f || y > lastCullBottom + 120f)) {
            return
        }
        val cap = activeProfile.maxFloatingTexts
        if (floatingTexts.size >= cap && floatingTexts.isNotEmpty()) {
            floatTextPool.release(floatingTexts.removeAt(0))
        }
        val ft = floatTextPool.acquire()
        ft.reset(x, y, text, colorInt, 0.85f, 0.85f, size)
        floatingTexts.add(ft)
    }

    fun selectTankSandbox(newClass: TankClass) {
        synchronized(lock) {
            if (!isSandboxControlsActive()) return
            val player = tanks.firstOrNull { it.isPlayer && it.alive } ?: return
            player.switchClass(newClass)
            recycleOwnedDrones(player.id)
            sandboxTriedClasses.add(newClass)
            if (sandboxTriedClasses.size >= 5) onAchievement(AchievementDef.SANDBOX_PRO)
            bannerText = "${newClass.displayName.uppercase()} EQUIPPED"
            bannerTimer = 1.6f
            sound.playEvolve()
        }
    }

    fun cycleTankSandbox(delta: Int) {
        synchronized(lock) {
            if (!isSandboxControlsActive()) return
            val player = tanks.firstOrNull { it.isPlayer && it.alive } ?: return
            val all = TankClass.entries
            val cur = all.indexOf(player.tankClass).coerceAtLeast(0)
            val nextIdx = (cur + delta + all.size) % all.size
            val next = all[nextIdx]
            player.switchClass(next)
            recycleOwnedDrones(player.id)
            sandboxTriedClasses.add(next)
            if (sandboxTriedClasses.size >= 5) onAchievement(AchievementDef.SANDBOX_PRO)
            bannerText = "${next.displayName.uppercase()} (${nextIdx + 1}/${all.size})"
            bannerTimer = 1.4f
            sound.playSelect()
        }
    }

    fun toggleGodMode() {
        synchronized(lock) {
            if (!isSandboxControlsActive()) return
            sandboxGodMode = !sandboxGodMode
            sandboxConfig = sandboxConfig.copy(unlimitedHealth = sandboxGodMode)
            val player = tanks.firstOrNull { it.isPlayer && it.alive }
            if (sandboxGodMode && player != null) player.hp = player.maxHp()
            bannerText = if (sandboxGodMode) "UNLIMITED HEALTH: ON" else "UNLIMITED HEALTH: OFF"
            bannerTimer = 1.4f
            sound.playSelect()
        }
    }

    fun maxAllStats() {
        synchronized(lock) {
            if (!isSandboxControlsActive()) return
            val player = tanks.firstOrNull { it.isPlayer && it.alive } ?: return
            for (i in player.stats.indices) player.stats[i] = 7
            player.statPoints = 0
            player.hp = player.maxHp()
            bannerText = "ALL STATS MAXED!"
            bannerTimer = 1.5f
            sound.playEvolve()
        }
    }

    fun resetAllStats() {
        synchronized(lock) {
            if (!isSandboxControlsActive()) return
            val player = tanks.firstOrNull { it.isPlayer && it.alive } ?: return
            for (i in player.stats.indices) player.stats[i] = 0
            player.statPoints = 33
            player.hp = player.maxHp()
            bannerText = "STATS RESET (33 PTS)"
            bannerTimer = 1.5f
            sound.playSelect()
        }
    }

    fun setSandboxTankColor(team: TeamColor) {
        synchronized(lock) {
            preferredTeam = team
            if (!isSandboxControlsActive()) return
            val player = tanks.firstOrNull { it.isPlayer && it.alive } ?: return
            player.fillColor = team.fillColor
            player.strokeColor = team.strokeColor
            for (d in drones) { if (d.ownerId == player.id) d.alive = false }
            sound.playSelect()
        }
    }

    fun spawnDummyBot() {
        synchronized(lock) {
            if (!isSandboxControlsActive() || tanks.count { !it.isPlayer && !it.isRemotePlayer && !it.isBoss && !it.isArenaCloser && it.alive } >= 50) return
            val player = tanks.firstOrNull { it.isPlayer && it.alive }
            val ang = Random.nextFloat() * 6.283f
            val dist = 260f + Random.nextFloat() * 160f
            val bx = ((player?.x ?: (worldWidth * 0.5f)) + cos(ang) * dist).coerceIn(100f, worldWidth - 100f)
            val by = ((player?.y ?: (worldHeight * 0.5f)) + sin(ang) * dist).coerceIn(100f, worldHeight - 100f)
            val enemyColors = TeamColor.entries.filter { it.fillColor != (player?.fillColor ?: 0) }
            val pickColor = enemyColors.randomOrNull() ?: TeamColor.RED
            val dummy = acquireTank(
                id = nextId++,
                name = "Bot ${tanks.count { !it.isPlayer } + 1}",
                isPlayer = false,
                x = bx,
                y = by,
                tankClass = TankClass.entries.filter { it.tier <= 45 }.random(),
                team = null,
                fillColor = pickColor.fillColor,
                strokeColor = pickColor.strokeColor
            )
            dummy.botArchetype = sandboxConfig.botDifficulty
            dummy.botBehavior = resolveEffectiveBehavior(sandboxConfig.botBehavior)
            dummy.isEasyBot = sandboxConfig.botDifficulty == BotArchetype.EASY
            dummy.level = listOf(15, 30, 45).random()
            dummy.hp = dummy.maxHp()
            tanks.add(dummy)
            bannerText = "SPAWNED ${dummy.botArchetype.label.uppercase()} ${dummy.tankClass.displayName.uppercase()}"
            bannerTimer = 1.4f
            sound.playOrbCollect(2)
        }
    }

    fun spawnSandboxBoss() {
        synchronized(lock) {
            if (!isSandboxControlsActive()) return
            if (tanks.any { it.isBoss && it.alive }) {
                bannerText = "BOSS ALREADY ACTIVE"
                bannerTimer = 1.2f
                return
            }
            val player = tanks.firstOrNull { it.isPlayer && it.alive }
            val ang = player?.angleRad ?: 0f
            val bx = ((player?.x ?: (worldWidth * 0.5f)) + cos(ang) * 420f).coerceIn(140f, worldWidth - 140f)
            val by = ((player?.y ?: (worldHeight * 0.5f)) + sin(ang) * 420f).coerceIn(140f, worldHeight - 140f)
            spawnFallenBoosterBoss(bx, by, isSandboxSpawn = true)
        }
    }

    fun selfDestructSandbox() {
        synchronized(lock) {
            if (!isSandboxControlsActive()) return
            val player = tanks.firstOrNull { it.isPlayer && it.alive } ?: return
            player.x = worldWidth * 0.5f
            player.y = worldHeight * 0.5f
            player.vx = 0f; player.vy = 0f
            player.hp = player.maxHp()
            player.switchClass(TankClass.TANK)
            player.statPoints = 33
            for (i in player.stats.indices) player.stats[i] = 0
            recycleOwnedDrones(player.id)
            bannerText = "RESET TO BASE TANK (LV 45)"
            bannerTimer = 1.6f
            sound.playKo()
        }
    }

    fun spawnAlphaNearPlayer() {
        synchronized(lock) {
            if (!isSandboxControlsActive()) return
            val player = tanks.firstOrNull { it.isPlayer && it.alive }
            val ang = player?.angleRad ?: (Random.nextFloat() * 6.283f)
            val ax = ((player?.x ?: (worldWidth * 0.5f)) + cos(ang) * 260f).coerceIn(120f, worldWidth - 120f)
            val ay = ((player?.y ?: (worldHeight * 0.5f)) + sin(ang) * 260f).coerceIn(120f, worldHeight - 120f)
            shapes.add(
                acquireShape(nextId++, ShapeKind.ALPHA_PENTAGON, ax, ay, Random.nextFloat() * 6.283f, rotSpeed = 0.16f)
            )
            bannerText = "ALPHA PENTAGON SPAWNED"
            bannerTimer = 1.4f
            sound.playCrateBreak()
        }
    }

    fun clearDummyBots() {
        synchronized(lock) {
            if (!isSandboxControlsActive()) return
            compactAndRecycle(tanks, tankPool) { it.isPlayer }
            recycleOrphanedProjectiles()
            bannerText = "BOTS & BOSSES CLEARED"
            bannerTimer = 1.2f
            sound.playSelect()
        }
    }

    fun returnToTitle() {
        synchronized(lock) {
            flushPendingScoreCallbacks()
            isSeasonalMatch = false
            phase = DiepPhase.TITLE
            moveX = 0f; moveY = 0f
            isFiringInput = false
            creatorMode = false
            creatorRecordingActive = false
            creatorRespawnTimer = 0f
        }
    }

    fun flushPendingScoreCallbacks() {
        val delta = pendingRegularScoreDelta
        if (delta > 0) {
            pendingRegularScoreDelta = 0
            onRegularScoreEarned(delta)
        }
        val player = tanks.firstOrNull { it.isPlayer }
        if (isSeasonalMatch && player != null && player.score > lastReportedSeasonalScore) {
            lastReportedSeasonalScore = player.score
            onSeasonalScoreUpdated(player.score, gameMode)
        }
    }

    fun restoreBossSchedule(state: BossScheduleState) {
        synchronized(lock) {
            val now = System.currentTimeMillis()
            bossVariantIndex = ((state.variantIndex % FallenBoosterVariant.entries.size) + FallenBoosterVariant.entries.size) % FallenBoosterVariant.entries.size
            bossActiveUntilEpochMs = if (state.activeUntilEpochMs > now) state.activeUntilEpochMs else 0L
            bossNextSpawnEpochMs = when {
                state.nextSpawnEpochMs > now -> state.nextSpawnEpochMs
                bossActiveUntilEpochMs > now -> bossActiveUntilEpochMs + BOSS_RESPAWN_INTERVAL_MS
                else -> now + BOSS_RESPAWN_INTERVAL_MS
            }
            bossSpawnTimer = ((bossNextSpawnEpochMs - now) / 1000L).toFloat().coerceAtLeast(0f)
        }
    }

    private fun applyMultiplayerBossSchedule(seed: Long) {
        val now = System.currentTimeMillis()
        val cycleMs = BOSS_RESPAWN_INTERVAL_MS + BOSS_ACTIVE_DURATION_MS // 35 min total deterministic cycle
        val offsetMs = ((seed.coerceAtLeast(1L) * 7919L) % cycleMs)
        val shifted = now + offsetMs
        val cycleIdx = (shifted / cycleMs).toInt()
        val posInCycle = shifted % cycleMs
        bossVariantIndex = ((cycleIdx % FallenBoosterVariant.entries.size) + FallenBoosterVariant.entries.size) % FallenBoosterVariant.entries.size
        if (posInCycle < BOSS_RESPAWN_INTERVAL_MS) {
            bossNextSpawnEpochMs = now + (BOSS_RESPAWN_INTERVAL_MS - posInCycle)
            bossActiveUntilEpochMs = 0L
        } else {
            val activeLeftMs = (cycleMs - posInCycle).coerceIn(1_000L, BOSS_ACTIVE_DURATION_MS)
            bossActiveUntilEpochMs = now + activeLeftMs
            bossNextSpawnEpochMs = now // Spawn immediately to join synced active boss window
        }
    }

    private fun isBossEligibleMode(): Boolean =
        gameMode in listOf(
            GameMode.WORLD_MATCH, GameMode.FFA, GameMode.TEAMS_2, GameMode.TEAMS_3, GameMode.TEAMS_4,
            GameMode.MAZE, GameMode.DOMINATION, GameMode.CTF, GameMode.BATTLE_ROYALE
        )

    private fun currentBossScheduleSnapshot(): BossScheduleState = BossScheduleState(
        nextSpawnEpochMs = bossNextSpawnEpochMs,
        activeUntilEpochMs = bossActiveUntilEpochMs,
        variantIndex = bossVariantIndex
    )

    private fun resetBossAfterEnd(nowMs: Long, despawned: Boolean, finishedName: String) {
        bossVariantIndex = (bossVariantIndex + 1) % FallenBoosterVariant.entries.size
        bossActiveUntilEpochMs = 0L
        bossNextSpawnEpochMs = nowMs + BOSS_RESPAWN_INTERVAL_MS
        bossSpawnTimer = BOSS_RESPAWN_INTERVAL_SEC
        if (despawned) {
            bannerText = "${finishedName.uppercase()} DESPAWNED! NEXT IN 30:00"
            bannerTimer = 3.2f
        }
        onBossStateChanged(currentBossScheduleSnapshot())
    }

    private fun spawnFallenBoosterBoss(
        x: Float = worldWidth * 0.5f,
        y: Float = 260f,
        isSandboxSpawn: Boolean = false
    ) {
        val variant = FallenBoosterVariant.byIndex(bossVariantIndex)
        val boss = acquireTank(
            id = nextId++,
            name = variant.displayName,
            isPlayer = false,
            x = x.coerceIn(200f, worldWidth - 200f),
            y = y.coerceIn(200f, worldHeight - 200f),
            tankClass = TankClass.RIFT_STALKER,
            team = null,
            fillColor = variant.bodyColorHex.toInt(),
            strokeColor = variant.strokeColorHex.toInt(),
            isBoss = true
        )
        boss.bossVariant = variant
        boss.bossSpecialTimer = variant.specialIntervalSec * 0.65f
        boss.bossPatrolX = (360f + Random.nextFloat() * (worldWidth - 720f)).coerceIn(260f, worldWidth - 260f)
        boss.bossPatrolY = (360f + Random.nextFloat() * (worldHeight - 720f)).coerceIn(260f, worldHeight - 260f)
        boss.bossPatrolTimer = 6f + Random.nextFloat() * 3f
        boss.hp = boss.maxHp()
        tanks.add(boss)
        val nowMs = System.currentTimeMillis()
        if (!isSandboxSpawn) {
            bossActiveUntilEpochMs = nowMs + BOSS_ACTIVE_DURATION_MS
            onBossStateChanged(currentBossScheduleSnapshot())
        } else {
            bossVariantIndex = (bossVariantIndex + 1) % FallenBoosterVariant.entries.size
        }
        bannerText = "⚠ BOSS: ${variant.displayName.uppercase()} (${variant.abilityLabel.uppercase()})!"
        bannerTimer = 4.0f
        spawnShockwave(boss.x, boss.y, 260f, variant.accentColorHex.toInt(), 0.7f, 0.7f)
        sound.playKo()
    }

    private fun triggerRoundWin(winnerText: String) {
        if (arenaCloserActive) return
        roundWinner = winnerText
        arenaCloserActive = true
        roundEndTimer = 5.5f
        bannerText = "$winnerText — ARENA CLOSERS!"
        bannerTimer = 5.5f
        // Spawn 4 iconic giant yellow invincible Arena Closers sweeping inward!
        val corners = listOf(120f to 120f, worldWidth - 120f to 120f, 120f to worldHeight - 120f, worldWidth - 120f to worldHeight - 120f)
        for ((cx, cy) in corners) {
            tanks.add(
                acquireTank(
                    id = nextId++,
                    name = "Arena Closer",
                    isPlayer = false,
                    x = cx,
                    y = cy,
                    tankClass = TankClass.TANK,
                    team = null,
                    fillColor = 0xFFFFE869.toInt(),
                    strokeColor = 0xFFB8A333.toInt(),
                    isArenaCloser = true
                )
            )
        }
        sound.playEvolve()
    }

    fun step(rawDt: Float) {
        val maxDt = if (graphicsConfig.fpsTarget == FpsTarget.MAX) MAX_FRAME_DT else FIXED_SIM_DT
        val dt = rawDt.coerceIn(0.00001f, maxDt)
        synchronized(lock) {
            if (phase == DiepPhase.PAUSED) return
            simTime += dt
            if (bannerTimer > 0f) bannerTimer = (bannerTimer - dt).coerceAtLeast(0f)
            if (skillCooldownTimer > 0f) skillCooldownTimer = (skillCooldownTimer - dt).coerceAtLeast(0f)
            if (screenShake > 0f) screenShake = (screenShake - dt * 36f).coerceAtLeast(0f)

            for (i in 0 until floatingTexts.size) {
                val ft = floatingTexts[i]
                ft.y -= 42f * dt
                ft.life -= dt
            }
            compactAndRecycle(floatingTexts, floatTextPool) { it.life > 0f }

            for (i in 0 until shockwaves.size) {
                shockwaves[i].life -= dt
            }
            compactAndRecycle(shockwaves, shockwavePool) { it.life > 0f }

            for (i in 0 until lightningArcs.size) {
                lightningArcs[i].life -= dt
            }
            compactAndRecycle(lightningArcs, lightningPool) { it.life > 0f }

            val drag = (1f - dt * 3.8f).coerceAtLeast(0f)
            for (i in 0 until particles.size) {
                val p = particles[i]
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.vx *= drag
                p.vy *= drag
                p.life -= dt
            }
            compactAndRecycle(particles, particlePool) { it.life > 0f }

            // Supply drops disabled outside Sandbox so tanks stay balanced without special power-ups.
            if (phase == DiepPhase.PLAYING && isSandboxControlsActive()) {
                supplyDropTimer -= dt
                if (supplyDropTimer <= 0f) {
                    supplyDropTimer = 22f
                    if (aliveSupplyDropsCount() < 3) {
                        val sx = worldWidth * 0.2f + Random.nextFloat() * worldWidth * 0.6f
                        val sy = worldHeight * 0.2f + Random.nextFloat() * worldHeight * 0.6f
                        val pwr = PowerUpKind.entries.random()
                        val sd = supplyDropPool.acquire()
                        sd.reset(nextId++, sx, sy, pwr)
                        supplyDrops.add(sd)
                        bannerText = "GOLDEN SUPPLY DROP: ${pwr.label}!"
                        bannerTimer = 2.4f
                    }
                }
            }
            for (i in 0 until supplyDrops.size) {
                val sd = supplyDrops[i]
                if (sd.fallTimer > 0f) sd.fallTimer = (sd.fallTimer - dt).coerceAtLeast(0f)
            }
            for (i in 0 until barrels.size) {
                val br = barrels[i]
                br.hitFlash = (br.hitFlash - dt * 5f).coerceAtLeast(0f)
            }
            for (i in 0 until destructibleWalls.size) {
                val dw = destructibleWalls[i]
                dw.hitFlash = (dw.hitFlash - dt * 5f).coerceAtLeast(0f)
            }

            // Healing Beacons tick (grid-accelerated)
            for (i in 0 until beacons.size) {
                val bc = beacons[i]
                bc.life -= dt
                val rSq = bc.radius * bc.radius
                tankGrid.forEachInRadius(bc.x, bc.y, bc.radius + 72f) { ally ->
                    if (ally.alive && (ally.id == bc.ownerId || (ally.team != null && ally.team == bc.team))) {
                        if (distSq(ally.x, ally.y, bc.x, bc.y) < rSq) {
                            val maxH = ally.maxHp()
                            ally.hp = (ally.hp + maxH * 0.16f * dt).coerceAtMost(maxH)
                        }
                    }
                }
            }
            compactAndRecycle(beacons, beaconPool) { it.life > 0f }

            // Proximity Mines tick (grid-accelerated, zero allocations)
            for (i in 0 until mines.size) {
                val m = mines[i]
                if (!m.alive) continue
                m.life -= dt
                m.armTimer = (m.armTimer - dt).coerceAtLeast(0f)
                if (m.life <= 0f) { m.alive = false; continue }
                if (m.armTimer <= 0f) {
                    var trigger = false
                    tankGrid.forEachInRadius(m.x, m.y, 58f + 72f) { cand ->
                        if (!trigger && cand.alive && isEnemy(m.team, m.ownerId, cand.team, cand.id) && distSq(m.x, m.y, cand.x, cand.y) < 58f * 58f) {
                            trigger = true
                        }
                    }
                    if (trigger) {
                        m.alive = false
                        triggerExplosion(m.x, m.y, 195f, 155f, tankById[m.ownerId], 0xFFFF7043.toInt())
                    }
                }
            }
            compactAndRecycle(mines, minePool) { it.alive }

            // Battle Royale Shrinking Storm / Lava Ring! (zero-allocation survivor check)
            if (gameMode == GameMode.BATTLE_ROYALE && phase == DiepPhase.PLAYING && !arenaCloserActive) {
                stormRadius = (stormRadius - dt * 24f).coerceAtLeast(280f)
                val cx = worldWidth * 0.5f; val cy = worldHeight * 0.5f
                val stormSq = stormRadius * stormRadius
                var aliveNonCloser = 0
                var lastSurvivor: TankEntity? = null
                for (i in 0 until tanks.size) {
                    val t = tanks[i]
                    if (!t.alive) continue
                    if (!isInvincible(t) && distSq(t.x, t.y, cx, cy) > stormSq) {
                        t.hp -= (12f + (1f - stormRadius / stormMaxRadius) * 28f) * dt
                        t.hitFlash = 0.45f; t.lastDamageTime = simTime
                        if (t.hp <= 0f) killTank(t, null, "Lava Storm")
                    }
                    if (t.alive && !t.isArenaCloser) {
                        aliveNonCloser++
                        lastSurvivor = t
                    }
                }
                if (aliveNonCloser == 1 && lastSurvivor?.isPlayer == true) {
                    lastMatchVictory = true
                    triggerRoundWin("VICTORY ROYALE!")
                }
            }

            // Tag mode shrinking arena wall! (zero-allocation team check)
            if (gameMode == GameMode.TAG && phase == DiepPhase.PLAYING && !arenaCloserActive) {
                tagShrinkInset = (tagShrinkInset + dt * 9.5f).coerceAtMost(worldWidth * 0.30f)
                tagTeamAliveBuf.fill(false)
                var aliveNonCloser = 0
                var lastTeamIdx = -1
                var distinctTeamCount = 0
                for (i in 0 until tanks.size) {
                    val t = tanks[i]
                    if (!t.alive || t.isArenaCloser) continue
                    aliveNonCloser++
                    val tm = t.team
                    if (!t.isBoss && tm != null) {
                        val ord = tm.ordinal
                        if (!tagTeamAliveBuf[ord]) {
                            tagTeamAliveBuf[ord] = true
                            lastTeamIdx = ord
                            distinctTeamCount++
                        }
                    }
                }
                if (distinctTeamCount == 1 && aliveNonCloser >= 2 && lastTeamIdx >= 0) {
                    triggerRoundWin("${TeamColor.entries[lastTeamIdx].label.uppercase()} TEAM WINS TAG!")
                }
            }

            // Round-end Arena Closer countdown
            if (arenaCloserActive) {
                roundEndTimer -= dt
                if (roundEndTimer <= 0f && phase == DiepPhase.PLAYING) {
                    val p = tanks.firstOrNull { it.isPlayer }
                    lastDeathHandled = true
                    phase = DiepPhase.DEAD
                    onPlayerDied(
                        p?.score ?: 0,
                        p?.level ?: 1,
                        p?.kills ?: 0,
                        roundWinner.ifEmpty { "Arena Closer" },
                        (simTime - matchStartTime).toInt().coerceAtLeast(1)
                    )
                    return
                }
            }

            // Synced 30-minute Fallen Booster Boss spawn + 5-minute active despawn cycle
            if (phase == DiepPhase.PLAYING && !arenaCloserActive && isBossEligibleMode()) {
                val nowMs = System.currentTimeMillis()
                var activeBoss: TankEntity? = null
                for (i in 0 until tanks.size) {
                    val cand = tanks[i]
                    if (cand.isBoss && !cand.isRaidBoss && cand.alive) {
                        activeBoss = cand
                        break
                    }
                }
                if (activeBoss != null) {
                    if (bossActiveUntilEpochMs <= 0L) {
                        bossActiveUntilEpochMs = nowMs + BOSS_ACTIVE_DURATION_MS
                    } else if (nowMs >= bossActiveUntilEpochMs) {
                        val name = activeBoss.bossVariant.displayName
                        spawnShockwave(activeBoss.x, activeBoss.y, 220f, activeBoss.bossVariant.accentColorHex.toInt(), 0.6f, 0.6f)
                        recycleOwnedDrones(activeBoss.id)
                        activeBoss.alive = false
                        activeBoss.deathTimer = 0.35f
                        resetBossAfterEnd(nowMs, despawned = true, finishedName = name)
                    }
                } else {
                    if (nowMs >= bossNextSpawnEpochMs) {
                        val margin = 520f
                        val bx = margin + Random.nextFloat() * (worldWidth - margin * 2f).coerceAtLeast(200f)
                        val by = margin + Random.nextFloat() * (worldHeight - margin * 2f).coerceAtLeast(200f)
                        spawnFallenBoosterBoss(bx, by, isSandboxSpawn = false)
                    }
                    bossSpawnTimer = ((bossNextSpawnEpochMs - nowMs) / 1000L).toFloat().coerceAtLeast(0f)
                }
            }

            shapeSpawnTimer -= dt
            if (shapeSpawnTimer <= 0f) {
                val isMegaWorld = worldWidth >= 10000f
                val humanPlayers = currentRealPlayersInMatch().coerceAtLeast(1)
                val extraHumans = (humanPlayers - 1).coerceAtLeast(0)
                var activeTanks = 0
                for (i in tanks.indices) {
                    val tk = tanks[i]
                    if (tk.alive && !tk.isBoss && !tk.isArenaCloser) activeTanks++
                }
                // Slower, steady refill interval for squares, triangles, and pentagons.
                shapeSpawnTimer = (0.95f / (1f + extraHumans * 0.14f + (activeTanks / 25f) * 0.12f))
                    .coerceIn(0.45f, 0.95f)

                var aliveShapes = 0
                var aliveAlphas = 0
                var aliveCrashers = 0
                for (i in shapes.indices) {
                    val sh = shapes[i]
                    if (!sh.alive) continue
                    aliveShapes++
                    if (sh.kind == ShapeKind.ALPHA_PENTAGON) aliveAlphas++
                    else if (sh.kind == ShapeKind.CRASHER) aliveCrashers++
                }
                val baseMaxShapes = if (isMegaWorld) {
                    2400 + extraHumans * 55
                } else {
                    520 + extraHumans * 25
                }
                val targetMaxShapes = baseMaxShapes.coerceAtMost(if (isMegaWorld) 3600 else 900)
                val targetMaxAlphas = when {
                    isMegaWorld && effectiveQuality() == GraphicsQuality.LOW -> 24
                    isMegaWorld -> (38 + extraHumans / 2).coerceAtMost(52)
                    effectiveQuality() == GraphicsQuality.LOW -> 8
                    else -> (12 + extraHumans / 3).coerceAtMost(18)
                }
                val targetMaxCrashers = when {
                    isMegaWorld && effectiveQuality() == GraphicsQuality.LOW -> 24
                    isMegaWorld -> (36 + extraHumans / 2).coerceAtMost(50)
                    effectiveQuality() == GraphicsQuality.LOW -> 8
                    else -> (14 + extraHumans / 3).coerceAtMost(20)
                }
                if (aliveShapes < targetMaxShapes) {
                    val deficit = targetMaxShapes - aliveShapes
                    if (isMegaWorld && deficit > 250) {
                        shapeSpawnTimer = 0.25f
                    }
                    val batch = (1 + extraHumans / 4 + deficit / 55)
                        .coerceIn(1, if (isMegaWorld) 24 else 4)
                    repeat(batch) {
                        if (Random.nextFloat() < 0.35f) {
                            spawnShapeNearActivePlayer()
                        } else {
                            spawnRandomShape()
                        }
                    }
                }
                if (aliveAlphas < targetMaxAlphas) spawnAlphaPentagon()
                if (aliveCrashers < targetMaxCrashers) spawnCrasher()
            }

            botRespawnTimer -= dt
            if (botRespawnTimer <= 0f) {
                botRespawnTimer = 2.0f
                maintainAiPopulation()
            }

            // Rebuild spatial grids & O(1) tank lookup map once before entity updates (zero allocations)
            shapeGrid.clear()
            for (i in 0 until shapes.size) {
                val s = shapes[i]
                if (s.alive) shapeGrid.insert(s, s.x, s.y)
            }
            tankGrid.clear()
            tankById.clear()
            for (i in 0 until tanks.size) {
                val t = tanks[i]
                tankById[t.id] = t
                if (t.alive) tankGrid.insert(t, t.x, t.y)
            }

            for (i in 0 until tanks.size) updateTank(tanks[i], dt)
            for (i in 0 until shapes.size) updateShape(shapes[i], dt)
            for (i in 0 until bullets.size) updateBullet(bullets[i], dt)
            // Rebuild bullet & drone spatial grids and O(1) bullet map so Aegis defense AI sees live trajectories
            bulletGrid.clear()
            bulletById.clear()
            for (i in 0 until bullets.size) {
                val b = bullets[i]
                if (b.alive) {
                    bulletGrid.insert(b, b.x, b.y)
                    bulletById[b.id] = b
                }
            }
            droneGrid.clear()
            for (i in 0 until drones.size) {
                val d = drones[i]
                if (d.alive) droneGrid.insert(d, d.x, d.y)
            }
            for (i in 0 until traps.size) updateTrap(traps[i], dt)
            for (i in 0 until drones.size) updateDrone(drones[i], dt)
            for (i in 0 until baseDrones.size) updateBaseDrone(baseDrones[i], dt)
            updateActivePet(dt)
            for (i in 0 until dominators.size) updateDominator(dominators[i], dt)
            for (i in 0 until flags.size) updateFlag(flags[i], dt)

            rebuildAuxiliaryGrids()
            resolveCollisions(dt)

            compactAndRecycle(tanks, tankPool) { it.alive || it.isPlayer || it.isRemotePlayer || it.deathTimer > 0f }
            compactAndRecycle(shapes, shapePool) { it.alive || it.deathTimer > 0f }
            compactAndRecycle(bullets, bulletPool) { it.alive || it.fadeTimer > 0f }
            compactAndRecycle(traps, trapPool) { it.alive }
            compactAndRecycle(drones, dronePool) { it.alive }

            var player: TankEntity? = null
            for (i in 0 until tanks.size) {
                val t = tanks[i]
                if (t.isPlayer) {
                    player = t
                    break
                }
            }
            if (phase == DiepPhase.PLAYING && player != null && player.alive) {
                // Extended Scope camera peek toward aim vector for Sniper/Assassin/Stalker/Predator!
                val peek = player.tankClass.scopePeek
                val peekX = if (peek > 0f) cos(player.angleRad) * peek else 0f
                val peekY = if (peek > 0f) sin(player.angleRad) * peek else 0f
                val camAlpha = 1f - exp(-8.0f * dt)
                camX += (player.x + peekX - camX) * camAlpha
                camY += (player.y + peekY - camY) * camAlpha
                val targetZoom = (player.tankClass.fovZoom * 0.995f.pow((player.level - 1).coerceAtLeast(0))).coerceIn(0.50f, 1.0f)
                val zoomAlpha = 1f - exp(-4.2f * dt)
                camZoom += (targetZoom - camZoom) * zoomAlpha
            } else if (phase == DiepPhase.TITLE) {
                camX = worldWidth * 0.5f + cos(simTime * 0.14f) * 340f
                camY = worldHeight * 0.5f + sin(simTime * 0.11f) * 240f
                camZoom = 0.72f
            }

            compactAndRecycle(barrels, barrelPool) { it.alive }
            compactDestructibleWalls()
            compactAndRecycle(supplyDrops, supplyDropPool) { it.alive }

            // Record Kill-Cam / Creator Mode Replay frame (20Hz; up to 30s rolling clip in Creator Mode)
            if (phase == DiepPhase.PLAYING && player != null && player.alive) {
                if (creatorMode) {
                    creatorRecordTimer += dt
                    stepCreatorAutopilot(player, dt)
                }
                replayAccum += dt
                if (replayAccum >= 0.05f) {
                    replayAccum = 0f
                    recordReplayFrame(player)
                }
            }

            if (phase == DiepPhase.PLAYING && player != null && !player.alive) {
                if (creatorMode) {
                    if (creatorRespawnTimer <= 0f) {
                        creatorRespawnTimer = 1.8f
                        bannerText = "CREATOR BOT RESPAWNING..."
                        bannerTimer = 1.6f
                    } else {
                        creatorRespawnTimer -= dt
                        if (creatorRespawnTimer <= 0f) {
                            player.alive = true
                            player.hp = player.maxHp()
                            player.score = 0
                            player.level = 1
                            player.statPoints = 0
                            player.stats.fill(0)
                            player.switchClass(TankClass.TANK)
                            recycleOwnedDrones(player.id)
                            player.x = Random.nextFloat() * (worldWidth - 600f) + 300f
                            player.y = Random.nextFloat() * (worldHeight - 600f) + 300f
                            player.spawnShieldTimer = 2.5f
                            lastDeathHandled = false
                            bannerText = "CREATOR MODE • AI BOT RECORDING"
                            bannerTimer = 1.8f
                        }
                    }
                } else if (!lastDeathHandled) {
                    lastDeathHandled = true
                    phase = DiepPhase.DEAD
                    if (gameMode != GameMode.SANDBOX && player.score > bestScore) bestScore = player.score
                    sound.playDefeat()
                    onPlayerDied(
                        player.score,
                        player.level,
                        player.kills,
                        lastKillerName.ifEmpty { "Enemy Tank" },
                        (simTime - matchStartTime).toInt().coerceAtLeast(1)
                    )
                }
            }

            // Enforce smooth quality caps using pooled recycling so bursts never trigger GC stutter
            val capProf = activeProfile
            while (shockwaves.size > capProf.maxShockwaves) {
                shockwavePool.release(shockwaves.removeAt(0))
            }
            while (floatingTexts.size > capProf.maxFloatingTexts) {
                floatTextPool.release(floatingTexts.removeAt(0))
            }
            while (lightningArcs.size > capProf.maxLightningArcs) {
                lightningPool.release(lightningArcs.removeAt(0))
            }
        }
    }

    private fun isEnemy(teamA: TeamColor?, idA: Int, teamB: TeamColor?, idB: Int): Boolean {
        if (idA == idB) return false
        if (teamA != null && teamB != null && teamA == teamB) return false
        return true
    }

    private fun isInvincible(t: TankEntity): Boolean =
        t.spawnShieldTimer > 0f || t.skillShieldTimer > 0f || t.isArenaCloser || (isSandboxControlsActive() && sandboxGodMode && t.isPlayer)

    private fun aliveSupplyDropsCount(): Int {
        var count = 0
        for (i in 0 until supplyDrops.size) {
            if (supplyDrops[i].alive) count++
        }
        return count
    }

    private fun compactDestructibleWalls() {
        var writeIdx = 0
        val size = destructibleWalls.size
        for (readIdx in 0 until size) {
            val dw = destructibleWalls[readIdx]
            if (dw.alive) {
                if (writeIdx != readIdx) destructibleWalls[writeIdx] = dw
                writeIdx++
            }
        }
        while (destructibleWalls.size > writeIdx) {
            destructibleWalls.removeAt(destructibleWalls.size - 1)
        }
    }

    private fun triggerExplosion(x: Float, y: Float, radius: Float, dmg: Float, owner: TankEntity?, colorInt: Int) {
        spawnShockwave(x, y, radius, colorInt, 0.5f, 0.5f)
        spawnBurstParticles(x, y, colorInt, 12, 240f, 5.5f)
        screenShake = screenShake.coerceAtLeast(12f)
        sound.playKo()
        val rSq = radius * radius
        tankGrid.forEachInRadius(x, y, radius + 72f) { t ->
            if (!t.alive || isInvincible(t)) return@forEachInRadius
            val dSq = distSq(x, y, t.x, t.y)
            if (dSq < rSq) {
                val d = sqrt(dSq)
                val falloff = (1f - d / radius).coerceIn(0.25f, 1f)
                t.hp -= dmg * falloff
                t.hitFlash = 1f; t.lastDamageTime = simTime
                val ang = atan2(t.y - y, t.x - x)
                t.vx += cos(ang) * 420f * falloff; t.vy += sin(ang) * 420f * falloff
                if (t.hp <= 0f) killTank(t, owner, "Explosion")
            }
        }
        shapeGrid.forEachInRadius(x, y, radius + 78f) { s ->
            if (s.alive && distSq(x, y, s.x, s.y) < rSq) {
                s.hp -= dmg; s.hitFlash = 1f
                if (s.hp <= 0f) killShape(s, owner)
            }
        }
        barrelGrid.forEachInRadius(x, y, radius + 30f) { other ->
            if (other.alive && distSq(x, y, other.x, other.y) < rSq) {
                other.hp -= dmg
            }
        }
    }

    private fun recordReplayFrame(player: TankEntity) {
        val range = 680f
        val rangeSq = range * range
        val ents = ArrayList<ReplayEntity>(24)
        tankGrid.forEachInRadius(player.x, player.y, range + 72f) { t ->
            if (!t.alive || distSq(player.x, player.y, t.x, t.y) > rangeSq) return@forEachInRadius
            ents.add(ReplayEntity(t.x, t.y, t.radius, t.angleRad, t.fillColor, t.strokeColor, t.isPlayer, t.isBoss))
        }
        shapeGrid.forEachInRadius(player.x, player.y, range + 78f) { s ->
            if (!s.alive || ents.size > 38 || distSq(player.x, player.y, s.x, s.y) > rangeSq) return@forEachInRadius
            ents.add(ReplayEntity(s.x, s.y, s.kind.radius, s.angleRad, s.kind.fillColor, s.kind.strokeColor, false, false, true, s.kind.sides))
        }
        val blts = ArrayList<ReplayBullet>(32)
        bulletGrid.forEachInRadius(player.x, player.y, range + 40f) { b ->
            if (!b.alive || blts.size > 40 || distSq(player.x, player.y, b.x, b.y) > rangeSq) return@forEachInRadius
            blts.add(ReplayBullet(b.x, b.y, b.radius, b.fillColor))
        }
        replayBuffer.addLast(ReplayFrame(player.x, player.y, ents, blts))
        val maxFrames = if (creatorMode) 600 else 60
        while (replayBuffer.size > maxFrames) replayBuffer.removeFirst()
        if (creatorMode) creatorRecordedFramesCount++
    }

    private fun pushOutOfEnemyBase(x: Float, y: Float, r: Float, team: TeamColor?): Triple<Float, Float, BaseZone?> {
        var nx = x
        var ny = y
        var hitBase: BaseZone? = null
        for (base in baseZones) {
            if (team == base.team) continue
            if (base.contains(nx, ny, margin = r)) {
                val dLeft = if (base.left <= 1f) Float.MAX_VALUE else kotlin.math.abs(nx - (base.left - r))
                val dRight = if (base.right >= worldWidth - 1f) Float.MAX_VALUE else kotlin.math.abs((base.right + r) - nx)
                val dTop = if (base.top <= 1f) Float.MAX_VALUE else kotlin.math.abs(ny - (base.top - r))
                val dBottom = if (base.bottom >= worldHeight - 1f) Float.MAX_VALUE else kotlin.math.abs((base.bottom + r) - ny)
                val m = minOf(dLeft, dRight, dTop, dBottom)
                when (m) {
                    dLeft -> nx = base.left - r
                    dRight -> nx = base.right + r
                    dTop -> ny = base.top - r
                    else -> ny = base.bottom + r
                }
                hitBase = base
            }
        }
        return Triple(nx, ny, hitBase)
    }

    private fun pushOutOfWalls(x: Float, y: Float, r: Float): Pair<Float, Float> {
        var nx = x
        var ny = y
        for (w in walls) {
            val closestX = nx.coerceIn(w.left, w.right)
            val closestY = ny.coerceIn(w.top, w.bottom)
            val dx = nx - closestX
            val dy = ny - closestY
            val d2 = dx * dx + dy * dy
            if (d2 < r * r) {
                val d = sqrt(d2)
                if (d > 0.001f) {
                    val push = r - d
                    nx += (dx / d) * push
                    ny += (dy / d) * push
                } else {
                    val dLeft = nx - w.left
                    val dRight = w.right - nx
                    val dTop = ny - w.top
                    val dBottom = w.bottom - ny
                    val m = minOf(dLeft, dRight, dTop, dBottom)
                    when (m) {
                        dLeft -> nx = w.left - r
                        dRight -> nx = w.right + r
                        dTop -> ny = w.top - r
                        else -> ny = w.bottom + r
                    }
                }
            }
        }
        for (dw in destructibleWalls) {
            if (!dw.alive) continue
            val closestX = nx.coerceIn(dw.left, dw.right)
            val closestY = ny.coerceIn(dw.top, dw.bottom)
            val dx = nx - closestX
            val dy = ny - closestY
            val d2 = dx * dx + dy * dy
            if (d2 < r * r && d2 > 0.001f) {
                val d = sqrt(d2)
                val push = r - d
                nx += (dx / d) * push
                ny += (dy / d) * push
            }
        }
        return nx to ny
    }

    private fun updateTank(t: TankEntity, dt: Float) {
        if (!t.alive) {
            t.deathTimer = (t.deathTimer - dt).coerceAtLeast(0f)
            return
        }
        t.hitFlash = (t.hitFlash - dt * 6f).coerceAtLeast(0f)
        t.levelUpPulse = (t.levelUpPulse - dt * 1.4f).coerceAtLeast(0f)
        t.spawnShieldTimer = (t.spawnShieldTimer - dt).coerceAtLeast(0f)
        t.skillShieldTimer = (t.skillShieldTimer - dt).coerceAtLeast(0f)
        t.dashTimer = (t.dashTimer - dt).coerceAtLeast(0f)
        t.plasmaDashTimer = (t.plasmaDashTimer - dt).coerceAtLeast(0f)
        t.phaseVeilTimer = (t.phaseVeilTimer - dt).coerceAtLeast(0f)
        t.overclockTimer = (t.overclockTimer - dt).coerceAtLeast(0f)
        t.timeSlowTimer = (t.timeSlowTimer - dt).coerceAtLeast(0f)
        t.classAbilityCooldown = (t.classAbilityCooldown - dt).coerceAtLeast(0f)
        t.frostTimer = (t.frostTimer - dt).coerceAtLeast(0f)
        // Gravity Well suction field physics
        if (t.gravityWellTimer > 0f) {
            t.gravityWellTimer = (t.gravityWellTimer - dt).coerceAtLeast(0f)
            val gr = t.gravityWellRadius
            val gr2 = gr * gr
            tankGrid.forEachInRadius(t.gravityWellX, t.gravityWellY, gr) { foe ->
                if (foe.alive && isEnemy(t.team, t.id, foe.team, foe.id)) {
                    val d2 = distSq(t.gravityWellX, t.gravityWellY, foe.x, foe.y)
                    if (d2 in 25f..gr2) {
                        val d = sqrt(d2)
                        foe.vx += ((t.gravityWellX - foe.x) / d) * 460f * dt
                        foe.vy += ((t.gravityWellY - foe.y) / d) * 460f * dt
                    }
                }
            }
            shapeGrid.forEachInRadius(t.gravityWellX, t.gravityWellY, gr) { s ->
                if (s.alive) {
                    val d2 = distSq(t.gravityWellX, t.gravityWellY, s.x, s.y)
                    if (d2 in 25f..gr2) {
                        val d = sqrt(d2)
                        s.vx += ((t.gravityWellX - s.x) / d) * 320f * dt
                        s.vy += ((t.gravityWellY - s.y) / d) * 320f * dt
                    }
                }
            }
        }
        // Time-Dilation Bubble physics (slows enemies & hostile bullets)
        if (t.timeBubbleTimer > 0f) {
            t.timeBubbleTimer = (t.timeBubbleTimer - dt).coerceAtLeast(0f)
            val tr = t.timeBubbleRadius
            val tr2 = tr * tr
            tankGrid.forEachInRadius(t.timeBubbleX, t.timeBubbleY, tr) { foe ->
                if (foe.alive && isEnemy(t.team, t.id, foe.team, foe.id) &&
                    distSq(t.timeBubbleX, t.timeBubbleY, foe.x, foe.y) < tr2
                ) {
                    foe.timeSlowTimer = foe.timeSlowTimer.coerceAtLeast(0.2f)
                }
            }
            bulletGrid.forEachInRadius(t.timeBubbleX, t.timeBubbleY, tr) { b ->
                if (b.alive && isEnemy(t.team, t.id, b.team, b.ownerId) &&
                    distSq(t.timeBubbleX, t.timeBubbleY, b.x, b.y) < tr2
                ) {
                    val drag = (1f - dt * 2.2f).coerceIn(0.6f, 1f)
                    b.vx *= drag
                    b.vy *= drag
                }
            }
        }
        // Repair Pylon beacon healing
        if (t.repairPylonTimer > 0f) {
            t.repairPylonTimer = (t.repairPylonTimer - dt).coerceAtLeast(0f)
            val pr2 = 155f * 155f
            tankGrid.forEachInRadius(t.repairPylonX, t.repairPylonY, 155f) { ally ->
                if (ally.alive && !isEnemy(t.team, t.id, ally.team, ally.id) &&
                    distSq(t.repairPylonX, t.repairPylonY, ally.x, ally.y) < pr2
                ) {
                    ally.hp = (ally.hp + ally.maxHp() * 0.085f * dt).coerceAtMost(ally.maxHp())
                }
            }
        }
        // Paradox Engine / Chronos Sovereign Echo Volley delayed shot
        if (t.echoShotPending > 0) {
            t.echoShotTimer -= dt
            if (t.echoShotTimer <= 0f) {
                t.echoShotPending--
                val bSpd = t.bulletSpeed() * 1.15f
                spawnBullet(
                    ownerId = t.id, team = t.team,
                    x = t.x + cos(t.echoShotAngle) * (t.radius * 1.55f),
                    y = t.y + sin(t.echoShotAngle) * (t.radius * 1.55f),
                    vx = cos(t.echoShotAngle) * bSpd,
                    vy = sin(t.echoShotAngle) * bSpd,
                    radius = (t.radius * 0.28f).coerceAtLeast(7f),
                    hp = t.bulletPenetration() * 0.72f,
                    damage = t.bulletDamage() * 0.68f,
                    fillColor = 0xFFFFE082.toInt(),
                    strokeColor = 0xFFFF8F00.toInt(),
                    life = 1.6f, maxLife = 1.6f, isLaser = true
                )
                t.echoShotTimer = 0.22f
            }
        }
        if (t.powerUpTimer > 0f) {
            t.powerUpTimer = (t.powerUpTimer - dt).coerceAtLeast(0f)
            if (t.powerUpTimer <= 0f) t.activePowerUp = null
        }

        // Magnet XP power-up pulls nearby low-HP shapes closer (spatial grid accelerated)
        if (t.activePowerUp == PowerUpKind.MAGNET_XP) {
            val magRangeSq = 380f * 380f
            shapeGrid.forEachInRadius(t.x, t.y, 440f) { s ->
                if (s.alive) {
                    val d2 = distSq(t.x, t.y, s.x, s.y)
                    if (d2 < magRangeSq) {
                        val d = sqrt(d2).coerceAtLeast(1f)
                        s.vx += ((t.x - s.x) / d) * 320f * dt
                        s.vy += ((t.y - s.y) / d) * 320f * dt
                    }
                }
            }
        }

        // Special Healer passive beam disabled outside Sandbox for fair standard tank combat.
        if (isSandboxControlsActive() && t.squadRole == SquadRole.HEALER && t.team != null) {
            var hurtAlly: TankEntity? = null
            var bestFrac = 0.98f
            val healRangeSq = 280f * 280f
            tankGrid.forEachInRadius(t.x, t.y, 320f) { cand ->
                if (cand.alive && cand.id != t.id && cand.team == t.team && distSq(t.x, t.y, cand.x, cand.y) < healRangeSq) {
                    val frac = cand.hp / cand.maxHp()
                    if (frac < bestFrac) {
                        bestFrac = frac
                        hurtAlly = cand
                    }
                }
            }
            hurtAlly?.let {
                it.hp = (it.hp + it.maxHp() * 0.08f * dt).coerceAtMost(it.maxHp())
            }
        }

        // Speed Boost Pads
        for (i in 0 until boostPads.size) {
            val bp = boostPads[i]
            val rr = bp.radius + t.radius * 0.5f
            if (distSq(t.x, t.y, bp.x, bp.y) < rr * rr) {
                t.vx += cos(bp.angleRad) * 980f * dt
                t.vy += sin(bp.angleRad) * 980f * dt
            }
        }

        // Level 60 Fittings / Body Auras (balanced steady Medic Ring / gentle Heat Coil)
        val auraRadius = t.radius * 2.9f
        val auraRadiusSq = auraRadius * auraRadius
        if (t.bodyUpgrade == BodyUpgrade.HEAL_AURA) {
            if (simTime - t.lastDamageTime > 1.5f) {
                t.hp = (t.hp + t.maxHp() * 0.025f * dt).coerceAtMost(t.maxHp())
            }
            if (t.team != null) {
                tankGrid.forEachInRadius(t.x, t.y, auraRadius + 72f) { ally ->
                    if (ally.alive && ally.id != t.id && ally.team == t.team &&
                        distSq(t.x, t.y, ally.x, ally.y) < auraRadiusSq
                    ) {
                        ally.hp = (ally.hp + ally.maxHp() * 0.03f * dt).coerceAtMost(ally.maxHp())
                    }
                }
            }
        } else if (t.bodyUpgrade == BodyUpgrade.DAMAGE_AURA) {
            tankGrid.forEachInRadius(t.x, t.y, auraRadius + 72f) { foe ->
                if (foe.alive && isEnemy(t.team, t.id, foe.team, foe.id) &&
                    distSq(t.x, t.y, foe.x, foe.y) < auraRadiusSq && !isInvincible(foe)
                ) {
                    foe.hp -= 18f * dt; foe.hitFlash = 0.35f; foe.lastDamageTime = simTime
                    if (foe.hp <= 0f) killTank(foe, t)
                }
            }
            shapeGrid.forEachInRadius(t.x, t.y, auraRadius + 78f) { s ->
                if (s.alive && distSq(t.x, t.y, s.x, s.y) < auraRadiusSq) {
                    s.hp -= 16f * dt; s.hitFlash = 0.3f
                    if (s.hp <= 0f) killShape(s, t)
                }
            }
        }

        // Safe Base Zone healing (base drones handle intruder damage!)
        var inOwnBase = false
        for (base in baseZones) {
            if (base.contains(t.x, t.y) && t.team == base.team) {
                inOwnBase = true
                t.hp = (t.hp + t.maxHp() * 0.25f * dt).coerceAtMost(t.maxHp())
            }
        }

        if (isSandboxControlsActive() && sandboxGodMode && t.isPlayer) {
            t.hp = t.maxHp()
        } else if (!inOwnBase && !t.isArenaCloser) {
            val outOfCombat = (simTime - t.lastDamageTime) > 5f
            val regenMult = if (outOfCombat) 3.8f else 0.7f
            t.hp = (t.hp + t.regenRate() * regenMult * dt).coerceAtMost(t.maxHp())
        }

        if (t.isPlayer) {
            val applySandboxRules = isSandboxControlsActive()
            t.sandboxSpeedMult = if (applySandboxRules) sandboxConfig.speedMultiplier else 1f
            t.sandboxBulletPowerMult = if (applySandboxRules) sandboxConfig.bulletPowerMultiplier else 1f
        }

        var wantFire = false
        var accelX = 0f
        var accelY = 0f

        if (t.isPlayer && phase == DiepPhase.PLAYING && !creatorMode) {
            accelX = moveX
            accelY = moveY
            if (autoSpin) {
                t.angleRad += dt * 2.15f
            } else if (aimX * aimX + aimY * aimY > 0.04f) {
                t.angleRad = atan2(aimY, aimX)
            }
            wantFire = isFiringInput || autoFire
        } else if (t.isArenaCloser) {
            var victim: TankEntity? = null
            var bestD2 = Float.MAX_VALUE
            for (i in 0 until tanks.size) {
                val cand = tanks[i]
                if (!cand.alive || cand.isArenaCloser) continue
                val d2 = distSq(t.x, t.y, cand.x, cand.y)
                if (d2 < bestD2) {
                    bestD2 = d2
                    victim = cand
                }
            }
            if (victim != null) {
                val dx = victim.x - t.x; val dy = victim.y - t.y
                val d = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                t.angleRad = atan2(dy, dx)
                accelX = dx / d; accelY = dy / d
                wantFire = true
            }
        } else if (t.isBoss) {
            val aiOut = updateFallenBoosterBossAi(t, dt)
            accelX = aiOut.first
            accelY = aiOut.second
            wantFire = aiOut.third
        } else if (t.isRemotePlayer) {
            val lerp = 1f - exp(-13.5f * dt)
            t.x += (t.netTargetX - t.x) * lerp
            t.y += (t.netTargetY - t.y) * lerp
            val dAng = wrapAngle(t.netTargetAngle - t.angleRad)
            t.angleRad = wrapAngle(t.angleRad + dAng * lerp)
            wantFire = t.netFiring
        } else {
            updateAiBrain(t, dt)
            accelX = t.aiDirX
            accelY = t.aiDirY
            wantFire = t.aiWantFire
        }

        if (!t.isRemotePlayer) {
            val mag = sqrt(accelX * accelX + accelY * accelY)
            if (mag > 1f) { accelX /= mag; accelY /= mag }

            val spd = t.moveSpeed()
            t.vx += (accelX * spd - t.vx) * (dt * 7.2f).coerceAtMost(1f)
            t.vy += (accelY * spd - t.vy) * (dt * 7.2f).coerceAtMost(1f)

            val inset = if (gameMode == GameMode.TAG) tagShrinkInset else 0f
            var nx = (t.x + t.vx * dt).coerceIn(inset + t.radius, worldWidth - inset - t.radius)
            var ny = (t.y + t.vy * dt).coerceIn(inset + t.radius, worldHeight - inset - t.radius)
            val pushed = pushOutOfWalls(nx, ny, t.radius)
            var finalX = pushed.first
            var finalY = pushed.second
            if (!t.isArenaCloser && gameMode != GameMode.CTF) {
                val basePush = pushOutOfEnemyBase(finalX, finalY, t.radius, t.team)
                if (basePush.third != null) {
                    finalX = basePush.first
                    finalY = basePush.second
                }
            }
            t.x = finalX
            t.y = finalY
        }

        // Multi-phase Omega Core Mega-Boss Logic (Boss Raid)
        if (t.isRaidBoss) {
            val hpFrac = (t.hp / t.maxHp()).coerceIn(0f, 1f)
            val newPhase = when {
                hpFrac < 0.30f -> 3
                hpFrac < 0.65f -> 2
                else -> 1
            }
            if (newPhase > t.raidPhase) {
                t.raidPhase = newPhase
                spawnShockwave(t.x, t.y, 420f, 0xFFFF2E63.toInt(), 0.7f, 0.7f)
                screenShake = 16f
                bannerText = "OMEGA CORE PHASE $newPhase!"
                bannerTimer = 2.8f
                sound.playKo()
            }
            raidSpiralAngle += dt * (1.2f + t.raidPhase * 0.55f)
            raidPatternTimer -= dt
            if (raidPatternTimer <= 0f) {
                raidPatternTimer = if (t.raidPhase == 3) 0.22f else 0.34f
                val spokes = if (t.raidPhase >= 2) 8 else 6
                for (i in 0 until spokes) {
                    val a = raidSpiralAngle + (2.0 * PI * i / spokes).toFloat()
                    spawnBullet(
                        ownerId = t.id, team = t.team,
                        x = t.x + cos(a) * t.radius, y = t.y + sin(a) * t.radius,
                        vx = cos(a) * 330f, vy = sin(a) * 330f,
                        radius = 16f, hp = 28f, damage = 20f,
                        fillColor = 0xFFFF2E63.toInt(), strokeColor = 0xFF8C0E34.toInt(),
                        life = 3.2f, maxLife = 3.2f
                    )
                }
            }
            // Telegraphed sweeping crimson laser beam in Phase 2 & 3!
            if (t.raidPhase >= 2) {
                if (!bossLaser.active) {
                    val target = tanks.firstOrNull { it.alive && it.team == TeamColor.BLUE }
                    if (target != null && Random.nextFloat() < dt * 0.16f) {
                        bossLaser.active = true
                        bossLaser.warningTimer = 1.6f
                        bossLaser.fireTimer = 2.8f
                        bossLaser.angleRad = atan2(target.y - t.y, target.x - t.x) - 0.55f
                        bossLaser.sweepDir = if (Random.nextBoolean()) 1f else -1f
                    }
                } else if (bossLaser.warningTimer > 0f) {
                    bossLaser.warningTimer -= dt
                } else if (bossLaser.fireTimer > 0f) {
                    bossLaser.fireTimer -= dt
                    bossLaser.angleRad += dt * (0.42f + t.raidPhase * 0.08f) * bossLaser.sweepDir
                    // Ray hit check vs squad
                    val lx = cos(bossLaser.angleRad); val ly = sin(bossLaser.angleRad)
                    for (ally in tanks) {
                        if (!ally.alive || ally.team != TeamColor.BLUE || isInvincible(ally)) continue
                        val px = ally.x - t.x; val py = ally.y - t.y
                        val proj = px * lx + py * ly
                        if (proj > 0f && proj < bossLaser.length) {
                            val perp = kotlin.math.abs(px * ly - py * lx)
                            if (perp < ally.radius + 18f) {
                                ally.hp -= 55f * dt; ally.hitFlash = 0.8f; ally.lastDamageTime = simTime
                                if (ally.hp <= 0f) killTank(ally, t, "Omega Laser")
                            }
                        }
                    }
                } else {
                    bossLaser.active = false
                }
            }
        }

        // Invisibility fading for Stalker / Manager / Landmine, Stealth Bushes & Phantom Boss!
        var insideBush = false
        for (i in 0 until bushes.size) {
            val bush = bushes[i]
            if (distSq(t.x, t.y, bush.x, bush.y) < bush.radius * bush.radius) {
                insideBush = true
                break
            }
        }
        t.inBush = insideBush
        val curSpeed = sqrt(t.vx * t.vx + t.vy * t.vy)
        val stealthByClass = t.tankClass.canInvis && curSpeed < 22f && !wantFire
        val stealthByBush = t.inBush && !wantFire && t.hitFlash <= 0.05f
        val stealthByBoss = t.isBoss && t.bossStealthTimer > 0f
        if ((stealthByClass || stealthByBush || stealthByBoss) && (stealthByBoss || t.hitFlash <= 0.05f) && t.carryingFlagTeam == null) {
            t.invisAlpha = (t.invisAlpha - dt * (if (stealthByBush || stealthByBoss) 3.2f else 1.1f)).coerceAtLeast(if (stealthByBoss) 0.18f else 0.14f)
        } else {
            t.invisAlpha = (t.invisAlpha + dt * 3.8f).coerceAtMost(1f)
        }

        val baseReload = t.reloadInterval()
        val startingBurst = wantFire && !t.wasFiring
        val isNecro = t.tankClass == TankClass.NECROMANCER || t.tankClass == TankClass.NEXUS_HIVE
        val autoCount = t.tankClass.autoTurretCount
        val useMultiTurretBarrels = autoCount > 1
        for (i in t.tankClass.barrels.indices) {
            val spec = t.tankClass.barrels[i]
            if (spec.isDecorative) continue
            t.barrelRecoils[i] = (t.barrelRecoils[i] - dt * 5.8f).coerceAtLeast(0f)
            // Multi-turret tanks (Auto 3 / Auto 5) and Orbital Core fire independently via dedicated AI loops below
            if (useMultiTurretBarrels || t.tankClass.ability.orbitalLaserSatellites > 0) continue
            val effWeapon = spec.effectiveWeapon(t.tankClass.weaponType)
            val isDroneBarrel = effWeapon == WeaponType.DRONE || effWeapon == WeaponType.MINION
            val isTrapBarrel = effWeapon == WeaponType.TRAP
            val interval = (baseReload * spec.reloadMult).coerceAtLeast(0.08f)
            // Initialize authentic diep.io barrel stagger offset when beginning a firing burst from idle
            if (startingBurst && !isDroneBarrel && !isTrapBarrel && spec.delay > 0f && t.barrelCooldowns[i] <= 0f) {
                t.barrelCooldowns[i] = spec.delay * interval
            }
            if (t.barrelCooldowns[i] > 0f) {
                t.barrelCooldowns[i] -= dt
            } else if (wantFire || isDroneBarrel) {
                if (isDroneBarrel) {
                    var owned = 0
                    for (di in 0 until drones.size) {
                        val dd = drones[di]
                        if (dd.alive && dd.ownerId == t.id) owned++
                    }
                    // Necromancer primarily converts Squares into drones; keep only slow emergency refill if < 2
                    val allowPassiveSpawn = if (isNecro) owned < 2 else owned < t.tankClass.maxDrones
                    if (allowPassiveSpawn) {
                        spawnDrone(t, spec)
                        t.barrelCooldowns[i] = if (isNecro) interval * 1.9f else interval
                        t.barrelRecoils[i] = 1f
                    } else {
                        t.barrelCooldowns[i] = 0.25f
                    }
                } else if (isTrapBarrel) {
                    fireTrap(t, spec, i)
                    t.barrelCooldowns[i] = interval
                } else {
                    fireBarrel(t, spec, i)
                    t.barrelCooldowns[i] = interval
                }
            }
        }
        t.wasFiring = wantFire

        // Independent multi-turret AI for Auto 3 (3 turrets) & Auto 5 (5 turrets)
        if (useMultiTurretBarrels) {
            val count = autoCount.coerceAtMost(t.autoTurretAngles.size)
            for (ti in 0 until count) {
                val mountAng = t.angleRad + (ti * (2f * PI.toFloat() / count.toFloat()))
                val mx = t.x + cos(mountAng) * (t.radius * 0.56f)
                val my = t.y + sin(mountAng) * (t.radius * 0.56f)
                var targetX = Float.NaN
                var targetY = Float.NaN
                var bestTankD2 = 620f * 620f
                tankGrid.forEachInRadius(mx, my, 640f) { cand ->
                    if (!cand.alive || !isEnemy(t.team, t.id, cand.team, cand.id) || cand.invisAlpha <= 0.3f) return@forEachInRadius
                    val d2 = distSq(mx, my, cand.x, cand.y)
                    if (d2 < bestTankD2) {
                        bestTankD2 = d2; targetX = cand.x; targetY = cand.y
                    }
                }
                if (targetX.isNaN()) {
                    var bestShapeD2 = 480f * 480f
                    shapeGrid.forEachInRadius(mx, my, 500f) { cand ->
                        if (!cand.alive) return@forEachInRadius
                        val d2 = distSq(mx, my, cand.x, cand.y)
                        if (d2 < bestShapeD2) {
                            bestShapeD2 = d2; targetX = cand.x; targetY = cand.y
                        }
                    }
                }
                t.autoTurretCooldowns[ti] = (t.autoTurretCooldowns[ti] - dt).coerceAtLeast(0f)
                if (!targetX.isNaN() && !targetY.isNaN()) {
                    val aimA = atan2(targetY - my, targetX - mx)
                    t.autoTurretAngles[ti] = aimA
                    if (t.autoTurretCooldowns[ti] <= 0f) {
                        t.autoTurretCooldowns[ti] = (baseReload * (0.96f + (ti % 2) * 0.08f)).coerceAtLeast(0.18f)
                        val spdAuto = t.bulletSpeed()
                        val bLife = 2.1f * t.tankClass.stats.bulletRange
                        spawnBullet(
                            ownerId = t.id,
                            team = t.team,
                            x = mx + cos(aimA) * (t.radius * 0.95f),
                            y = my + sin(aimA) * (t.radius * 0.95f),
                            vx = cos(aimA) * spdAuto,
                            vy = sin(aimA) * spdAuto,
                            radius = (t.radius * 0.24f).coerceAtLeast(6.5f),
                            hp = t.bulletPenetration(),
                            damage = t.bulletDamage(),
                            fillColor = t.fillColor,
                            strokeColor = t.strokeColor,
                            life = bLife,
                            maxLife = bLife
                        )
                        if (ti < t.barrelRecoils.size) t.barrelRecoils[ti] = 1f
                        if (t.isPlayer) sound.playShoot(1.08f + Random.nextFloat() * 0.1f)
                    }
                } else {
                    t.autoTurretAngles[ti] = mountAng + sin(simTime * 0.8f + ti) * 0.35f
                }
            }
        }

        // Orbital Core (Lv 60): 4 orbiting laser-turret satellites firing continuous beam bursts
        val satCount = t.tankClass.ability.orbitalLaserSatellites
        if (satCount > 0) {
            val count = satCount.coerceAtMost(t.satelliteAngles.size)
            val orbitR = t.radius * 1.92f
            for (si in 0 until count) {
                val orbitAng = simTime * 1.15f + (si * (2f * PI.toFloat() / count.toFloat()))
                val sx = t.x + cos(orbitAng) * orbitR
                val sy = t.y + sin(orbitAng) * orbitR
                var targetX = Float.NaN
                var targetY = Float.NaN
                var bestD2 = 760f * 760f
                tankGrid.forEachInRadius(sx, sy, 780f) { cand ->
                    if (!cand.alive || !isEnemy(t.team, t.id, cand.team, cand.id) || cand.invisAlpha <= 0.3f) return@forEachInRadius
                    val d2 = distSq(sx, sy, cand.x, cand.y)
                    if (d2 < bestD2) {
                        bestD2 = d2; targetX = cand.x; targetY = cand.y
                    }
                }
                if (targetX.isNaN()) {
                    var bestShapeD2 = 560f * 560f
                    shapeGrid.forEachInRadius(sx, sy, 580f) { cand ->
                        if (!cand.alive) return@forEachInRadius
                        val d2 = distSq(sx, sy, cand.x, cand.y)
                        if (d2 < bestShapeD2) {
                            bestShapeD2 = d2; targetX = cand.x; targetY = cand.y
                        }
                    }
                }
                t.satelliteCooldowns[si] = (t.satelliteCooldowns[si] - dt).coerceAtLeast(0f)
                if (!targetX.isNaN() && !targetY.isNaN()) {
                    val aimA = atan2(targetY - sy, targetX - sx)
                    t.satelliteAngles[si] = aimA
                    if (t.satelliteCooldowns[si] <= 0f) {
                        t.satelliteCooldowns[si] = (baseReload * 0.85f).coerceAtLeast(0.16f)
                        val spdBeam = t.bulletSpeed() * 1.25f
                        val bLife = 1.65f * t.tankClass.stats.bulletRange
                        spawnBullet(
                            ownerId = t.id,
                            team = t.team,
                            x = sx + cos(aimA) * 18f,
                            y = sy + sin(aimA) * 18f,
                            vx = cos(aimA) * spdBeam,
                            vy = sin(aimA) * spdBeam,
                            radius = 7.5f,
                            hp = t.bulletPenetration() * 1.15f,
                            damage = t.bulletDamage(),
                            fillColor = 0xFF40C4FF.toInt(),
                            strokeColor = 0xFF006064.toInt(),
                            life = bLife,
                            maxLife = bLife,
                            isLaser = true
                        )
                        if (t.isPlayer) sound.playShoot(1.22f)
                    }
                } else {
                    t.satelliteAngles[si] = orbitAng + PI.toFloat() * 0.5f
                }
            }
        }

        // Autonomous top-mounted single Auto-Turret (Auto Trapper, Auto Gunner, BodyUpgrade.AUTO_TURRET)
        if ((autoCount == 1) || t.bodyUpgrade == BodyUpgrade.AUTO_TURRET) {
            var targetX = Float.NaN
            var targetY = Float.NaN
            var bestTankD2 = 560f * 560f
            tankGrid.forEachInRadius(t.x, t.y, 580f) { cand ->
                if (!cand.alive || !isEnemy(t.team, t.id, cand.team, cand.id) || cand.invisAlpha <= 0.3f) return@forEachInRadius
                val d2 = distSq(t.x, t.y, cand.x, cand.y)
                if (d2 < bestTankD2) {
                    bestTankD2 = d2
                    targetX = cand.x
                    targetY = cand.y
                }
            }
            if (targetX.isNaN()) {
                var bestShapeD2 = 440f * 440f
                shapeGrid.forEachInRadius(t.x, t.y, 460f) { cand ->
                    if (!cand.alive) return@forEachInRadius
                    val d2 = distSq(t.x, t.y, cand.x, cand.y)
                    if (d2 < bestShapeD2) {
                        bestShapeD2 = d2
                        targetX = cand.x
                        targetY = cand.y
                    }
                }
            }
            val tx = if (targetX.isNaN()) null else targetX
            val ty = if (targetY.isNaN()) null else targetY
            t.autoTurretCooldown = (t.autoTurretCooldown - dt).coerceAtLeast(0f)
            if (tx != null && ty != null) {
                t.autoTurretAngle = atan2(ty - t.y, tx - t.x)
                if (t.autoTurretCooldown <= 0f) {
                    t.autoTurretCooldown = (baseReload * 1.15f).coerceAtLeast(0.20f)
                    val spdAuto = t.bulletSpeed() * 1.05f
                    spawnBullet(
                        ownerId = t.id,
                        team = t.team,
                        x = t.x + cos(t.autoTurretAngle) * (t.radius * 0.85f),
                        y = t.y + sin(t.autoTurretAngle) * (t.radius * 0.85f),
                        vx = cos(t.autoTurretAngle) * spdAuto,
                        vy = sin(t.autoTurretAngle) * spdAuto,
                        radius = (t.radius * 0.25f).coerceAtLeast(6.5f),
                        hp = t.bulletPenetration() * 0.65f,
                        damage = t.bulletDamage() * 0.62f,
                        fillColor = t.fillColor,
                        strokeColor = t.strokeColor,
                        life = 1.9f,
                        maxLife = 1.9f
                    )
                }
            } else {
                t.autoTurretAngle += dt * 1.2f
            }
        }

        // Citadel (Lv 60): orbiting ring of electrified traps that periodically zap enemies within 180px
        if (t.tankClass.maxOrbitTraps > 0) {
            val maxTraps = t.tankClass.maxOrbitTraps.coerceAtMost(aegisSlotUsed.size)
            var activeOrbit = 0
            for (s in 0 until maxTraps) aegisSlotUsed[s] = false
            for (ti in 0 until traps.size) {
                val tr = traps[ti]
                if (tr.alive && tr.isOrbitShield && tr.ownerId == t.id) {
                    activeOrbit++
                    if (tr.orbitSlot in 0 until maxTraps) aegisSlotUsed[tr.orbitSlot] = true
                }
            }

            // Aim top mini-trapper turret toward closest threatening enemy projectile, or sweep evenly
            var threatAngle = Float.NaN
            var bestThreatT = Float.MAX_VALUE
            bulletGrid.forEachInRadius(t.x, t.y, AegisDefenseSystem.AEGIS_DETECTION_RADIUS) { b ->
                if (!b.alive || !isEnemy(t.team, t.id, b.team, b.ownerId)) return@forEachInRadius
                if (AegisDefenseSystem.computeThreatIntercept(t.x, t.y, t.radius, b.x, b.y, b.vx, b.vy, aegisThreatBuf)) {
                    val tClosest = aegisThreatBuf[2]
                    if (tClosest < bestThreatT) {
                        bestThreatT = tClosest
                        threatAngle = atan2(b.y - t.y, b.x - t.x)
                    }
                }
            }
            if (threatAngle.isNaN()) {
                var bestShapeD2 = MINI_TRAPPER_OBSTACLE_DETECT_RADIUS * MINI_TRAPPER_OBSTACLE_DETECT_RADIUS
                shapeGrid.forEachInRadius(t.x, t.y, MINI_TRAPPER_OBSTACLE_DETECT_RADIUS) { cand ->
                    if (!cand.alive) return@forEachInRadius
                    val d2 = distSq(t.x, t.y, cand.x, cand.y)
                    if (d2 < bestShapeD2) {
                        bestShapeD2 = d2
                        threatAngle = atan2(cand.y - t.y, cand.x - t.x)
                    }
                }
            }
            if (!threatAngle.isNaN()) {
                t.miniTrapperAngle = threatAngle
            } else {
                t.miniTrapperAngle += dt * 1.55f
            }

            t.miniTrapperCooldown = (t.miniTrapperCooldown - dt).coerceAtLeast(0f)
            if (activeOrbit < maxTraps && t.miniTrapperCooldown <= 0f) {
                var nextSlot = 0
                for (s in 0 until maxTraps) {
                    if (!aegisSlotUsed[s]) { nextSlot = s; break }
                }
                AegisDefenseSystem.computeMiniTrapperTurretPos(
                    tankX = t.x,
                    tankY = t.y,
                    tankRadius = t.radius,
                    turretAngleRad = t.miniTrapperAngle,
                    out = aegisTurretBuf
                )
                val muzzleX = aegisTurretBuf[2]
                val muzzleY = aegisTurretBuf[3]
                val deploySpd = 240f
                val trap = acquireTrap(
                    id = nextId++,
                    ownerId = t.id,
                    team = t.team,
                    x = muzzleX,
                    y = muzzleY,
                    vx = cos(t.miniTrapperAngle) * deploySpd,
                    vy = sin(t.miniTrapperAngle) * deploySpd,
                    angleRad = t.miniTrapperAngle,
                    hp = (t.bulletPenetration() * t.tankClass.stats.trapHealth * 2.2f)
                        .coerceAtLeast(AegisDefenseSystem.AEGIS_MIN_TRAP_HP),
                    damage = t.bulletDamage() * 1.25f,
                    fillColor = 0xFFFFD54F.toInt(),
                    strokeColor = 0xFF8C6D00.toInt(),
                    life = t.tankClass.stats.trapLifeSec.coerceAtLeast(18f),
                    isOrbitShield = true,
                    orbitSlot = nextSlot,
                    isElectric = t.tankClass.ability.electricTrapShockRangePx > 0f,
                    defenseState = DefenseState.REPOSITION_GUARD
                )
                traps.add(trap)
                t.miniTrapperCooldown = (baseReload * 0.72f).coerceIn(0.22f, 0.45f)
            }
        }
    }

    private fun updateFallenBoosterBossAi(t: TankEntity, dt: Float): Triple<Float, Float, Boolean> {
        val variant = t.bossVariant
        if (t.bossSpecialTimer > 0f) t.bossSpecialTimer -= dt
        if (t.bossStealthTimer > 0f) t.bossStealthTimer -= dt
        if (t.bossDashBurstTimer > 0f) t.bossDashBurstTimer -= dt
        if (t.bossPatrolTimer > 0f) t.bossPatrolTimer -= dt

        // Full-arena roaming waypoint management so the boss never gets stuck in a corner
        val margin = 360f
        val maxX = (worldWidth - margin).coerceAtLeast(margin + 100f)
        val maxY = (worldHeight - margin).coerceAtLeast(margin + 100f)
        val needNewWaypoint = t.bossPatrolTimer <= 0f ||
            t.bossPatrolX < margin * 0.5f || t.bossPatrolX > worldWidth - margin * 0.5f ||
            t.bossPatrolY < margin * 0.5f || t.bossPatrolY > worldHeight - margin * 0.5f ||
            distSq(t.x, t.y, t.bossPatrolX, t.bossPatrolY) < 160f * 160f
        if (needNewWaypoint) {
            var bestX = t.bossPatrolX
            var bestY = t.bossPatrolY
            var bestDist = -1f
            repeat(4) {
                val cx = margin + Random.nextFloat() * (maxX - margin)
                val cy = margin + Random.nextFloat() * (maxY - margin)
                val d = distSq(t.x, t.y, cx, cy)
                if (d > bestDist) {
                    bestDist = d
                    bestX = cx
                    bestY = cy
                }
            }
            t.bossPatrolX = bestX
            t.bossPatrolY = bestY
            t.bossPatrolTimer = 7.5f + Random.nextFloat() * 4f
        }

        // Prioritize the highest-level living tank within range (tie-break by nearest)
        val aggroRangeSq = 1150f * 1150f
        var priorityTarget: TankEntity? = null
        var bestLevel = -1
        var bestTargetDistSq = Float.MAX_VALUE
        for (cand in tanks) {
            if (!cand.alive || cand.id == t.id || cand.isBoss || cand.isArenaCloser || cand.isRaidBoss) continue
            if (cand.invisAlpha < 0.25f) continue
            val dSq = distSq(t.x, t.y, cand.x, cand.y)
            if (dSq > aggroRangeSq) continue
            if (cand.level > bestLevel || (cand.level == bestLevel && dSq < bestTargetDistSq)) {
                bestLevel = cand.level
                bestTargetDistSq = dSq
                priorityTarget = cand
            }
        }

        var moveDx = t.bossPatrolX - t.x
        var moveDy = t.bossPatrolY - t.y
        var aimAngle = atan2(moveDy, moveDx)
        var wantFire = false

        // Always notice nearby obstacles (destructible walls / polygons) along patrol route
        val nearbyWall = destructibleWalls.firstOrNull { it.alive && distSq(t.x, t.y, it.cx, it.cy) < 520f * 520f }
        val nearbyShape = if (nearbyWall == null) {
            shapes.filter { it.alive && distSq(t.x, t.y, it.x, it.y) < 620f * 620f }
                .minByOrNull { distSq(t.x, t.y, it.x, it.y) }
        } else null

        if (priorityTarget != null) {
            val dx = priorityTarget.x - t.x
            val dy = priorityTarget.y - t.y
            val dist = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
            aimAngle = atan2(dy, dx)
            wantFire = true
            val isRammer = variant == FallenBoosterVariant.CLASSIC ||
                variant == FallenBoosterVariant.PHANTOM ||
                variant == FallenBoosterVariant.TITAN
            if (isRammer || dist > 280f) {
                moveDx = dx / dist
                moveDy = dy / dist
            } else {
                // Orbit aggressively while firing
                val sign = if (((t.id + (simTime / 4f).toInt()) % 2) == 0) 1f else -1f
                moveDx = (-dy / dist) * sign * 0.85f + (dx / dist) * 0.15f
                moveDy = (dx / dist) * sign * 0.85f + (dy / dist) * 0.15f
            }
            // If a destructible wall is right between boss and target, blast it too
            if (nearbyWall != null && distSq(t.x, t.y, nearbyWall.cx, nearbyWall.cy) < 230f * 230f) {
                aimAngle = atan2(nearbyWall.cy - t.y, nearbyWall.cx - t.x)
            }
        } else {
            val pd = sqrt(moveDx * moveDx + moveDy * moveDy).coerceAtLeast(1f)
            moveDx /= pd
            moveDy /= pd
            if (nearbyWall != null) {
                aimAngle = atan2(nearbyWall.cy - t.y, nearbyWall.cx - t.x)
                wantFire = true
            } else if (nearbyShape != null) {
                aimAngle = atan2(nearbyShape.y - t.y, nearbyShape.x - t.x)
                wantFire = true
            }
        }

        // Smoothly turn toward target/obstacle/waypoint
        val turnDiff = wrapAngle(aimAngle - t.angleRad)
        t.angleRad = wrapAngle(t.angleRad + turnDiff * (dt * 6.5f).coerceAtMost(1f))

        // Variant-specific special ability cadence
        if (t.bossSpecialTimer <= 0f) {
            t.bossSpecialTimer = variant.specialIntervalSec
            val accent = variant.accentColorHex.toInt()
            val bodyCol = variant.bodyColorHex.toInt()
            val strokeCol = variant.strokeColorHex.toInt()
            val dmgBase = t.bulletDamage() * variant.damageMult
            when (variant) {
                FallenBoosterVariant.CLASSIC -> {
                    t.bossDashBurstTimer = 1.6f
                    spawnShockwave(t.x, t.y, 130f, accent, 0.35f, 0.35f)
                    for (offset in listOf(-0.65f, 0.65f, -2.1f, 2.1f)) {
                        val a = t.angleRad + offset
                        spawnBullet(
                            ownerId = t.id, team = null,
                            x = t.x + cos(a) * t.radius, y = t.y + sin(a) * t.radius,
                            vx = cos(a) * 430f, vy = sin(a) * 430f,
                            radius = 12f, hp = 18f, damage = dmgBase * 0.9f,
                            fillColor = accent, strokeColor = strokeCol,
                            life = 2.1f, maxLife = 2.1f
                        )
                    }
                }
                FallenBoosterVariant.VOLT -> {
                    val victims = tanks.filter {
                        it.alive && it.id != t.id && !it.isArenaCloser && !it.isBoss &&
                            distSq(t.x, t.y, it.x, it.y) < 420f * 420f
                    }.sortedBy { distSq(t.x, t.y, it.x, it.y) }.take(3)
                    var prevX = t.x
                    var prevY = t.y
                    for (v in victims) {
                        spawnLightningArc(prevX, prevY, v.x, v.y, 0.32f, 0.32f, accent)
                        prevX = v.x
                        prevY = v.y
                        if (!isInvincible(v)) {
                            v.hp -= dmgBase * 0.72f
                            v.frostTimer = v.frostTimer.coerceAtLeast(1.8f)
                            v.hitFlash = 0.85f
                            v.lastDamageTime = simTime
                            if (v.hp <= 0f) killTank(v, t, "Volt Lightning")
                        }
                    }
                    spawnShockwave(t.x, t.y, 200f, accent, 0.4f, 0.4f)
                }
                FallenBoosterVariant.FROST -> {
                    spawnShockwave(t.x, t.y, 280f, accent, 0.55f, 0.55f)
                    for (v in tanks) {
                        if (!v.alive || v.id == t.id || v.isArenaCloser || v.isBoss) continue
                        if (distSq(t.x, t.y, v.x, v.y) <= 280f * 280f && !isInvincible(v)) {
                            v.frostTimer = v.frostTimer.coerceAtLeast(2.6f)
                            v.hp -= dmgBase * 0.35f
                            v.hitFlash = 0.55f
                            v.lastDamageTime = simTime
                            if (v.hp <= 0f) killTank(v, t, "Frost Nova")
                        }
                    }
                    for (i in 0 until 6) {
                        val a = t.angleRad + (2.0 * PI * i / 6.0).toFloat()
                        spawnBullet(
                            ownerId = t.id, team = null,
                            x = t.x + cos(a) * t.radius, y = t.y + sin(a) * t.radius,
                            vx = cos(a) * 360f, vy = sin(a) * 360f,
                            radius = 11f, hp = 15f, damage = dmgBase * 0.75f,
                            fillColor = accent, strokeColor = strokeCol,
                            life = 2.4f, maxLife = 2.4f
                        )
                    }
                }
                FallenBoosterVariant.RICOCHET -> {
                    for (i in -2..2) {
                        val a = t.angleRad + i * 0.22f
                        spawnBullet(
                            ownerId = t.id, team = null,
                            x = t.x + cos(a) * t.radius, y = t.y + sin(a) * t.radius,
                            vx = cos(a) * 440f, vy = sin(a) * 440f,
                            radius = 12f, hp = 20f, damage = dmgBase * 0.9f,
                            fillColor = accent, strokeColor = strokeCol,
                            life = 3.2f, maxLife = 3.2f,
                            bouncesLeft = 4
                        )
                    }
                }
                FallenBoosterVariant.SWARM -> {
                    val existing = drones.count { it.alive && it.ownerId == t.id }
                    val toSpawn = (6 - existing).coerceIn(0, 2)
                    repeat(toSpawn) { idx ->
                        val a = t.angleRad + (if (idx == 0) -1.2f else 1.2f)
                        spawnDroneEntity(
                            ownerId = t.id, team = null,
                            x = t.x + cos(a) * (t.radius + 14f),
                            y = t.y + sin(a) * (t.radius + 14f),
                            vx = cos(a) * 240f, vy = sin(a) * 240f,
                            hp = 24f, damage = 11f,
                            fillColor = accent, strokeColor = strokeCol
                        )
                    }
                    spawnShockwave(t.x, t.y, 150f, accent, 0.35f, 0.35f)
                }
                FallenBoosterVariant.SIEGE -> {
                    for (i in -1..1) {
                        val a = t.angleRad + i * 0.24f
                        spawnBullet(
                            ownerId = t.id, team = null,
                            x = t.x + cos(a) * t.radius, y = t.y + sin(a) * t.radius,
                            vx = cos(a) * 340f, vy = sin(a) * 340f,
                            radius = 19f, hp = 36f, damage = dmgBase * 1.15f,
                            fillColor = accent, strokeColor = strokeCol,
                            life = 2.6f, maxLife = 2.6f
                        )
                    }
                    screenShake = screenShake.coerceAtLeast(7f)
                }
                FallenBoosterVariant.PHANTOM -> {
                    t.bossStealthTimer = 2.2f
                    t.bossDashBurstTimer = 1.4f
                    spawnShockwave(t.x, t.y, 160f, accent, 0.45f, 0.45f)
                }
                FallenBoosterVariant.NOVA -> {
                    val isLowHp = t.hp < t.maxHp() * 0.5f
                    val count = if (isLowHp) 14 else 6
                    if (isLowHp) {
                        spawnShockwave(t.x, t.y, 260f, accent, 0.5f, 0.5f)
                        screenShake = screenShake.coerceAtLeast(9f)
                    }
                    for (i in 0 until count) {
                        val a = t.angleRad + (2.0 * PI * i / count).toFloat()
                        spawnBullet(
                            ownerId = t.id, team = null,
                            x = t.x + cos(a) * t.radius, y = t.y + sin(a) * t.radius,
                            vx = cos(a) * (if (isLowHp) 390f else 340f),
                            vy = sin(a) * (if (isLowHp) 390f else 340f),
                            radius = 12f, hp = 16f, damage = dmgBase * (if (isLowHp) 1.0f else 0.78f),
                            fillColor = if (isLowHp) accent else bodyCol, strokeColor = strokeCol,
                            life = 2.5f, maxLife = 2.5f
                        )
                    }
                }
                FallenBoosterVariant.MAGNET -> {
                    spawnShockwave(t.x, t.y, 420f, accent, 0.6f, 0.6f)
                    val mSq = 420f * 420f
                    shapeGrid.forEachInRadius(t.x, t.y, 420f + 78f) { sh ->
                        if (!sh.alive) return@forEachInRadius
                        val dx = t.x - sh.x; val dy = t.y - sh.y
                        val dSq = dx * dx + dy * dy
                        if (dSq in 100f..mSq) {
                            val d = sqrt(dSq)
                            sh.vx += (dx / d) * 320f
                            sh.vy += (dy / d) * 320f
                        }
                    }
                    bulletGrid.forEachInRadius(t.x, t.y, 420f + 40f) { b ->
                        if (!b.alive || b.ownerId == t.id) return@forEachInRadius
                        val dx = t.x - b.x; val dy = t.y - b.y
                        val dSq = dx * dx + dy * dy
                        if (dSq in 100f..mSq) {
                            val d = sqrt(dSq)
                            b.vx += (dx / d) * 260f
                            b.vy += (dy / d) * 260f
                        }
                    }
                }
                FallenBoosterVariant.TITAN -> {
                    val slamR = 280f
                    spawnShockwave(t.x, t.y, slamR, accent, 0.6f, 0.6f)
                    spawnBurstParticles(t.x, t.y, accent, 14, 280f, 6f)
                    screenShake = screenShake.coerceAtLeast(13f)
                    tankGrid.forEachInRadius(t.x, t.y, slamR + 72f) { v ->
                        if (!v.alive || v.id == t.id || v.isArenaCloser || v.isBoss) return@forEachInRadius
                        val dx = v.x - t.x; val dy = v.y - t.y
                        val dSq = dx * dx + dy * dy
                        if (dSq <= slamR * slamR) {
                            val d = sqrt(dSq).coerceAtLeast(1f)
                            v.vx += (dx / d) * 440f
                            v.vy += (dy / d) * 440f
                            if (!isInvincible(v)) {
                                v.hp -= dmgBase * 1.15f
                                v.hitFlash = 0.85f
                                v.lastDamageTime = simTime
                                if (v.hp <= 0f) killTank(v, t, "Titan Slam")
                            }
                        }
                    }
                }
            }
        }

        return Triple(moveDx, moveDy, wantFire)
    }

    private fun updateAiBrain(bot: TankEntity, dt: Float) {
        bot.aiTimer -= dt
        // Stagger AI target retargeting to avoid re-scanning hundreds of entities on every 60Hz substep
        if (bot.aiTimer > 0f) return
        bot.aiTimer = 0.12f + (bot.id % 5) * 0.015f

        // CTF AI: Return captured enemy flag to own base OR seek enemy flag!
        if (gameMode == GameMode.CTF && bot.team != null) {
            if (bot.carryingFlagTeam != null) {
                val myBase = baseZones.firstOrNull { it.team == bot.team }
                if (myBase != null) {
                    val dx = myBase.centerX - bot.x; val dy = myBase.centerY - bot.y
                    val d = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                    bot.aiDirX = dx / d; bot.aiDirY = dy / d
                    bot.aiWantFire = true
                    bot.angleRad = atan2(-dy, -dx)
                    return
                }
            }
            val enemyFlag = flags.firstOrNull { it.team != bot.team && it.carrierId == -1 }
            if (enemyFlag != null && (bot.id % 3 == 0)) {
                val dx = enemyFlag.x - bot.x; val dy = enemyFlag.y - bot.y
                val d = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                bot.aiDirX = dx / d; bot.aiDirY = dy / d
                bot.angleRad = atan2(dy, dx)
                bot.aiWantFire = d < 420f
                return
            }
        }

        // Retreat back to own safe base when low on HP (thruster tanks recoil-boost backwards!)
        val isThrusterTank = bot.tankClass == TankClass.TRI_ANGLE ||
            bot.tankClass == TankClass.BOOSTER ||
            bot.tankClass == TankClass.FIGHTER ||
            bot.tankClass == TankClass.VECTOR_BASTION ||
            bot.tankClass == TankClass.TECTONIC_RIG ||
            bot.tankClass == TankClass.RIFT_STALKER ||
            bot.tankClass == TankClass.VOID_PHANTOM
        if (bot.team != null && bot.hp < bot.maxHp() * 0.28f) {
            val myBase = baseZones.firstOrNull { it.team == bot.team }
            if (myBase != null) {
                val dx = myBase.centerX - bot.x; val dy = myBase.centerY - bot.y
                val d = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                bot.aiDirX = dx / d; bot.aiDirY = dy / d
                if (isThrusterTank) {
                    bot.angleRad = atan2(dy, dx)
                    bot.aiWantFire = true
                } else {
                    bot.aiWantFire = false
                }
                return
            }
        }

        // Avoid enemy base zones
        for (base in baseZones) {
            if (bot.team != base.team && base.contains(bot.x, bot.y, margin = 120f)) {
                val dx = bot.x - base.centerX; val dy = bot.y - base.centerY
                val d = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                bot.aiDirX = dx / d; bot.aiDirY = dy / d
                return
            }
        }

        // Stay inside shrinking Tag zone
        if (gameMode == GameMode.TAG && tagShrinkInset > 40f) {
            val margin = tagShrinkInset + 180f
            if (bot.x < margin || bot.x > worldWidth - margin || bot.y < margin || bot.y > worldHeight - margin) {
                val dx = worldWidth * 0.5f - bot.x; val dy = worldHeight * 0.5f - bot.y
                val d = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                bot.aiDirX = dx / d; bot.aiDirY = dy / d
                return
            }
        }

        // Domination AI: Attack unowned Dominators
        if (gameMode == GameMode.DOMINATION) {
            val dom = dominators.filter { it.owner != bot.team }.minByOrNull { distSq(bot.x, bot.y, it.x, it.y) }
            if (dom != null && distSq(bot.x, bot.y, dom.x, dom.y) < 760f * 760f) {
                val dx = dom.x - bot.x; val dy = dom.y - bot.y
                val d = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                bot.angleRad = atan2(dy, dx)
                bot.aiWantFire = d < 520f
                val dir = if (d > 340f) 0.7f else -0.25f
                bot.aiDirX = dx / d * dir - dy / d * 0.5f
                bot.aiDirY = dy / d * dir + dx / d * 0.5f
                return
            }
        }

        // Necromancer AI: prioritize rebuilding square army if below half cap
        val isNecro = bot.tankClass == TankClass.NECROMANCER || bot.tankClass == TankClass.NEXUS_HIVE
        if (isNecro) {
            var ownedDrones = 0
            for (di in 0 until drones.size) {
                val dd = drones[di]
                if (dd.alive && dd.ownerId == bot.id) ownedDrones++
            }
            if (ownedDrones < bot.tankClass.maxDrones / 2) {
                var nearestSq: PolygonShape? = null
                var bestD2 = 760f * 760f
                shapeGrid.forEachInRadius(bot.x, bot.y, 760f) { cand ->
                    if (!cand.alive || cand.kind != ShapeKind.SQUARE) return@forEachInRadius
                    val d2 = distSq(bot.x, bot.y, cand.x, cand.y)
                    if (d2 < bestD2) {
                        bestD2 = d2
                        nearestSq = cand
                    }
                }
                val sq = nearestSq
                if (sq != null) {
                    val dx = sq.x - bot.x; val dy = sq.y - bot.y
                    val d = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                    bot.angleRad = atan2(dy, dx)
                    bot.aiDirX = dx / d; bot.aiDirY = dy / d
                    bot.aiWantFire = true
                    return
                }
            }
        }

        // Combat vs nearest visible ENEMY tank (spatial-grid accelerated, zero allocations)
        var rival: TankEntity? = null
        var rivalDistSq = Float.MAX_VALUE
        val searchR = if (bot.tankClass.scopePeek > 100f) 1120f else 960f
        tankGrid.forEachInRadius(bot.x, bot.y, searchR) { cand ->
            if (!cand.alive || !isEnemy(bot.team, bot.id, cand.team, cand.id) || cand.spawnShieldTimer > 0f || cand.invisAlpha <= 0.25f || cand.isArenaCloser) return@forEachInRadius
            val d2 = distSq(bot.x, bot.y, cand.x, cand.y)
            if (d2 < rivalDistSq) {
                rivalDistSq = d2
                rival = cand
            }
        }
        val rivalDist = if (rival != null) sqrt(rivalDistSq) else Float.MAX_VALUE

        val archetype = bot.botArchetype
        val effectiveBehavior = bot.botBehavior
        val recentlyHit = (simTime - bot.lastDamageTime) < 3.0f
        val canEngageTank = effectiveBehavior != BotBehavior.PASSIVE || recentlyHit
        val effectiveAggroRange = if (effectiveBehavior == BotBehavior.AGGRESSIVE) {
            archetype.aggroRange * 1.18f
        } else {
            archetype.aggroRange * 0.78f
        }
        val isRammer = bot.tankClass.isHexShell && bot.tankClass.barrels.isEmpty()
        val isDroneMaster = bot.tankClass.maxDrones > 0
        val isFactoryClass = bot.tankClass == TankClass.FACTORY || bot.tankClass == TankClass.FOUNDRY_SOVEREIGN
        val isTrapperClass = bot.tankClass.barrels.any { it.isTrapLauncher }
        val minHpRatio = if (archetype == BotArchetype.HARD) 0.22f else 0.30f

        if (canEngageTank && rival != null && rivalDist < effectiveAggroRange && (bot.hp > bot.maxHp() * minHpRatio || bot.level > rival!!.level)) {
            val primarySpeedMult = bot.tankClass.barrels.firstOrNull { it.damageMult > 0f }?.speedMult ?: 1f
            val estBulletSpd = (bot.bulletSpeed() * primarySpeedMult).coerceAtLeast(240f)
            val leadTime = ((rivalDist / estBulletSpd) * archetype.leadFactor).coerceIn(0f, 0.72f)
            val aimX = rival!!.x + rival!!.vx * leadTime
            val aimY = rival!!.y + rival!!.vy * leadTime
            val dx = rival!!.x - bot.x
            val dy = rival!!.y - bot.y
            val wobble = if (archetype.aimWobbleAmp > 0f) sin(simTime * 1.9f + bot.id) * archetype.aimWobbleAmp else 0f

            // Stealth ambush classes stay still when target is still outside ambush range
            if (bot.tankClass.canInvis && !recentlyHit && rivalDist > 340f) {
                bot.aiDirX = 0f; bot.aiDirY = 0f
                bot.angleRad = atan2(aimY - bot.y, aimX - bot.x)
                bot.aiWantFire = false
                return
            }

            bot.angleRad = atan2(aimY - bot.y, aimX - bot.x) + wobble
            bot.aiWantFire = if (isDroneMaster || archetype.fireDutyCycle >= 0.99f) true
                else ((simTime + bot.id) % 3.2f) < (3.2f * archetype.fireDutyCycle)

            val ideal = when {
                isRammer -> 0f
                isFactoryClass -> 360f
                isDroneMaster -> 420f
                isTrapperClass -> 310f
                bot.tankClass.scopePeek > 120f -> 500f
                bot.tankClass.scopePeek > 60f -> 410f
                else -> 270f
            }
            val dir = when {
                isRammer -> 1.0f
                rivalDist > ideal + 45f -> archetype.chaseFactor
                rivalDist < ideal - 55f -> -archetype.chaseFactor
                else -> 0f
            }
            val strafeSign = if ((bot.id + (simTime * 0.25f).toInt()) % 2 == 0) 1f else -1f
            val strafe = if (isRammer && recentlyHit) strafeSign * 0.35f else strafeSign * archetype.strafeMag
            val nx = dx / rivalDist.coerceAtLeast(1f)
            val ny = dy / rivalDist.coerceAtLeast(1f)
            bot.aiDirX = nx * dir - ny * strafe
            bot.aiDirY = ny * dir + nx * strafe
            return
        }

        // Stealth classes patiently hold ambush position when idle
        if (bot.tankClass.canInvis && !recentlyHit) {
            bot.aiDirX = 0f; bot.aiDirY = 0f
            bot.aiWantFire = false
            bot.aiTimer = 0.65f
            return
        }

        // Trapper units scan nearby shapes (triangles, squares, pentagons, alpha pentagons, crashers)
        // within a defined detection radius and fire to clear/defend obstacles.
        if (isTrapperClass) {
            var obstacle: PolygonShape? = null
            var bestObstacleScore = Float.MAX_VALUE
            shapeGrid.forEachInRadius(bot.x, bot.y, TRAPPER_OBSTACLE_DETECT_RADIUS) { cand ->
                if (!cand.alive) return@forEachInRadius
                val isPriorityShape = cand.kind == ShapeKind.PENTAGON ||
                    cand.kind == ShapeKind.ALPHA_PENTAGON ||
                    cand.kind == ShapeKind.CRASHER
                val d2 = distSq(bot.x, bot.y, cand.x, cand.y)
                val bonus = if (isPriorityShape) 18000f else 0f
                val score = d2 - bonus
                if (score < bestObstacleScore) {
                    bestObstacleScore = score
                    obstacle = cand
                }
            }
            val targetShape = obstacle
            if (targetShape != null) {
                val aimX = targetShape.x + targetShape.vx * 0.12f
                val aimY = targetShape.y + targetShape.vy * 0.12f
                val dx = aimX - bot.x
                val dy = aimY - bot.y
                val d = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                bot.angleRad = atan2(dy, dx)
                bot.aiWantFire = d <= TRAPPER_OBSTACLE_DETECT_RADIUS
                if (d > 240f) {
                    bot.aiDirX = dx / d; bot.aiDirY = dy / d
                } else {
                    bot.aiDirX = -dy / d * 0.5f; bot.aiDirY = dx / d * 0.5f
                }
                return
            }
        }

        // Nearest polygon shape via spatial grid (zero allocation, never scans all 1,600 shapes)
        var shape: PolygonShape? = null
        var bestShapeScore = Float.MAX_VALUE
        shapeGrid.forEachInRadius(bot.x, bot.y, 760f) { cand ->
            if (!cand.alive) return@forEachInRadius
            val bonus = when {
                isNecro && cand.kind == ShapeKind.SQUARE -> 28000f
                cand.kind == ShapeKind.PENTAGON -> 12000f
                else -> 0f
            }
            val score = distSq(bot.x, bot.y, cand.x, cand.y) - bonus
            if (score < bestShapeScore) {
                bestShapeScore = score
                shape = cand
            }
        }
        if (shape != null) {
            val dx = shape!!.x - bot.x; val dy = shape!!.y - bot.y
            val d = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
            bot.angleRad = atan2(dy, dx)
            bot.aiWantFire = d < 460f
            if (d > 210f) {
                bot.aiDirX = dx / d; bot.aiDirY = dy / d
            } else {
                bot.aiDirX = -dy / d * 0.45f; bot.aiDirY = dx / d * 0.45f
            }
            return
        }

        bot.aiTimer = 1.6f + Random.nextFloat() * 1.4f
        val dx = worldWidth * 0.5f - bot.x; val dy = worldHeight * 0.5f - bot.y
        val d = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
        bot.aiDirX = dx / d * 0.6f + (Random.nextFloat() - 0.5f) * 0.8f
        bot.aiDirY = dy / d * 0.6f + (Random.nextFloat() - 0.5f) * 0.8f
        bot.aiWantFire = false
    }

    private fun fireBarrel(t: TankEntity, spec: BarrelDef, barrelIndex: Int) {
        val baseAngle = t.angleRad + (spec.angle * 0.0174533f)
        val cosA = cos(baseAngle); val sinA = sin(baseAngle)
        val r = t.radius
        val spawnDist = r * (spec.length + spec.offsetY)
        val bx = t.x + cosA * spawnDist - sinA * (r * spec.offsetX)
        val by = t.y + sinA * spawnDist + cosA * (r * spec.offsetX)

        val bSpd = t.bulletSpeed() * spec.speedMult
        val muzzleW = spec.resolvedEndWidth
        val bRadius = (r * muzzleW * 0.44f * spec.bulletSizeMult).coerceAtLeast(8f)

        val ricochetStacks = if (t.isPlayer) (playerModifiers[AmmoModifier.RICOCHET] ?: 0) else 0
        val pierceStacks = if (t.isPlayer) (playerModifiers[AmmoModifier.PIERCING_LASER] ?: 0) else 0
        val critStacks = if (t.isPlayer) (playerModifiers[AmmoModifier.CRIT_OVERLOAD] ?: 0) else 0
        val isCrit = critStacks > 0 && Random.nextFloat() < (0.16f + (critStacks - 1) * 0.06f).coerceAtMost(0.35f)
        val isLaser = pierceStacks > 0 || spec.isPiercing || spec.isBeamBurst
        val pierceMult = (1f + pierceStacks * 0.35f + if (spec.isPiercing) 0.45f else 0f).coerceAtMost(2.55f)

        val isBossShot = t.isBoss && !t.isRaidBoss
        val bossVar = t.bossVariant
        val bossBounces = if (isBossShot && bossVar == FallenBoosterVariant.RICOCHET) 4 else 0
        val bossLaser = isBossShot && bossVar == FallenBoosterVariant.VOLT
        val bossBulletFill = if (isBossShot) bossVar.accentColorHex.toInt() else t.fillColor
        val bossBulletStroke = if (isBossShot) bossVar.strokeColorHex.toInt() else t.strokeColor

        val totalBounces = (ricochetStacks + bossBounces).coerceAtMost(4)
        val effectiveSpread = if (spec.spreadDeg > 0f) spec.spreadDeg else t.tankClass.stats.spreadDeg
        val fireAngle = baseAngle + ((Random.nextFloat() - 0.5f) * effectiveSpread) * 0.0174533f
        val rangeLife = (if (t.isArenaCloser) 3.4f else if (totalBounces > 0) 3.4f else 2.2f) *
            t.tankClass.stats.bulletRange.coerceAtLeast(0.45f) * spec.rangeMult
        val clusterCount = if (spec.isClusterShell) t.tankClass.ability.clusterShrapnelCount else 0

        val isCadenceHit = t.tankClass.ability.hasCadenceBurst && (++t.cadenceCounter % 3 == 0)
        val cadenceMult = if (isCadenceHit) 1.45f else 1.0f
        if (t.tankClass.ability.hasEchoVolley && t.echoShotPending < 2 && barrelIndex == 0) {
            t.echoShotPending = 1
            t.echoShotTimer = 0.24f
            t.echoShotAngle = fireAngle
        }
        val finalDmg = t.bulletDamage() * spec.damageMult * cadenceMult * (if (isCrit) 1.45f else 1f) * (if (isBossShot) bossVar.damageMult else 1f)
        spawnBullet(
            ownerId = t.id,
            team = t.team,
            x = bx,
            y = by,
            vx = cos(fireAngle) * bSpd * (if (isLaser || bossLaser) 1.12f else 1f),
            vy = sin(fireAngle) * bSpd * (if (isLaser || bossLaser) 1.12f else 1f),
            radius = bRadius * (if (isCrit || isCadenceHit) 1.18f else 1f) * (if (isBossShot && bossVar == FallenBoosterVariant.SIEGE) 1.38f else 1f),
            hp = t.bulletPenetration() * spec.damageMult * pierceMult,
            damage = finalDmg,
            fillColor = when {
                isCrit || isCadenceHit -> 0xFFFFE869.toInt()
                isLaser -> t.tankClass.accentColor
                clusterCount > 0 -> 0xFFFF5252.toInt()
                else -> bossBulletFill
            },
            strokeColor = when {
                isCrit || isCadenceHit -> 0xFFC79A00.toInt()
                isLaser -> 0xFF1A237E.toInt()
                clusterCount > 0 -> 0xFF8E0000.toInt()
                else -> bossBulletStroke
            },
            life = rangeLife,
            maxLife = rangeLife,
            bouncesLeft = totalBounces,
            isCrit = isCrit || isCadenceHit,
            isLaser = isLaser || bossLaser,
            missileKind = spec.missileKind,
            clusterSplitCount = clusterCount
        )

        t.barrelRecoils[barrelIndex] = 1f
        val physicsRecoilBonus = when (t.tankClass.movementPhysics) {
            MovementPhysicsType.DIRECTIONAL_RECOIL,
            MovementPhysicsType.IMPULSE_PROPULSION,
            MovementPhysicsType.PISTON_DASH,
            MovementPhysicsType.RECOIL_VECTORED -> 1.48f
            MovementPhysicsType.GYRO_DRIFT,
            MovementPhysicsType.ANCHORED_LEVITATION -> 0.45f
            else -> 1.0f
        }
        val recoilForce = if (t.isArenaCloser) 0f else 68f * spec.recoil * physicsRecoilBonus
        t.vx -= cos(fireAngle) * recoilForce
        t.vy -= sin(fireAngle) * recoilForce

        if (t.isPlayer) {
            if (spec.bulletSizeMult > 1.4f || clusterCount > 0) screenShake = screenShake.coerceAtLeast(6.5f)
            sound.playShoot(if (spec.bulletSizeMult > 1.4f || clusterCount > 0) 0.55f else 1.05f + Random.nextFloat() * 0.14f)
        }
    }

    private fun fireTrap(t: TankEntity, spec: BarrelDef, barrelIndex: Int) {
        val baseAngle = t.angleRad + (spec.angle * 0.0174533f)
        val spreadRad = ((Random.nextFloat() - 0.5f) * spec.spreadDeg) * 0.0174533f
        val fireAngle = baseAngle + spreadRad
        val bx = t.x + cos(baseAngle) * (t.radius * (spec.length + spec.offsetY))
        val by = t.y + sin(baseAngle) * (t.radius * (spec.length + spec.offsetY))
        val spd = t.bulletSpeed() * spec.speedMult * t.tankClass.stats.bulletRange.coerceAtLeast(0.55f)
        val isElectricTrap = t.tankClass.ability.electricTrapShockRangePx > 0f
        traps.add(
            acquireTrap(
                id = nextId++,
                ownerId = t.id,
                team = t.team,
                x = bx,
                y = by,
                vx = cos(fireAngle) * spd,
                vy = sin(fireAngle) * spd,
                angleRad = fireAngle,
                hp = t.bulletPenetration() * t.tankClass.stats.trapHealth * 1.4f,
                damage = t.bulletDamage() * spec.damageMult,
                fillColor = if (isElectricTrap) 0xFFFFD54F.toInt() else t.fillColor,
                strokeColor = if (isElectricTrap) 0xFF8C6D00.toInt() else t.strokeColor,
                life = t.tankClass.stats.trapLifeSec,
                isElectric = isElectricTrap
            )
        )
        t.barrelRecoils[barrelIndex] = 1f
        if (t.isPlayer) sound.playShoot(0.75f)
    }

    private fun spawnDrone(t: TankEntity, spec: BarrelDef) {
        val baseAngle = t.angleRad + (spec.angle * 0.0174533f)
        val isQuantum = t.tankClass == TankClass.QUANTUM_OVERLORD || t.tankClass == TankClass.NEXUS_HIVE
        val kind = when (t.tankClass) {
            TankClass.FACTORY, TankClass.FOUNDRY_SOVEREIGN -> DroneKind.MINION
            TankClass.NECROMANCER, TankClass.NEXUS_HIVE -> DroneKind.SQUARE
            else -> DroneKind.TRIANGLE
        }
        val isSwarmClass = t.tankClass == TankClass.BATTLESHIP || t.tankClass == TankClass.HIVE_ARCHITECT
        val isSwarmDrone = isSwarmClass && (nextId % 2 == 0)
        val hpMult = when {
            isQuantum -> 1.65f
            kind == DroneKind.MINION -> 1.65f
            kind == DroneKind.SQUARE -> 1.35f
            else -> if (isSwarmClass) 0.58f else 1.1f
        }
        val dmgMult = t.tankClass.stats.droneDamage * when {
            kind == DroneKind.MINION -> 0.85f
            kind == DroneKind.SQUARE -> 1.12f
            else -> if (isSwarmClass) 0.72f else 1.08f
        }
        val fill = when {
            isQuantum -> 0xFFB388FF.toInt()
            kind == DroneKind.SQUARE -> 0xFFFFE869.toInt()
            else -> t.fillColor
        }
        val stroke = when {
            isQuantum -> 0xFF4A148C.toInt()
            kind == DroneKind.SQUARE -> 0xFFBFAD4F.toInt()
            else -> t.strokeColor
        }
        spawnDroneEntity(
            ownerId = t.id,
            team = t.team,
            x = t.x + cos(baseAngle) * (t.radius * 1.45f),
            y = t.y + sin(baseAngle) * (t.radius * 1.45f),
            vx = cos(baseAngle) * (if (isSwarmClass) 250f else 185f),
            vy = sin(baseAngle) * (if (isSwarmClass) 250f else 185f),
            hp = t.bulletPenetration() * hpMult,
            damage = t.bulletDamage() * dmgMult,
            fillColor = fill,
            strokeColor = stroke,
            kind = kind,
            isSwarm = isSwarmDrone,
            life = if (isSwarmClass) 4.2f else -1f,
            isPhaseShift = isQuantum
        )
    }

    private fun triggerClusterSplit(b: BulletEntity) {
        if (b.hasSplit || b.clusterSplitCount <= 0) return
        b.hasSplit = true
        val count = b.clusterSplitCount.coerceIn(2, 8)
        val baseAngle = atan2(b.vy, b.vx)
        val shrapSpd = 380f
        for (i in 0 until count) {
            val ang = baseAngle + (i * (2f * PI.toFloat() / count.toFloat()))
            spawnBullet(
                ownerId = b.ownerId,
                team = b.team,
                x = b.x + cos(ang) * (b.radius * 0.65f),
                y = b.y + sin(ang) * (b.radius * 0.65f),
                vx = cos(ang) * shrapSpd,
                vy = sin(ang) * shrapSpd,
                radius = (b.radius * 0.42f).coerceIn(8f, 16f),
                hp = (b.hp * 0.42f).coerceAtLeast(10f),
                damage = (b.damage * 0.48f).coerceAtLeast(8f),
                fillColor = 0xFFFF9100.toInt(),
                strokeColor = 0xFFBF360C.toInt(),
                life = 0.78f,
                maxLife = 0.78f,
                isMiniShard = true,
                isCrit = true
            )
        }
        spawnShockwave(b.x, b.y, b.radius * 3.8f, 0xFFFF7043.toInt(), 0.36f)
        spawnBurstParticles(b.x, b.y, 0xFFFFD54F.toInt(), 12, 240f, 5.5f)
    }

    private fun updateShape(s: PolygonShape, dt: Float) {
        if (!s.alive) { s.deathTimer = (s.deathTimer - dt).coerceAtLeast(0f); return }
        if (s.hitFlash > 0f) s.hitFlash = (s.hitFlash - dt * 6f).coerceAtLeast(0f)
        val inActiveView = !hasRenderBounds ||
            (s.x >= lastCullLeft - 260f && s.x <= lastCullRight + 260f &&
                s.y >= lastCullTop - 260f && s.y <= lastCullBottom + 260f)
        if (!inActiveView && s.kind != ShapeKind.CRASHER && s.vx * s.vx + s.vy * s.vy < 4f) {
            return
        }
        s.angleRad += s.rotSpeed * dt
        s.vx *= (1f - dt * 2.5f).coerceAtLeast(0f)
        s.vy *= (1f - dt * 2.5f).coerceAtLeast(0f)
        if (s.kind == ShapeKind.CRASHER) {
            val target = tanks.filter { it.alive && distSq(s.x, s.y, it.x, it.y) < 580f * 580f && it.invisAlpha > 0.3f }
                .minByOrNull { distSq(s.x, s.y, it.x, it.y) }
            if (target != null) {
                val dx = target.x - s.x; val dy = target.y - s.y
                val d = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                s.angleRad = atan2(dy, dx)
                s.vx += (dx / d) * 320f * dt; s.vy += (dy / d) * 320f * dt
            }
        }
        val pushed = pushOutOfWalls(
            (s.x + s.vx * dt).coerceIn(s.kind.radius, worldWidth - s.kind.radius),
            (s.y + s.vy * dt).coerceIn(s.kind.radius, worldHeight - s.kind.radius),
            s.kind.radius
        )
        s.x = pushed.first; s.y = pushed.second
    }

    private fun updateBullet(b: BulletEntity, dt: Float) {
        if (!b.alive) { b.fadeTimer = (b.fadeTimer - dt).coerceAtLeast(0f); return }
        b.prevX = b.x
        b.prevY = b.y
        b.x += b.vx * dt
        b.y += b.vy * dt
        b.life -= dt

        // Authentic diep.io secondary missile exhaust & side-cannon bullets for Skimmer & Rocketeer
        if (b.missileKind != MissileKind.NONE && b.life > 0.12f && bullets.size < 420) {
            val heading = atan2(b.vy, b.vx)
            if (b.missileKind == MissileKind.ROCKETEER) {
                // Rocketeer booster accelerates steadily forward along its trajectory
                val boostSpd = 210f * dt
                b.vx += cos(heading) * boostSpd
                b.vy += sin(heading) * boostSpd
            }
            b.subFireTimer -= dt
            if (b.subFireTimer <= 0f) {
                val subRadius = (b.radius * 0.34f).coerceIn(5.2f, 8.5f)
                if (b.missileKind == MissileKind.SKIMMER) {
                    b.subFireTimer = 0.18f
                    val spinAngle = heading + simTime * 4.5f
                    val sideSpd = 290f
                    for (side in -1..1 step 2) {
                        val ang = spinAngle + (side * (PI * 0.5).toFloat())
                        spawnBullet(
                            ownerId = b.ownerId,
                            team = b.team,
                            x = b.x + cos(ang) * (b.radius * 0.9f),
                            y = b.y + sin(ang) * (b.radius * 0.9f),
                            vx = cos(ang) * sideSpd,
                            vy = sin(ang) * sideSpd,
                            radius = subRadius,
                            hp = b.hp * 0.24f,
                            damage = b.damage * 0.28f,
                            fillColor = b.fillColor,
                            strokeColor = b.strokeColor,
                            life = 0.68f,
                            maxLife = 0.68f,
                            isMiniShard = true
                        )
                    }
                } else {
                    b.subFireTimer = 0.11f
                    val exhaustAngle = heading + PI.toFloat() + (Random.nextFloat() - 0.5f) * 0.38f
                    val exSpd = 320f
                    spawnBullet(
                        ownerId = b.ownerId,
                        team = b.team,
                        x = b.x - cos(heading) * (b.radius * 0.95f),
                        y = b.y - sin(heading) * (b.radius * 0.95f),
                        vx = cos(exhaustAngle) * exSpd,
                        vy = sin(exhaustAngle) * exSpd,
                        radius = subRadius,
                        hp = b.hp * 0.20f,
                        damage = b.damage * 0.24f,
                        fillColor = 0xFFFFB74D.toInt(),
                        strokeColor = 0xFFE65100.toInt(),
                        life = 0.52f,
                        maxLife = 0.52f,
                        isMiniShard = true
                    )
                }
            }
        }

        // Ricochet bounce off arena edges!
        if (b.bouncesLeft > 0) {
            if (b.x < b.radius || b.x > worldWidth - b.radius) {
                b.vx = -b.vx; b.x = b.x.coerceIn(b.radius, worldWidth - b.radius); b.bouncesLeft--
            }
            if (b.y < b.radius || b.y > worldHeight - b.radius) {
                b.vy = -b.vy; b.y = b.y.coerceIn(b.radius, worldHeight - b.radius); b.bouncesLeft--
            }
        }
        // Team Base Shield Barrier: friendly shots exit freely, enemy/boss shots are blocked at the border!
        for (base in baseZones) {
            if (b.team != base.team && base.contains(b.x, b.y, margin = b.radius)) {
                val pushed = pushOutOfEnemyBase(b.x, b.y, b.radius, b.team)
                b.x = pushed.first
                b.y = pushed.second
                b.alive = false
                b.fadeTimer = 0.14f
                if (shockwaves.size < activeProfile.maxShockwaves) {
                    spawnShockwave(b.x, b.y, 26f, base.team.baseStrokeColor, 0.22f, 0.22f)
                }
                return
            }
        }

        val hitWall = walls.firstOrNull { it.containsCircle(b.x, b.y, b.radius) }
        if (hitWall != null && b.bouncesLeft > 0) {
            val dx = kotlin.math.min(kotlin.math.abs(b.x - hitWall.left), kotlin.math.abs(b.x - hitWall.right))
            val dy = kotlin.math.min(kotlin.math.abs(b.y - hitWall.top), kotlin.math.abs(b.y - hitWall.bottom))
            if (dx < dy) b.vx = -b.vx else b.vy = -b.vy
            b.bouncesLeft--
        } else if (b.life <= 0f || b.x < 0f || b.x > worldWidth || b.y < 0f || b.y > worldHeight || hitWall != null) {
            if (b.clusterSplitCount > 0) triggerClusterSplit(b)
            b.alive = false
            b.fadeTimer = 0.22f
        }
    }

    private fun isBulletClaimedByDefense(
        ownerId: Int,
        bulletId: Int,
        ignoreTrapId: Int = -1,
        ignoreDroneId: Int = -1
    ): Boolean {
        for (i in 0 until traps.size) {
            val tr = traps[i]
            if (tr.alive && tr.ownerId == ownerId && tr.id != ignoreTrapId &&
                tr.defenseState == DefenseState.INTERCEPTING && tr.interceptBulletId == bulletId
            ) return true
        }
        for (i in 0 until drones.size) {
            val d = drones[i]
            if (d.alive && d.ownerId == ownerId && d.id != ignoreDroneId &&
                d.defenseState == DefenseState.INTERCEPTING && d.interceptBulletId == bulletId
            ) return true
        }
        return false
    }

    private fun updateTrap(tr: TrapEntity, dt: Float) {
        if (!tr.alive) return
        tr.prevX = tr.x
        tr.prevY = tr.y
        // Citadel electrified traps periodically zap nearby enemies within 180px
        if (tr.isElectric) {
            tr.shockTimer -= dt
            if (tr.shockTimer <= 0f) {
                tr.shockTimer = 0.55f
                val owner = tankById[tr.ownerId]
                val shockR = 180f
                val shockRSq = shockR * shockR
                var zapped = false
                tankGrid.forEachInRadius(tr.x, tr.y, shockR) { cand ->
                    if (!cand.alive || !isEnemy(tr.team, tr.ownerId, cand.team, cand.id) || cand.spawnShieldTimer > 0f) return@forEachInRadius
                    if (distSq(tr.x, tr.y, cand.x, cand.y) <= shockRSq) {
                        if (!isInvincible(cand)) {
                            cand.hp -= (tr.damage * 0.42f).coerceAtLeast(6f)
                            cand.hitFlash = 0.8f
                            cand.lastDamageTime = simTime
                            if (cand.hp <= 0f) killTank(cand, owner)
                        }
                        zapped = true
                    }
                }
                if (zapped) {
                    spawnShockwave(tr.x, tr.y, shockR * 0.85f, 0xFFFFE869.toInt(), 0.24f)
                }
            }
        }
        if (tr.isOrbitShield) {
            val owner = tankById[tr.ownerId]
            if (owner == null || !owner.alive || owner.tankClass.maxOrbitTraps <= 0) {
                tr.alive = false
                return
            }
            tr.life = 45f
            AegisDefenseSystem.computeOrbitTrapTarget(
                tankX = owner.x,
                tankY = owner.y,
                tankRadius = owner.radius,
                slotIndex = tr.orbitSlot,
                totalSlots = owner.tankClass.maxOrbitTraps,
                simTime = simTime,
                out = aegisOrbitBuf
            )
            val homeX = aegisOrbitBuf[0]
            val homeY = aegisOrbitBuf[1]
            val homeDx = homeX - tr.x
            val homeDy = homeY - tr.y
            val distToHome = sqrt(homeDx * homeDx + homeDy * homeDy)

            var hasThreat = false
            // Validate existing intercept assignment first
            if (tr.interceptBulletId != -1) {
                val b = bulletById[tr.interceptBulletId]
                if (b != null && b.alive && isEnemy(owner.team, owner.id, b.team, b.ownerId) &&
                    AegisDefenseSystem.computeThreatIntercept(owner.x, owner.y, owner.radius, b.x, b.y, b.vx, b.vy, aegisThreatBuf)
                ) {
                    hasThreat = true
                    tr.interceptX = aegisThreatBuf[0]
                    tr.interceptY = aegisThreatBuf[1]
                } else {
                    tr.interceptBulletId = -1
                }
            }
            // If free, look for the most urgent unclaimed threatening enemy bullet near owner
            if (!hasThreat) {
                var bestScore = Float.MAX_VALUE
                var bestId = -1
                var bestIx = 0f
                var bestIy = 0f
                bulletGrid.forEachInRadius(owner.x, owner.y, AegisDefenseSystem.AEGIS_DETECTION_RADIUS) { b ->
                    if (!b.alive || !isEnemy(owner.team, owner.id, b.team, b.ownerId)) return@forEachInRadius
                    if (!AegisDefenseSystem.computeThreatIntercept(owner.x, owner.y, owner.radius, b.x, b.y, b.vx, b.vy, aegisThreatBuf)) return@forEachInRadius
                    val ix = aegisThreatBuf[0]; val iy = aegisThreatBuf[1]
                    val tClosest = aegisThreatBuf[2]
                    val dTrap = sqrt(distSq(tr.x, tr.y, ix, iy))
                    // Prefer units already positioned along the threat vector
                    if (dTrap > 240f) return@forEachInRadius
                    if (isBulletClaimedByDefense(owner.id, b.id, ignoreTrapId = tr.id)) return@forEachInRadius
                    val urgencyScore = dTrap + tClosest * 180f
                    if (urgencyScore < bestScore) {
                        bestScore = urgencyScore
                        bestId = b.id
                        bestIx = ix
                        bestIy = iy
                    }
                }
                if (bestId != -1) {
                    hasThreat = true
                    tr.interceptBulletId = bestId
                    tr.interceptX = bestIx
                    tr.interceptY = bestIy
                }
            }

            tr.defenseState = AegisDefenseSystem.resolveDefenseTransition(tr.defenseState, hasThreat, distToHome)

            if (tr.defenseState == DefenseState.INTERCEPTING) {
                val ixDx = tr.interceptX - tr.x
                val ixDy = tr.interceptY - tr.y
                val iDist = sqrt(ixDx * ixDx + ixDy * ixDy).coerceAtLeast(1f)
                val targetVx = (ixDx / iDist) * AegisDefenseSystem.AEGIS_INTERCEPT_SPEED
                val targetVy = (ixDy / iDist) * AegisDefenseSystem.AEGIS_INTERCEPT_SPEED
                tr.vx += (targetVx - tr.vx) * (dt * 16f).coerceAtMost(1f)
                tr.vy += (targetVy - tr.vy) * (dt * 16f).coerceAtMost(1f)
                tr.angleRad += dt * 4.5f
            } else {
                // Spring-follow dynamically alongside the moving tank in its rotating shield ring
                val gain = AegisDefenseSystem.AEGIS_ORBIT_FOLLOW_GAIN
                val targetVx = homeDx * gain + owner.vx * 0.65f
                val targetVy = homeDy * gain + owner.vy * 0.65f
                tr.vx += (targetVx - tr.vx) * (dt * 9.5f).coerceAtMost(1f)
                tr.vy += (targetVy - tr.vy) * (dt * 9.5f).coerceAtMost(1f)
                tr.angleRad += dt * 0.7f
            }
            val pushed = pushOutOfWalls(
                (tr.x + tr.vx * dt).coerceIn(tr.radius, worldWidth - tr.radius),
                (tr.y + tr.vy * dt).coerceIn(tr.radius, worldHeight - tr.radius),
                tr.radius
            )
            val basePush = pushOutOfEnemyBase(pushed.first, pushed.second, tr.radius, tr.team)
            tr.x = basePush.first; tr.y = basePush.second
            return
        }

        tr.vx *= (1f - dt * 3.4f).coerceAtLeast(0f)
        tr.vy *= (1f - dt * 3.4f).coerceAtLeast(0f)
        tr.angleRad += dt * 0.2f
        val pushed = pushOutOfWalls(
            (tr.x + tr.vx * dt).coerceIn(tr.radius, worldWidth - tr.radius),
            (tr.y + tr.vy * dt).coerceIn(tr.radius, worldHeight - tr.radius),
            tr.radius
        )
        val basePush = pushOutOfEnemyBase(pushed.first, pushed.second, tr.radius, tr.team)
        tr.x = basePush.first; tr.y = basePush.second
        if (basePush.third != null) {
            tr.vx *= -0.45f
            tr.vy *= -0.45f
        }
        tr.life -= dt
        if (tr.life <= 0f) tr.alive = false
    }

    private fun updateDrone(d: DroneEntity, dt: Float) {
        val owner = tanks.firstOrNull { it.id == d.ownerId && it.alive }
        if (owner == null) { d.alive = false; return }

        if (d.life > 0f) {
            d.life -= dt
            if (d.life <= 0f) { d.alive = false; return }
        }

        // Authentic diep.io anchor/target logic per drone type (Minion / Swarm / Standard / Square)
        var tx = owner.x + cos(simTime * 1.8f + d.id * 1.1f) * (if (d.kind == DroneKind.MINION) 105f else 92f)
        var ty = owner.y + sin(simTime * 1.8f + d.id * 1.1f) * (if (d.kind == DroneKind.MINION) 105f else 92f)
        var shootTargetX = Float.NaN
        var shootTargetY = Float.NaN

        val isAutoGuardDrone = owner.tankClass == TankClass.FABRICATOR ||
            owner.tankClass == TankClass.HYBRID ||
            owner.tankClass == TankClass.OVERTRAPPER
        val manualControl = !d.isSwarm && !isAutoGuardDrone && owner.isPlayer && !creatorMode && (isFiringInput || droneRepel)
        if (manualControl) {
            val dirMult = if (droneRepel) -1f else 1f
            val anchorDist = when (d.kind) {
                DroneKind.MINION -> 280f
                DroneKind.SQUARE -> AegisDefenseSystem.AEGIS_SQUARE_MANUAL_RANGE
                DroneKind.TRIANGLE -> 370f
            }
            tx = owner.x + cos(owner.angleRad) * anchorDist * dirMult
            ty = owner.y + sin(owner.angleRad) * anchorDist * dirMult
            if (d.kind == DroneKind.MINION) {
                shootTargetX = tx
                shootTargetY = ty
                // Keep Factory minions orbiting in a firing ring around the cursor/target (diep.io style!)
                val orbitA = simTime * 2.2f + d.id * 1.05f
                tx += cos(orbitA) * (if (droneRepel) 190f else 120f)
                ty += sin(orbitA) * (if (droneRepel) 190f else 120f)
            }
        } else {
            val aggroR = when {
                d.kind == DroneKind.SQUARE -> AegisDefenseSystem.AEGIS_SQUARE_AGGRO_RANGE
                isAutoGuardDrone -> 310f
                owner.isBoss -> 560f
                d.isSwarm -> 520f
                else -> 420f
            }
            val aggroRSq = aggroR * aggroR
            var target: TankEntity? = null
            var bestTargetD2 = Float.MAX_VALUE
            tankGrid.forEachInRadius(owner.x, owner.y, aggroR + 72f) { cand ->
                if (!cand.alive || !isEnemy(owner.team, owner.id, cand.team, cand.id) || cand.invisAlpha <= 0.3f) return@forEachInRadius
                if (distSq(owner.x, owner.y, cand.x, cand.y) < aggroRSq) {
                    val d2 = distSq(d.x, d.y, cand.x, cand.y)
                    if (d2 < bestTargetD2) {
                        bestTargetD2 = d2
                        target = cand
                    }
                }
            }
            if (target != null) {
                shootTargetX = target!!.x; shootTargetY = target!!.y
                if (d.kind == DroneKind.MINION) {
                    val orbitA = atan2(d.y - target!!.y, d.x - target!!.x) + 0.35f
                    tx = target!!.x + cos(orbitA) * 165f
                    ty = target!!.y + sin(orbitA) * 165f
                } else {
                    tx = target!!.x; ty = target!!.y
                }
            } else {
                var shape: PolygonShape? = null
                var bestShapeD2 = Float.MAX_VALUE
                val shapeAggroR = if (d.kind == DroneKind.SQUARE) AegisDefenseSystem.AEGIS_SQUARE_SHAPE_RANGE else 340f
                val shapeAggroRSq = shapeAggroR * shapeAggroR
                shapeGrid.forEachInRadius(owner.x, owner.y, shapeAggroR + 60f) { cand ->
                    if (!cand.alive) return@forEachInRadius
                    if (distSq(owner.x, owner.y, cand.x, cand.y) < shapeAggroRSq) {
                        val d2 = distSq(d.x, d.y, cand.x, cand.y)
                        if (d2 < bestShapeD2) {
                            bestShapeD2 = d2
                            shape = cand
                        }
                    }
                }
                if (shape != null) {
                    shootTargetX = shape!!.x; shootTargetY = shape!!.y
                    if (d.kind == DroneKind.MINION) {
                        val orbitA = atan2(d.y - shape!!.y, d.x - shape!!.x) + 0.3f
                        tx = shape!!.x + cos(orbitA) * 135f
                        ty = shape!!.y + sin(orbitA) * 135f
                    } else {
                        tx = shape!!.x; ty = shape!!.y
                    }
                }
            }
        }

        // Citadel / orbit-trap defensive drone interception
        var droneIntercepting = false
        if (owner.tankClass.maxOrbitTraps > 0 && !(owner.isPlayer && droneRepel)) {
            var hasThreat = false
            if (d.interceptBulletId != -1) {
                val b = bulletById[d.interceptBulletId]
                if (b != null && b.alive && isEnemy(owner.team, owner.id, b.team, b.ownerId) &&
                    AegisDefenseSystem.computeThreatIntercept(owner.x, owner.y, owner.radius, b.x, b.y, b.vx, b.vy, aegisThreatBuf)
                ) {
                    hasThreat = true
                    d.interceptX = aegisThreatBuf[0]
                    d.interceptY = aegisThreatBuf[1]
                } else {
                    d.interceptBulletId = -1
                }
            }
            if (!hasThreat) {
                var bestScore = Float.MAX_VALUE
                var bestId = -1
                var bestIx = 0f
                var bestIy = 0f
                bulletGrid.forEachInRadius(owner.x, owner.y, AegisDefenseSystem.AEGIS_DETECTION_RADIUS) { b ->
                    if (!b.alive || !isEnemy(owner.team, owner.id, b.team, b.ownerId)) return@forEachInRadius
                    if (!AegisDefenseSystem.computeThreatIntercept(owner.x, owner.y, owner.radius, b.x, b.y, b.vx, b.vy, aegisThreatBuf)) return@forEachInRadius
                    val ix = aegisThreatBuf[0]; val iy = aegisThreatBuf[1]
                    val tClosest = aegisThreatBuf[2]
                    val dDist = sqrt(distSq(d.x, d.y, ix, iy))
                    if (dDist > 260f) return@forEachInRadius
                    if (isBulletClaimedByDefense(owner.id, b.id, ignoreDroneId = d.id)) return@forEachInRadius
                    val urgency = dDist + tClosest * 160f
                    if (urgency < bestScore) {
                        bestScore = urgency
                        bestId = b.id
                        bestIx = ix
                        bestIy = iy
                    }
                }
                if (bestId != -1) {
                    hasThreat = true
                    d.interceptBulletId = bestId
                    d.interceptX = bestIx
                    d.interceptY = bestIy
                }
            }
            val homeDist = sqrt(distSq(d.x, d.y, tx, ty))
            d.defenseState = AegisDefenseSystem.resolveDefenseTransition(d.defenseState, hasThreat, homeDist)
            if (d.defenseState == DefenseState.INTERCEPTING) {
                tx = d.interceptX
                ty = d.interceptY
                droneIntercepting = true
            }
        } else {
            d.defenseState = DefenseState.IDLE_ORBIT
            d.interceptBulletId = -1
        }

        // Soft separation from sibling drones so drones spread naturally like diep.io
        var sepX = 0f; var sepY = 0f
        val minSep = when (d.kind) {
            DroneKind.SQUARE -> 42f
            DroneKind.MINION -> 34f
            DroneKind.TRIANGLE -> 24f
        }
        val minSepSq = minSep * minSep
        droneGrid.forEachInRadius(d.x, d.y, minSep + 4f) { other ->
            if (!other.alive || other.id == d.id || other.ownerId != d.ownerId) return@forEachInRadius
            val ox = d.x - other.x; val oy = d.y - other.y
            val od2 = ox * ox + oy * oy
            if (od2 > 0.1f && od2 < minSepSq) {
                val od = sqrt(od2)
                val push = (minSep - od) / minSep
                sepX += (ox / od) * push * 140f
                sepY += (oy / od) * push * 140f
            }
        }

        val dx = tx - d.x; val dy = ty - d.y
        val dist = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
        val spdMult = owner.tankClass.stats.droneSpeed.coerceAtLeast(0.6f) * when {
            d.kind == DroneKind.MINION -> 0.62f
            d.isSwarm -> 0.95f
            d.kind == DroneKind.SQUARE -> if (d.isPhaseShift) 1.05f else 0.78f
            else -> 0.76f
        }
        val spd = if (droneIntercepting) AegisDefenseSystem.AEGIS_INTERCEPT_SPEED else owner.bulletSpeed() * spdMult
        val desiredVx = (dx / dist) * spd + sepX
        val desiredVy = (dy / dist) * spd + sepY
        val steerRate = if (droneIntercepting) 14f else 6f
        d.vx += (desiredVx - d.vx) * (dt * steerRate).coerceAtMost(1f)
        d.vy += (desiredVy - d.vy) * (dt * steerRate).coerceAtMost(1f)
        val dRadius = when (d.kind) {
            DroneKind.MINION -> 14f
            DroneKind.SQUARE -> AegisDefenseSystem.AEGIS_SQUARE_DRONE_HALF_SIZE
            DroneKind.TRIANGLE -> 13f
        }
        val pushed = pushOutOfWalls(d.x + d.vx * dt, d.y + d.vy * dt, dRadius)
        val basePush = pushOutOfEnemyBase(pushed.first, pushed.second, dRadius, d.team)
        d.x = basePush.first; d.y = basePush.second
        if (basePush.third != null) {
            d.vx *= -0.55f
            d.vy *= -0.55f
        }

        if (d.kind == DroneKind.MINION) {
            // Factory/Foundry minions aim their cannon & fire small bullets continuously at targets!
            val aimAngle = if (!shootTargetX.isNaN()) atan2(shootTargetY - d.y, shootTargetX - d.x) else atan2(d.vy, d.vx)
            d.angleRad = aimAngle
            d.fireCooldown = (d.fireCooldown - dt).coerceAtLeast(0f)
            if (!shootTargetX.isNaN() && d.fireCooldown <= 0f) {
                d.fireCooldown = (owner.reloadInterval() * 1.45f).coerceIn(0.32f, 0.78f)
                val bSpd = owner.bulletSpeed() * 0.95f
                spawnBullet(
                    ownerId = d.ownerId,
                    team = d.team,
                    x = d.x + cos(aimAngle) * 18f,
                    y = d.y + sin(aimAngle) * 18f,
                    vx = cos(aimAngle) * bSpd,
                    vy = sin(aimAngle) * bSpd,
                    radius = 6.2f,
                    hp = owner.bulletPenetration() * 0.36f,
                    damage = owner.bulletDamage() * 0.34f,
                    fillColor = d.fillColor,
                    strokeColor = d.strokeColor,
                    life = 1.15f,
                    maxLife = 1.15f
                )
            }
        } else {
            d.angleRad = atan2(d.vy, d.vx)
        }
    }

    private fun updateBaseDrone(bd: BaseDroneEntity, dt: Float) {
        var intruder: TankEntity? = null
        var bestD2 = Float.MAX_VALUE
        tankGrid.forEachInBounds(
            bd.base.left - 160f, bd.base.top - 160f,
            bd.base.right + 160f, bd.base.bottom + 160f
        ) { cand ->
            if (!cand.alive || cand.team == bd.team || cand.isArenaCloser || !bd.base.contains(cand.x, cand.y, margin = 130f)) return@forEachInBounds
            val d2 = distSq(bd.x, bd.y, cand.x, cand.y)
            if (d2 < bestD2) {
                bestD2 = d2
                intruder = cand
            }
        }
        val tx = intruder?.x ?: (bd.base.centerX + cos(simTime * 1.1f + bd.id) * 105f)
        val ty = intruder?.y ?: (bd.base.centerY + sin(simTime * 1.1f + bd.id) * 105f)
        val dx = tx - bd.x; val dy = ty - bd.y
        val d = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
        val spd = if (intruder != null) 460f else 170f
        bd.vx += ((dx / d) * spd - bd.vx) * (dt * 5.5f).coerceAtMost(1f)
        bd.vy += ((dy / d) * spd - bd.vy) * (dt * 5.5f).coerceAtMost(1f)
        bd.x += bd.vx * dt; bd.y += bd.vy * dt
        bd.angleRad = atan2(bd.vy, bd.vx)
        val hit = intruder
        if (hit != null && distSq(bd.x, bd.y, hit.x, hit.y) < (hit.radius + 18f) * (hit.radius + 18f)) {
            if (!isInvincible(hit)) {
                hit.hp -= hit.maxHp() * 0.55f * dt
                hit.hitFlash = 0.9f
                hit.lastDamageTime = simTime
                if (hit.hp <= 0f) killTank(hit, null, "${bd.team.label} Base Drone")
            }
        }
    }

    private fun updateDominator(dom: DominatorEntity, dt: Float) {
        dom.hitFlash = (dom.hitFlash - dt * 5f).coerceAtLeast(0f)
        dom.cooldown = (dom.cooldown - dt).coerceAtLeast(0f)
        var target: TankEntity? = null
        var bestD2 = 580f * 580f
        tankGrid.forEachInRadius(dom.x, dom.y, 640f) { cand ->
            if (!cand.alive || cand.isArenaCloser || (dom.owner != null && cand.team == dom.owner)) return@forEachInRadius
            val d2 = distSq(dom.x, dom.y, cand.x, cand.y)
            if (d2 < bestD2) {
                bestD2 = d2
                target = cand
            }
        }
        if (target != null) {
            dom.angleRad = atan2(target.y - dom.y, target.x - dom.x)
            if (dom.cooldown <= 0f) {
                dom.cooldown = 0.95f
                val fill = dom.owner?.fillColor ?: 0xFFFFE869.toInt()
                val stroke = dom.owner?.strokeColor ?: 0xFFB8A333.toInt()
                spawnBullet(
                    ownerId = dom.id,
                    team = dom.owner,
                    x = dom.x + cos(dom.angleRad) * (dom.radius * 1.45f),
                    y = dom.y + sin(dom.angleRad) * (dom.radius * 1.45f),
                    vx = cos(dom.angleRad) * 410f,
                    vy = sin(dom.angleRad) * 410f,
                    radius = 24f,
                    hp = 90f,
                    damage = 38f,
                    fillColor = fill,
                    strokeColor = stroke,
                    life = 2.4f,
                    maxLife = 2.4f
                )
            }
        } else {
            dom.angleRad += dt * 0.4f
        }
    }

    private fun updateFlag(fl: FlagEntity, dt: Float) {
        if (fl.carrierId != -1) {
            val carrier = tanks.firstOrNull { it.id == fl.carrierId && it.alive }
            if (carrier == null) {
                fl.carrierId = -1
                fl.droppedTimer = 12f
            } else {
                fl.x = carrier.x
                fl.y = carrier.y
                // Check if carrier reached their OWN base!
                val carrierBase = baseZones.firstOrNull { it.team == carrier.team }
                if (carrierBase != null && carrierBase.contains(carrier.x, carrier.y)) {
                    val ct = carrier.team!!
                    val nextScore = (flagScoreMap[ct] ?: 0) + 1
                    flagScoreMap[ct] = nextScore
                    carrier.carryingFlagTeam = null
                    fl.carrierId = -1
                    fl.x = fl.homeX; fl.y = fl.homeY; fl.isHome = true
                    bannerText = "${ct.label.uppercase()} CAPTURED THE FLAG! ($nextScore/10)"
                    bannerTimer = 2.8f
                    sound.playEvolve()
                    if (carrier.isPlayer) onAchievement(AchievementDef.FLAG_RUNNER)
                    if (nextScore >= 10) triggerRoundWin("${ct.label.uppercase()} TEAM WINS CTF!")
                }
            }
            return
        }
        if (!fl.isHome) {
            fl.droppedTimer -= dt
            if (fl.droppedTimer <= 0f) { fl.x = fl.homeX; fl.y = fl.homeY; fl.isHome = true }
        }
        // Pick up or return dropped flag
        for (t in tanks) {
            if (!t.alive || t.isArenaCloser || t.team == null) continue
            if (distSq(t.x, t.y, fl.x, fl.y) < (t.radius + 32f) * (t.radius + 32f)) {
                if (t.team == fl.team && !fl.isHome) {
                    fl.x = fl.homeX; fl.y = fl.homeY; fl.isHome = true
                    bannerText = "${fl.team.label.uppercase()} FLAG RETURNED!"
                    bannerTimer = 1.6f
                    sound.playSelect()
                } else if (t.team != fl.team && t.carryingFlagTeam == null) {
                    fl.carrierId = t.id
                    fl.isHome = false
                    t.carryingFlagTeam = fl.team
                    bannerText = "${t.name} STOLE ${fl.team.label.uppercase()} FLAG!"
                    bannerTimer = 2.0f
                    sound.playOrbCollect(4)
                }
                break
            }
        }
    }

    private fun resolveCollisions(dt: Float) {
        // Rebuild uniform spatial hash grids (zero allocations, single center cell per entity)
        shapeGrid.clear()
        for (i in 0 until shapes.size) {
            val s = shapes[i]
            if (s.alive) shapeGrid.insert(s, s.x, s.y)
        }
        tankGrid.clear()
        tankById.clear()
        for (i in 0 until tanks.size) {
            val t = tanks[i]
            tankById[t.id] = t
            if (t.alive) tankGrid.insert(t, t.x, t.y)
        }

        // 1. Bullets vs Shapes, Dominators, Traps, Enemy Tanks (broad-phase grid accelerated)
        for (bi in 0 until bullets.size) {
            val b = bullets[bi]
            if (!b.alive) continue
            val owner = tankById[b.ownerId]

            for (dom in dominators) {
                if (b.team != null && dom.owner == b.team) continue
                val rr = b.radius + dom.radius
                if (distSq(b.x, b.y, dom.x, dom.y) < rr * rr) {
                    dom.hp -= b.damage
                    dom.hitFlash = 1f
                    dom.lastAttackerTeam = b.team
                    dom.lastAttackerIsPlayer = owner?.isPlayer == true
                    b.alive = false; b.fadeTimer = 0.2f
                    if (dom.hp <= 0f) {
                        val newOwner = dom.lastAttackerTeam
                        if (newOwner != null) {
                            dom.owner = newOwner
                            dom.hp = dom.maxHp
                            bannerText = "${newOwner.label.uppercase()} CAPTURED A DOMINATOR!"
                            bannerTimer = 2.8f
                            sound.playEvolve()
                            if (dom.lastAttackerIsPlayer) onAchievement(AchievementDef.DOMINATOR_FLIP)
                            if (dominators.all { it.owner == newOwner }) {
                                triggerRoundWin("${newOwner.label.uppercase()} CONTROLS ALL 4!")
                            }
                        }
                    }
                    break
                }
            }
            if (!b.alive) continue

            trapGrid.forEachInRadius(b.x, b.y, b.radius + 26f) { tr ->
                if (!b.alive || !tr.alive || !isEnemy(b.team, b.ownerId, tr.team, tr.ownerId)) return@forEachInRadius
                val rr = b.radius + tr.radius
                if (distSq(b.x, b.y, tr.x, tr.y) < rr * rr) {
                    tr.hp -= b.damage
                    b.hp -= tr.damage * 0.55f
                    if (tr.isOrbitShield && shockwaves.size < activeProfile.maxShockwaves) {
                        spawnShockwave(b.x, b.y, 28f, 0xFF00E5FF.toInt(), 0.22f, 0.22f)
                    }
                    if (tr.hp <= 0f) tr.alive = false
                    if (b.hp <= 0f) { b.alive = false; b.fadeTimer = 0.2f }
                }
            }
            if (!b.alive) continue

            // Enemy Bullets vs Drones (allows defensive shielding drones to physically intercept & absorb hits!)
            droneGrid.forEachInRadius(b.x, b.y, b.radius + 32f) { d ->
                if (!b.alive || !d.alive || !isEnemy(b.team, b.ownerId, d.team, d.ownerId)) return@forEachInRadius
                val dRad = when (d.kind) {
                    DroneKind.MINION -> 14f
                    DroneKind.SQUARE -> AegisDefenseSystem.AEGIS_SQUARE_DRONE_HALF_SIZE
                    DroneKind.TRIANGLE -> 13f
                }
                val rr = b.radius + dRad
                if (distSq(b.x, b.y, d.x, d.y) < rr * rr) {
                    d.hp -= b.damage
                    b.hp -= d.damage * 0.65f
                    if (d.defenseState == DefenseState.INTERCEPTING && shockwaves.size < activeProfile.maxShockwaves) {
                        spawnShockwave(b.x, b.y, 24f, 0xFF00E5FF.toInt(), 0.18f, 0.18f)
                    }
                    if (d.hp <= 0f) d.alive = false
                    if (b.hp <= 0f) { b.alive = false; b.fadeTimer = 0.18f }
                }
            }
            if (!b.alive) continue

            // Bullets vs Explosive Barrels (grid accelerated)
            barrelGrid.forEachInRadius(b.x, b.y, b.radius + 30f) { br ->
                if (!b.alive || !br.alive) return@forEachInRadius
                val rr = b.radius + br.radius
                if (distSq(b.x, b.y, br.x, br.y) < rr * rr) {
                    br.hp -= b.damage; br.hitFlash = 1f
                    b.alive = false; b.fadeTimer = 0.18f
                    if (br.hp <= 0f) {
                        br.alive = false
                        triggerExplosion(br.x, br.y, 210f, 165f, owner, 0xFFFF7043.toInt())
                    }
                }
            }
            if (!b.alive) continue

            // Bullets vs Destructible Cover Walls
            for (dwi in 0 until destructibleWalls.size) {
                val dw = destructibleWalls[dwi]
                if (dw.containsCircle(b.x, b.y, b.radius)) {
                    dw.hp -= b.damage; dw.hitFlash = 1f
                    b.hp -= 12f
                    if (dw.hp <= 0f) {
                        dw.alive = false
                        spawnShockwave(dw.cx, dw.cy, 95f, 0xFFFFB74D.toInt())
                        spawnBurstParticles(dw.cx, dw.cy, 0xFFFFB74D.toInt(), 8, 170f, 5f)
                        if (owner != null && owner.alive) {
                            awardXp(owner, 90)
                            if (owner.isPlayer) spawnFloatText(dw.cx, dw.cy, "+90", 0xFFFFB74D.toInt(), 18f)
                        }
                    }
                    if (!b.isLaser && b.hp <= 0f) { b.alive = false; b.fadeTimer = 0.18f; break }
                }
            }
            if (!b.alive) continue

            // Bullets vs Golden Supply Drops (grid accelerated)
            supplyDropGrid.forEachInRadius(b.x, b.y, b.radius + 32f) { sd ->
                if (!b.alive || !sd.alive || !sd.landed) return@forEachInRadius
                val rr = b.radius + sd.radius
                if (distSq(b.x, b.y, sd.x, sd.y) < rr * rr) {
                    sd.hp -= b.damage
                    b.alive = false; b.fadeTimer = 0.18f
                    if (sd.hp <= 0f && owner != null && owner.alive) {
                        sd.alive = false
                        owner.activePowerUp = sd.powerUp
                        owner.powerUpTimer = sd.powerUp.durationSec
                        spawnShockwave(sd.x, sd.y, 130f, sd.powerUp.colorInt)
                        if (owner.isPlayer) {
                            spawnFloatText(sd.x, sd.y - 14f, sd.powerUp.label, sd.powerUp.colorInt, 24f)
                            sound.playEvolve()
                        }
                    }
                }
            }
            if (!b.alive) continue

            val bMidX = (b.prevX + b.x) * 0.5f
            val bMidY = (b.prevY + b.y) * 0.5f
            val bHalfSpan = sqrt(distSq(b.prevX, b.prevY, b.x, b.y)) * 0.5f
            shapeGrid.forEachInRadius(bMidX, bMidY, b.radius + bHalfSpan + 78f) { s ->
                if (!b.alive || !s.alive) return@forEachInRadius
                val rr = b.radius + s.kind.radius
                if (segmentIntersectsCircle(b.prevX, b.prevY, b.x, b.y, s.x, s.y, rr)) {
                    s.hp -= b.damage; s.hitFlash = 1f; s.lastHitByTankId = b.ownerId
                    val d = sqrt(distSq(b.x, b.y, s.x, s.y)).coerceAtLeast(1f)
                    s.vx += ((s.x - b.x) / d) * 65f; s.vy += ((s.y - b.y) / d) * 65f
                    applyBulletModifiersOnHit(b, owner, s.x, s.y)
                    b.hp -= s.kind.bodyDamage * 0.85f
                    if (s.hp <= 0f) killShape(s, owner) else if (owner?.isPlayer == true) sound.playHit(false)
                    if (b.hp <= 0f) {
                        if (b.clusterSplitCount > 0) triggerClusterSplit(b)
                        b.alive = false; b.fadeTimer = 0.22f
                    }
                }
            }
            if (!b.alive) continue

            tankGrid.forEachInRadius(b.x, b.y, b.radius + 72f) { t ->
                if (!b.alive || !t.alive || !isEnemy(b.team, b.ownerId, t.team, t.id) || t.spawnShieldTimer > 0f) return@forEachInRadius
                val rr = b.radius + t.radius
                if (distSq(b.x, b.y, t.x, t.y) < rr * rr) {
                    if (!isInvincible(t)) {
                        val armorMult = (1f - t.chassisArmor).coerceIn(0.6f, 1f)
                        val phaseMult = if (t.phaseVeilTimer > 0f) 0.5f else 1f
                        t.hp -= b.damage * armorMult * phaseMult; t.hitFlash = 1f; t.lastDamageTime = simTime
                        if (owner?.isPlayer == true && (playerModifiers[AmmoModifier.FROST_ROUNDS] ?: 0) > 0) {
                            t.frostTimer = 2.0f
                        }
                        if (owner?.isBoss == true && !owner.isRaidBoss &&
                            (owner.bossVariant == FallenBoosterVariant.FROST || owner.bossVariant == FallenBoosterVariant.VOLT)
                        ) {
                            t.frostTimer = t.frostTimer.coerceAtLeast(1.8f)
                        }
                        if (b.isCrit && owner?.isPlayer == true) {
                            spawnFloatText(t.x, t.y - t.radius - 10f, "CRIT!", 0xFFFFE869.toInt(), 18f)
                        }
                    }
                    applyBulletModifiersOnHit(b, owner, t.x, t.y)
                    val d = sqrt(distSq(b.x, b.y, t.x, t.y)).coerceAtLeast(1f)
                    val knockForce = if (owner?.isBoss == true && owner.bossVariant == FallenBoosterVariant.SIEGE) 360f else 90f
                    t.vx += ((t.x - b.x) / d) * knockForce; t.vy += ((t.y - b.y) / d) * knockForce
                    b.hp -= t.bodyDamage() * 0.9f
                    if (t.hp <= 0f) killTank(t, owner) else if (owner?.isPlayer == true || t.isPlayer) sound.playHit(b.damage > 25f)
                    if (b.hp <= 0f) {
                        if (b.clusterSplitCount > 0) triggerClusterSplit(b)
                        b.alive = false; b.fadeTimer = 0.22f
                    }
                }
            }
        }

        // Tanks touching landed Golden Supply Drops (grid accelerated)
        for (ti in 0 until tanks.size) {
            val t = tanks[ti]
            if (!t.alive) continue
            supplyDropGrid.forEachInRadius(t.x, t.y, t.radius + 32f) { sd ->
                if (!sd.alive || !sd.landed) return@forEachInRadius
                val rr = t.radius + sd.radius
                if (distSq(t.x, t.y, sd.x, sd.y) < rr * rr) {
                    sd.alive = false
                    t.activePowerUp = sd.powerUp
                    t.powerUpTimer = sd.powerUp.durationSec
                    spawnShockwave(sd.x, sd.y, 130f, sd.powerUp.colorInt)
                    if (t.isPlayer) {
                        spawnFloatText(sd.x, sd.y - 14f, sd.powerUp.label, sd.powerUp.colorInt, 24f)
                        sound.playEvolve()
                    }
                }
            }
        }

        // 2. Traps vs Geometric Shapes & Enemy Tanks (grid accelerated, swept against shapes)
        for (tri in 0 until traps.size) {
            val tr = traps[tri]
            if (!tr.alive) continue
            val owner = tankById[tr.ownerId]

            // Traps collide with, knock back, damage, and destroy squares, triangles, pentagons, alpha pentagons, and crashers
            val trMidX = (tr.prevX + tr.x) * 0.5f
            val trMidY = (tr.prevY + tr.y) * 0.5f
            val trHalfSpan = sqrt(distSq(tr.prevX, tr.prevY, tr.x, tr.y)) * 0.5f
            shapeGrid.forEachInRadius(trMidX, trMidY, tr.radius + trHalfSpan + 78f) { s ->
                if (!tr.alive || !s.alive) return@forEachInRadius
                val rr = tr.radius + s.kind.radius
                if (segmentIntersectsCircle(tr.prevX, tr.prevY, tr.x, tr.y, s.x, s.y, rr)) {
                    val dx = s.x - tr.x
                    val dy = s.y - tr.y
                    val d2 = dx * dx + dy * dy
                    val d = sqrt(d2).coerceAtLeast(1f)
                    val nx = dx / d
                    val ny = dy / d
                    if (d < rr) {
                        val overlap = rr - d
                        s.x += nx * overlap * 0.65f
                        s.y += ny * overlap * 0.65f
                        if (!tr.isOrbitShield) {
                            tr.x -= nx * overlap * 0.35f
                            tr.y -= ny * overlap * 0.35f
                        }
                    }
                    val trSpeedSq = tr.vx * tr.vx + tr.vy * tr.vy
                    if (trSpeedSq > 45f * 45f) {
                        s.hp -= tr.damage * 0.85f
                        s.vx += nx * 110f
                        s.vy += ny * 110f
                        tr.vx *= 0.62f
                        tr.vy *= 0.62f
                        tr.hp -= s.kind.bodyDamage * 0.7f
                        if (s.hp > 0f && owner?.isPlayer == true) sound.playHit(false)
                    } else {
                        s.hp -= tr.damage * dt * 12f
                        s.vx += nx * 42f * dt * 10f
                        s.vy += ny * 42f * dt * 10f
                        tr.hp -= s.kind.bodyDamage * dt * 6f
                    }
                    s.hitFlash = 1f
                    s.lastHitByTankId = tr.ownerId
                    if (s.hp <= 0f) killShape(s, owner)
                    if (tr.hp <= 0f) tr.alive = false
                }
            }
            if (!tr.alive) continue

            tankGrid.forEachInRadius(tr.x, tr.y, tr.radius + 72f) { t ->
                if (!tr.alive || !t.alive || !isEnemy(tr.team, tr.ownerId, t.team, t.id)) return@forEachInRadius
                val rr = tr.radius + t.radius
                if (distSq(tr.x, tr.y, t.x, t.y) < rr * rr) {
                    if (!isInvincible(t)) {
                        val phaseMult = if (t.phaseVeilTimer > 0f) 0.5f else 1f
                        t.hp -= tr.damage * dt * 8f * phaseMult; t.hitFlash = 0.9f; t.lastDamageTime = simTime
                    }
                    tr.hp -= t.bodyDamage() * dt * 6f
                    if (t.hp <= 0f) killTank(t, owner)
                    if (tr.hp <= 0f) tr.alive = false
                }
            }
        }

        // 3. Drones vs Shapes & Enemy Tanks (grid accelerated)
        for (di in 0 until drones.size) {
            val d = drones[di]
            if (!d.alive) continue
            val owner = tankById[d.ownerId]
            val dHitR = if (d.kind == DroneKind.SQUARE) AegisDefenseSystem.AEGIS_SQUARE_DRONE_HALF_SIZE else 14f
            shapeGrid.forEachInRadius(d.x, d.y, dHitR + 78f) { s ->
                if (!d.alive || !s.alive) return@forEachInRadius
                val rr = dHitR + s.kind.radius
                if (distSq(d.x, d.y, s.x, s.y) < rr * rr) {
                    s.hp -= d.damage * dt * 8f; s.hitFlash = 1f
                    d.hp -= s.kind.bodyDamage * dt * 6f
                    if (s.hp <= 0f) killShape(s, owner)
                    if (d.hp <= 0f) d.alive = false
                }
            }
            if (!d.alive) continue
            tankGrid.forEachInRadius(d.x, d.y, dHitR + 72f) { t ->
                if (!d.alive || !t.alive || !isEnemy(d.team, d.ownerId, t.team, t.id) || t.spawnShieldTimer > 0f) return@forEachInRadius
                val rr = dHitR + t.radius
                if (distSq(d.x, d.y, t.x, t.y) < rr * rr) {
                    if (!isInvincible(t)) {
                        val phaseMult = if (t.phaseVeilTimer > 0f) 0.5f else 1f
                        t.hp -= d.damage * dt * 9f * phaseMult; t.hitFlash = 1f; t.lastDamageTime = simTime
                    }
                    d.hp -= t.bodyDamage() * dt * 7f
                    if (t.hp <= 0f) killTank(t, owner)
                    if (d.hp <= 0f) d.alive = false
                }
            }
        }

        // 4. Tanks vs Shapes (grid accelerated)
        for (i in 0 until tanks.size) {
            val t = tanks[i]
            if (!t.alive) continue
            shapeGrid.forEachInRadius(t.x, t.y, t.radius + 78f) { s ->
                if (!t.alive || !s.alive) return@forEachInRadius
                val rr = t.radius + s.kind.radius
                val d2 = distSq(t.x, t.y, s.x, s.y)
                if (d2 < rr * rr && d2 > 0.01f) {
                    val d = sqrt(d2)
                    val nx = (s.x - t.x) / d; val ny = (s.y - t.y) / d
                    val overlap = rr - d
                    t.x -= nx * overlap * 0.4f; t.y -= ny * overlap * 0.4f
                    s.x += nx * overlap * 0.6f; s.y += ny * overlap * 0.6f
                    s.vx += nx * 160f; s.vy += ny * 160f
                    s.hp -= t.bodyDamage() * dt * 5.5f; s.hitFlash = 1f
                    if (!isInvincible(t)) {
                        val phaseMult = if (t.phaseVeilTimer > 0f) 0.5f else 1f
                        t.hp -= s.kind.bodyDamage * dt * 3.5f * phaseMult; t.hitFlash = 0.8f; t.lastDamageTime = simTime
                    }
                    if (s.hp <= 0f) killShape(s, t)
                    if (t.hp <= 0f) killTank(t, null)
                }
            }
        }

        // 5. Tank vs Tank separation & ramming (grid accelerated)
        for (i in 0 until tanks.size) {
            val a = tanks[i]; if (!a.alive) continue
            tankGrid.forEachInRadius(a.x, a.y, a.radius + 72f) { b ->
                if (!a.alive || !b.alive || b.id <= a.id) return@forEachInRadius
                val rr = a.radius + b.radius
                val d2 = distSq(a.x, a.y, b.x, b.y)
                if (d2 < rr * rr && d2 > 0.01f) {
                    val d = sqrt(d2)
                    val nx = (b.x - a.x) / d; val ny = (b.y - a.y) / d
                    val push = (rr - d) * 0.5f
                    a.x -= nx * push; a.y -= ny * push
                    b.x += nx * push; b.y += ny * push
                    if (isEnemy(a.team, a.id, b.team, b.id) && a.spawnShieldTimer <= 0f && b.spawnShieldTimer <= 0f) {
                        if (!isInvincible(a)) {
                            val pA = if (a.phaseVeilTimer > 0f) 0.5f else 1f
                            a.hp -= b.bodyDamage() * dt * 5f * pA; a.hitFlash = 0.8f; a.lastDamageTime = simTime
                        }
                        if (!isInvincible(b)) {
                            val pB = if (b.phaseVeilTimer > 0f) 0.5f else 1f
                            b.hp -= a.bodyDamage() * dt * 5f * pB; b.hitFlash = 0.8f; b.lastDamageTime = simTime
                        }
                        if (a.hp <= 0f) killTank(a, b)
                        if (b.hp <= 0f) killTank(b, a)
                    }
                }
            }
        }
    }

    private fun applyBulletModifiersOnHit(b: BulletEntity, owner: TankEntity?, hx: Float, hy: Float) {
        if (owner == null || !owner.isPlayer || b.isMiniShard) return
        // Chain Lightning arcs electricity to up to 2 nearby enemies/shapes
        val zapStacks = playerModifiers[AmmoModifier.CHAIN_LIGHTNING] ?: 0
        if (zapStacks > 0) {
            val rangeSq = 230f * 230f
            val zapDmg = b.damage * (0.45f + (zapStacks - 1) * 0.2f)
            var count = 0
            tankGrid.forEachInRadius(hx, hy, 250f + 72f) { foe ->
                if (count >= 2) return@forEachInRadius
                if (foe.alive && isEnemy(owner.team, owner.id, foe.team, foe.id) && distSq(hx, hy, foe.x, foe.y) in 900f..rangeSq) {
                    spawnLightningArc(hx, hy, foe.x, foe.y)
                    if (!isInvincible(foe)) {
                        foe.hp -= zapDmg; foe.hitFlash = 0.7f
                        if (foe.hp <= 0f) killTank(foe, owner)
                    }
                    count++
                }
            }
            if (count < 2) {
                shapeGrid.forEachInRadius(hx, hy, 250f + 78f) { sh ->
                    if (count >= 2) return@forEachInRadius
                    if (sh.alive && distSq(hx, hy, sh.x, sh.y) in 900f..rangeSq) {
                        spawnLightningArc(hx, hy, sh.x, sh.y)
                        sh.hp -= zapDmg; sh.hitFlash = 0.7f
                        if (sh.hp <= 0f) killShape(sh, owner)
                        count++
                    }
                }
            }
        }
        // Split Shot spawns 3 mini-bullets on impact
        val splitStacks = playerModifiers[AmmoModifier.SPLIT_SHOT] ?: 0
        if (splitStacks > 0 && bullets.size < activeProfile.maxSplitBulletsCap) {
            val baseA = atan2(b.vy, b.vx)
            for (idx in 0 until SPLIT_SHOT_OFFSETS.size) {
                val a = baseA + SPLIT_SHOT_OFFSETS[idx]
                spawnBullet(
                    ownerId = b.ownerId, team = b.team,
                    x = hx + cos(a) * 18f, y = hy + sin(a) * 18f,
                    vx = cos(a) * 440f, vy = sin(a) * 440f,
                    radius = (b.radius * 0.55f).coerceAtLeast(5.5f),
                    hp = 10f, damage = b.damage * (0.42f + (splitStacks - 1) * 0.15f),
                    fillColor = 0xFFFF9F1C.toInt(), strokeColor = 0xFFB86D00.toInt(),
                    life = 0.65f, maxLife = 0.65f, isMiniShard = true
                )
            }
        }
    }

    private fun killShape(s: PolygonShape, killer: TankEntity?) {
        s.alive = false
        s.deathTimer = 0.25f
        spawnBurstParticles(s.x, s.y, s.kind.fillColor, if (s.kind == ShapeKind.ALPHA_PENTAGON) 14 else 5, 165f, if (s.kind == ShapeKind.ALPHA_PENTAGON) 6f else 4f)
        if (killer != null && killer.alive) {
            // Authentic diep.io Necromancer mechanic: converting destroyed Squares directly into square drones!
            if ((killer.tankClass == TankClass.NECROMANCER || killer.tankClass == TankClass.NEXUS_HIVE) && s.kind == ShapeKind.SQUARE) {
                var owned = 0
                for (di in 0 until drones.size) {
                    val dd = drones[di]
                    if (dd.alive && dd.ownerId == killer.id) owned++
                }
                if (owned < killer.tankClass.maxDrones) {
                    spawnDroneEntity(
                        ownerId = killer.id,
                        team = killer.team,
                        x = s.x,
                        y = s.y,
                        vx = 0f,
                        vy = 0f,
                        hp = killer.bulletPenetration() * 1.35f,
                        damage = killer.bulletDamage() * 1.15f,
                        fillColor = 0xFFFFE869.toInt(),
                        strokeColor = 0xFFBFAD4F.toInt(),
                        kind = DroneKind.SQUARE
                    )
                }
            }
            if (killer.isPlayer && (playerModifiers[AmmoModifier.VAMPIRIC_HULL] ?: 0) > 0) {
                killer.hp = (killer.hp + 2.5f).coerceAtMost(killer.maxHp())
            }
            awardXp(killer, s.kind.xpReward)
            if (killer.isPlayer) {
                spawnFloatText(s.x, s.y - 10f, "+${s.kind.xpReward}", s.kind.fillColor, if (s.kind == ShapeKind.ALPHA_PENTAGON) 28f else 17f)
            }
            if (killer.isPlayer && s.kind == ShapeKind.ALPHA_PENTAGON) {
                screenShake = 11f
                spawnShockwave(s.x, s.y, 190f, 0xFF768DFC.toInt())
                bannerText = "ALPHA PENTAGON! +3,000 XP"
                bannerTimer = 2.6f
                onAchievement(AchievementDef.ALPHA_HUNTER)
                sound.playEvolve()
            } else if (killer.isPlayer) {
                sound.playCrateBreak()
            }
        }
    }

    private fun computeTankKillReward(victim: TankEntity, killer: TankEntity): Int {
        if (victim.isRaidBoss) return 15000
        if (victim.isBoss) return 5000
        val scoreShare = victim.score * 0.50f
        val levelBase = 100f + victim.level * 35f
        val baseReward = maxOf(scoreShare, levelBase)
        val levelDiff = victim.level - killer.level
        val scaleMult = if (levelDiff >= 0) {
            (1f + levelDiff * 0.06f).coerceAtMost(2.2f)
        } else {
            (1f + levelDiff * 0.02f).coerceAtLeast(0.45f)
        }
        return (baseReward * scaleMult).toInt().coerceAtLeast(60)
    }

    private fun killTank(victim: TankEntity, killer: TankEntity?, customReason: String? = null) {
        if (!victim.alive || isInvincible(victim)) return

        // Drop carried flag if CTF
        if (victim.carryingFlagTeam != null) {
            flags.firstOrNull { it.carrierId == victim.id }?.let { fl ->
                fl.carrierId = -1; fl.droppedTimer = 12f
            }
            victim.carryingFlagTeam = null
        }

        // Tag Mode: convert victim onto killer's team instead of eliminating them!
        if (gameMode == GameMode.TAG && !arenaCloserActive && killer?.team != null && victim.team != killer.team) {
            val newTeam = killer.team!!
            victim.team = newTeam
            victim.fillColor = newTeam.fillColor
            victim.strokeColor = newTeam.strokeColor
            victim.hp = victim.maxHp()
            victim.spawnShieldTimer = 2.5f
            val (rx, ry) = spawnPointForTeam(newTeam)
            victim.x = rx; victim.y = ry
            recycleOwnedDrones(victim.id)
            if (killer.alive) {
                val tagReward = computeTankKillReward(victim, killer)
                awardXp(killer, tagReward)
                if (killer.isPlayer) {
                    killer.kills++
                    spawnFloatText(killer.x, killer.y - killer.radius - 16f, "+$tagReward XP", 0xFFFFE869.toInt(), 20f)
                    bannerText = "TAGGED ${victim.name.uppercase()} (+$tagReward XP)!"
                    bannerTimer = 2.2f
                    onAchievement(AchievementDef.TEAM_CONVERT)
                    sound.playKo()
                    onHudUpdate(buildHudSnapshot())
                }
            }
            if (victim.isPlayer) {
                bannerText = "CONVERTED TO ${newTeam.label.uppercase()} TEAM!"
                bannerTimer = 2.4f
                sound.playHit(true)
            }
            return
        }

        victim.alive = false
        victim.deathTimer = 0.35f
        spawnBurstParticles(victim.x, victim.y, victim.fillColor, if (victim.isBoss) 18 else 10, 230f, if (victim.isBoss) 6.5f else 5f)
        if (victim.isPlayer) lastKillerName = customReason ?: killer?.name ?: "Polygon Shape"
        // Track normal bot deaths in the selected country's 100-bot pool (5-minute respawn timer!)
        if (!victim.isPlayer && !victim.isRemotePlayer && !victim.isBoss && !victim.isRaidBoss && !victim.isArenaCloser && gameMode != GameMode.SANDBOX && !isWorldMatchActive()) {
            countryBotPool.recordBotDeath(selectedCountryCode)
        }
        if (killer != null && killer.alive) {
            killer.kills += 1
            if (killer.isPlayer && (playerModifiers[AmmoModifier.VAMPIRIC_HULL] ?: 0) > 0) {
                val stacks = playerModifiers[AmmoModifier.VAMPIRIC_HULL] ?: 1
                killer.hp = (killer.hp + killer.maxHp() * (0.22f * stacks)).coerceAtMost(killer.maxHp())
                spawnFloatText(killer.x, killer.y - killer.radius - 16f, "+LEECH!", 0xFFF14E54.toInt(), 18f)
            }
            val xpBonus = computeTankKillReward(victim, killer)
            awardXp(killer, xpBonus)
            spawnShockwave(victim.x, victim.y, victim.radius * 3f, victim.fillColor)
            if (killer.isPlayer) {
                screenShake = if (victim.isBoss) 18f else 8f
                val koLabel = if (!victim.isBoss && !victim.isRemotePlayer && gameMode != GameMode.SANDBOX) "KO! +$xpBonus XP (5m)" else "KO! +$xpBonus XP"
                spawnFloatText(victim.x, victim.y - victim.radius, koLabel, 0xFFFFE869.toInt(), 22f)
                onAchievement(AchievementDef.FIRST_KILL)
                onHudUpdate(buildHudSnapshot())
                if (victim.isRaidBoss) {
                    lastMatchVictory = true
                    bossLaser.active = false
                    onAchievement(AchievementDef.BOSS_SLAYER)
                    triggerRoundWin("OMEGA CORE DEFEATED! RAID VICTORY!")
                    return
                } else if (victim.isBoss) {
                    bannerText = "DEFEATED ${victim.bossVariant.displayName.uppercase()}! +5,000 XP • NEXT IN 30:00"
                    onAchievement(AchievementDef.BOSS_SLAYER)
                } else {
                    bannerText = "DESTROYED ${victim.name.uppercase()}! +$xpBonus XP"
                }
                bannerTimer = 3.2f
                sound.playKo()
            } else if (victim.isRaidBoss) {
                lastMatchVictory = true
                bossLaser.active = false
                triggerRoundWin("SQUAD DEFEATED OMEGA CORE!")
            }
        }
        if (victim.isBoss && !victim.isRaidBoss) {
            recycleOwnedDrones(victim.id)
            if (gameMode != GameMode.SANDBOX) {
                resetBossAfterEnd(System.currentTimeMillis(), despawned = false, finishedName = victim.bossVariant.displayName)
            }
        }
    }

    private fun awardXp(t: TankEntity, xp: Int) {
        t.score += xp
        if (t.isPlayer && isWorldMatchActive()) {
            val stepNow = t.score / WORLD_MATCH_COIN_SCORE_STEP
            if (stepNow > lastAwardedCoinStep) {
                val stepsEarned = stepNow - lastAwardedCoinStep
                val coinsEarned = stepsEarned * WORLD_MATCH_COINS_PER_STEP
                lastAwardedCoinStep = stepNow
                worldCoins += coinsEarned
                worldCoinsEarnedThisMatch += coinsEarned
                spawnFloatText(t.x, t.y - t.radius - 28f, "+$coinsEarned COINS!", 0xFFFFD54F.toInt(), 22f)
                sound.playOrbCollect(5)
                onWorldCoinsChanged(worldCoins)
            }
        }
        if (t.isPlayer && gameMode != GameMode.SANDBOX) {
            if (isSeasonalMatch) {
                if (t.score > lastReportedSeasonalScore + 250 || t.score >= 1_000 && lastReportedSeasonalScore == 0) {
                    lastReportedSeasonalScore = t.score
                    onSeasonalScoreUpdated(t.score, gameMode)
                }
            } else if (!isOfflineFallbackSession && xp > 0) {
                pendingRegularScoreDelta += xp
                if (pendingRegularScoreDelta >= 250) {
                    val flush = pendingRegularScoreDelta
                    pendingRegularScoreDelta = 0
                    onRegularScoreEarned(flush)
                }
            }
            if (t.score > bestScore) bestScore = t.score
        }
        while (t.level < 60) {
            val need = t.currentLevelFloorScore() + t.xpToNextLevel()
            if (t.score >= need) {
                t.level++
                t.hp = (t.hp + 2f).coerceAtMost(t.maxHp())
                if (t.level <= 28 || t.level % 3 == 0) t.statPoints++
                if (t.isPlayer) {
                    t.levelUpPulse = 1f
                    // Tier milestone particle bursts & achievements (15, 30, 45, 60)
                    when (t.level) {
                        15 -> {
                            onAchievement(AchievementDef.LEVEL_15)
                            spawnShockwave(t.x, t.y, 130f, 0xFF42F5C5.toInt(), 0.45f)
                            spawnBurstParticles(t.x, t.y, 0xFF42F5C5.toInt(), 14, 175f, 4.5f)
                            bannerText = "LEVEL 15! CORE UPGRADES UNLOCKED"
                            bannerTimer = 2.4f
                        }
                        30 -> {
                            onAchievement(AchievementDef.LEVEL_30)
                            spawnShockwave(t.x, t.y, 160f, 0xFF69F062.toInt(), 0.48f)
                            spawnBurstParticles(t.x, t.y, 0xFF69F062.toInt(), 16, 200f, 5f)
                            bannerText = "LEVEL 30! SPECIALIZATIONS UNLOCKED"
                            bannerTimer = 2.4f
                        }
                        45 -> {
                            onAchievement(AchievementDef.LEVEL_45)
                            spawnShockwave(t.x, t.y, 195f, 0xFFFF9100.toInt(), 0.52f)
                            spawnBurstParticles(t.x, t.y, 0xFFFF9100.toInt(), 20, 225f, 5.5f)
                            bannerText = "LEVEL 45! MASTER CLASSES UNLOCKED"
                            bannerTimer = 2.6f
                        }
                        60 -> if (!t.isCelestial) {
                            t.isCelestial = true
                            if (level60Pet == null) {
                                level60Pet = PetTankType.SPARK_PUP
                            }
                            t.hp = t.maxHp()
                            screenShake = 12f
                            spawnShockwave(t.x, t.y, 240f, 0xFFFFE869.toInt(), 0.62f)
                            spawnBurstParticles(t.x, t.y, 0xFFFFE869.toInt(), 26, 270f, 6f)
                            bannerText = "★ LEVEL 60 APEX EVOLUTION UNLOCKED!"
                            bannerTimer = 3.5f
                            onAchievement(AchievementDef.CELESTIAL)
                        }
                        else -> if (t.level % 5 == 0) {
                            spawnBurstParticles(t.x, t.y, 0xFFFFE869.toInt(), 6, 120f, 3.5f)
                        }
                    }
                    if (queuedMaxStat in 0 until StatKind.entries.size && t.statPoints > 0 && t.stats[queuedMaxStat] < 7) {
                        t.stats[queuedMaxStat]++
                        t.statPoints--
                    }
                    sound.playOrbCollect((t.level % 6))
                } else {
                    if (t.isEasyBot) {
                        if (t.level >= 20) break
                        if (t.statPoints > 0) {
                            val s = Random.nextInt(8)
                            if (t.stats[s] < 3) { t.stats[s]++; t.statPoints-- }
                        }
                        if (t.level == 15 && t.tankClass.tier == 1) {
                            val nextChoices = t.tankClass.availableUpgrades(t.level)
                            if (nextChoices.isNotEmpty()) t.switchClass(nextChoices.random())
                        }
                    } else {
                        if (t.statPoints > 0) {
                            val s = Random.nextInt(8)
                            if (t.stats[s] < 7) { t.stats[s]++; t.statPoints-- }
                        }
                        val nextChoices = t.tankClass.availableUpgrades(t.level)
                        if (nextChoices.isNotEmpty()) {
                            t.switchClass(nextChoices.random())
                        }
                    }
                }
            } else {
                break
            }
        }
    }

    private fun pickAllAreaShapeKind(): ShapeKind {
        val roll = Random.nextFloat()
        return when {
            roll < 0.60f -> ShapeKind.SQUARE    // 60% Squares
            roll < 0.90f -> ShapeKind.TRIANGLE  // 30% Triangles
            else -> ShapeKind.PENTAGON          // 10% Pentagons (+ nest alphas)
        }
    }

    private fun spawnRandomShapeInBounds(minX: Float, minY: Float, maxX: Float, maxY: Float) {
        val kind = pickAllAreaShapeKind()
        val spanX = (maxX - minX).coerceAtLeast(10f)
        val spanY = (maxY - minY).coerceAtLeast(10f)
        repeat(8) {
            val x = (minX + Random.nextFloat() * spanX).coerceIn(120f, worldWidth - 120f)
            val y = (minY + Random.nextFloat() * spanY).coerceIn(120f, worldHeight - 120f)
            if (walls.none { it.containsCircle(x, y, kind.radius + 10f) }) {
                shapes.add(
                    acquireShape(nextId++, kind, x, y, Random.nextFloat() * 6.283f, rotSpeed = (Random.nextFloat() - 0.5f) * 0.7f)
                )
                return
            }
        }
    }

    private fun spawnShapeNearActivePlayer() {
        var anchorCount = 0
        var chosenX = camX
        var chosenY = camY
        for (i in 0 until tanks.size) {
            val t = tanks[i]
            if (t.alive && (t.isPlayer || t.isRemotePlayer)) {
                anchorCount++
                if (Random.nextInt(anchorCount) == 0) {
                    chosenX = t.x
                    chosenY = t.y
                }
            }
        }
        val kind = pickAllAreaShapeKind()
        val minTankDistSq = 260f * 260f
        repeat(10) {
            val angle = Random.nextFloat() * 6.283f
            val dist = 340f + Random.nextFloat() * 1010f
            val x = (chosenX + cos(angle) * dist).coerceIn(120f, worldWidth - 120f)
            val y = (chosenY + sin(angle) * dist).coerceIn(120f, worldHeight - 120f)
            var blocked = false
            for (wi in 0 until walls.size) {
                if (walls[wi].containsCircle(x, y, kind.radius + 10f)) {
                    blocked = true
                    break
                }
            }
            if (!blocked) {
                for (ti in 0 until tanks.size) {
                    val t = tanks[ti]
                    if (t.alive && distSq(t.x, t.y, x, y) < minTankDistSq) {
                        blocked = true
                        break
                    }
                }
            }
            if (!blocked) {
                shapes.add(
                    acquireShape(nextId++, kind, x, y, Random.nextFloat() * 6.283f, rotSpeed = (Random.nextFloat() - 0.5f) * 0.7f)
                )
                return
            }
        }
        spawnRandomShape()
    }

    private fun spawnRandomShape() {
        val kind = pickAllAreaShapeKind()
        // Only 25% of Pentagons cluster in the center nest so 75% (plus all Squares & Triangles) fill every area of the map.
        val inNest = (kind == ShapeKind.PENTAGON && Random.nextFloat() < 0.25f)
        repeat(10) {
            val x: Float
            val y: Float
            if (inNest) {
                val a = Random.nextFloat() * 6.283f
                val r = Random.nextFloat() * nestRadius
                x = worldWidth * 0.5f + cos(a) * r
                y = worldHeight * 0.5f + sin(a) * r
            } else {
                x = 120f + Random.nextFloat() * (worldWidth - 240f)
                y = 120f + Random.nextFloat() * (worldHeight - 240f)
            }
            if (walls.none { it.containsCircle(x, y, kind.radius + 10f) }) {
                shapes.add(
                    acquireShape(nextId++, kind, x, y, Random.nextFloat() * 6.283f, rotSpeed = (Random.nextFloat() - 0.5f) * 0.7f)
                )
                return
            }
        }
    }

    private fun spawnAlphaPentagon() {
        val a = Random.nextFloat() * 6.283f
        val r = 100f + Random.nextFloat() * (nestRadius - 140f)
        shapes.add(
            acquireShape(nextId++, ShapeKind.ALPHA_PENTAGON, worldWidth * 0.5f + cos(a) * r, worldHeight * 0.5f + sin(a) * r, Random.nextFloat() * 6.283f, rotSpeed = 0.16f)
        )
    }

    private fun spawnCrasher() {
        val a = Random.nextFloat() * 6.283f
        val r = Random.nextFloat() * nestRadius
        shapes.add(acquireShape(nextId++, ShapeKind.CRASHER, worldWidth * 0.5f + cos(a) * r, worldHeight * 0.5f + sin(a) * r, a))
    }

    private fun spawnAiTank(team: TeamColor?) {
        val archetype = when {
            Random.nextFloat() < 0.28f -> BotArchetype.HARD
            Random.nextFloat() < 0.65f -> BotArchetype.NORMAL
            else -> BotArchetype.EASY
        }
        spawnArchetypeBot(team, archetype, BotBehavior.AGGRESSIVE)
    }

    private fun spawnArchetypeBot(
        team: TeamColor?,
        archetype: BotArchetype,
        configuredBehavior: BotBehavior = BotBehavior.AGGRESSIVE
    ) {
        val (px, py) = spawnPointForTeam(team)
        val baseName = aiNames.random()
        val regionTag = if (isWorldMatchActive()) {
            CountryDirectory.allCountries.random().flagEmoji + " "
        } else {
            ""
        }
        val displayName = when (archetype) {
            BotArchetype.HARD -> "★ $regionTag$baseName"
            BotArchetype.EASY -> "$regionTag$baseName"
            BotArchetype.NORMAL -> "$regionTag$baseName"
        }
        val botClass = when (archetype) {
            BotArchetype.HARD -> listOf(TankClass.MAGNETRON, TankClass.PENDULUM, TankClass.MIRAGE, TankClass.FABRICATOR, TankClass.PYLON).random()
            BotArchetype.NORMAL -> listOf(TankClass.TANK, TankClass.TWIN, TankClass.SNIPER, TankClass.MAGNETRON, TankClass.PENDULUM, TankClass.MIRAGE).random()
            BotArchetype.EASY -> TankClass.TANK
        }
        val bot = acquireTank(
            id = nextId++,
            name = displayName.take(14),
            isPlayer = false,
            x = px,
            y = py,
            tankClass = botClass,
            team = team
        )
        bot.botArchetype = archetype
        bot.botBehavior = resolveEffectiveBehavior(configuredBehavior)
        bot.isEasyBot = archetype == BotArchetype.EASY
        val startXp = archetype.starterXpOptions.random()
        if (startXp > 0) awardXp(bot, startXp)
        bot.hp = bot.maxHp()
        tanks.add(bot)
    }

    // ==================== AUTHENTIC DIEP.IO CANVAS 2D RENDERER ====================
    fun draw(canvas: Canvas, width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        synchronized(lock) {
            val theme = arenaTheme
            canvas.drawColor(theme.outerBg)

            val baseScale = (min(width, height) / 620f).coerceIn(0.56f, 1.95f)
            val scale = baseScale * camZoom
            val shakeX = if (screenShake > 0.2f) (Random.nextFloat() - 0.5f) * screenShake else 0f
            val shakeY = if (screenShake > 0.2f) (Random.nextFloat() - 0.5f) * screenShake else 0f

            canvas.save()
            canvas.translate(width * 0.5f + shakeX, height * 0.5f + shakeY)
            canvas.scale(scale, scale)
            canvas.translate(-camX, -camY)

            val viewHalfW = (width * 0.5f) / scale + gridSize
            val viewHalfH = (height * 0.5f) / scale + gridSize
            val cullLeft = camX - viewHalfW - 140f
            val cullRight = camX + viewHalfW + 140f
            val cullTop = camY - viewHalfH - 140f
            val cullBottom = camY + viewHalfH + 140f
            lastCullLeft = cullLeft
            lastCullRight = cullRight
            lastCullTop = cullTop
            lastCullBottom = cullBottom
            hasRenderBounds = true

            // Playable arena concrete surface
            fillPaint.color = theme.arenaBg
            fillPaint.alpha = 255
            canvas.drawRect(0f, 0f, worldWidth, worldHeight, fillPaint)

            // Colored Safe Team Base Zones
            for (base in baseZones) {
                fillPaint.color = base.team.baseFillColor
                fillPaint.alpha = if (theme == ArenaTheme.NEON) 58 else 72
                canvas.drawRect(base.left, base.top, base.right, base.bottom, fillPaint)
                strokePaint.color = base.team.baseStrokeColor
                strokePaint.alpha = 215
                strokePaint.strokeWidth = 9f * activeClarityStroke
                canvas.drawRect(base.left, base.top, base.right, base.bottom, strokePaint)
            }
            fillPaint.alpha = 255
            strokePaint.alpha = 255

            val prof = activeProfile

            // Central Pentagon Nest subtle pink aura
            if (prof.showNestAura) {
                fillPaint.color = if (theme.neonTrails) 0x22F177DD else 0x16F177DD
                canvas.drawCircle(worldWidth * 0.5f, worldHeight * 0.5f, nestRadius, fillPaint)
            }

            // Batched non-AA graph-paper grid lines (1 single native draw call, ultra-crisp & fast!)
            gridPaint.color = theme.gridColor
            gridPaint.strokeWidth = (if (theme.neonTrails) 1.4f else 1.6f) * activeClarityStroke.coerceAtMost(1.15f)
            val startX = (((camX - viewHalfW) / gridSize).toInt() * gridSize).coerceAtLeast(0f)
            val endX = (camX + viewHalfW).coerceAtMost(worldWidth)
            val startY = (((camY - viewHalfH) / gridSize).toInt() * gridSize).coerceAtLeast(0f)
            val endY = (camY + viewHalfH).coerceAtMost(worldHeight)
            var gIdx = 0
            var gx = startX
            while (gx <= endX && gIdx + 4 <= gridLinesBuf.size) {
                gridLinesBuf[gIdx++] = gx
                gridLinesBuf[gIdx++] = startY
                gridLinesBuf[gIdx++] = gx
                gridLinesBuf[gIdx++] = endY
                gx += gridSize
            }
            var gy = startY
            while (gy <= endY && gIdx + 4 <= gridLinesBuf.size) {
                gridLinesBuf[gIdx++] = startX
                gridLinesBuf[gIdx++] = gy
                gridLinesBuf[gIdx++] = endX
                gridLinesBuf[gIdx++] = gy
                gy += gridSize
            }
            if (gIdx > 0) canvas.drawLines(gridLinesBuf, 0, gIdx, gridPaint)

            // Maze Walls (culled)
            for (w in walls) {
                if (w.right < cullLeft || w.left > cullRight || w.bottom < cullTop || w.top > cullBottom) continue
                fillPaint.color = theme.wallFill
                fillPaint.alpha = 255
                canvas.drawRect(w.left, w.top, w.right, w.bottom, fillPaint)
                strokePaint.color = theme.wallStroke
                strokePaint.alpha = 255
                strokePaint.strokeWidth = 7f
                canvas.drawRect(w.left, w.top, w.right, w.bottom, strokePaint)
            }

            // Speed Boost Pads (under entities)
            for (bp in boostPads) {
                if (bp.x !in cullLeft..cullRight || bp.y !in cullTop..cullBottom) continue
                canvas.save()
                canvas.translate(bp.x, bp.y)
                canvas.rotate(bp.angleRad * 57.2958f)
                fillPaint.color = 0x4400E5FF; fillPaint.alpha = 110
                canvas.drawCircle(0f, 0f, bp.radius, fillPaint)
                strokePaint.color = 0xFF00E5FF.toInt(); strokePaint.alpha = 200; strokePaint.strokeWidth = 5f
                val pulse = ((simTime * 3f) % 1f) * 18f - 9f
                for (offIdx in 0 until BOOST_ARROW_OFFSETS.size) {
                    val ox = BOOST_ARROW_OFFSETS[offIdx] + pulse
                    canvas.drawLine(ox - 12f, -18f, ox + 10f, 0f, strokePaint)
                    canvas.drawLine(ox - 12f, 18f, ox + 10f, 0f, strokePaint)
                }
                canvas.restore()
            }

            // Healing Beacons (spatially culled)
            beaconGrid.forEachInBounds(cullLeft - 170f, cullTop - 170f, cullRight + 170f, cullBottom + 170f) { bc ->
                if (bc.x + bc.radius < cullLeft || bc.x - bc.radius > cullRight ||
                    bc.y + bc.radius < cullTop || bc.y - bc.radius > cullBottom) return@forEachInBounds
                fillPaint.color = 0x2443FF91; fillPaint.alpha = 110
                canvas.drawCircle(bc.x, bc.y, bc.radius, fillPaint)
                strokePaint.color = 0xFF43FF91.toInt(); strokePaint.alpha = 200; strokePaint.strokeWidth = 4f
                canvas.drawCircle(bc.x, bc.y, bc.radius, strokePaint)
                fillPaint.color = 0xFF43FF91.toInt(); fillPaint.alpha = 255
                canvas.drawCircle(bc.x, bc.y, 16f, fillPaint)
            }

            // Destructible Cover Walls
            for (dwi in 0 until destructibleWalls.size) {
                val dw = destructibleWalls[dwi]
                if (!dw.alive || dw.right < cullLeft || dw.left > cullRight || dw.bottom < cullTop || dw.top > cullBottom) continue
                fillPaint.color = if (dw.hitFlash > 0.3f) Color.WHITE else 0xFFD9954E.toInt()
                fillPaint.alpha = 255
                canvas.drawRect(dw.left, dw.top, dw.right, dw.bottom, fillPaint)
                strokePaint.color = 0xFF6E4319.toInt(); strokePaint.strokeWidth = 5f
                canvas.drawRect(dw.left, dw.top, dw.right, dw.bottom, strokePaint)
                // Crack line when damaged
                if (dw.hp < dw.maxHp * 0.7f) {
                    strokePaint.strokeWidth = 3f
                    canvas.drawLine(dw.left + 8f, dw.top + 6f, dw.cx, dw.cy, strokePaint)
                    canvas.drawLine(dw.cx, dw.cy, dw.right - 8f, dw.bottom - 6f, strokePaint)
                }
            }

            // Explosive Barrels (spatially culled)
            barrelGrid.forEachInBounds(cullLeft - 32f, cullTop - 32f, cullRight + 32f, cullBottom + 32f) { br ->
                if (!br.alive || br.x !in cullLeft..cullRight || br.y !in cullTop..cullBottom) return@forEachInBounds
                fillPaint.color = if (br.hitFlash > 0.3f) Color.WHITE else 0xFFE53935.toInt()
                fillPaint.alpha = 255
                canvas.drawCircle(br.x, br.y, br.radius, fillPaint)
                strokePaint.color = 0xFF611515.toInt(); strokePaint.strokeWidth = 4.2f
                canvas.drawCircle(br.x, br.y, br.radius, strokePaint)
                fillPaint.color = 0xFFFFD54F.toInt()
                canvas.drawCircle(br.x, br.y, br.radius * 0.42f, fillPaint)
            }

            // Proximity Mines (spatially culled)
            mineGrid.forEachInBounds(cullLeft - 28f, cullTop - 28f, cullRight + 28f, cullBottom + 28f) { m ->
                if (!m.alive || m.x !in cullLeft..cullRight || m.y !in cullTop..cullBottom) return@forEachInBounds
                val blink = ((simTime * 6f).toInt() % 2 == 0)
                fillPaint.color = 0xFF424242.toInt(); fillPaint.alpha = 255
                canvas.drawCircle(m.x, m.y, m.radius, fillPaint)
                fillPaint.color = if (m.armTimer > 0f) 0xFFFFD54F.toInt() else if (blink) 0xFFFF5252.toInt() else 0xFF880E0E.toInt()
                canvas.drawCircle(m.x, m.y, m.radius * 0.45f, fillPaint)
            }

            // Golden Supply Drops (spatially culled)
            supplyDropGrid.forEachInBounds(cullLeft - 85f, cullTop - 85f, cullRight + 85f, cullBottom + 85f) { sd ->
                if (!sd.alive || sd.x !in cullLeft..cullRight || sd.y !in cullTop..cullBottom) return@forEachInBounds
                if (!sd.landed) {
                    val f = (sd.fallTimer / 1.6f).coerceIn(0f, 1f)
                    strokePaint.color = sd.powerUp.colorInt; strokePaint.alpha = 180; strokePaint.strokeWidth = 4f
                    canvas.drawCircle(sd.x, sd.y, sd.radius + f * 54f, strokePaint)
                    fillPaint.color = 0x44FFD54F; fillPaint.alpha = 100
                    canvas.drawCircle(sd.x, sd.y, sd.radius * (1f - f * 0.35f), fillPaint)
                } else {
                    val r = sd.radius
                    rectTmp.set(sd.x - r, sd.y - r, sd.x + r, sd.y + r)
                    fillPaint.color = 0xFFFFD54F.toInt(); fillPaint.alpha = 255
                    canvas.drawRoundRect(rectTmp, 8f, 8f, fillPaint)
                    strokePaint.color = sd.powerUp.colorInt; strokePaint.strokeWidth = 4.5f
                    canvas.drawRoundRect(rectTmp, 8f, 8f, strokePaint)
                    textPaint.textSize = 13f; textPaint.color = 0xFF1A1A1A.toInt()
                    canvas.drawText(sd.powerUp.label, sd.x, sd.y + 5f, textPaint)
                }
            }
            fillPaint.alpha = 255
            strokePaint.alpha = 255

            // Shrinking Red Zone border for Tag mode
            if (gameMode == GameMode.TAG && tagShrinkInset > 2f) {
                strokePaint.color = 0x99F14E54.toInt()
                strokePaint.strokeWidth = 14f
                canvas.drawRect(tagShrinkInset, tagShrinkInset, worldWidth - tagShrinkInset, worldHeight - tagShrinkInset, strokePaint)
            }

            // Battle Royale Shrinking Storm / Lava Ring
            if (gameMode == GameMode.BATTLE_ROYALE) {
                strokePaint.color = 0xCCFF5722.toInt()
                strokePaint.strokeWidth = 22f
                canvas.drawCircle(worldWidth * 0.5f, worldHeight * 0.5f, stormRadius, strokePaint)
                strokePaint.color = 0x55FFEB3B
                strokePaint.strokeWidth = 6f
                canvas.drawCircle(worldWidth * 0.5f, worldHeight * 0.5f, stormRadius - 12f, strokePaint)
            }

            // Rebuild bullet & drone spatial grids for O(visible) camera culling
            bulletGrid.clear()
            for (i in 0 until bullets.size) {
                val b = bullets[i]
                bulletGrid.insert(b, b.x, b.y)
            }
            droneGrid.clear()
            for (i in 0 until drones.size) {
                val d = drones[i]
                droneGrid.insert(d, d.x, d.y)
            }

            for (dom in dominators) {
                if (dom.x in cullLeft..cullRight && dom.y in cullTop..cullBottom) drawDominator(canvas, dom)
            }
            shapeGrid.forEachInBounds(cullLeft - 78f, cullTop - 78f, cullRight + 78f, cullBottom + 78f) { s ->
                if (s.x in cullLeft..cullRight && s.y in cullTop..cullBottom) drawShape(canvas, s)
            }
            fillPaint.alpha = 255
            strokePaint.alpha = 255
            trapGrid.forEachInBounds(cullLeft - 28f, cullTop - 28f, cullRight + 28f, cullBottom + 28f) { tr ->
                if (tr.alive && tr.x in cullLeft..cullRight && tr.y in cullTop..cullBottom) drawTrap(canvas, tr)
            }
            bulletGrid.forEachInBounds(cullLeft - 40f, cullTop - 40f, cullRight + 40f, cullBottom + 40f) { b ->
                if (b.x in cullLeft..cullRight && b.y in cullTop..cullBottom) drawBullet(canvas, b, theme.neonTrails)
            }
            fillPaint.alpha = 255
            strokePaint.alpha = 255
            droneGrid.forEachInBounds(cullLeft - 28f, cullTop - 28f, cullRight + 28f, cullBottom + 28f) { d ->
                if (d.x in cullLeft..cullRight && d.y in cullTop..cullBottom) {
                    val dr = when {
                        d.kind == DroneKind.MINION -> 14f
                        d.kind == DroneKind.SQUARE -> AegisDefenseSystem.AEGIS_SQUARE_DRONE_HALF_SIZE
                        d.isSwarm -> 10.5f
                        else -> 13f
                    }
                    drawDrone(
                        canvas, d.x, d.y, d.angleRad, d.fillColor, d.strokeColor, dr,
                        d.kind, d.defenseState == DefenseState.INTERCEPTING, d.isPhaseShift
                    )
                }
            }
            for (bdi in 0 until baseDrones.size) {
                val bd = baseDrones[bdi]
                if (bd.x in cullLeft..cullRight && bd.y in cullTop..cullBottom) drawDrone(canvas, bd.x, bd.y, bd.angleRad, bd.team.fillColor, bd.team.strokeColor, 16f)
            }

            // Zero-allocation Healer Repair Link Beams (spatial grid accelerated)
            strokePaint.color = 0xFF43FF91.toInt()
            strokePaint.strokeWidth = 6f * activeClarityStroke
            val beamRangeSq = 280f * 280f
            tankGrid.forEachInBounds(cullLeft - 320f, cullTop - 320f, cullRight + 320f, cullBottom + 320f) { t ->
                if (!t.alive || t.squadRole != SquadRole.HEALER || t.team == null) return@forEachInBounds
                var bestTarget: TankEntity? = null
                var bestHpFrac = 0.98f
                tankGrid.forEachInRadius(t.x, t.y, 280f + 72f) { mate ->
                    if (!mate.alive || mate.id == t.id || mate.team != t.team) return@forEachInRadius
                    val maxH = mate.maxHp()
                    val frac = mate.hp / maxH
                    if (frac < bestHpFrac && distSq(t.x, t.y, mate.x, mate.y) < beamRangeSq) {
                        bestHpFrac = frac
                        bestTarget = mate
                    }
                }
                val target = bestTarget
                if (target != null) {
                    strokePaint.alpha = 180
                    canvas.drawLine(t.x, t.y, target.x, target.y, strokePaint)
                }
            }
            strokePaint.alpha = 255

            tankGrid.forEachInBounds(cullLeft - 72f, cullTop - 72f, cullRight + 72f, cullBottom + 72f) { t ->
                if (t.x in cullLeft..cullRight && t.y in cullTop..cullBottom) drawTank(canvas, t)
            }
            fillPaint.alpha = 255
            strokePaint.alpha = 255
            drawActivePet(canvas)
            fillPaint.alpha = 255
            strokePaint.alpha = 255
            for (fl in flags) {
                if (fl.x in cullLeft..cullRight && fl.y in cullTop..cullBottom) drawFlag(canvas, fl)
            }

            // Omega Core Raid Boss Sweeping Laser!
            if (bossLaser.active) {
                val rb = tanks.firstOrNull { it.isRaidBoss && it.alive }
                if (rb != null) {
                    val ex = rb.x + cos(bossLaser.angleRad) * bossLaser.length
                    val ey = rb.y + sin(bossLaser.angleRad) * bossLaser.length
                    if (bossLaser.warningTimer > 0f) {
                        strokePaint.color = 0x99FFEA00.toInt()
                        strokePaint.strokeWidth = 8f
                        canvas.drawLine(rb.x, rb.y, ex, ey, strokePaint)
                    } else {
                        strokePaint.color = 0x77FF1744
                        strokePaint.strokeWidth = 48f
                        canvas.drawLine(rb.x, rb.y, ex, ey, strokePaint)
                        strokePaint.color = 0xFFFFFFFF.toInt()
                        strokePaint.strokeWidth = 14f
                        canvas.drawLine(rb.x, rb.y, ex, ey, strokePaint)
                    }
                }
            }

            // Stealth Bushes / Nebula Clouds (quality-scaled overdraw)
            for (bush in bushes) {
                if (bush.x !in cullLeft..cullRight || bush.y !in cullTop..cullBottom) continue
                fillPaint.color = if (bush.isNebula) 0x885C3A8A.toInt() else 0x882E7D32.toInt()
                fillPaint.alpha = 145
                canvas.drawCircle(bush.x, bush.y, bush.radius, fillPaint)
                if (prof.detailedBushes) {
                    fillPaint.color = if (bush.isNebula) 0x667C4DFF else 0x6643A047
                    canvas.drawCircle(bush.x - bush.radius * 0.35f, bush.y - bush.radius * 0.2f, bush.radius * 0.56f, fillPaint)
                    canvas.drawCircle(bush.x + bush.radius * 0.32f, bush.y + bush.radius * 0.24f, bush.radius * 0.52f, fillPaint)
                }
            }
            fillPaint.alpha = 255

            // Pooled Hit / Explosion / KO Spark Particles (culled to camera viewport)
            for (i in 0 until particles.size) {
                val p = particles[i]
                if (p.x !in cullLeft..cullRight || p.y !in cullTop..cullBottom) continue
                val tNorm = (p.life / p.maxLife).coerceIn(0f, 1f)
                fillPaint.color = p.colorInt
                fillPaint.alpha = (tNorm * 235f).toInt()
                canvas.drawCircle(p.x, p.y, p.radius * (0.45f + 0.55f * tNorm), fillPaint)
            }
            fillPaint.alpha = 255

            // Chain Lightning Arcs (culled to camera viewport)
            for (arc in lightningArcs) {
                if ((arc.x1 < cullLeft && arc.x2 < cullLeft) || (arc.x1 > cullRight && arc.x2 > cullRight) ||
                    (arc.y1 < cullTop && arc.y2 < cullTop) || (arc.y1 > cullBottom && arc.y2 > cullBottom)) continue
                val a = ((arc.life / arc.maxLife).coerceIn(0f, 1f) * 255f).toInt()
                strokePaint.color = arc.colorInt
                strokePaint.alpha = a
                strokePaint.strokeWidth = 5f * activeClarityStroke
                val mx = (arc.x1 + arc.x2) * 0.5f + (Random.nextFloat() - 0.5f) * 28f
                val my = (arc.y1 + arc.y2) * 0.5f + (Random.nextFloat() - 0.5f) * 28f
                canvas.drawLine(arc.x1, arc.y1, mx, my, strokePaint)
                canvas.drawLine(mx, my, arc.x2, arc.y2, strokePaint)
            }
            strokePaint.alpha = 255

            // Shockwave pulse rings (culled to camera viewport, double ring on ULTRA!)
            for (sw in shockwaves) {
                if (sw.x + sw.maxRadius < cullLeft || sw.x - sw.maxRadius > cullRight ||
                    sw.y + sw.maxRadius < cullTop || sw.y - sw.maxRadius > cullBottom) continue
                val p = 1f - (sw.life / sw.maxLife).coerceIn(0f, 1f)
                val rad = sw.maxRadius * p
                val alpha = ((1f - p) * 210f).toInt().coerceIn(0, 255)
                strokePaint.color = sw.colorInt
                strokePaint.alpha = alpha
                strokePaint.strokeWidth = (10f * (1f - p)).coerceAtLeast(2f)
                canvas.drawCircle(sw.x, sw.y, rad, strokePaint)
                if (prof.doubleShockwaves && p > 0.14f) {
                    strokePaint.alpha = (alpha * 0.55f).toInt()
                    strokePaint.strokeWidth = (4.5f * (1f - p)).coerceAtLeast(1.4f)
                    canvas.drawCircle(sw.x, sw.y, rad * 0.72f, strokePaint)
                }
            }
            strokePaint.alpha = 255

            // Floating XP / KO popups (single pass on LOW, outlined on MED+)
            for (ft in floatingTexts) {
                if (ft.x !in cullLeft..cullRight || ft.y !in cullTop..cullBottom) continue
                val a = ((ft.life / ft.maxLife).coerceIn(0f, 1f) * 255f).toInt()
                textPaint.textSize = ft.size
                textPaint.color = ft.colorInt
                textPaint.alpha = a
                if (prof.outlineFloatingText) {
                    textStrokePaint.textSize = ft.size
                    textStrokePaint.color = 0xFF222222.toInt()
                    textStrokePaint.alpha = a
                    textStrokePaint.strokeWidth = 3.8f * activeClarityTextStroke
                    canvas.drawText(ft.text, ft.x, ft.y, textStrokePaint)
                }
                canvas.drawText(ft.text, ft.x, ft.y, textPaint)
            }
            textPaint.alpha = 255
            textStrokePaint.alpha = 255

            fillPaint.alpha = 255
            strokePaint.alpha = 255
            strokePaint.color = theme.borderColor
            strokePaint.strokeWidth = 6f
            canvas.drawRect(0f, 0f, worldWidth, worldHeight, strokePaint)

            canvas.restore()

            // Authentic diep.io #1 Leader Arrow in screen space (all match modes)
            drawLeaderArrow(canvas, width, height, scale)
        }
    }

    private fun drawLeaderArrow(canvas: Canvas, width: Int, height: Int, scale: Float) {
        if (phase != DiepPhase.PLAYING && phase != DiepPhase.PAUSED) return
        var leader: TankEntity? = null
        var bestScore = Int.MIN_VALUE
        for (i in 0 until tanks.size) {
            val t = tanks[i]
            if (!t.alive || t.isArenaCloser) continue
            if (leader == null || t.score > bestScore) {
                leader = t
                bestScore = t.score
            }
        }
        if (leader == null || leader.isPlayer) return

        val halfW = width * 0.5f
        val halfH = height * 0.5f
        val dxWorld = leader.x - camX
        val dyWorld = leader.y - camY
        val sx = halfW + dxWorld * scale
        val sy = halfH + dyWorld * scale
        val visiblePad = 40f
        if (sx >= visiblePad && sx <= width - visiblePad && sy >= visiblePad && sy <= height - visiblePad) {
            return
        }

        val distSq = dxWorld * dxWorld + dyWorld * dyWorld
        if (distSq < 1f) return
        val dist = kotlin.math.sqrt(distSq)
        val nx = dxWorld / dist
        val ny = dyWorld / dist
        val px = -ny
        val py = nx

        // Smooth elliptical orbit inside HUD safe margins (scales cleanly across phone/tablet/TV)
        val orbitRx = (halfW * 0.72f).coerceAtLeast(64f)
        val orbitRy = (halfH * 0.66f).coerceAtLeast(56f)
        val cx = halfW + nx * orbitRx
        val cy = halfH + ny * orbitRy
        val arrowLen = (min(width, height) * 0.048f).coerceIn(18f, 34f)
        val arrowHalfBase = arrowLen * 0.68f
        val backLen = arrowLen * 0.42f

        val tipX = cx + nx * arrowLen
        val tipY = cy + ny * arrowLen
        val leftX = cx - nx * backLen + px * arrowHalfBase
        val leftY = cy - ny * backLen + py * arrowHalfBase
        val rightX = cx - nx * backLen - px * arrowHalfBase
        val rightY = cy - ny * backLen - py * arrowHalfBase

        polyPath.reset()
        polyPath.moveTo(tipX, tipY)
        polyPath.lineTo(leftX, leftY)
        polyPath.lineTo(rightX, rightY)
        polyPath.close()

        val prevStrokeWidth = strokePaint.strokeWidth
        fillPaint.color = 0xFF3E3E3E.toInt()
        fillPaint.alpha = 115
        canvas.drawPath(polyPath, fillPaint)

        strokePaint.color = 0xFF1A1A1A.toInt()
        strokePaint.alpha = 155
        strokePaint.strokeWidth = 3f
        canvas.drawPath(polyPath, strokePaint)

        // Subtle #1 leader accent indicator (team color in team modes, gold in FFA/solo modes)
        fillPaint.color = leader.team?.fillColor ?: 0xFFFFE066.toInt()
        fillPaint.alpha = 175
        canvas.drawCircle(cx + nx * (arrowLen * 0.10f), cy + ny * (arrowLen * 0.10f), arrowLen * 0.19f, fillPaint)

        fillPaint.alpha = 255
        strokePaint.alpha = 255
        strokePaint.strokeWidth = prevStrokeWidth
    }

    private fun drawDominator(canvas: Canvas, dom: DominatorEntity) {
        val fill = if (dom.hitFlash > 0.35f) Color.WHITE else (dom.owner?.fillColor ?: 0xFFFFE869.toInt())
        val stroke = dom.owner?.strokeColor ?: 0xFFB8A333.toInt()
        canvas.save()
        canvas.translate(dom.x, dom.y)
        // Hex base plate
        polyPath.reset()
        val pr = dom.radius * 1.18f
        for (i in 0 until 6) {
            val a = (2.0 * PI * i / 6.0).toFloat()
            val px = cos(a) * pr; val py = sin(a) * pr
            if (i == 0) polyPath.moveTo(px, py) else polyPath.lineTo(px, py)
        }
        polyPath.close()
        fillPaint.color = 0xFF666666.toInt(); fillPaint.alpha = 255
        canvas.drawPath(polyPath, fillPaint)
        strokePaint.color = 0xFF3E3E3E.toInt(); strokePaint.strokeWidth = 5f
        canvas.drawPath(polyPath, strokePaint)

        // Heavy cannon
        canvas.rotate(dom.angleRad * 57.2958f)
        barrelPath.reset()
        barrelPath.moveTo(0f, -26f)
        barrelPath.lineTo(dom.radius * 1.48f, -18f)
        barrelPath.lineTo(dom.radius * 1.48f, 18f)
        barrelPath.lineTo(0f, 26f)
        barrelPath.close()
        fillPaint.color = 0xFF999999.toInt(); canvas.drawPath(barrelPath, fillPaint)
        strokePaint.color = 0xFF555555.toInt(); strokePaint.strokeWidth = 4.5f; canvas.drawPath(barrelPath, strokePaint)

        fillPaint.color = fill; canvas.drawCircle(0f, 0f, dom.radius, fillPaint)
        strokePaint.color = stroke; strokePaint.strokeWidth = 5f; canvas.drawCircle(0f, 0f, dom.radius, strokePaint)
        canvas.restore()

        drawHealthBar(canvas, dom.x, dom.y + dom.radius + 22f, dom.radius * 1.8f, (dom.hp / dom.maxHp).coerceIn(0f, 1f))
    }

    private fun drawFlag(canvas: Canvas, fl: FlagEntity) {
        val pulse = 1f + sin(simTime * 5f) * 0.08f
        canvas.save()
        canvas.translate(fl.x, fl.y)
        if (fl.carrierId != -1) canvas.translate(0f, -44f)
        // Flagpole
        strokePaint.color = 0xFF333333.toInt(); strokePaint.strokeWidth = 5f
        canvas.drawLine(-10f, 22f, -10f, -26f, strokePaint)
        // Pennant triangle
        polyPath.reset()
        polyPath.moveTo(-10f, -26f)
        polyPath.lineTo(24f * pulse, -14f)
        polyPath.lineTo(-10f, -2f)
        polyPath.close()
        fillPaint.color = fl.team.fillColor; fillPaint.alpha = 255
        canvas.drawPath(polyPath, fillPaint)
        strokePaint.color = fl.team.strokeColor; strokePaint.strokeWidth = 3f
        canvas.drawPath(polyPath, strokePaint)
        canvas.restore()
    }

    private fun drawShape(canvas: Canvas, s: PolygonShape) {
        val alpha = if (s.alive) 255 else ((s.deathTimer / 0.25f).coerceIn(0f, 1f) * 255).toInt()
        val scale = if (s.alive) 1f else (1f + (1f - s.deathTimer / 0.25f) * 0.35f)
        val r = s.kind.radius * scale
        canvas.save()
        canvas.translate(s.x, s.y)
        canvas.rotate(s.angleRad * 57.2958f)
        polyPath.reset()
        val sides = s.kind.sides
        for (i in 0 until sides) {
            val a = (2.0 * PI * i / sides).toFloat()
            val px = cos(a) * r; val py = sin(a) * r
            if (i == 0) polyPath.moveTo(px, py) else polyPath.lineTo(px, py)
        }
        polyPath.close()
        fillPaint.color = if (s.hitFlash > 0.35f) Color.WHITE else s.kind.fillColor
        fillPaint.alpha = alpha
        canvas.drawPath(polyPath, fillPaint)
        strokePaint.color = s.kind.strokeColor
        strokePaint.alpha = alpha
        strokePaint.strokeWidth = (r * 0.145f).coerceIn(2.6f, 7.6f) * activeClarityStroke
        canvas.drawPath(polyPath, strokePaint)
        canvas.restore()
        if (s.alive && s.hp < s.kind.maxHp) {
            val barOffset = (s.kind.radius * 0.34f).coerceIn(10f, 20f)
            drawHealthBar(canvas, s.x, s.y + s.kind.radius + barOffset, s.kind.radius * 1.45f, (s.hp / s.kind.maxHp).coerceIn(0f, 1f))
        }
    }

    private fun drawTrap(canvas: Canvas, tr: TrapEntity) {
        canvas.save()
        canvas.translate(tr.x, tr.y)
        canvas.rotate(tr.angleRad * 57.2958f)
        polyPath.reset()
        val outer = tr.radius * 1.15f
        val inner = tr.radius * 0.45f
        for (i in 0 until 6) {
            val a = (PI * i / 3.0).toFloat()
            val rad = if (i % 2 == 0) outer else inner
            val px = cos(a) * rad; val py = sin(a) * rad
            if (i == 0) polyPath.moveTo(px, py) else polyPath.lineTo(px, py)
        }
        polyPath.close()
        fillPaint.color = tr.fillColor; fillPaint.alpha = 255
        canvas.drawPath(polyPath, fillPaint)
        strokePaint.color = if (tr.isOrbitShield && tr.defenseState == DefenseState.INTERCEPTING) 0xFFFFFFFF.toInt() else tr.strokeColor
        strokePaint.alpha = 255
        strokePaint.strokeWidth = if (tr.isOrbitShield) 4.0f else 3.2f
        canvas.drawPath(polyPath, strokePaint)
        if (tr.isElectric) {
            strokePaint.color = 0xAAFFE869.toInt()
            strokePaint.strokeWidth = 3.0f
            canvas.drawCircle(0f, 0f, outer * (1.16f + sin(simTime * 10f + tr.id) * 0.08f), strokePaint)
        } else if (tr.isOrbitShield && tr.defenseState == DefenseState.INTERCEPTING) {
            strokePaint.color = 0xAA00E5FF.toInt()
            strokePaint.strokeWidth = 3.0f
            canvas.drawCircle(0f, 0f, outer * 1.18f, strokePaint)
        }
        canvas.restore()
        if (tr.isOrbitShield && tr.alive && tr.maxHp > 0f && tr.hp < tr.maxHp) {
            drawHealthBar(canvas, tr.x, tr.y + tr.radius + 9f, tr.radius * 1.55f, (tr.hp / tr.maxHp).coerceIn(0f, 1f))
        }
    }

    private fun drawBullet(canvas: Canvas, b: BulletEntity, neonTrails: Boolean) {
        val prof = activeProfile
        val alpha = if (b.alive) 255 else ((b.fadeTimer / 0.22f).coerceIn(0f, 1f) * 255).toInt()
        val r = if (b.alive) b.radius else b.radius * (1f + (1f - b.fadeTimer / 0.22f) * 0.35f)
        if (b.alive && prof.showBulletTrails) {
            val trailLen = when {
                b.isLaser -> 0.085f
                neonTrails -> 0.055f
                else -> 0.028f
            } * prof.neonTrailMult
            strokePaint.color = when {
                b.isLaser -> 0xFF6CF0EC.toInt()
                b.isCrit -> 0xFFFF7043.toInt()
                b.bouncesLeft > 0 -> 0xFFFFD54F.toInt()
                else -> b.fillColor
            }
            strokePaint.alpha = when {
                b.isLaser -> 175
                neonTrails -> 135
                else -> 70
            }
            strokePaint.strokeWidth = r * (if (b.isLaser) 1.75f else if (neonTrails) 1.55f else 1.15f)
            canvas.drawLine(b.x, b.y, b.x - b.vx * trailLen, b.y - b.vy * trailLen, strokePaint)
        }
        // Modifier halo for roguelike ammo cards (HIGH & ULTRA) & Apex cluster shell ring
        if (b.alive && (b.clusterSplitCount > 0 || (prof.showModifierHalos && (b.isCrit || b.isLaser || b.bouncesLeft > 0)))) {
            strokePaint.color = when {
                b.clusterSplitCount > 0 -> 0xFFFFD54F.toInt()
                b.isLaser -> 0xFF6CF0EC.toInt()
                b.isCrit -> 0xFFFF5722.toInt()
                else -> 0xFFFFE082.toInt()
            }
            strokePaint.alpha = 200
            strokePaint.strokeWidth = (if (b.isCrit || b.clusterSplitCount > 0) 4.2f else 3.2f) * activeClarityStroke
            canvas.drawCircle(b.x, b.y, r + 3.8f, strokePaint)
        }
        if (b.alive && b.missileKind != MissileKind.NONE) {
            val angDeg = atan2(b.vy, b.vx) * 57.2958f
            canvas.save()
            canvas.translate(b.x, b.y)
            canvas.rotate(angDeg)
            fillPaint.color = 0xFF787878.toInt(); fillPaint.alpha = alpha
            strokePaint.color = 0xFF424242.toInt(); strokePaint.alpha = alpha; strokePaint.strokeWidth = 2.6f
            if (b.missileKind == MissileKind.SKIMMER) {
                rectTmp.set(-r * 0.32f, -r * 1.38f, r * 0.32f, r * 1.38f)
                canvas.drawRect(rectTmp, fillPaint)
                canvas.drawRect(rectTmp, strokePaint)
            } else {
                rectTmp.set(-r * 1.32f, -r * 0.48f, -r * 0.35f, r * 0.48f)
                canvas.drawRect(rectTmp, fillPaint)
                canvas.drawRect(rectTmp, strokePaint)
            }
            canvas.restore()
        }
        fillPaint.color = if (b.isLaser && b.alive) 0xFFE0FFFF.toInt() else b.fillColor
        fillPaint.alpha = alpha
        canvas.drawCircle(b.x, b.y, r, fillPaint)
        if (b.alive && prof.bulletSpecularDot && r >= 8f) {
            // Subtle crisp specular highlight dot for ultra-clear projectile readability
            fillPaint.color = Color.WHITE
            fillPaint.alpha = 105
            canvas.drawCircle(b.x - r * 0.28f, b.y - r * 0.28f, r * 0.26f, fillPaint)
        }
        strokePaint.color = when {
            b.isLaser -> 0xFF00B2E1.toInt()
            b.bouncesLeft > 0 -> 0xFFFFB300.toInt()
            else -> b.strokeColor
        }
        strokePaint.alpha = alpha
        strokePaint.strokeWidth = (r * 0.22f).coerceIn(2.4f, 4.4f) * activeClarityStroke
        canvas.drawCircle(b.x, b.y, r, strokePaint)
    }

    private fun drawDrone(
        canvas: Canvas,
        x: Float,
        y: Float,
        angleRad: Float,
        fillColor: Int,
        strokeColor: Int,
        r: Float,
        kind: DroneKind = DroneKind.TRIANGLE,
        isIntercepting: Boolean = false,
        isPhaseShift: Boolean = false
    ) {
        canvas.save()
        canvas.translate(x, y)
        if (isPhaseShift) {
            strokePaint.color = 0xCCBA68C8.toInt()
            strokePaint.alpha = 210
            strokePaint.strokeWidth = 2.8f
            canvas.drawCircle(0f, 0f, r * 1.48f, strokePaint)
        }
        if (isIntercepting) {
            strokePaint.color = 0xCC00E5FF.toInt()
            strokePaint.alpha = 220
            strokePaint.strokeWidth = 3.0f
            canvas.drawCircle(0f, 0f, r * 1.38f, strokePaint)
        }
        canvas.rotate(angleRad * 57.2958f)
        val droneStroke = (r * 0.18f).coerceIn(2.2f, 3.8f) * activeClarityStroke
        when (kind) {
            DroneKind.MINION -> {
                // Factory/Foundry mini tank: barrel + circular body
                rectTmp.set(0f, -r * 0.34f, r * 1.42f, r * 0.34f)
                fillPaint.color = 0xFF999999.toInt(); fillPaint.alpha = 255
                canvas.drawRect(rectTmp, fillPaint)
                strokePaint.color = 0xFF555555.toInt(); strokePaint.alpha = 255; strokePaint.strokeWidth = (droneStroke * 0.85f).coerceAtLeast(2.0f)
                canvas.drawRect(rectTmp, strokePaint)
                fillPaint.color = fillColor; fillPaint.alpha = 255
                canvas.drawCircle(0f, 0f, r, fillPaint)
                strokePaint.color = strokeColor; strokePaint.alpha = 255; strokePaint.strokeWidth = droneStroke
                canvas.drawCircle(0f, 0f, r, strokePaint)
            }
            DroneKind.SQUARE -> {
                // Exact equal-sided square drone (width == height == 2 * halfSide)
                val halfSide = r
                rectTmp.set(-halfSide, -halfSide, halfSide, halfSide)
                fillPaint.color = fillColor; fillPaint.alpha = 255
                canvas.drawRoundRect(rectTmp, 1.5f, 1.5f, fillPaint)
                strokePaint.color = strokeColor; strokePaint.alpha = 255; strokePaint.strokeWidth = droneStroke
                canvas.drawRoundRect(rectTmp, 1.5f, 1.5f, strokePaint)
            }
            DroneKind.TRIANGLE -> {
                polyPath.reset()
                for (i in 0 until 3) {
                    val a = (2.0 * PI * i / 3.0).toFloat()
                    val px = cos(a) * r; val py = sin(a) * r
                    if (i == 0) polyPath.moveTo(px, py) else polyPath.lineTo(px, py)
                }
                polyPath.close()
                fillPaint.color = fillColor; fillPaint.alpha = 255
                canvas.drawPath(polyPath, fillPaint)
                strokePaint.color = strokeColor; strokePaint.alpha = 255; strokePaint.strokeWidth = droneStroke
                canvas.drawPath(polyPath, strokePaint)
            }
        }
        canvas.restore()
    }

    private fun drawTank(canvas: Canvas, t: TankEntity) {
        val baseAlpha = if (t.alive) 255 else ((t.deathTimer / 0.35f).coerceIn(0f, 1f) * 255).toInt()
        // Stealth / Phase veil fade (owner sees self clearer at 0.38 min alpha)
        val veilFactor = if (t.phaseVeilTimer > 0f) 0.58f else 1f
        val visFactor = if (t.isPlayer) (t.invisAlpha * veilFactor).coerceAtLeast(0.38f) else (t.invisAlpha * veilFactor)
        val alpha = (baseAlpha * visFactor).toInt().coerceIn(0, 255)
        if (alpha < 10) return
        val r = t.radius * (if (t.alive) 1f else (1f + (1f - t.deathTimer / 0.35f) * 0.45f))

        // World-space secondary mechanic fields (Gravity Well, Time-Dilation Bubble, Repair Pylon)
        if (t.alive && t.gravityWellTimer > 0f && t.gravityWellRadius > 0f) {
            val gwR = t.gravityWellRadius
            val fade = (t.gravityWellTimer / 1.5f).coerceIn(0.25f, 1f)
            fillPaint.color = 0xFF7C4DFF.toInt()
            fillPaint.alpha = (42 * fade).toInt()
            canvas.drawCircle(t.gravityWellX, t.gravityWellY, gwR, fillPaint)
            strokePaint.color = 0xFFB388FF.toInt()
            strokePaint.alpha = (165 * fade).toInt()
            strokePaint.strokeWidth = 3.5f
            canvas.drawCircle(t.gravityWellX, t.gravityWellY, gwR, strokePaint)
            val pullR = gwR * (0.85f - ((simTime * 0.9f) % 0.72f))
            strokePaint.color = 0xFFE040FB.toInt()
            strokePaint.alpha = (150 * fade).toInt()
            strokePaint.strokeWidth = 2.8f
            canvas.drawCircle(t.gravityWellX, t.gravityWellY, pullR, strokePaint)
            fillPaint.color = 0xFF1A0033.toInt()
            fillPaint.alpha = (210 * fade).toInt()
            canvas.drawCircle(t.gravityWellX, t.gravityWellY, 16f + sin(simTime * 10f) * 3f, fillPaint)
        }
        if (t.alive && t.timeBubbleTimer > 0f && t.timeBubbleRadius > 0f) {
            val tbR = t.timeBubbleRadius
            val fade = (t.timeBubbleTimer / 1.5f).coerceIn(0.25f, 1f)
            fillPaint.color = 0xFFFFB300.toInt()
            fillPaint.alpha = (38 * fade).toInt()
            canvas.drawCircle(t.timeBubbleX, t.timeBubbleY, tbR, fillPaint)
            strokePaint.color = 0xFFFFE082.toInt()
            strokePaint.alpha = (185 * fade).toInt()
            strokePaint.strokeWidth = 3.5f
            canvas.drawCircle(t.timeBubbleX, t.timeBubbleY, tbR, strokePaint)
            canvas.save()
            canvas.translate(t.timeBubbleX, t.timeBubbleY)
            strokePaint.strokeWidth = 2.4f
            canvas.rotate(simTime * 28f)
            canvas.drawLine(0f, 0f, tbR * 0.62f, 0f, strokePaint)
            canvas.rotate(simTime * 95f)
            canvas.drawLine(0f, 0f, tbR * 0.42f, 0f, strokePaint)
            canvas.restore()
        }
        if (t.alive && t.repairPylonTimer > 0f) {
            val fade = (t.repairPylonTimer / 1.5f).coerceIn(0.25f, 1f)
            val rpR = 165f
            fillPaint.color = 0xFF00E676.toInt()
            fillPaint.alpha = (36 * fade).toInt()
            canvas.drawCircle(t.repairPylonX, t.repairPylonY, rpR, fillPaint)
            strokePaint.color = 0xFF69F0AE.toInt()
            strokePaint.alpha = (175 * fade).toInt()
            strokePaint.strokeWidth = 3.2f
            canvas.drawCircle(t.repairPylonX, t.repairPylonY, rpR, strokePaint)
            fillPaint.color = 0xFF00E676.toInt()
            fillPaint.alpha = (225 * fade).toInt()
            canvas.drawRect(t.repairPylonX - 13f, t.repairPylonY - 4f, t.repairPylonX + 13f, t.repairPylonY + 4f, fillPaint)
            canvas.drawRect(t.repairPylonX - 4f, t.repairPylonY - 13f, t.repairPylonX + 4f, t.repairPylonY + 13f, fillPaint)
        }

        canvas.save()
        canvas.translate(t.x, t.y)

        // Active status rings behind tank (Phase Veil, Overclock, Time-Dilation Slow)
        if (t.alive && t.phaseVeilTimer > 0f) {
            strokePaint.color = 0xFFE040FB.toInt()
            strokePaint.alpha = (alpha * 0.85f).toInt()
            strokePaint.strokeWidth = 4f
            canvas.drawCircle(0f, 0f, r * (1.28f + sin(simTime * 12f) * 0.06f), strokePaint)
        }
        if (t.alive && t.overclockTimer > 0f) {
            strokePaint.color = 0xFF00E676.toInt()
            strokePaint.alpha = (alpha * 0.85f).toInt()
            strokePaint.strokeWidth = 3.8f
            canvas.drawCircle(0f, 0f, r * (1.24f + sin(simTime * 16f) * 0.05f), strokePaint)
        }
        if (t.alive && t.timeSlowTimer > 0f) {
            strokePaint.color = 0xFFFFB300.toInt()
            strokePaint.alpha = (alpha * 0.8f).toInt()
            strokePaint.strokeWidth = 3.2f
            canvas.drawCircle(0f, 0f, r * 1.18f, strokePaint)
        }

        // Body Upgrade Aura rings behind tank
        if (t.alive && t.bodyUpgrade == BodyUpgrade.HEAL_AURA) {
            val pulse = 1f + sin(simTime * 4f) * 0.06f
            val ar = 175f * pulse
            fillPaint.color = 0x2243FF91
            fillPaint.alpha = (alpha * 0.28f).toInt()
            canvas.drawCircle(0f, 0f, ar, fillPaint)
            strokePaint.color = 0xFF43FF91.toInt()
            strokePaint.alpha = (alpha * 0.5f).toInt()
            strokePaint.strokeWidth = 3f
            canvas.drawCircle(0f, 0f, ar, strokePaint)
        } else if (t.alive && t.bodyUpgrade == BodyUpgrade.DAMAGE_AURA) {
            val pulse = 1f + sin(simTime * 5f) * 0.07f
            val ar = 155f * pulse
            fillPaint.color = 0x26F14E54
            fillPaint.alpha = (alpha * 0.3f).toInt()
            canvas.drawCircle(0f, 0f, ar, fillPaint)
            strokePaint.color = 0xFFF14E54.toInt()
            strokePaint.alpha = (alpha * 0.55f).toInt()
            strokePaint.strokeWidth = 3.5f
            canvas.drawCircle(0f, 0f, ar, strokePaint)
        }

        // Celestial Lv 60 pulsing golden halo!
        if (t.isCelestial) {
            val haloR = r * (1.36f + sin(simTime * 4.5f) * 0.06f)
            strokePaint.color = 0xFFFFE869.toInt()
            strokePaint.alpha = (alpha * 0.85f).toInt()
            strokePaint.strokeWidth = 5.5f
            canvas.drawCircle(0f, 0f, haloR, strokePaint)
        } else if (t.isBoss && !t.isRaidBoss) {
            val auraR = r * (1.28f + sin(simTime * 3.6f) * 0.05f)
            strokePaint.color = t.bossVariant.accentColorHex.toInt()
            strokePaint.alpha = (alpha * 0.72f).toInt()
            strokePaint.strokeWidth = 4.5f
            canvas.drawCircle(0f, 0f, auraR, strokePaint)
        }

        // Spike Saw rotating blade ring behind tank
        if (t.bodyUpgrade == BodyUpgrade.SPIKE_SAW) {
            canvas.save()
            canvas.rotate(simTime * 3.8f * 57.2958f)
            polyPath.reset()
            val teeth = 12
            val outerR = r * 1.38f
            val innerR = r * 1.02f
            for (i in 0 until teeth * 2) {
                val a = (PI * i / teeth).toFloat()
                val rad = if (i % 2 == 0) outerR else innerR
                val px = cos(a) * rad; val py = sin(a) * rad
                if (i == 0) polyPath.moveTo(px, py) else polyPath.lineTo(px, py)
            }
            polyPath.close()
            fillPaint.color = 0xFF7D5EA8.toInt(); fillPaint.alpha = alpha
            canvas.drawPath(polyPath, fillPaint)
            strokePaint.color = 0xFF3E295E.toInt(); strokePaint.alpha = alpha; strokePaint.strokeWidth = 3f
            canvas.drawPath(polyPath, strokePaint)
            canvas.restore()
        }

        // Level 60 Visual Fittings rendered behind/around hull
        when (t.bodyUpgrade) {
            BodyUpgrade.ARMOR_PLATE -> {
                canvas.save()
                canvas.rotate(t.angleRad * 57.2958f)
                for (i in 0 until 6) {
                    canvas.save()
                    canvas.rotate(i * 60f)
                    barrelPath.reset()
                    barrelPath.moveTo(r * 0.92f, -r * 0.44f)
                    barrelPath.lineTo(r * 1.18f, -r * 0.30f)
                    barrelPath.lineTo(r * 1.18f, r * 0.30f)
                    barrelPath.lineTo(r * 0.92f, r * 0.44f)
                    barrelPath.close()
                    fillPaint.color = 0xFF78909C.toInt(); fillPaint.alpha = alpha
                    canvas.drawPath(barrelPath, fillPaint)
                    strokePaint.color = 0xFF37474F.toInt(); strokePaint.alpha = alpha; strokePaint.strokeWidth = 3f
                    canvas.drawPath(barrelPath, strokePaint)
                    fillPaint.color = 0xFFFFD54F.toInt(); fillPaint.alpha = alpha
                    canvas.drawCircle(r * 1.07f, 0f, r * 0.08f, fillPaint)
                    canvas.restore()
                }
                canvas.restore()
            }
            BodyUpgrade.RECOIL_FINS -> {
                canvas.save()
                canvas.rotate(t.angleRad * 57.2958f)
                for (si in 0 until SIDE_SIGNS.size) {
                    val side = SIDE_SIGNS[si]
                    barrelPath.reset()
                    barrelPath.moveTo(r * 0.25f, side * r * 0.78f)
                    barrelPath.lineTo(-r * 0.55f, side * r * 1.56f)
                    barrelPath.lineTo(-r * 0.88f, side * r * 1.44f)
                    barrelPath.lineTo(-r * 0.48f, side * r * 0.76f)
                    barrelPath.close()
                    fillPaint.color = 0xFF29B6F6.toInt(); fillPaint.alpha = alpha
                    canvas.drawPath(barrelPath, fillPaint)
                    strokePaint.color = 0xFF01579B.toInt(); strokePaint.alpha = alpha; strokePaint.strokeWidth = 3f
                    canvas.drawPath(barrelPath, strokePaint)
                }
                canvas.restore()
            }
            BodyUpgrade.TWIN_THRUST -> {
                canvas.save()
                canvas.rotate(t.angleRad * 57.2958f)
                for (si in 0 until SIDE_SIGNS.size) {
                    val side = SIDE_SIGNS[si]
                    canvas.save()
                    canvas.rotate(180f + side * 26f)
                    barrelPath.reset()
                    barrelPath.moveTo(r * 0.65f, -r * 0.24f)
                    barrelPath.lineTo(r * 1.38f, -r * 0.36f)
                    barrelPath.lineTo(r * 1.38f, r * 0.36f)
                    barrelPath.lineTo(r * 0.65f, r * 0.24f)
                    barrelPath.close()
                    fillPaint.color = 0xFF616161.toInt(); fillPaint.alpha = alpha
                    canvas.drawPath(barrelPath, fillPaint)
                    strokePaint.color = 0xFF212121.toInt(); strokePaint.alpha = alpha; strokePaint.strokeWidth = 3f
                    canvas.drawPath(barrelPath, strokePaint)
                    val flameR = r * (0.20f + sin(simTime * 18f + side) * 0.05f)
                    fillPaint.color = 0xFFFFAB40.toInt(); fillPaint.alpha = (alpha * 0.85f).toInt()
                    canvas.drawCircle(r * 1.48f, 0f, flameR, fillPaint)
                    canvas.restore()
                }
                canvas.restore()
            }
            else -> Unit
        }

        // Smasher / Landmine hex shell OR Spike 12-point saw shell behind body!
        if (t.tankClass.isSpikeShell) {
            canvas.save()
            canvas.rotate(simTime * 1.4f * 57.2958f)
            polyPath.reset()
            val outerR = r * 1.38f
            val innerR = r * 0.94f
            for (i in 0 until 24) {
                val a = (2.0 * PI * i / 24.0).toFloat()
                val rad = if (i % 2 == 0) outerR else innerR
                val px = cos(a) * rad; val py = sin(a) * rad
                if (i == 0) polyPath.moveTo(px, py) else polyPath.lineTo(px, py)
            }
            polyPath.close()
            fillPaint.color = 0xFF4A4A4A.toInt(); fillPaint.alpha = alpha
            canvas.drawPath(polyPath, fillPaint)
            canvas.restore()
        } else if (t.tankClass.isSquareShell) {
            canvas.save()
            canvas.rotate(t.angleRad * 57.2958f)
            val sq = r * 1.12f
            rectTmp.set(-sq, -sq, sq, sq)
            fillPaint.color = 0xFF4A4A4A.toInt(); fillPaint.alpha = alpha
            canvas.drawRoundRect(rectTmp, r * 0.22f, r * 0.22f, fillPaint)
            canvas.restore()
        } else if (t.tankClass.isHexShell) {
            canvas.save()
            canvas.rotate(simTime * 0.9f * 57.2958f)
            polyPath.reset()
            val hr = r * 1.24f
            for (i in 0 until 6) {
                val a = (2.0 * PI * i / 6.0).toFloat()
                val px = cos(a) * hr; val py = sin(a) * hr
                if (i == 0) polyPath.moveTo(px, py) else polyPath.lineTo(px, py)
            }
            polyPath.close()
            fillPaint.color = 0xFF555555.toInt(); fillPaint.alpha = alpha
            canvas.drawPath(polyPath, fillPaint)
            canvas.restore()
        }

        canvas.save()
        canvas.rotate(t.angleRad * 57.2958f)
        val usesRingTurrets = t.tankClass.autoTurretCount > 1
        val usesOrbitalSatellites = t.tankClass.ability.orbitalLaserSatellites > 0
        if (!usesRingTurrets && !usesOrbitalSatellites) {
            for (i in t.tankClass.barrels.indices) {
                val spec = t.tankClass.barrels[i]
                val kick = (t.barrelRecoils.getOrNull(i) ?: 0f) * (r * 0.24f)
                canvas.save()
                canvas.rotate(spec.angle)
                val hw = (r * spec.width) * 0.5f
                val endHw = (r * spec.resolvedEndWidth) * 0.5f
                val startX = if (spec.offsetY != 0f) r * spec.offsetY else -r * 0.1f
                val len = r * (spec.length + spec.offsetY) - kick
                val oy = r * spec.offsetX
                barrelPath.reset()
                barrelPath.moveTo(startX, oy - hw)
                barrelPath.lineTo(len, oy - endHw)
                barrelPath.lineTo(len, oy + endHw)
                barrelPath.lineTo(startX, oy + hw)
                barrelPath.close()
                fillPaint.color = when {
                    t.hitFlash > 0.4f -> Color.WHITE
                    spec.shape == BarrelShape.LASER -> 0xFF81D4FA.toInt()
                    else -> 0xFF999999.toInt()
                }
                fillPaint.alpha = alpha
                canvas.drawPath(barrelPath, fillPaint)
                if (spec.shape == BarrelShape.LASER && t.hitFlash <= 0.4f) {
                    fillPaint.color = 0xFF00E5FF.toInt()
                    fillPaint.alpha = (alpha * 0.85f).toInt()
                    canvas.drawRect(startX + r * 0.18f, oy - endHw * 0.35f, len - r * 0.08f, oy + endHw * 0.35f, fillPaint)
                } else if (t.isPlayer && equippedTurret != GarageTurret.CLASSIC && t.hitFlash <= 0.4f) {
                    // Garage turret collar band
                    fillPaint.color = equippedTurret.colorInt
                    fillPaint.alpha = (alpha * 0.85f).toInt()
                    canvas.drawRect(r * 0.42f, oy - hw * 0.88f, r * 0.62f, oy + hw * 0.88f, fillPaint)
                }
                strokePaint.color = if (spec.shape == BarrelShape.LASER) 0xFF01579B.toInt() else 0xFF555555.toInt()
                strokePaint.alpha = alpha; strokePaint.strokeWidth = (r * 0.12f).coerceIn(2.6f, 6.0f) * activeClarityStroke
                canvas.drawPath(barrelPath, strokePaint)
                canvas.restore()
            }
        }
        if (t.bodyUpgrade == BodyUpgrade.DUAL_SCOPES) {
            // Precision optic rail collar & glowing scope lens on top of tank aim axis
            fillPaint.color = 0xFFFFCA28.toInt(); fillPaint.alpha = alpha
            canvas.drawRect(r * 0.35f, -r * 0.56f, r * 0.78f, -r * 0.34f, fillPaint)
            canvas.drawRect(r * 0.35f, r * 0.34f, r * 0.78f, r * 0.56f, fillPaint)
            strokePaint.color = 0xFF4E342E.toInt(); strokePaint.alpha = alpha; strokePaint.strokeWidth = 2.6f
            canvas.drawRect(r * 0.35f, -r * 0.56f, r * 0.78f, -r * 0.34f, strokePaint)
            canvas.drawRect(r * 0.35f, r * 0.34f, r * 0.78f, r * 0.56f, strokePaint)
            fillPaint.color = 0xFF40C4FF.toInt(); fillPaint.alpha = alpha
            canvas.drawCircle(r * 0.78f, -r * 0.45f, r * 0.11f, fillPaint)
            canvas.drawCircle(r * 0.78f, r * 0.45f, r * 0.11f, fillPaint)
        }
        canvas.restore()

        // Garage chassis armor bevel rim behind body border
        if (t.isPlayer && equippedChassis != GarageChassis.STANDARD) {
            strokePaint.color = equippedChassis.colorInt
            strokePaint.alpha = (alpha * 0.9f).toInt()
            strokePaint.strokeWidth = 5.2f * activeClarityStroke
            canvas.drawCircle(0f, 0f, r * 1.12f, strokePaint)
        }

        val hullFillColor = when {
            t.hitFlash > 0.4f -> Color.WHITE
            t.frostTimer > 0f -> 0xFF56CCF2.toInt()
            else -> t.fillColor
        }
        val hullStrokeColor = if (t.spawnShieldTimer > 0f && ((simTime * 10).toInt() % 2 == 0)) Color.WHITE else t.strokeColor
        canvas.save()
        canvas.rotate(t.angleRad * 57.2958f)
        drawHullSilhouette(
            canvas = canvas,
            shape = t.tankClass.hullShape,
            radius = r,
            fillColor = hullFillColor,
            strokeColor = hullStrokeColor,
            accentColor = t.tankClass.accentColor,
            fill = fillPaint,
            stroke = strokePaint,
            path = polyPath,
            strokeWidth = (r * 0.125f).coerceIn(2.8f, 6.4f) * activeClarityStroke,
            alpha = alpha,
            spinDeg = simTime * 42f
        )
        canvas.restore()

        // Subtle inner armor plate ring for equipped Garage chassis
        if (t.isPlayer && equippedChassis != GarageChassis.STANDARD && t.hitFlash <= 0.4f) {
            strokePaint.color = equippedChassis.colorInt
            strokePaint.alpha = (alpha * 0.72f).toInt()
            strokePaint.strokeWidth = 2.6f
            canvas.drawCircle(0f, 0f, r * 0.72f, strokePaint)
        }

        // Squad Role emblem in Boss Raid & Team modes (only when no center auto-turret occupies center)
        val showRoleEmblem = t.alive && !t.isBoss && !t.isArenaCloser &&
            (gameMode == GameMode.BOSS_RAID || gameMode.teamCount >= 2) &&
            t.tankClass.autoTurretCount != 1 && t.bodyUpgrade != BodyUpgrade.AUTO_TURRET
        if (showRoleEmblem) {
            when (t.squadRole) {
                SquadRole.HEALER -> {
                    val arm = r * 0.36f
                    val thick = r * 0.14f
                    fillPaint.color = 0xFF43FF91.toInt()
                    fillPaint.alpha = (alpha * 0.92f).toInt()
                    canvas.drawRect(-arm, -thick, arm, thick, fillPaint)
                    canvas.drawRect(-thick, -arm, thick, arm, fillPaint)
                }
                SquadRole.TANK -> {
                    strokePaint.color = 0xFF6CF0EC.toInt()
                    strokePaint.alpha = (alpha * 0.9f).toInt()
                    strokePaint.strokeWidth = 3.4f
                    canvas.drawCircle(0f, 0f, r * 0.46f, strokePaint)
                }
                SquadRole.DPS -> {
                    canvas.save()
                    canvas.rotate(t.angleRad * 57.2958f)
                    polyPath.reset()
                    val cr = r * 0.36f
                    polyPath.moveTo(cr * 0.9f, 0f)
                    polyPath.lineTo(-cr * 0.55f, -cr * 0.68f)
                    polyPath.lineTo(-cr * 0.18f, 0f)
                    polyPath.lineTo(-cr * 0.55f, cr * 0.68f)
                    polyPath.close()
                    fillPaint.color = 0xFFFFEB3B.toInt()
                    fillPaint.alpha = (alpha * 0.85f).toInt()
                    canvas.drawPath(polyPath, fillPaint)
                    canvas.restore()
                }
            }
        }

        // Single Center Auto-Turret (Auto Gunner / Auto Trapper OR BodyUpgrade.AUTO_TURRET)
        if (t.tankClass.autoTurretCount == 1 || t.bodyUpgrade == BodyUpgrade.AUTO_TURRET) {
            canvas.save()
            canvas.rotate(t.autoTurretAngle * 57.2958f)
            barrelPath.reset()
            barrelPath.moveTo(0f, -r * 0.22f)
            barrelPath.lineTo(r * 1.1f, -r * 0.22f)
            barrelPath.lineTo(r * 1.1f, r * 0.22f)
            barrelPath.lineTo(0f, r * 0.22f)
            barrelPath.close()
            fillPaint.color = 0xFF999999.toInt(); fillPaint.alpha = alpha; canvas.drawPath(barrelPath, fillPaint)
            strokePaint.color = 0xFF555555.toInt(); strokePaint.alpha = alpha; strokePaint.strokeWidth = (r * 0.105f).coerceIn(2.4f, 4.8f) * activeClarityStroke; canvas.drawPath(barrelPath, strokePaint)
            fillPaint.color = if (t.bodyUpgrade == BodyUpgrade.AUTO_TURRET) 0xFFFFB24D.toInt() else 0xFF7D7D7D.toInt()
            canvas.drawCircle(0f, 0f, r * 0.46f, fillPaint)
            strokePaint.color = 0xFF4A4A4A.toInt(); canvas.drawCircle(0f, 0f, r * 0.46f, strokePaint)
            canvas.restore()
        }

        // Independent Multi-Turrets (Auto 3 / Auto 5) mounted around hull rim
        if (t.tankClass.autoTurretCount > 1) {
            val count = t.tankClass.autoTurretCount.coerceAtMost(t.autoTurretAngles.size)
            for (ti in 0 until count) {
                val mountA = t.angleRad + (2f * PI.toFloat() * ti / count)
                val mx = cos(mountA) * (r * 0.72f)
                val my = sin(mountA) * (r * 0.72f)
                canvas.save()
                canvas.translate(mx, my)
                canvas.rotate(t.autoTurretAngles[ti] * 57.2958f)
                barrelPath.reset()
                barrelPath.moveTo(0f, -r * 0.17f)
                barrelPath.lineTo(r * 0.86f, -r * 0.17f)
                barrelPath.lineTo(r * 0.86f, r * 0.17f)
                barrelPath.lineTo(0f, r * 0.17f)
                barrelPath.close()
                fillPaint.color = 0xFF999999.toInt(); fillPaint.alpha = alpha; canvas.drawPath(barrelPath, fillPaint)
                strokePaint.color = 0xFF555555.toInt(); strokePaint.alpha = alpha; strokePaint.strokeWidth = (r * 0.09f).coerceIn(2.2f, 4.0f) * activeClarityStroke; canvas.drawPath(barrelPath, strokePaint)
                fillPaint.color = 0xFF7D7D7D.toInt(); fillPaint.alpha = alpha; canvas.drawCircle(0f, 0f, r * 0.32f, fillPaint)
                strokePaint.color = 0xFF4A4A4A.toInt(); strokePaint.alpha = alpha; canvas.drawCircle(0f, 0f, r * 0.32f, strokePaint)
                canvas.restore()
            }
        }

        // Orbital Core: 4 orbiting laser-turret satellites
        val satCount = t.tankClass.ability.orbitalLaserSatellites.coerceAtMost(t.satelliteAngles.size)
        if (satCount > 0) {
            strokePaint.color = 0x5500E5FF.toInt()
            strokePaint.alpha = (alpha * 0.5f).toInt()
            strokePaint.strokeWidth = 2.2f
            val orbitR = r * 2.05f
            canvas.drawCircle(0f, 0f, orbitR, strokePaint)
            for (si in 0 until satCount) {
                val orbitA = simTime * 1.15f + (2f * PI.toFloat() * si / satCount)
                val sx = cos(orbitA) * orbitR
                val sy = sin(orbitA) * orbitR
                canvas.save()
                canvas.translate(sx, sy)
                canvas.rotate(t.satelliteAngles[si] * 57.2958f)
                barrelPath.reset()
                barrelPath.moveTo(0f, -r * 0.16f)
                barrelPath.lineTo(r * 0.78f, -r * 0.12f)
                barrelPath.lineTo(r * 0.78f, r * 0.12f)
                barrelPath.lineTo(0f, r * 0.16f)
                barrelPath.close()
                fillPaint.color = 0xFF81D4FA.toInt(); fillPaint.alpha = alpha; canvas.drawPath(barrelPath, fillPaint)
                strokePaint.color = 0xFF01579B.toInt(); strokePaint.alpha = alpha; strokePaint.strokeWidth = 2.4f; canvas.drawPath(barrelPath, strokePaint)
                fillPaint.color = 0xFF00E5FF.toInt(); fillPaint.alpha = alpha; canvas.drawCircle(0f, 0f, r * 0.28f, fillPaint)
                strokePaint.color = 0xFF006064.toInt(); strokePaint.alpha = alpha; canvas.drawCircle(0f, 0f, r * 0.28f, strokePaint)
                canvas.restore()
            }
            // Central reactor ring
            fillPaint.color = 0xFF00E5FF.toInt(); fillPaint.alpha = (alpha * 0.85f).toInt()
            canvas.drawCircle(0f, 0f, r * 0.34f, fillPaint)
            strokePaint.color = 0xFFFFFFFF.toInt(); strokePaint.alpha = (alpha * 0.75f).toInt(); strokePaint.strokeWidth = 2.4f
            canvas.drawCircle(0f, 0f, r * 0.56f, strokePaint)
        }

        // Citadel electrified core ring
        if (t.tankClass.ability.electricTrapShockRangePx > 0f) {
            val pulse = 1f + sin(simTime * 6f) * 0.08f
            strokePaint.color = 0xFF00E5FF.toInt()
            strokePaint.alpha = (alpha * 0.82f).toInt()
            strokePaint.strokeWidth = 3.2f
            canvas.drawCircle(0f, 0f, r * 0.56f * pulse, strokePaint)
            fillPaint.color = 0xFF00E5FF.toInt()
            fillPaint.alpha = (alpha * 0.65f).toInt()
            canvas.drawCircle(0f, 0f, r * 0.22f, fillPaint)
        }

        // Phantom Blade active plasma dash halo
        if (t.plasmaDashTimer > 0f) {
            strokePaint.color = 0xFFE040FB.toInt()
            strokePaint.alpha = (alpha * 0.9f).toInt()
            strokePaint.strokeWidth = 4.6f
            canvas.drawCircle(0f, 0f, r * 1.48f, strokePaint)
        }

        // Active Skill Shield Dome
        if (t.skillShieldTimer > 0f && t.alive) {
            val domeR = r * 1.48f
            fillPaint.color = 0x4443FF91
            fillPaint.alpha = 90
            canvas.drawCircle(0f, 0f, domeR, fillPaint)
            strokePaint.color = 0xFF43FF91.toInt()
            strokePaint.alpha = 220
            strokePaint.strokeWidth = 4.5f
            canvas.drawCircle(0f, 0f, domeR, strokePaint)
        }
        canvas.restore()

        if (t.alive && visFactor > 0.25f) {
            if (!t.isPlayer) {
                textPaint.textSize = if (t.isBoss) 26f else if (t.isRemotePlayer) 20f else 18f
                textPaint.color = when {
                    t.isBoss -> 0xFFFFE869.toInt()
                    t.isRemotePlayer -> 0xFF6CF0EC.toInt()
                    else -> Color.WHITE
                }
                textPaint.alpha = alpha
                textStrokePaint.textSize = textPaint.textSize
                textStrokePaint.color = 0xFF2B2B2B.toInt()
                textStrokePaint.alpha = alpha
                textStrokePaint.strokeWidth = 4.2f
                val label = if (t.isRemotePlayer) "★ ${t.name}" else t.name
                canvas.drawText(label, t.x, t.y - r - 12f, textStrokePaint)
                canvas.drawText(label, t.x, t.y - r - 12f, textPaint)
            }
            if (t.hp < t.maxHp() && !t.isArenaCloser) {
                drawHealthBar(canvas, t.x, t.y + r + 14f, r * 1.9f, (t.hp / t.maxHp()).coerceIn(0f, 1f))
            }
        }
        textPaint.alpha = 255
        textStrokePaint.alpha = 255
    }

    private fun drawHealthBar(canvas: Canvas, cx: Float, cy: Float, width: Float, frac: Float) {
        val h = 7.5f
        val left = cx - width * 0.5f
        rectTmp.set(left, cy, left + width, cy + h)
        fillPaint.color = 0xFF555555.toInt(); fillPaint.alpha = 220
        canvas.drawRoundRect(rectTmp, h * 0.5f, h * 0.5f, fillPaint)
        if (frac > 0.01f) {
            rectTmp.set(left + 1.5f, cy + 1.5f, left + 1.5f + (width - 3f) * frac, cy + h - 1.5f)
            fillPaint.color = when {
                frac > 0.5f -> 0xFF85E37D.toInt()
                frac > 0.25f -> 0xFFFFE869.toInt()
                else -> 0xFFFC7677.toInt()
            }
            fillPaint.alpha = 255
            canvas.drawRoundRect(rectTmp, h * 0.4f, h * 0.4f, fillPaint)
        }
    }

    fun setActivePet(pet: PetTankType?) {
        setActivePets(if (pet != null) listOf(pet) else emptyList())
    }

    fun selectLevel60Pet(pet: PetTankType?) {
        synchronized(lock) {
            val safePet = if (pet == null || pet in LEVEL_60_FREE_PETS) pet else LEVEL_60_FREE_PETS.first()
            level60Pet = safePet
            for (i in 0 until maxPetSlots) {
                petEntities[i].initialized = false
                petFireTimers[i] = 0.2f + i * 0.08f
            }
            if (safePet != null) {
                bannerText = "LV 60 PET: ${safePet.displayName.uppercase()}!"
                bannerTimer = 2.0f
                sound.playSelect()
            }
            onHudUpdate(buildHudSnapshot())
        }
    }

    private fun effectiveMatchPets(player: TankEntity?): List<PetTankType> {
        val paid = activePetTypes
        val free = level60Pet
        if (free == null || player == null || (!isSandboxControlsActive() && player.level < 60)) {
            return paid
        }
        return if (free in paid) paid else (paid + free).take(maxPetSlots)
    }

    fun setActivePets(pets: List<PetTankType>) {
        synchronized(lock) {
            val capped = pets.distinct().take(MAX_EQUIPPED_PETS)
            val prev = activePetTypes
            if (prev != capped) {
                activePetTypes = capped
                for (i in 0 until maxPetSlots) {
                    petEntities[i].initialized = false
                    petFireTimers[i] = 0.2f + i * 0.08f
                }
            }
        }
    }

    fun triggerPetSkill() {
        synchronized(lock) {
            val player = tanks.firstOrNull { it.isPlayer && it.alive } ?: return
            val pets = effectiveMatchPets(player)
            if (pets.isEmpty()) {
                bannerText = "EQUIP A PET FIRST!"
                bannerTimer = 1.6f
                return
            }
            if (petSkillCooldownTimer > 0f) {
                return
            }
            petOverdriveTimer = 4.0f
            petSkillCooldownTimer = 10.0f
            var healed = false
            for (i in pets.indices) {
                val pet = pets[i]
                val ent = petEntities[i]
                if (ent.initialized) {
                    spawnShockwave(ent.x, ent.y, 110f, pet.accentColorHex.toInt(), 0.45f, 0.45f)
                    if (i == 0) {
                        val label = if (pets.size > 1) "SQUAD BOOST!" else "PET BOOST!"
                        spawnFloatText(ent.x, ent.y - 26f, label, pet.accentColorHex.toInt())
                    }
                }
                if (!healed && (pet.healPerSec > 0f || pet.shieldAura)) {
                    player.hp = (player.hp + player.maxHp() * 0.14f).coerceAtMost(player.maxHp())
                    healed = true
                }
            }
            sound.playEvolve()
        }
    }

    private fun updateActivePet(dt: Float) {
        if (petOverdriveTimer > 0f) petOverdriveTimer = (petOverdriveTimer - dt).coerceAtLeast(0f)
        if (petSkillCooldownTimer > 0f) petSkillCooldownTimer = (petSkillCooldownTimer - dt).coerceAtLeast(0f)
        val player = tanks.firstOrNull { it.isPlayer && it.alive }
        val pets = effectiveMatchPets(player)
        if (pets.isEmpty()) return
        if (phase != DiepPhase.PLAYING || player == null) {
            for (i in 0 until maxPetSlots) petEntities[i].initialized = false
            return
        }

        petOrbitAngle += dt * 1.15f
        val count = pets.size
        val spacing = (2.0 * Math.PI / count.toDouble()).toFloat()

        var totalHealPerSec = 0f
        var hasShieldAura = false

        for (i in pets.indices) {
            val pet = pets[i]
            val ent = petEntities[i]
            val angle = petOrbitAngle + i * spacing
            val targetX = player.x + cos(angle) * pet.orbitDistance
            val targetY = player.y + sin(angle) * pet.orbitDistance
            if (!ent.initialized) {
                ent.x = targetX
                ent.y = targetY
                ent.angleRad = player.angleRad
                ent.initialized = true
            } else {
                val follow = (dt * 6.5f).coerceAtMost(1f)
                ent.x += (targetX - ent.x) * follow
                ent.y += (targetY - ent.y) * follow
            }
            ent.x = ent.x.coerceIn(24f, worldWidth - 24f)
            ent.y = ent.y.coerceIn(24f, worldHeight - 24f)
            ent.recoil = (ent.recoil - dt * 6f).coerceAtLeast(0f)

            if (pet.healPerSec > 0f) totalHealPerSec += pet.healPerSec
            if (pet.shieldAura) hasShieldAura = true

            // Auto-target nearest enemy tank (priority) or polygon shape using spatial grids
            val range = pet.range
            val rangeSq = range * range
            var targetPosX = Float.NaN
            var targetPosY = Float.NaN
            var bestDistSq = rangeSq

            tankGrid.forEachInRadius(ent.x, ent.y, range + 72f) { t ->
                if (!t.alive || t.id == player.id || !isEnemy(player.team, player.id, t.team, t.id)) return@forEachInRadius
                val d2 = distSq(ent.x, ent.y, t.x, t.y)
                if (d2 < bestDistSq) {
                    bestDistSq = d2
                    targetPosX = t.x
                    targetPosY = t.y
                }
            }
            if (targetPosX.isNaN()) {
                shapeGrid.forEachInRadius(ent.x, ent.y, range + 78f) { s ->
                    if (!s.alive) return@forEachInRadius
                    val d2 = distSq(ent.x, ent.y, s.x, s.y)
                    if (d2 < bestDistSq) {
                        bestDistSq = d2
                        targetPosX = s.x
                        targetPosY = s.y
                    }
                }
            }

            petFireTimers[i] = (petFireTimers[i] - dt).coerceAtLeast(0f)
            if (!targetPosX.isNaN()) {
                val aimAngle = atan2(targetPosY - ent.y, targetPosX - ent.x)
                ent.angleRad = aimAngle
                if (petFireTimers[i] <= 0f) {
                    petFireTimers[i] = if (petOverdriveTimer > 0f) pet.fireCooldown * 0.65f else pet.fireCooldown
                    ent.recoil = 1f
                    val petRadius = 15f
                    val bodyColor = pet.bodyColorHex.toInt()
                    val strokeColor = pet.strokeColorHex.toInt()
                    val levelScale = (1f + (player.level.coerceAtLeast(1) - 1) * 0.007f).coerceAtMost(1.30f)
                    for (deg in pet.barrelAnglesDeg) {
                        val shotAngle = aimAngle + Math.toRadians(deg.toDouble()).toFloat()
                        val bx = ent.x + cos(shotAngle) * (petRadius * pet.barrelLength)
                        val by = ent.y + sin(shotAngle) * (petRadius * pet.barrelLength)
                        spawnBullet(
                            ownerId = player.id,
                            team = player.team,
                            x = bx,
                            y = by,
                            vx = cos(shotAngle) * pet.bulletSpeed,
                            vy = sin(shotAngle) * pet.bulletSpeed,
                            radius = pet.bulletRadius,
                            hp = (if (pet.isLaser) 36f else if (pet.isSplash) 42f else 18f) * levelScale,
                            damage = pet.bulletDamage * levelScale,
                            fillColor = if (pet.isCrown) 0xFFFFE869.toInt() else bodyColor,
                            strokeColor = strokeColor,
                            life = (pet.range / pet.bulletSpeed + 0.35f).coerceIn(0.9f, 2.2f),
                            maxLife = (pet.range / pet.bulletSpeed + 0.35f).coerceIn(0.9f, 2.2f),
                            isCrit = pet.isCrown || pet.isSplash,
                            isLaser = pet.isLaser
                        )
                    }
                }
            } else {
                ent.angleRad = player.angleRad
            }
        }

        // Apply combined passive perks with balanced cap when running up to 3 pets
        if (totalHealPerSec > 0f && player.hp < player.maxHp()) {
            player.hp = (player.hp + totalHealPerSec.coerceAtMost(16f) * dt).coerceAtMost(player.maxHp())
        }
        if (hasShieldAura && player.hp < player.maxHp()) {
            player.hp = (player.hp + 2.5f * dt).coerceAtMost(player.maxHp())
        }
    }

    private fun drawActivePet(canvas: Canvas) {
        val player = tanks.firstOrNull { it.isPlayer && it.alive } ?: return
        val pets = effectiveMatchPets(player)
        if (pets.isEmpty()) return
        if (phase != DiepPhase.PLAYING) return

        // Draw single shared shield aura around player if any equipped pet provides it
        val shieldPet = pets.firstOrNull { it.shieldAura }
        if (shieldPet != null) {
            val shieldAccent = shieldPet.accentColorHex.toInt()
            fillPaint.color = shieldAccent
            fillPaint.alpha = 36
            canvas.drawCircle(player.x, player.y, player.radius * 1.48f, fillPaint)
            strokePaint.color = shieldAccent
            strokePaint.alpha = 140
            strokePaint.strokeWidth = 3f
            canvas.drawCircle(player.x, player.y, player.radius * 1.48f, strokePaint)
            fillPaint.alpha = 255
            strokePaint.alpha = 255
        }

        for (i in pets.indices) {
            val pet = pets[i]
            val ent = petEntities[i]
            if (!ent.initialized) continue

            val px = ent.x
            val py = ent.y
            val r = 15f
            val bodyColor = pet.bodyColorHex.toInt()
            val strokeColor = pet.strokeColorHex.toInt()
            val accentColor = pet.accentColorHex.toInt()

            // Heal link beam for medic pets
            if (pet.healPerSec > 0f && player.hp < player.maxHp()) {
                strokePaint.color = 0xFF64FFDA.toInt()
                strokePaint.alpha = 175
                strokePaint.strokeWidth = 4f
                canvas.drawLine(px, py, player.x, player.y, strokePaint)
                strokePaint.alpha = 255
            }

            // Golden glow for King Dragon
            if (pet.isCrown) {
                fillPaint.color = accentColor
                fillPaint.alpha = 52
                canvas.drawCircle(px, py, r * 1.65f, fillPaint)
                fillPaint.alpha = 255
            }

            // Overdrive pulse ring
            if (petOverdriveTimer > 0f) {
                strokePaint.color = accentColor
                strokePaint.alpha = 180
                strokePaint.strokeWidth = 2.6f
                canvas.drawCircle(px, py, r * 1.55f, strokePaint)
                strokePaint.alpha = 255
            }

            // Barrels
            val bLen = r * pet.barrelLength - ent.recoil * 4.5f
            val bHalfW = r * pet.barrelWidth * 0.5f
            for (deg in pet.barrelAnglesDeg) {
                canvas.save()
                canvas.translate(px, py)
                canvas.rotate(Math.toDegrees(ent.angleRad.toDouble()).toFloat() + deg)
                rectTmp.set(0f, -bHalfW, bLen, bHalfW)
                fillPaint.color = 0xFF999999.toInt()
                fillPaint.alpha = 255
                canvas.drawRect(rectTmp, fillPaint)
                strokePaint.color = 0xFF424242.toInt()
                strokePaint.alpha = 255
                strokePaint.strokeWidth = 2.4f
                canvas.drawRect(rectTmp, strokePaint)
                canvas.restore()
            }

            // Cute pet ears
            val earR = r * 0.36f
            fillPaint.color = strokeColor
            fillPaint.alpha = 255
            canvas.drawCircle(px - r * 0.62f, py - r * 0.62f, earR, fillPaint)
            canvas.drawCircle(px + r * 0.62f, py - r * 0.62f, earR, fillPaint)
            fillPaint.color = accentColor
            canvas.drawCircle(px - r * 0.62f, py - r * 0.62f, earR * 0.58f, fillPaint)
            canvas.drawCircle(px + r * 0.62f, py - r * 0.62f, earR * 0.58f, fillPaint)

            // Pet body
            fillPaint.color = bodyColor
            fillPaint.alpha = 255
            canvas.drawCircle(px, py, r, fillPaint)
            strokePaint.color = strokeColor
            strokePaint.alpha = 255
            strokePaint.strokeWidth = 3f
            canvas.drawCircle(px, py, r, strokePaint)

            // Center emblem
            fillPaint.color = accentColor
            canvas.drawCircle(px, py, r * 0.34f, fillPaint)
            if (pet.healPerSec > 0f && !pet.isCrown) {
                fillPaint.color = Color.WHITE
                canvas.drawRect(px - 1.5f, py - 4.5f, px + 1.5f, py + 4.5f, fillPaint)
                canvas.drawRect(px - 4.5f, py - 1.5f, px + 4.5f, py + 1.5f, fillPaint)
            }

            // Compact floating tag above pet
            textPaint.textSize = 10.5f
            textPaint.color = accentColor
            textStrokePaint.textSize = 10.5f
            textStrokePaint.color = 0xFF1A1A1A.toInt()
            textStrokePaint.strokeWidth = 3.2f
            canvas.drawText(pet.displayName, px, py - r - 9f, textStrokePaint)
            canvas.drawText(pet.displayName, px, py - r - 9f, textPaint)
        }
    }

    private fun buildHudSnapshot(): DiepHudSnapshot {
        val player = tanks.firstOrNull { it.isPlayer }
        val allRanked = tanks.filter { it.alive && !it.isArenaCloser }.sortedByDescending { it.score }
        val playerIdx = allRanked.indexOfFirst { it.isPlayer }
        val topSix = allRanked.take(6)
        val board = ArrayList<LeaderboardEntry>(7)
        for (i in topSix.indices) {
            val t = topSix[i]
            board.add(
                LeaderboardEntry(
                    name = t.name,
                    score = t.score,
                    isPlayer = t.isPlayer,
                    tankClass = t.tankClass.displayName,
                    barColor = t.team?.fillColor ?: (if (t.isPlayer) 0xFF00B2E1.toInt() else 0xFF43FF91.toInt()),
                    rank = i + 1
                )
            )
        }
        // Row 7: always show current player with their real rank when outside Top 6;
        // if player is already inside Top 6, show the #7 ranked tank cleanly without duplicating.
        if (playerIdx >= 6) {
            val pt = allRanked[playerIdx]
            board.add(
                LeaderboardEntry(
                    name = pt.name,
                    score = pt.score,
                    isPlayer = true,
                    tankClass = pt.tankClass.displayName,
                    barColor = pt.team?.fillColor ?: 0xFF00B2E1.toInt(),
                    rank = playerIdx + 1
                )
            )
        } else if (playerIdx in 0..5) {
            val seventh = allRanked.getOrNull(6)
            if (seventh != null) {
                board.add(
                    LeaderboardEntry(
                        name = seventh.name,
                        score = seventh.score,
                        isPlayer = false,
                        tankClass = seventh.tankClass.displayName,
                        barColor = seventh.team?.fillColor ?: 0xFF43FF91.toInt(),
                        rank = 7
                    )
                )
            }
        } else if (player != null) {
            board.add(
                LeaderboardEntry(
                    name = player.name,
                    score = player.score,
                    isPlayer = true,
                    tankClass = player.tankClass.displayName,
                    barColor = player.team?.fillColor ?: 0xFF00B2E1.toInt(),
                    rank = allRanked.size + 1
                )
            )
        }
        val teamScoreList = gameMode.activeTeams().map { tm ->
            TeamScoreEntry(tm, tanks.filter { it.alive && it.team == tm }.sumOf { it.score })
        }.sortedByDescending { it.score }

        val tagList = if (gameMode == GameMode.TAG) {
            gameMode.activeTeams().map { tm ->
                TeamScoreEntry(tm, tanks.count { it.alive && !it.isArenaCloser && it.team == tm })
            }
        } else emptyList()

        val flagList = if (gameMode == GameMode.CTF) {
            listOf(TeamColor.BLUE, TeamColor.RED).map { TeamScoreEntry(it, flagScoreMap[it] ?: 0) }
        } else emptyList()

        val domStates = dominators.map { DominatorHudState(it.owner, (it.hp / it.maxHp).coerceIn(0f, 1f)) }
        val activeBoss = tanks.firstOrNull { it.isBoss && it.alive }

        val mmBases = baseZones.map {
            MinimapBase(it.left / worldWidth, it.top / worldHeight, it.right / worldWidth, it.bottom / worldHeight, it.team.fillColor)
        }
        val leaderId = allRanked.firstOrNull()?.id
        val blips = ArrayList<MinimapBlip>()
        for (dom in dominators) {
            blips.add(MinimapBlip(dom.x / worldWidth, dom.y / worldHeight, dom.owner?.fillColor ?: 0xFFFFE869.toInt(), isLeader = true, isSquare = true))
        }
        for (fl in flags) {
            blips.add(MinimapBlip(fl.x / worldWidth, fl.y / worldHeight, fl.team.fillColor, isLeader = true))
        }
        for (t in tanks) {
            if (!t.alive || t.isPlayer || t.isArenaCloser) continue
            val isTeammate = (player?.team != null && t.team == player.team)
            val isLeader = (t.id == leaderId)
            if (isTeammate || isLeader || t.isBoss) {
                blips.add(MinimapBlip(t.x / worldWidth, t.y / worldHeight, if (t.isBoss) 0xFF9E9E9E.toInt() else (t.team?.fillColor ?: 0xFFF14E54.toInt()), isLeader = isLeader || t.isBoss))
            }
        }

        val pFloor = player?.currentLevelFloorScore() ?: 0
        val pNeed = player?.xpToNextLevel() ?: 1
        val lvProg = if (player == null || player.level >= 60 || pNeed <= 0) 1f else ((player.score - pFloor).toFloat() / pNeed).coerceIn(0f, 1f)

        val classUpgrades = if (gameMode == GameMode.SANDBOX) emptyList() else if (player != null && player.alive) {
            player.tankClass.availableUpgrades(player.level)
        } else emptyList()

        val countryInfoNow = CountryDirectory.findByCode(selectedCountryCode)
        val isWorldMode = isWorldMatchActive()
        val isSandboxNow = isSandboxControlsActive()
        var remoteAliveCount = 0
        var wmEasy = 0
        var wmNormal = 0
        var wmHard = 0
        var normalBotsCount = 0
        var hardBotsCount = 0
        var aliveTanksCount = 0
        var dummyCount = 0
        val playerTeamNow = player?.team
        val squadMembers = mutableListOf<SquadMemberHudInfo>()
        for (i in 0 until tanks.size) {
            val t = tanks[i]
            if (!t.alive) continue
            if (t.isRemotePlayer) remoteAliveCount++
            if (!t.isArenaCloser && !t.isBoss) {
                aliveTanksCount++
                if (!t.isPlayer && playerTeamNow != null && t.team == playerTeamNow) {
                    val memberId = if (t.isRemotePlayer && t.remoteUid.isNotBlank()) t.remoteUid else "squad_${t.id}"
                    squadMembers.add(
                        SquadMemberHudInfo(
                            id = memberId,
                            name = t.name.ifBlank { "Ally ${t.id}" },
                            teamName = playerTeamNow.name,
                            level = t.level,
                            isRemoteHuman = t.isRemotePlayer,
                            isAlive = true
                        )
                    )
                }
                if (!t.isPlayer && !t.isRemotePlayer) {
                    if (isSandboxNow) dummyCount++
                    when (t.botArchetype) {
                        BotArchetype.EASY -> if (isWorldMode) wmEasy++
                        BotArchetype.NORMAL -> {
                            normalBotsCount++
                            if (isWorldMode) wmNormal++
                        }
                        BotArchetype.HARD -> {
                            hardBotsCount++
                            if (isWorldMode) wmHard++
                        }
                    }
                }
            }
        }
        val sortedSquadMembers = squadMembers
            .sortedWith(compareByDescending<SquadMemberHudInfo> { it.isRemoteHuman }.thenByDescending { it.level })
            .take(16)
        val realPlayersNow = currentRealPlayersInMatch()
        countryBotPool.setRealPlayers(countryInfoNow.code, realPlayersNow)
        val countryStatusNow = countryBotPool.getStatus(countryInfoNow.code)
        val nowEpochMs = System.currentTimeMillis()
        if (nowEpochMs - cachedGlobalBotsAtMs >= 1000L) {
            cachedGlobalActiveBots = countryBotPool.totalActiveBotsGlobal(nowEpochMs)
            cachedGlobalBotsAtMs = nowEpochMs
        }
        val wmHumans = realPlayersNow.coerceAtLeast(1)

        return DiepHudSnapshot(
            playerName = player?.name ?: playerName,
            gameMode = gameMode,
            playerTeam = player?.team,
            score = player?.score ?: 0,
            level = player?.level ?: 0,
            levelProgress = lvProg,
            tankClass = player?.tankClass ?: TankClass.TANK,
            statPoints = player?.statPoints ?: 0,
            stats = player?.stats?.toList() ?: List(8) { 0 },
            queuedMaxStat = queuedMaxStat,
            classUpgrades = classUpgrades,
            kills = player?.kills ?: 0,
            autoFire = autoFire,
            autoSpin = autoSpin,
            droneRepel = droneRepel,
            isSandbox = gameMode == GameMode.SANDBOX,
            sandboxGodMode = sandboxGodMode,
            bodyUpgrade = player?.bodyUpgrade ?: BodyUpgrade.NONE,
            squadRole = player?.squadRole ?: squadRole,
            isCelestial = player?.isCelestial ?: false,
            activeSkill = activeSkill,
            activeGadget = equippedGadget,
            skillCooldownFrac = if (player != null && player.tankClass.ability.cooldownSec > 0f) {
                (player.classAbilityCooldown / player.tankClass.ability.cooldownSec).coerceIn(0f, 1f)
            } else {
                (skillCooldownTimer / activeSkill.cooldownSec).coerceIn(0f, 1f)
            },
            skillReady = if (player != null && player.tankClass.ability.cooldownSec > 0f) {
                player.classAbilityCooldown <= 0f
            } else {
                skillCooldownTimer <= 0f
            },
            activePowerUp = player?.activePowerUp,
            powerUpTimer = player?.powerUpTimer ?: 0f,
            pendingModifiers = pendingModifiers,
            equippedModifiers = playerModifiers.toMap(),
            inBushStealth = player?.inBush == true && (player.invisAlpha < 0.7f),
            matchSeed = matchSeed,
            isMultiplayer = isMultiplayerMatch,
            multiplayerRoomCode = activeRoomCode.ifEmpty { fallbackRoomCode },
            offlineFallbackActive = isOfflineFallbackSession,
            normalBotsCount = normalBotsCount,
            hardBotsCount = hardBotsCount,
            aliveTanksCount = aliveTanksCount,
            stormRadiusPct = ((stormRadius / stormMaxRadius) * 100f).toInt().coerceIn(5, 100),
            raidBossPhase = (activeBoss?.takeIf { it.isRaidBoss }?.raidPhase) ?: 0,
            playerFillColor = player?.fillColor ?: preferredTeam.fillColor,
            playerStrokeColor = player?.strokeColor ?: preferredTeam.strokeColor,
            dummyCount = dummyCount,
            dominators = domStates,
            tagCounts = tagList,
            flagScores = flagList,
            carryingFlagTeam = player?.carryingFlagTeam,
            bossActive = activeBoss != null,
            bossName = activeBoss?.name ?: "",
            bossHpFrac = activeBoss?.let { (it.hp / it.maxHp()).coerceIn(0f, 1f) } ?: 0f,
            bossAbilityLabel = activeBoss?.bossVariant?.abilityLabel ?: "",
            bossAccentColor = activeBoss?.bossVariant?.accentColorHex?.toInt() ?: 0xFFFFE869.toInt(),
            bossActiveRemainingSec = if (activeBoss != null && bossActiveUntilEpochMs > 0L) {
                ((bossActiveUntilEpochMs - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(0)
            } else 0,
            bossRespawnRemainingSec = if (activeBoss == null) {
                ((bossNextSpawnEpochMs - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(0)
            } else 0,
            nextBossName = FallenBoosterVariant.byIndex(bossVariantIndex).displayName,
            showBossRespawnTimer = activeBoss == null && isBossEligibleMode() && !arenaCloserActive,
            roundWinner = roundWinner,
            arenaCloserActive = arenaCloserActive,
            arenaShrinkPct = if (gameMode == GameMode.TAG) (((worldWidth - tagShrinkInset * 2f) / worldWidth) * 100f).toInt().coerceIn(30, 100) else 100,
            leaderboard = board,
            teamScores = teamScoreList,
            minimapBases = mmBases,
            minimapBlips = blips,
            playerNormX = (player?.x ?: (worldWidth * 0.5f)) / worldWidth,
            playerNormY = (player?.y ?: (worldHeight * 0.5f)) / worldHeight,
            playerAngleRad = player?.angleRad ?: 0f,
            bannerText = bannerText,
            bannerTimer = bannerTimer,
            diedKillerName = lastKillerName,
            bestScore = bestScore,
            survivalSeconds = (simTime - matchStartTime).toInt().coerceAtLeast(0),
            liveFps = liveFps,
            effectiveQualityLabel = effectiveQuality().shortLabel,
            showFpsHud = graphicsConfig.showFps,
            countryCode = if (isWorldMode) CountryDirectory.WORLD_COUNTRY_CODE else countryInfoNow.code,
            countryFlag = if (isWorldMode) "🌐" else countryInfoNow.flagEmoji,
            countryName = if (isWorldMode) "World" else countryInfoNow.name,
            countryPlayingCount = if (isWorldMode) {
                wmHumans + wmEasy + wmNormal + wmHard
            } else {
                countryStatusNow.activeBots + 1 + remoteAliveCount
            },
            countryBotsActive = if (isWorldMode) wmEasy + wmNormal + wmHard else countryStatusNow.activeBots,
            countryBotsRespawning = countryStatusNow.respawningBots,
            nextBotRespawnSec = countryStatusNow.nextRespawnSec,
            globalPlayersCount = cachedGlobalActiveBots + 1 + remoteAliveCount,
            isWorldMatch = isWorldMatchActive(),
            worldCoins = worldCoins,
            nextCoinProgressFrac = if (isWorldMatchActive()) {
                ((player?.score ?: 0) % WORLD_MATCH_COIN_SCORE_STEP).toFloat() / WORLD_MATCH_COIN_SCORE_STEP.toFloat()
            } else 0f,
            scoreToNextCoin = if (isWorldMatchActive()) {
                WORLD_MATCH_COIN_SCORE_STEP - ((player?.score ?: 0) % WORLD_MATCH_COIN_SCORE_STEP)
            } else WORLD_MATCH_COIN_SCORE_STEP,
            worldMatchCoinsEarnedThisMatch = if (isWorldMatchActive()) worldCoinsEarnedThisMatch else 0,
            activePetsInMatchCount = effectiveMatchPets(player).size,
            selectedLv60Pet = level60Pet,
            petSkillReady = petSkillCooldownTimer <= 0f,
            petSkillCooldownFrac = (petSkillCooldownTimer / 10.0f).coerceIn(0f, 1f),
            worldMatchEasyBots = wmEasy,
            worldMatchNormalBots = wmNormal,
            worldMatchHardBots = wmHard,
            worldMatchHumansCount = wmHumans,
            isSeasonalMatch = isSeasonalMatch,
            lowNetworkMode = lowNetworkMode,
            lowDataEnabled = lowDataEnabled,
            creatorMode = creatorMode,
            creatorRecordingActive = creatorRecordingActive,
            creatorRecordedFrames = creatorRecordedFramesCount,
            creatorElapsedSec = creatorRecordTimer.toInt().coerceAtLeast(0),
            creatorVerified = isCreatorVerified,
            creatorBadgeLabel = if (isCreatorVerified && creatorPlatformLabel.isNotBlank()) "$creatorPlatformLabel • $creatorFollowerCount+" else "",
            squadTeammates = sortedSquadMembers
        )
    }

    private fun distSq(x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val dx = x2 - x1; val dy = y2 - y1
        return dx * dx + dy * dy
    }

    /** Zero-allocation swept segment-to-circle test so fast bullets and traps never pass through shapes. */
    private fun segmentIntersectsCircle(
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        cx: Float,
        cy: Float,
        radius: Float
    ): Boolean {
        val segX = x2 - x1
        val segY = y2 - y1
        val segLenSq = segX * segX + segY * segY
        val rr = radius * radius
        if (segLenSq <= 0.0001f) {
            val dx = cx - x1
            val dy = cy - y1
            return dx * dx + dy * dy < rr
        }
        val t = (((cx - x1) * segX + (cy - y1) * segY) / segLenSq).coerceIn(0f, 1f)
        val closestX = x1 + t * segX
        val closestY = y1 + t * segY
        val dx = cx - closestX
        val dy = cy - closestY
        return dx * dx + dy * dy < rr
    }
}

private const val TRAPPER_OBSTACLE_DETECT_RADIUS = 520f
private const val MINI_TRAPPER_OBSTACLE_DETECT_RADIUS = 360f
private val SIDE_SIGNS = floatArrayOf(-1f, 1f)
private val BOOST_ARROW_OFFSETS = floatArrayOf(-16f, 4f)
private val SPLIT_SHOT_OFFSETS = floatArrayOf(-0.55f, 0f, 0.55f)

private val previewFillPaintTL = ThreadLocal.withInitial {
    Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
}
private val previewStrokePaintTL = ThreadLocal.withInitial {
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
    }
}
private val previewPathTL = ThreadLocal.withInitial { Path() }

fun drawTankPreviewOnCompose(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    radius: Float,
    tankClass: TankClass,
    angleDeg: Float,
    tankColor: Int = 0xFF00B2E1.toInt(),
    strokeColor: Int = 0xFF0085A8.toInt()
) {
    val fill = previewFillPaintTL.get()!!
    val stroke = previewStrokePaintTL.get()!!
    val previewStroke = (radius * 0.125f).coerceIn(1.8f, 4.8f)
    stroke.strokeWidth = previewStroke
    val path = previewPathTL.get()!!
    canvas.save()
    canvas.translate(cx, cy)

    if (tankClass.isSpikeShell) {
        path.reset()
        val outerR = radius * 1.38f
        val innerR = radius * 0.94f
        for (i in 0 until 24) {
            val a = (2.0 * PI * i / 24.0).toFloat()
            val rad = if (i % 2 == 0) outerR else innerR
            val px = cos(a) * rad; val py = sin(a) * rad
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        fill.color = 0xFF4A4A4A.toInt()
        canvas.drawPath(path, fill)
    } else if (tankClass.isSquareShell) {
        canvas.save()
        canvas.rotate(angleDeg)
        val sq = radius * 1.12f
        val cr = radius * 0.22f
        fill.color = 0xFF4A4A4A.toInt()
        canvas.drawRoundRect(-sq, -sq, sq, sq, cr, cr, fill)
        canvas.restore()
    } else if (tankClass.isHexShell) {
        path.reset()
        val hr = radius * 1.24f
        for (i in 0 until 6) {
            val a = (2.0 * PI * i / 6.0).toFloat()
            val px = cos(a) * hr; val py = sin(a) * hr
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        fill.color = 0xFF555555.toInt()
        canvas.drawPath(path, fill)
    }

    canvas.rotate(angleDeg)
    val usesRingTurrets = tankClass.autoTurretCount > 1
    val usesOrbitalSatellites = tankClass.ability.orbitalLaserSatellites > 0
    if (!usesRingTurrets && !usesOrbitalSatellites) {
        for (spec in tankClass.barrels) {
            canvas.save()
            canvas.rotate(spec.angle)
            val hw = (radius * spec.width) * 0.5f
            val endHw = (radius * spec.resolvedEndWidth) * 0.5f
            val startX = if (spec.offsetY != 0f) radius * spec.offsetY else 0f
            val len = radius * (spec.length + spec.offsetY)
            val oy = radius * spec.offsetX
            path.reset()
            path.moveTo(startX, oy - hw)
            path.lineTo(len, oy - endHw)
            path.lineTo(len, oy + endHw)
            path.lineTo(startX, oy + hw)
            path.close()
            fill.color = if (spec.shape == BarrelShape.LASER) 0xFF81D4FA.toInt() else 0xFF999999.toInt()
            stroke.color = if (spec.shape == BarrelShape.LASER) 0xFF01579B.toInt() else 0xFF555555.toInt()
            canvas.drawPath(path, fill)
            canvas.drawPath(path, stroke)
            canvas.restore()
        }
    }
    drawHullSilhouette(
        canvas = canvas,
        shape = tankClass.hullShape,
        radius = radius,
        fillColor = tankColor,
        strokeColor = strokeColor,
        accentColor = tankClass.accentColor,
        fill = fill,
        stroke = stroke,
        path = path,
        strokeWidth = previewStroke,
        alpha = 255,
        spinDeg = 0f
    )

    if (tankClass.autoTurretCount == 1) {
        path.reset()
        path.moveTo(0f, -radius * 0.22f)
        path.lineTo(radius * 1.05f, -radius * 0.22f)
        path.lineTo(radius * 1.05f, radius * 0.22f)
        path.lineTo(0f, radius * 0.22f)
        path.close()
        fill.color = 0xFF999999.toInt(); canvas.drawPath(path, fill)
        stroke.color = 0xFF555555.toInt(); canvas.drawPath(path, stroke)
        fill.color = 0xFF7D7D7D.toInt(); canvas.drawCircle(0f, 0f, radius * 0.46f, fill)
        stroke.color = 0xFF4A4A4A.toInt(); canvas.drawCircle(0f, 0f, radius * 0.46f, stroke)
    } else if (usesRingTurrets) {
        val count = tankClass.autoTurretCount
        for (ti in 0 until count) {
            val aDeg = ti * (360f / count)
            val aRad = aDeg * 0.0174533f
            val mx = cos(aRad) * (radius * 0.72f)
            val my = sin(aRad) * (radius * 0.72f)
            canvas.save()
            canvas.translate(mx, my)
            canvas.rotate(aDeg)
            path.reset()
            path.moveTo(0f, -radius * 0.17f)
            path.lineTo(radius * 0.82f, -radius * 0.17f)
            path.lineTo(radius * 0.82f, radius * 0.17f)
            path.lineTo(0f, radius * 0.17f)
            path.close()
            fill.color = 0xFF999999.toInt(); canvas.drawPath(path, fill)
            stroke.color = 0xFF555555.toInt(); canvas.drawPath(path, stroke)
            fill.color = 0xFF7D7D7D.toInt(); canvas.drawCircle(0f, 0f, radius * 0.30f, fill)
            stroke.color = 0xFF4A4A4A.toInt(); canvas.drawCircle(0f, 0f, radius * 0.30f, stroke)
            canvas.restore()
        }
    }
    if (usesOrbitalSatellites) {
        val satCount = tankClass.ability.orbitalLaserSatellites
        stroke.color = 0x8800E5FF.toInt()
        canvas.drawCircle(0f, 0f, radius * 1.55f, stroke)
        for (si in 0 until satCount) {
            val aDeg = si * (360f / satCount) + 45f
            val aRad = aDeg * 0.0174533f
            val sx = cos(aRad) * (radius * 1.55f)
            val sy = sin(aRad) * (radius * 1.55f)
            canvas.save()
            canvas.translate(sx, sy)
            canvas.rotate(aDeg)
            path.reset()
            path.moveTo(0f, -radius * 0.14f)
            path.lineTo(radius * 0.65f, -radius * 0.11f)
            path.lineTo(radius * 0.65f, radius * 0.11f)
            path.lineTo(0f, radius * 0.14f)
            path.close()
            fill.color = 0xFF81D4FA.toInt(); canvas.drawPath(path, fill)
            stroke.color = 0xFF01579B.toInt(); canvas.drawPath(path, stroke)
            fill.color = 0xFF00E5FF.toInt(); canvas.drawCircle(0f, 0f, radius * 0.24f, fill)
            stroke.color = 0xFF006064.toInt(); canvas.drawCircle(0f, 0f, radius * 0.24f, stroke)
            canvas.restore()
        }
        fill.color = 0xFF00E5FF.toInt(); canvas.drawCircle(0f, 0f, radius * 0.34f, fill)
    }
    if (tankClass.ability.electricTrapShockRangePx > 0f) {
        stroke.color = 0xFF00E5FF.toInt()
        canvas.drawCircle(0f, 0f, radius * 0.56f, stroke)
        fill.color = 0xFF00E5FF.toInt()
        canvas.drawCircle(0f, 0f, radius * 0.22f, fill)
    }
    canvas.restore()
}

/**
 * Shared silhouette renderer used by BOTH the live arena tank renderer and all UI previews
 * (Upgrade Wheel cards, Upgrade Tree nodes, Sandbox Gallery, and Quick Switcher) so every
 * one of the 20 original Poly Clash tanks renders its unmistakable hull geometry identically.
 */
private fun drawHullSilhouette(
    canvas: Canvas,
    shape: HullShape,
    radius: Float,
    fillColor: Int,
    strokeColor: Int,
    accentColor: Int,
    fill: Paint,
    stroke: Paint,
    path: Path,
    strokeWidth: Float,
    alpha: Int,
    spinDeg: Float
) {
    val accentAlpha = (alpha * 0.9f).toInt().coerceIn(0, 255)
    stroke.strokeWidth = strokeWidth

    fun drawPoly(sides: Int, scale: Float, rotOffsetRad: Float = 0f, useFill: Int = fillColor, useStroke: Int = strokeColor) {
        path.reset()
        val pr = radius * scale
        for (i in 0 until sides) {
            val a = rotOffsetRad + (2.0 * PI * i / sides).toFloat()
            val px = cos(a) * pr; val py = sin(a) * pr
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        fill.color = useFill; fill.alpha = alpha
        canvas.drawPath(path, fill)
        stroke.color = useStroke; stroke.alpha = alpha
        canvas.drawPath(path, stroke)
    }

    fun drawStar(points: Int, outerScale: Float, innerScale: Float, rotOffsetRad: Float = 0f) {
        path.reset()
        for (i in 0 until points * 2) {
            val a = rotOffsetRad + (PI * i / points).toFloat()
            val pr = radius * (if (i % 2 == 0) outerScale else innerScale)
            val px = cos(a) * pr; val py = sin(a) * pr
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        fill.color = fillColor; fill.alpha = alpha
        canvas.drawPath(path, fill)
        stroke.color = strokeColor; stroke.alpha = alpha
        canvas.drawPath(path, stroke)
    }

    when (shape) {
        HullShape.CIRCLE -> {
            fill.color = fillColor; fill.alpha = alpha
            canvas.drawCircle(0f, 0f, radius, fill)
            stroke.color = strokeColor; stroke.alpha = alpha
            canvas.drawCircle(0f, 0f, radius, stroke)
            stroke.color = accentColor; stroke.alpha = (alpha * 0.5f).toInt(); stroke.strokeWidth = strokeWidth * 0.55f
            canvas.drawCircle(0f, 0f, radius * 0.55f, stroke)
        }
        HullShape.HORSESHOE -> {
            path.reset()
            path.moveTo(radius * 0.85f, -radius * 0.88f)
            path.lineTo(radius * 0.15f, -radius * 1.02f)
            path.lineTo(-radius * 0.88f, -radius * 0.72f)
            path.lineTo(-radius * 1.06f, 0f)
            path.lineTo(-radius * 0.88f, radius * 0.72f)
            path.lineTo(radius * 0.15f, radius * 1.02f)
            path.lineTo(radius * 0.85f, radius * 0.88f)
            path.lineTo(radius * 0.85f, radius * 0.44f)
            path.lineTo(radius * 0.10f, radius * 0.48f)
            path.lineTo(-radius * 0.36f, 0f)
            path.lineTo(radius * 0.10f, -radius * 0.48f)
            path.lineTo(radius * 0.85f, -radius * 0.44f)
            path.close()
            fill.color = fillColor; fill.alpha = alpha
            canvas.drawPath(path, fill)
            stroke.color = strokeColor; stroke.alpha = alpha
            canvas.drawPath(path, stroke)
            fill.color = accentColor; fill.alpha = accentAlpha
            canvas.drawCircle(radius * 0.74f, -radius * 0.66f, radius * 0.16f, fill)
            canvas.drawCircle(radius * 0.74f, radius * 0.66f, radius * 0.16f, fill)
        }
        HullShape.OCTAGON -> {
            drawPoly(8, 1.08f, 0.3927f)
            drawPoly(4, 0.54f, 0f, accentColor, strokeColor)
        }
        HullShape.CALIPER -> {
            path.reset()
            path.moveTo(radius * 1.12f, -radius * 0.72f)
            path.lineTo(radius * 0.35f, -radius * 1.10f)
            path.lineTo(-radius * 0.78f, -radius * 0.82f)
            path.lineTo(-radius * 1.02f, 0f)
            path.lineTo(-radius * 0.78f, radius * 0.82f)
            path.lineTo(radius * 0.35f, radius * 1.10f)
            path.lineTo(radius * 1.12f, radius * 0.72f)
            path.lineTo(radius * 0.58f, radius * 0.42f)
            path.lineTo(radius * 0.35f, 0f)
            path.lineTo(radius * 0.58f, -radius * 0.42f)
            path.close()
            fill.color = fillColor; fill.alpha = alpha
            canvas.drawPath(path, fill)
            stroke.color = strokeColor; stroke.alpha = alpha
            canvas.drawPath(path, stroke)
            fill.color = accentColor; fill.alpha = accentAlpha
            canvas.drawCircle(-radius * 0.08f, 0f, radius * 0.28f, fill)
        }
        HullShape.RING_ACCRETION -> {
            canvas.save()
            canvas.rotate(spinDeg)
            stroke.color = accentColor; stroke.alpha = (alpha * 0.78f).toInt(); stroke.strokeWidth = strokeWidth * 1.35f
            canvas.drawCircle(0f, 0f, radius * 1.18f, stroke)
            canvas.restore()
            fill.color = 0xFF1F1235.toInt(); fill.alpha = alpha
            canvas.drawCircle(0f, 0f, radius * 0.94f, fill)
            stroke.color = accentColor; stroke.alpha = alpha; stroke.strokeWidth = strokeWidth
            canvas.drawCircle(0f, 0f, radius * 0.94f, stroke)
            fill.color = fillColor; fill.alpha = alpha
            canvas.drawCircle(0f, 0f, radius * 0.52f, fill)
        }
        HullShape.PENDULUM -> {
            path.reset()
            path.moveTo(radius * 1.14f, 0f)
            path.lineTo(radius * 0.35f, -radius * 0.88f)
            path.lineTo(-radius * 0.65f, -radius * 0.82f)
            path.lineTo(-radius * 1.12f, 0f)
            path.lineTo(-radius * 0.65f, radius * 0.82f)
            path.lineTo(radius * 0.35f, radius * 0.88f)
            path.close()
            fill.color = fillColor; fill.alpha = alpha
            canvas.drawPath(path, fill)
            stroke.color = strokeColor; stroke.alpha = alpha
            canvas.drawPath(path, stroke)
            fill.color = accentColor; fill.alpha = accentAlpha
            canvas.drawCircle(0f, 0f, radius * 0.32f, fill)
        }
        HullShape.HOURGLASS -> {
            path.reset()
            path.moveTo(radius * 0.96f, -radius * 0.88f)
            path.lineTo(radius * 0.22f, -radius * 0.36f)
            path.lineTo(-radius * 0.22f, -radius * 0.36f)
            path.lineTo(-radius * 0.96f, -radius * 0.88f)
            path.lineTo(-radius * 0.96f, radius * 0.88f)
            path.lineTo(-radius * 0.22f, radius * 0.36f)
            path.lineTo(radius * 0.22f, radius * 0.36f)
            path.lineTo(radius * 0.96f, radius * 0.88f)
            path.close()
            fill.color = fillColor; fill.alpha = alpha
            canvas.drawPath(path, fill)
            stroke.color = strokeColor; stroke.alpha = alpha
            canvas.drawPath(path, stroke)
            fill.color = accentColor; fill.alpha = accentAlpha
            canvas.drawCircle(0f, 0f, radius * 0.22f, fill)
        }
        HullShape.GEAR_TRI -> {
            drawStar(6, 1.14f, 0.82f, 0f)
            fill.color = accentColor; fill.alpha = accentAlpha
            canvas.drawCircle(0f, 0f, radius * 0.42f, fill)
            stroke.color = strokeColor; stroke.alpha = alpha; stroke.strokeWidth = strokeWidth * 0.65f
            canvas.drawCircle(0f, 0f, radius * 0.42f, stroke)
        }
        HullShape.SUNDIAL -> {
            canvas.save()
            canvas.rotate(spinDeg * 0.5f)
            drawStar(12, 1.16f, 0.86f, 0f)
            canvas.restore()
            stroke.color = accentColor; stroke.alpha = accentAlpha; stroke.strokeWidth = strokeWidth * 0.7f
            canvas.drawCircle(0f, 0f, radius * 0.62f, stroke)
            canvas.drawLine(0f, 0f, radius * 0.58f, 0f, stroke)
            fill.color = accentColor; fill.alpha = accentAlpha
            canvas.drawCircle(0f, 0f, radius * 0.22f, fill)
        }
        HullShape.MIRAGE_DIAMOND -> {
            path.reset()
            path.moveTo(radius * 1.24f, 0f)
            path.lineTo(0f, -radius * 0.88f)
            path.lineTo(-radius * 1.08f, 0f)
            path.lineTo(0f, radius * 0.88f)
            path.close()
            fill.color = fillColor; fill.alpha = alpha
            canvas.drawPath(path, fill)
            stroke.color = strokeColor; stroke.alpha = alpha
            canvas.drawPath(path, stroke)
            fill.color = accentColor; fill.alpha = (alpha * 0.75f).toInt()
            canvas.drawCircle(radius * 0.16f, 0f, radius * 0.26f, fill)
        }
        HullShape.PRISM_TRI -> {
            drawPoly(3, 1.22f, 0f)
            stroke.color = accentColor; stroke.alpha = accentAlpha; stroke.strokeWidth = strokeWidth * 0.65f
            canvas.drawCircle(radius * 0.08f, 0f, radius * 0.36f, stroke)
        }
        HullShape.SCYTHE_WING -> {
            path.reset()
            path.moveTo(radius * 1.18f, 0f)
            path.lineTo(-radius * 0.42f, -radius * 1.18f)
            path.lineTo(-radius * 0.96f, -radius * 0.92f)
            path.lineTo(-radius * 0.46f, 0f)
            path.lineTo(-radius * 0.96f, radius * 0.92f)
            path.lineTo(-radius * 0.42f, radius * 1.18f)
            path.close()
            fill.color = fillColor; fill.alpha = alpha
            canvas.drawPath(path, fill)
            stroke.color = strokeColor; stroke.alpha = alpha
            canvas.drawPath(path, stroke)
            fill.color = accentColor; fill.alpha = accentAlpha
            canvas.drawCircle(radius * 0.12f, 0f, radius * 0.25f, fill)
        }
        HullShape.ECLIPSE_HALO -> {
            stroke.color = accentColor; stroke.alpha = (alpha * 0.85f).toInt(); stroke.strokeWidth = strokeWidth * 1.15f
            canvas.drawCircle(0f, 0f, radius * 1.14f, stroke)
            fill.color = 0xFF210B2C.toInt(); fill.alpha = alpha
            canvas.drawCircle(0f, 0f, radius * 0.94f, fill)
            fill.color = fillColor; fill.alpha = alpha
            canvas.drawCircle(radius * 0.18f, 0f, radius * 0.66f, fill)
            stroke.color = strokeColor; stroke.alpha = alpha; stroke.strokeWidth = strokeWidth
            canvas.drawCircle(0f, 0f, radius * 0.94f, stroke)
        }
        HullShape.HEX_BAY -> {
            drawPoly(6, 1.08f, 0.5236f)
            stroke.color = accentColor; stroke.alpha = accentAlpha; stroke.strokeWidth = strokeWidth * 0.6f
            canvas.drawCircle(0f, 0f, radius * 0.50f, stroke)
        }
        HullShape.HONEYCOMB -> {
            drawStar(6, 1.12f, 0.92f, 0.5236f)
            fill.color = accentColor; fill.alpha = (alpha * 0.72f).toInt()
            canvas.drawCircle(0f, 0f, radius * 0.34f, fill)
        }
        HullShape.CARRIER_CROSS -> {
            path.reset()
            val w = radius * 0.52f
            val l = radius * 1.12f
            path.moveTo(-w, -l); path.lineTo(w, -l); path.lineTo(w, -w)
            path.lineTo(l, -w); path.lineTo(l, w); path.lineTo(w, w)
            path.lineTo(w, l); path.lineTo(-w, l); path.lineTo(-w, w)
            path.lineTo(-l, w); path.lineTo(-l, -w); path.lineTo(-w, -w)
            path.close()
            fill.color = fillColor; fill.alpha = alpha
            canvas.drawPath(path, fill)
            stroke.color = strokeColor; stroke.alpha = alpha
            canvas.drawPath(path, stroke)
            fill.color = accentColor; fill.alpha = accentAlpha
            canvas.drawCircle(0f, 0f, radius * 0.30f, fill)
        }
        HullShape.CITADEL_RING -> {
            drawPoly(6, 1.16f, 0f)
            drawPoly(6, 0.64f, 0.5236f, accentColor, strokeColor)
        }
        HullShape.TRAPEZOID_BASE -> {
            path.reset()
            path.moveTo(radius * 0.96f, -radius * 0.64f)
            path.lineTo(-radius * 0.96f, -radius * 0.98f)
            path.lineTo(-radius * 0.96f, radius * 0.98f)
            path.lineTo(radius * 0.96f, radius * 0.64f)
            path.close()
            fill.color = fillColor; fill.alpha = alpha
            canvas.drawPath(path, fill)
            stroke.color = strokeColor; stroke.alpha = alpha
            canvas.drawPath(path, stroke)
            fill.color = accentColor; fill.alpha = accentAlpha
            canvas.drawCircle(-radius * 0.14f, 0f, radius * 0.28f, fill)
        }
        HullShape.PENTAGON_SHIELD -> {
            drawPoly(5, 1.14f, 0f)
            stroke.color = accentColor; stroke.alpha = accentAlpha; stroke.strokeWidth = strokeWidth * 0.65f
            canvas.drawCircle(0f, 0f, radius * 0.48f, stroke)
        }
        HullShape.TECTONIC_DIAMOND -> {
            drawPoly(4, 1.24f, 0f)
            drawPoly(4, 0.72f, 0.7854f, accentColor, strokeColor)
        }
        HullShape.OCTA_FORTRESS -> {
            drawStar(8, 1.20f, 0.88f, 0f)
            fill.color = accentColor; fill.alpha = accentAlpha
            canvas.drawCircle(0f, 0f, radius * 0.40f, fill)
            stroke.color = strokeColor; stroke.alpha = alpha; stroke.strokeWidth = strokeWidth * 0.65f
            canvas.drawCircle(0f, 0f, radius * 0.40f, stroke)
        }
    }
}
