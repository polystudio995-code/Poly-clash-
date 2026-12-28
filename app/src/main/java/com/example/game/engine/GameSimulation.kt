package com.example.game.engine

import android.opengl.Matrix
import com.example.game.audio.SoundEngine
import com.example.game.data.ChampionType
import com.example.game.data.GamePhase
import com.example.game.data.MatchResult
import com.example.game.model.AiPersona
import com.example.game.model.Bush
import com.example.game.model.ChampionEntity
import com.example.game.model.Crate
import com.example.game.model.EnergyOrb
import com.example.game.model.FloatingText
import com.example.game.model.HealthBerry
import com.example.game.model.HudSnapshot
import com.example.game.model.KillFeedEntry
import com.example.game.model.MinimapDot
import com.example.game.model.MinimapDotKind
import com.example.game.model.Obstacle
import com.example.game.model.ObstacleKind
import com.example.game.model.Particle
import com.example.game.model.Projectile
import com.example.game.model.ProjectedBar
import com.example.game.model.ProjectedText
import com.example.game.model.RuneGoal
import com.example.game.model.Shockwave
import com.example.game.model.SkyBeam
import com.example.game.model.SpeedPad
import com.example.game.model.WildMob
import com.example.game.model.WildMobKind
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class GameSimulation(
    private val sound: SoundEngine,
    private val onMatchFinished: (MatchResult) -> Unit
) {
    val lock = Any()

    // Arena dimensions
    val arenaRadius = 46f
    val waterRadius = 7.4f

    @Volatile
    var phase: GamePhase = GamePhase.LOBBY

    @Volatile
    var selectedChampion: ChampionType = ChampionType.VOLTFOX

    // Live entities
    val champions = ArrayList<ChampionEntity>()
    val wildMobs = ArrayList<WildMob>()
    val crates = ArrayList<Crate>()
    val bushes = ArrayList<Bush>()
    val obstacles = ArrayList<Obstacle>()
    val runeGoals = ArrayList<RuneGoal>()
    val orbs = ArrayList<EnergyOrb>()
    val berries = ArrayList<HealthBerry>()
    val speedPads = ArrayList<SpeedPad>()
    val projectiles = ArrayList<Projectile>()
    val particles = ArrayList<Particle>()
    val shockwaves = ArrayList<Shockwave>()
    val skyBeams = ArrayList<SkyBeam>()
    val floatingTexts = ArrayList<FloatingText>()
    val killFeed = ArrayList<KillFeedEntry>()

    // World & storm state
    var worldTime: Float = 0f
    var matchTime: Float = 0f
    var stormRadius: Float = arenaRadius
    var stormTargetRadius: Float = 8f
    var bossSpawned: Boolean = false
    var bossAlertTimer: Float = 0f
    var evolveBannerTimer: Float = 0f
    var comboCount: Int = 0
    var comboResetTimer: Float = 0f
    var comboBannerText: String = ""
    var comboBannerTimer: Float = 0f
    var screenShake: Float = 0f
    var camX: Float = 0f
    var camZ: Float = 0f
    var camZoom: Float = 1f

    // Target lock-on indicator for auto-aim
    var hasTargetLock: Boolean = false
    var targetLockX: Float = 0f
    var targetLockZ: Float = 0f
    var targetLockRadius: Float = 1.2f

    // Lobby interactive flourish
    var lobbyFlourishTimer: Float = 0f
    private var stepFxTimer: Float = 0f
    private var ambientMoteTimer: Float = 0f

    // Player inputs (volatile/thread-safe updates from Compose touch sticks)
    @Volatile var moveInputX: Float = 0f
    @Volatile var moveInputZ: Float = 0f
    @Volatile var aimInputX: Float = 0f
    @Volatile var aimInputZ: Float = 0f
    @Volatile var isAiming: Boolean = false
    @Volatile private var queuedAutoFire: Boolean = false
    @Volatile private var queuedManualFire: Boolean = false
    @Volatile private var queuedManualDirX: Float = 0f
    @Volatile private var queuedManualDirZ: Float = 1f
    @Volatile private var queuedDash: Boolean = false
    @Volatile private var queuedUlt: Boolean = false

    private var nextId = 1
    private var matchResultSent = false

    // Projection scratch buffers (used on GL thread)
    private val tmpVec = FloatArray(4)
    private val tmpOut = FloatArray(4)

    init {
        buildStaticShowcase()
    }

    private fun buildStaticShowcase() {
        synchronized(lock) {
            worldTime = 0f
            champions.clear()
            wildMobs.clear()
            crates.clear()
            bushes.clear()
            obstacles.clear()
            runeGoals.clear()
            orbs.clear()
            berries.clear()
            speedPads.clear()
            projectiles.clear()
            particles.clear()
            shockwaves.clear()
            floatingTexts.clear()
            killFeed.clear()
        }
    }

    fun startNewMatch(playerChampion: ChampionType) {
        synchronized(lock) {
            selectedChampion = playerChampion
            phase = GamePhase.PLAYING
            matchTime = 0f
            stormRadius = arenaRadius
            bossSpawned = false
            bossAlertTimer = 0f
            evolveBannerTimer = 0f
            comboCount = 0
            comboResetTimer = 0f
            comboBannerText = ""
            comboBannerTimer = 0f
            hasTargetLock = false
            screenShake = 0f
            matchResultSent = false
            nextId = 1

            moveInputX = 0f; moveInputZ = 0f
            aimInputX = 0f; aimInputZ = 0f
            isAiming = false
            queuedAutoFire = false; queuedManualFire = false
            queuedDash = false; queuedUlt = false

            champions.clear()
            wildMobs.clear()
            crates.clear()
            bushes.clear()
            obstacles.clear()
            runeGoals.clear()
            orbs.clear()
            berries.clear()
            speedPads.clear()
            projectiles.clear()
            particles.clear()
            shockwaves.clear()
            skyBeams.clear()
            floatingTexts.clear()
            killFeed.clear()

            // 1. Stone pillars, pine trees, and crystal outcrops for tactical cover
            val ringAngles = floatArrayOf(0.25f, 1.15f, 2.15f, 3.0f, 3.9f, 4.75f, 5.55f)
            ringAngles.forEachIndexed { idx, ang ->
                val r = 16.5f + (idx % 2) * 3.5f
                obstacles.add(
                    Obstacle(
                        x = cos(ang) * r,
                        z = sin(ang) * r,
                        radius = 1.65f,
                        height = 3.2f,
                        kind = if (idx % 2 == 0) ObstacleKind.STONE_PILLAR else ObstacleKind.CRYSTAL_ROCK,
                        yaw = ang * 57.3f
                    )
                )
            }
            for (i in 0 until 14) {
                val ang = (2.0 * PI * i / 14.0).toFloat() + 0.14f
                val r = 34f + (i % 3) * 3.8f
                obstacles.add(
                    Obstacle(
                        x = cos(ang) * r,
                        z = sin(ang) * r,
                        radius = 1.55f,
                        height = 4.6f,
                        kind = if (i % 3 == 0) ObstacleKind.CRYSTAL_ROCK else ObstacleKind.PINE_TREE,
                        yaw = i * 37f
                    )
                )
            }

            // 2. Lush stealth bushes scattered in ambushing clusters
            val bushCoords = arrayOf(
                Pair(0f, -12.5f), Pair(12.5f, 0f), Pair(0f, 12.5f), Pair(-12.5f, 0f),
                Pair(17f, 17f), Pair(-17f, 17f), Pair(17f, -17f), Pair(-17f, -17f),
                Pair(26f, 8f), Pair(-26f, -8f), Pair(8f, -26f), Pair(-8f, 26f)
            )
            bushCoords.forEachIndexed { idx, (bx, bz) ->
                bushes.add(Bush(bx, bz, radius = if (idx < 4) 3.7f else 3.2f, phaseOffset = idx * 0.9f))
            }

            // 3. Two Ancient Rune Goals (Unite-style orb banking sanctuaries!)
            runeGoals.add(RuneGoal(nextId++, x = -11.5f, z = -11.5f, radius = 3.2f))
            runeGoals.add(RuneGoal(nextId++, x = 11.5f, z = 11.5f, radius = 3.2f))

            // 4. Speed boost pads along outer approaches
            speedPads.add(SpeedPad(x = 0f, z = -22f))
            speedPads.add(SpeedPad(x = 22f, z = 0f))
            speedPads.add(SpeedPad(x = 0f, z = 22f))
            speedPads.add(SpeedPad(x = -22f, z = 0f))

            // 5. Healing berries
            val berrySpots = arrayOf(
                Pair(0f, 0f),
                Pair(14f, -14f), Pair(-14f, 14f),
                Pair(28f, -16f), Pair(-28f, 16f),
                Pair(0f, -31f), Pair(0f, 31f)
            )
            for ((bx, bz) in berrySpots) {
                berries.add(HealthBerry(nextId++, bx, bz))
            }

            // 6. Destructible golden supply crates
            for (i in 0 until 18) {
                val ang = (2.0 * PI * i / 18.0).toFloat() + Random.nextFloat() * 0.2f
                val r = 10.5f + Random.nextFloat() * 23f
                val cx = cos(ang) * r
                val cz = sin(ang) * r
                if (isClearForSpawn(cx, cz, 1.5f)) {
                    crates.add(Crate(nextId++, cx, cz))
                }
            }

            // 7. Wild roaming arena cubs (neutral mobs for XP/orbs)
            for (i in 0 until 8) {
                val ang = (2.0 * PI * i / 8.0).toFloat() + 0.3f
                val r = 21f + (i % 2) * 8f
                val mx = cos(ang) * r
                val mz = sin(ang) * r
                val kind = if (i % 2 == 0) WildMobKind.SPRIG_CUB else WildMobKind.CRYSTAL_MITE
                wildMobs.add(WildMob(nextId++, kind, mx, mz, mx, mz))
            }

            // 8. Spawn Player + 9 AI Champions around the outer meadow ring
            val totalChamps = 10
            val botNames = listOf(
                "Zappy", "Blaze", "Aqua", "Bramble", "Nova",
                "Ember", "Ripple", "Thorn", "Sparky"
            )
            val allTypes = ChampionType.entries
            val personas = AiPersona.entries
            val startOffset = Random.nextFloat() * (2f * PI.toFloat())

            for (i in 0 until totalChamps) {
                val ang = startOffset + (2f * PI.toFloat() * i / totalChamps)
                val spawnR = 30.5f
                val sx = cos(ang) * spawnR
                val sz = sin(ang) * spawnR
                val isPlayer = (i == 0)
                val type = if (isPlayer) playerChampion else allTypes[(i + Random.nextInt(4)) % allTypes.size]
                val name = if (isPlayer) playerChampion.displayName else botNames[(i - 1) % botNames.size]
                val entity = ChampionEntity(
                    id = nextId++,
                    name = name,
                    type = type,
                    isPlayer = isPlayer,
                    x = sx,
                    z = sz,
                    facingAngle = atan2(-sx, -sz) * 57.2958f,
                    persona = personas[i % personas.size]
                )
                champions.add(entity)
                if (isPlayer) {
                    camX = sx
                    camZ = sz
                }
            }
        }
    }

    fun requestAutoFire() {
        queuedAutoFire = true
    }

    fun requestManualFire(dirX: Float, dirZ: Float) {
        val len = sqrt(dirX * dirX + dirZ * dirZ)
        if (len > 0.1f) {
            queuedManualDirX = dirX / len
            queuedManualDirZ = dirZ / len
            queuedManualFire = true
        } else {
            queuedAutoFire = true
        }
    }

    fun requestDash() {
        queuedDash = true
    }

    fun requestUltimate() {
        queuedUlt = true
    }

    fun triggerLobbyFlourish() {
        synchronized(lock) {
            lobbyFlourishTimer = 0.72f
            val sec = selectedChampion.rgbSecondary
            spawnBurst(0f, 1.0f, 0f, 18, sec[0], sec[1], sec[2], 5.5f)
            sound.playOrbCollect(2)
        }
    }

    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        synchronized(lock) {
            worldTime += dt
            if (lobbyFlourishTimer > 0f) {
                lobbyFlourishTimer = (lobbyFlourishTimer - dt).coerceAtLeast(0f)
            }
            if (phase != GamePhase.PLAYING) {
                updateParticles(dt)
                return
            }

            matchTime += dt
            screenShake = (screenShake - dt * 2.8f).coerceAtLeast(0f)
            bossAlertTimer = (bossAlertTimer - dt).coerceAtLeast(0f)
            evolveBannerTimer = (evolveBannerTimer - dt).coerceAtLeast(0f)
            comboBannerTimer = (comboBannerTimer - dt).coerceAtLeast(0f)
            if (comboResetTimer > 0f) {
                comboResetTimer = (comboResetTimer - dt).coerceAtLeast(0f)
                if (comboResetTimer <= 0f) comboCount = 0
            }

            // Ambient golden pollen motes drifting over the sunlit meadow
            ambientMoteTimer -= dt
            if (ambientMoteTimer <= 0f && particles.size < 140) {
                ambientMoteTimer = 0.14f
                val ang = Random.nextFloat() * 6.283f
                val r = 2f + Random.nextFloat() * 14f
                particles.add(
                    Particle(
                        x = camX + cos(ang) * r,
                        y = 0.6f + Random.nextFloat() * 3.8f,
                        z = camZ + sin(ang) * r,
                        vx = (Random.nextFloat() - 0.5f) * 0.8f,
                        vy = 0.45f + Random.nextFloat() * 0.4f,
                        vz = (Random.nextFloat() - 0.5f) * 0.8f,
                        size = 0.10f + Random.nextFloat() * 0.08f,
                        life = 1.6f, maxLife = 1.6f,
                        r = 1f, g = 0.94f, b = 0.55f, gravity = 0f
                    )
                )
            }

            // Storm phases: smoothly closes in from 46 -> 8 over ~110 seconds
            val shrinkRate = when {
                matchTime < 15f -> 0.08f
                matchTime < 55f -> 0.40f
                matchTime < 90f -> 0.52f
                else -> 0.35f
            }
            stormRadius = (stormRadius - shrinkRate * dt).coerceAtLeast(stormTargetRadius)

            // Spawn Alpha Titan Boss in center lagoon at 22s!
            if (!bossSpawned && matchTime >= 22f) {
                bossSpawned = true
                bossAlertTimer = 3.6f
                wildMobs.add(WildMob(nextId++, WildMobKind.ALPHA_TITAN, 0f, 0f, 0f, 0f))
                shockwaves.add(Shockwave(0f, 0f, 1f, 11f, 1.0f, 1.0f, 1f, 0.3f, 0.9f))
                skyBeams.add(SkyBeam(0f, 0f, 1.8f, 1.8f, 2.2f, 24f, 1f, 0.28f, 0.92f))
                spawnBurst(0f, 1.2f, 0f, 28, 1f, 0.4f, 0.95f, 9f)
                sound.playUltimate()
            }

            val player = champions.firstOrNull { it.isPlayer }

            // Handle player queued actions
            if (player != null && player.alive) {
                if (queuedDash) {
                    queuedDash = false
                    triggerDash(player)
                }
                if (queuedUlt) {
                    queuedUlt = false
                    triggerUltimate(player)
                }
                if (queuedManualFire) {
                    queuedManualFire = false
                    fireAttack(player, queuedManualDirX, queuedManualDirZ)
                } else if (queuedAutoFire) {
                    queuedAutoFire = false
                    val aim = findAutoAimDir(player)
                    fireAttack(player, aim.first, aim.second)
                }
            } else {
                queuedDash = false; queuedUlt = false
                queuedManualFire = false; queuedAutoFire = false
            }

            // Update champions
            for (c in champions) {
                if (!c.alive) continue
                updateChampion(c, dt)
            }

            // Update wild mobs
            for (m in wildMobs) {
                if (!m.alive) continue
                updateWildMob(m, dt)
            }

            // Update crates flash
            for (cr in crates) {
                if (cr.hurtFlash > 0f) cr.hurtFlash = (cr.hurtFlash - dt * 5f).coerceAtLeast(0f)
            }

            // Update rune goals
            for (g in runeGoals) {
                g.pulsePhase += dt * 3.2f
                if (g.cooldown > 0f) g.cooldown = (g.cooldown - dt).coerceAtLeast(0f)
                g.occupyingChampId = -1
            }

            // Update berries
            for (b in berries) {
                b.phase += dt * 3f
                if (!b.active) {
                    b.respawnTimer -= dt
                    if (b.respawnTimer <= 0f) b.active = true
                }
            }

            // Update speed pads
            for (sp in speedPads) sp.phase += dt * 4f

            // Update orbs
            updateOrbs(dt)

            // Update projectiles
            updateProjectiles(dt)

            // Update target lock-on ring for player auto-aim
            if (player != null && player.alive) {
                val range = player.type.attackRange + 2.5f
                val enemy = champions.filter { it.alive && !it.isPlayer && !it.isStealthed && dist(player.x, player.z, it.x, it.z) <= range }
                    .minByOrNull { dist(player.x, player.z, it.x, it.z) }
                if (enemy != null) {
                    hasTargetLock = true; targetLockX = enemy.x; targetLockZ = enemy.z; targetLockRadius = enemy.radius * 1.45f
                } else {
                    val mob = wildMobs.filter { it.alive && dist(player.x, player.z, it.x, it.z) <= range }
                        .minByOrNull { dist(player.x, player.z, it.x, it.z) }
                    if (mob != null) {
                        hasTargetLock = true; targetLockX = mob.x; targetLockZ = mob.z; targetLockRadius = mob.radius * 1.45f
                    } else {
                        hasTargetLock = false
                    }
                }
                // Footstep dust & sparkling water splashes!
                val pSpd = sqrt(player.vx * player.vx + player.vz * player.vz)
                stepFxTimer -= dt
                if (pSpd > 2.2f && stepFxTimer <= 0f) {
                    stepFxTimer = if (player.inWater) 0.08f else 0.14f
                    if (player.inWater) {
                        particles.add(Particle(player.x, 0.18f, player.z, (Random.nextFloat() - 0.5f) * 2.5f, 2.8f, (Random.nextFloat() - 0.5f) * 2.5f, 0.16f, 0.35f, 0.35f, 0.5f, 0.95f, 1f, 9f))
                    } else {
                        particles.add(Particle(player.x, 0.12f, player.z, (Random.nextFloat() - 0.5f) * 1.2f, 0.8f, (Random.nextFloat() - 0.5f) * 1.2f, 0.14f, 0.28f, 0.28f, 0.82f, 0.92f, 0.65f, 2f))
                    }
                }
            } else {
                hasTargetLock = false
            }

            // Update VFX
            updateParticles(dt)
            updateShockwaves(dt)
            updateSkyBeams(dt)
            updateFloatingTexts(dt)
            updateKillFeed(dt)

            // Smooth camera follow player (or first alive bot if spectating)
            val focus = if (player != null && player.alive) player else champions.firstOrNull { it.alive }
            if (focus != null) {
                val leadX = if (focus.isPlayer) aimInputX * 2.2f else 0f
                val leadZ = if (focus.isPlayer) aimInputZ * 2.2f else 0f
                camX += ((focus.x + leadX) - camX) * (dt * 7.5f).coerceAtMost(1f)
                camZ += ((focus.z + leadZ) - camZ) * (dt * 7.5f).coerceAtMost(1f)
                val targetZoom = if (focus.isApex) 1.12f else 1.0f
                camZoom += (targetZoom - camZoom) * (dt * 2.5f).coerceAtMost(1f)
            }

            // Check match end!
            val aliveChamps = champions.filter { it.alive }
            if (!matchResultSent && player != null) {
                if (!player.alive) {
                    val placement = aliveChamps.size + 1
                    finishMatch(player, isVictory = false, placement = placement)
                } else if (aliveChamps.size <= 1) {
                    finishMatch(player, isVictory = true, placement = 1)
                }
            }
        }
    }

    private fun finishMatch(player: ChampionEntity, isVictory: Boolean, placement: Int) {
        matchResultSent = true
        phase = GamePhase.GAME_OVER
        if (isVictory) sound.playVictory() else sound.playDefeat()
        val trophyDelta = when (placement) {
            1 -> 18 + player.kos * 2
            2 -> 12 + player.kos
            3 -> 8 + player.kos
            4, 5 -> 4 + player.kos
            else -> -4 + player.kos
        }
        val result = MatchResult(
            isVictory = isVictory,
            placement = placement,
            totalPlayers = champions.size,
            kos = player.kos,
            orbsBanked = player.orbsBanked,
            finalLevel = player.level,
            damageDealt = player.damageDealt.toInt(),
            trophyDelta = trophyDelta,
            survivalSeconds = matchTime.toInt(),
            champion = player.type
        )
        onMatchFinished(result)
    }

    private fun updateChampion(c: ChampionEntity, dt: Float) {
        c.attackTimer = (c.attackTimer - dt).coerceAtLeast(0f)
        c.dashTimer = (c.dashTimer - dt).coerceAtLeast(0f)
        c.ultTimer = (c.ultTimer - dt).coerceAtLeast(0f)
        c.hurtFlash = (c.hurtFlash - dt * 4.5f).coerceAtLeast(0f)
        c.evolveFlash = (c.evolveFlash - dt * 1.4f).coerceAtLeast(0f)
        c.attackRecoil = (c.attackRecoil - dt * 6f).coerceAtLeast(0f)
        c.revealedTimer = (c.revealedTimer - dt).coerceAtLeast(0f)
        c.boostTimer = (c.boostTimer - dt).coerceAtLeast(0f)

        // Determine movement input
        var mx = 0f
        var mz = 0f
        if (c.isPlayer) {
            mx = moveInputX
            mz = moveInputZ
            if (isAiming && (aimInputX * aimInputX + aimInputZ * aimInputZ > 0.08f)) {
                c.facingAngle = atan2(aimInputX, aimInputZ) * 57.2958f
            }
        } else {
            updateAiBrain(c, dt)
            mx = c.aiMoveX
            mz = c.aiMoveZ
        }

        // Handle dash movement override
        if (c.dashActiveTimer > 0f) {
            c.dashActiveTimer = (c.dashActiveTimer - dt).coerceAtLeast(0f)
            val dashSpd = c.type.dashDistance / 0.20f
            c.vx = c.dashDirX * dashSpd
            c.vz = c.dashDirZ * dashSpd
            if (Random.nextFloat() < 0.7f) {
                val p = c.type.rgbSecondary
                particles.add(
                    Particle(c.x, 0.55f, c.z, -c.dashDirX * 1.5f, 1.2f, -c.dashDirZ * 1.5f, 0.22f, 0.28f, 0.28f, p[0], p[1], p[2], 1f)
                )
            }
        } else {
            val mag = sqrt(mx * mx + mz * mz)
            if (mag > 1f) { mx /= mag; mz /= mag }
            val speedMult = (if (c.isApex) 1.15f else 1f) *
                (if (c.boostTimer > 0f) 1.48f else 1f) *
                (if (c.inWater && c.type != ChampionType.TIDEFIN) 0.86f else if (c.inWater) 1.16f else 1f)
            val spd = c.type.baseSpeed * speedMult
            c.vx = mx * spd
            c.vz = mz * spd
            if (mag > 0.12f && !(c.isPlayer && isAiming)) {
                c.facingAngle = atan2(mx, mz) * 57.2958f
            }
            if (mag > 0.1f) {
                c.walkCycle += dt * 13f * speedMult
            }
        }

        c.x += c.vx * dt
        c.z += c.vz * dt

        // Keep inside physical island boundary
        val distFromCenter = sqrt(c.x * c.x + c.z * c.z)
        val maxR = arenaRadius - c.radius
        if (distFromCenter > maxR) {
            val nx = c.x / distFromCenter
            val nz = c.z / distFromCenter
            c.x = nx * maxR
            c.z = nz * maxR
        }

        // Collide with solid obstacles
        for (o in obstacles) {
            val dx = c.x - o.x
            val dz = c.z - o.z
            val minDist = c.radius + o.radius
            val d2 = dx * dx + dz * dz
            if (d2 < minDist * minDist && d2 > 1e-5f) {
                val d = sqrt(d2)
                c.x = o.x + (dx / d) * minDist
                c.z = o.z + (dz / d) * minDist
            }
        }

        // Collide gently with living crates
        for (cr in crates) {
            if (!cr.alive) continue
            val dx = c.x - cr.x
            val dz = c.z - cr.z
            val minDist = c.radius + cr.radius
            val d2 = dx * dx + dz * dz
            if (d2 < minDist * minDist && d2 > 1e-5f) {
                val d = sqrt(d2)
                c.x = cr.x + (dx / d) * minDist
                c.z = cr.z + (dz / d) * minDist
            }
        }

        // Bush stealth check
        c.inBush = bushes.any { b ->
            val dx = c.x - b.x; val dz = c.z - b.z
            dx * dx + dz * dz < (b.radius - 0.15f) * (b.radius - 0.15f)
        }
        // Water lagoon check
        c.inWater = (c.x * c.x + c.z * c.z) < (waterRadius * waterRadius)

        // Speed pad trigger
        for (sp in speedPads) {
            val dx = c.x - sp.x; val dz = c.z - sp.z
            if (dx * dx + dz * dz < sp.radius * sp.radius && c.boostTimer < 0.8f) {
                c.boostTimer = 2.6f
                shockwaves.add(Shockwave(sp.x, sp.z, 0.5f, 3.2f, 0.35f, 0.35f, 0.2f, 1f, 0.85f))
                if (c.isPlayer) sound.playDash()
            }
        }

        // Health berry pickup
        for (b in berries) {
            if (!b.active) continue
            val dx = c.x - b.x; val dz = c.z - b.z
            if (dx * dx + dz * dz < (c.radius + 1.05f) * (c.radius + 1.05f) && c.hp < c.maxHp) {
                b.active = false
                b.respawnTimer = 18f
                val healAmt = c.maxHp * 0.34f
                c.hp = (c.hp + healAmt).coerceAtMost(c.maxHp)
                spawnBurst(b.x, 0.6f, b.z, 10, 0.2f, 1f, 0.55f, 4.5f)
                addFloatingText("+${healAmt.toInt()} HP", c.x, 2.3f, c.z, 0xFF2EE68A)
                if (c.isPlayer) sound.playHeal()
            }
        }

        // Rune Goal banking mechanic! (Pokemon Unite twist)
        var insideGoal: RuneGoal? = null
        for (g in runeGoals) {
            val dx = c.x - g.x; val dz = c.z - g.z
            if (dx * dx + dz * dz < g.radius * g.radius) {
                insideGoal = g
                break
            }
        }
        if (insideGoal != null && insideGoal.cooldown <= 0f && c.heldOrbs > 0) {
            insideGoal.occupyingChampId = c.id
            c.bankingGoalId = insideGoal.id
            c.bankingProgress += dt * 0.72f
            if (c.bankingProgress >= 1f) {
                val banked = c.heldOrbs
                c.heldOrbs = 0
                c.orbsBanked += banked
                c.bankingProgress = 0f
                insideGoal.cooldown = 7f
                gainXp(c, banked * 2)
                c.shield = (c.shield + 260f + banked * 35f).coerceAtMost(c.maxHp * 0.55f)
                c.hp = (c.hp + c.maxHp * 0.22f).coerceAtMost(c.maxHp)
                shockwaves.add(Shockwave(insideGoal.x, insideGoal.z, 1f, 7.5f, 0.65f, 0.65f, 1f, 0.85f, 0.2f))
                spawnBurst(insideGoal.x, 1.0f, insideGoal.z, 20, 1f, 0.86f, 0.25f, 7f)
                addFloatingText("BANKED +$banked!", c.x, 2.6f, c.z, 0xFFFFD54F, isLarge = true)
                if (c.isPlayer) sound.playEvolve()
            }
        } else {
            c.bankingGoalId = -1
            c.bankingProgress = (c.bankingProgress - dt * 1.4f).coerceAtLeast(0f)
        }

        // Storm damage outside safe zone
        if (distFromCenter > stormRadius) {
            val dps = if (matchTime > 70f) 115f else 68f
            applyDamage(c, dps * dt, attacker = null, isStorm = true)
        }
    }

    private fun updateAiBrain(bot: ChampionEntity, dt: Float) {
        bot.aiThinkTimer -= dt
        val distCenter = sqrt(bot.x * bot.x + bot.z * bot.z)

        // Priority 1: Always run inward from the storm
        if (distCenter > stormRadius - 4.2f) {
            val inv = 1f / distCenter.coerceAtLeast(0.1f)
            bot.aiMoveX = -bot.x * inv
            bot.aiMoveZ = -bot.z * inv
            return
        }

        // Find nearest visible enemy champion
        var nearestEnemy: ChampionEntity? = null
        var nearestEnemyDist = Float.MAX_VALUE
        for (other in champions) {
            if (!other.alive || other.id == bot.id) continue
            val d = dist(bot.x, bot.z, other.x, other.z)
            if (other.isStealthed && d > 4.6f) continue
            if (d < nearestEnemyDist) {
                nearestEnemyDist = d
                nearestEnemy = other
            }
        }

        // Priority 2: Low HP -> seek berry or flee
        if (bot.hp < bot.maxHp * 0.34f) {
            val berry = berries.filter { it.active }.minByOrNull { dist(bot.x, bot.z, it.x, it.z) }
            if (berry != null) {
                val dx = berry.x - bot.x; val dz = berry.z - bot.z
                val d = sqrt(dx * dx + dz * dz).coerceAtLeast(0.1f)
                bot.aiMoveX = dx / d; bot.aiMoveZ = dz / d
                if (nearestEnemy != null && nearestEnemyDist < 6.5f) triggerDash(bot)
                return
            }
        }

        // Priority 3: Carry >= 3 orbs -> head to an active Rune Goal!
        if (bot.heldOrbs >= 3) {
            val goal = runeGoals.filter { it.cooldown <= 0f }.minByOrNull { dist(bot.x, bot.z, it.x, it.z) }
            if (goal != null) {
                val dx = goal.x - bot.x; val dz = goal.z - bot.z
                val d = sqrt(dx * dx + dz * dz).coerceAtLeast(0.1f)
                if (d > 1.3f) {
                    bot.aiMoveX = dx / d; bot.aiMoveZ = dz / d
                } else {
                    bot.aiMoveX = 0f; bot.aiMoveZ = 0f
                }
                if (nearestEnemy != null && nearestEnemyDist < bot.type.attackRange) {
                    fireAttack(bot, (nearestEnemy.x - bot.x) / nearestEnemyDist, (nearestEnemy.z - bot.z) / nearestEnemyDist)
                }
                return
            }
        }

        // Priority 4: Grab nearby floating energy orb
        val nearOrb = orbs.filter { !it.collected && dist(bot.x, bot.z, it.x, it.z) < 8.5f }
            .minByOrNull { dist(bot.x, bot.z, it.x, it.z) }
        if (nearOrb != null && (nearestEnemy == null || nearestEnemyDist > 7.5f)) {
            val dx = nearOrb.x - bot.x; val dz = nearOrb.z - bot.z
            val d = sqrt(dx * dx + dz * dz).coerceAtLeast(0.1f)
            bot.aiMoveX = dx / d; bot.aiMoveZ = dz / d
            return
        }

        // Priority 5: Engage enemy champion
        if (nearestEnemy != null && nearestEnemyDist < 18f) {
            val dx = nearestEnemy.x - bot.x; val dz = nearestEnemy.z - bot.z
            val d = nearestEnemyDist.coerceAtLeast(0.1f)
            val dirX = dx / d; val dirZ = dz / d
            if (bot.aiThinkTimer <= 0f) {
                bot.aiThinkTimer = 0.8f + Random.nextFloat() * 0.9f
                bot.aiStrafeSign = if (Random.nextBoolean()) 1f else -1f
            }
            val idealRange = bot.type.attackRange * 0.72f
            val radial = when {
                d > idealRange + 1.5f -> 0.85f
                d < idealRange - 2.2f -> -0.65f
                else -> 0f
            }
            val strafeX = -dirZ * bot.aiStrafeSign * 0.75f
            val strafeZ = dirX * bot.aiStrafeSign * 0.75f
            bot.aiMoveX = dirX * radial + strafeX
            bot.aiMoveZ = dirZ * radial + strafeZ

            if (d < bot.type.attackRange * 1.05f && bot.attackTimer <= 0f) {
                val jitter = (Random.nextFloat() - 0.5f) * 0.14f
                fireAttack(bot, dirX + jitter, dirZ - jitter)
            }
            if (d < 6.5f && bot.ultTimer <= 0f) {
                triggerUltimate(bot)
            } else if (d < 9f && bot.dashTimer <= 0f && Random.nextFloat() < 0.01f) {
                triggerDash(bot)
            }
            return
        }

        // Priority 6: Farm nearby crate or wild cub
        val crate = crates.filter { it.alive }.minByOrNull { dist(bot.x, bot.z, it.x, it.z) }
        val mob = wildMobs.filter { it.alive && it.kind != WildMobKind.ALPHA_TITAN }
            .minByOrNull { dist(bot.x, bot.z, it.x, it.z) }
        val tx = crate?.x ?: mob?.x ?: 0f
        val tz = crate?.z ?: mob?.z ?: 0f
        val dx = tx - bot.x; val dz = tz - bot.z
        val d = sqrt(dx * dx + dz * dz).coerceAtLeast(0.1f)
        if (d > 4.5f) {
            bot.aiMoveX = dx / d; bot.aiMoveZ = dz / d
        } else {
            bot.aiMoveX = 0f; bot.aiMoveZ = 0f
        }
        if ((crate != null || mob != null) && d < bot.type.attackRange * 0.9f && bot.attackTimer <= 0f) {
            fireAttack(bot, dx / d, dz / d)
        }
    }

    private fun updateWildMob(m: WildMob, dt: Float) {
        m.animTime += dt
        m.hurtFlash = (m.hurtFlash - dt * 5f).coerceAtLeast(0f)
        m.attackCooldown = (m.attackCooldown - dt).coerceAtLeast(0f)

        val target = champions.firstOrNull { it.id == m.targetChampionId && it.alive && !it.isStealthed }
            ?: champions.filter { it.alive && !it.isStealthed && dist(m.x, m.z, it.x, it.z) < (if (m.kind == WildMobKind.ALPHA_TITAN) 12f else 6.5f) }
                .minByOrNull { dist(m.x, m.z, it.x, it.z) }

        if (target != null) {
            val dx = target.x - m.x; val dz = target.z - m.z
            val d = sqrt(dx * dx + dz * dz).coerceAtLeast(0.1f)
            m.facingAngle = atan2(dx, dz) * 57.2958f
            val stopDist = if (m.kind == WildMobKind.ALPHA_TITAN) 6.5f else 2.2f
            if (d > stopDist) {
                val spd = if (m.kind == WildMobKind.ALPHA_TITAN) 3.4f else 2.8f
                m.x += (dx / d) * spd * dt
                m.z += (dz / d) * spd * dt
            }
            if (m.attackCooldown <= 0f) {
                m.attackCooldown = if (m.kind == WildMobKind.ALPHA_TITAN) 1.45f else 1.85f
                if (m.kind == WildMobKind.ALPHA_TITAN) {
                    // Radial boss plasma volley!
                    for (k in 0 until 6) {
                        val ang = atan2(dz, dx) + ((k - 2.5f) * 0.24f)
                        projectiles.add(
                            Projectile(
                                id = nextId++, ownerId = -m.id, type = null,
                                x = m.x, z = m.z, dirX = cos(ang), dirZ = sin(ang),
                                speed = 13.5f, damage = 130f, maxDist = 14f, radius = 0.55f,
                                r = 1f, g = 0.28f, b = 0.88f, isUlt = true, isFromMob = true
                            )
                        )
                    }
                    shockwaves.add(Shockwave(m.x, m.z, 0.8f, 4.5f, 0.45f, 0.45f, 1f, 0.28f, 0.85f))
                } else {
                    projectiles.add(
                        Projectile(
                            id = nextId++, ownerId = -m.id, type = null,
                            x = m.x, z = m.z, dirX = dx / d, dirZ = dz / d,
                            speed = 11f, damage = 65f, maxDist = 7.5f, radius = 0.36f,
                            r = 0.55f, g = 1f, b = 0.35f, isFromMob = true
                        )
                    )
                }
            }
        } else {
            // Return gently toward home camp
            val hx = m.homeX - m.x; val hz = m.homeZ - m.z
            val hd = sqrt(hx * hx + hz * hz)
            if (hd > 1.2f) {
                m.x += (hx / hd) * 2.0f * dt
                m.z += (hz / hd) * 2.0f * dt
                m.facingAngle = atan2(hx, hz) * 57.2958f
            }
        }
    }

    private fun findAutoAimDir(c: ChampionEntity): Pair<Float, Float> {
        // Prioritize nearest visible enemy, then wild mob, then crate
        val range = c.type.attackRange + 2.5f
        val enemy = champions.filter { it.alive && it.id != c.id && !it.isStealthed && dist(c.x, c.z, it.x, it.z) <= range }
            .minByOrNull { dist(c.x, c.z, it.x, it.z) }
        if (enemy != null) {
            val dx = enemy.x - c.x; val dz = enemy.z - c.z
            val d = sqrt(dx * dx + dz * dz).coerceAtLeast(0.01f)
            return dx / d to dz / d
        }
        val mob = wildMobs.filter { it.alive && dist(c.x, c.z, it.x, it.z) <= range }
            .minByOrNull { dist(c.x, c.z, it.x, it.z) }
        if (mob != null) {
            val dx = mob.x - c.x; val dz = mob.z - c.z
            val d = sqrt(dx * dx + dz * dz).coerceAtLeast(0.01f)
            return dx / d to dz / d
        }
        val crate = crates.filter { it.alive && dist(c.x, c.z, it.x, it.z) <= range }
            .minByOrNull { dist(c.x, c.z, it.x, it.z) }
        if (crate != null) {
            val dx = crate.x - c.x; val dz = crate.z - c.z
            val d = sqrt(dx * dx + dz * dz).coerceAtLeast(0.01f)
            return dx / d to dz / d
        }
        val rad = c.facingAngle * 0.0174533f
        return sin(rad) to cos(rad)
    }

    private fun fireAttack(c: ChampionEntity, dirX: Float, dirZ: Float) {
        if (c.attackTimer > 0f) return
        val lvlMult = 1f + (c.level - 1) * 0.16f
        val count = c.type.projCount + if (c.isApex) 1 else 0
        val spreadRad = c.type.projSpreadDeg * 0.0174533f
        val baseAng = atan2(dirZ, dirX)
        c.facingAngle = atan2(dirX, dirZ) * 57.2958f
        c.attackTimer = c.type.attackCooldown * if (c.isApex) 0.88f else 1f
        c.attackRecoil = 1f
        c.revealedTimer = 1.6f

        val col = c.type.rgbSecondary
        for (i in 0 until count) {
            val frac = if (count == 1) 0f else (i.toFloat() / (count - 1) - 0.5f)
            val ang = baseAng + frac * spreadRad
            val pxDir = cos(ang)
            val pzDir = sin(ang)
            projectiles.add(
                Projectile(
                    id = nextId++,
                    ownerId = c.id,
                    type = c.type,
                    x = c.x + pxDir * (c.radius + 0.35f),
                    z = c.z + pzDir * (c.radius + 0.35f),
                    dirX = pxDir,
                    dirZ = pzDir,
                    speed = c.type.projSpeed,
                    damage = c.type.attackDamage * lvlMult,
                    maxDist = c.type.attackRange + if (c.isApex) 1.5f else 0f,
                    radius = if (c.type == ChampionType.TIDEFIN) 0.48f else 0.34f,
                    r = col[0], g = col[1], b = col[2]
                )
            )
        }
        if (c.isPlayer) {
            val pitch = when (c.type) {
                ChampionType.VOLTFOX -> 1.35f
                ChampionType.PYROFANG -> 0.82f
                ChampionType.TIDEFIN -> 1.05f
                ChampionType.MOSSBACK -> 0.72f
            }
            sound.playShoot(pitch)
        }
    }

    private fun triggerDash(c: ChampionEntity) {
        if (c.dashTimer > 0f) return
        val rad = c.facingAngle * 0.0174533f
        val mx = if (c.isPlayer && (moveInputX * moveInputX + moveInputZ * moveInputZ > 0.05f)) moveInputX else sin(rad)
        val mz = if (c.isPlayer && (moveInputX * moveInputX + moveInputZ * moveInputZ > 0.05f)) moveInputZ else cos(rad)
        val len = sqrt(mx * mx + mz * mz).coerceAtLeast(0.01f)
        c.dashDirX = mx / len
        c.dashDirZ = mz / len
        c.facingAngle = atan2(c.dashDirX, c.dashDirZ) * 57.2958f
        c.dashActiveTimer = 0.20f
        c.dashTimer = c.type.dashCooldown * if (c.isApex) 0.84f else 1f
        if (c.type == ChampionType.MOSSBACK) {
            c.shield = (c.shield + 220f).coerceAtMost(c.maxHp * 0.5f)
        }
        val col = c.type.rgbSecondary
        shockwaves.add(Shockwave(c.x, c.z, 0.5f, 3.0f, 0.32f, 0.32f, col[0], col[1], col[2]))
        if (c.isPlayer) {
            sound.playDash()
            screenShake = maxOf(screenShake, 0.20f)
        }
    }

    private fun triggerUltimate(c: ChampionEntity) {
        if (c.ultTimer > 0f) return
        c.ultTimer = c.type.ultCooldown * if (c.isApex) 0.82f else 1f
        c.revealedTimer = 2.0f
        val col = c.type.rgbSecondary
        val pCol = c.type.rgbPrimary
        val blastRadius = if (c.isApex) 8.4f else 6.8f
        val baseDmg = (if (c.isApex) 360f else 280f) * (1f + (c.level - 1) * 0.14f)

        shockwaves.add(Shockwave(c.x, c.z, 0.8f, blastRadius, 0.55f, 0.55f, col[0], col[1], col[2]))
        shockwaves.add(Shockwave(c.x, c.z, 0.4f, blastRadius * 0.72f, 0.42f, 0.42f, pCol[0], pCol[1], pCol[2], 0.55f))
        spawnBurst(c.x, 1.0f, c.z, 26, col[0], col[1], col[2], 10f)

        // Champion-unique ultimate effects!
        when (c.type) {
            ChampionType.VOLTFOX -> {
                // Radial 10-bolt Thunder Nova + speed surge
                c.boostTimer = 2.8f
                for (i in 0 until 10) {
                    val ang = (2.0 * PI * i / 10.0).toFloat()
                    projectiles.add(
                        Projectile(nextId++, c.id, c.type, c.x, c.z, cos(ang), sin(ang), 22f, baseDmg * 0.65f, 11.5f, 0.42f, col[0], col[1], col[2], isUlt = true)
                    )
                }
            }
            ChampionType.PYROFANG -> {
                // Devastating close-range Inferno Ring + heavy fireballs
                for (i in 0 until 8) {
                    val ang = (2.0 * PI * i / 8.0).toFloat()
                    projectiles.add(
                        Projectile(nextId++, c.id, c.type, c.x, c.z, cos(ang), sin(ang), 17f, baseDmg * 0.78f, 9.5f, 0.56f, 1f, 0.48f, 0.08f, isUlt = true)
                    )
                }
            }
            ChampionType.TIDEFIN -> {
                // Massive healing shield + knockback tidal wave
                c.shield = (c.shield + 280f).coerceAtMost(c.maxHp * 0.6f)
                for (i in 0 until 12) {
                    val ang = (2.0 * PI * i / 12.0).toFloat()
                    projectiles.add(
                        Projectile(nextId++, c.id, c.type, c.x, c.z, cos(ang), sin(ang), 18f, baseDmg * 0.58f, 12.5f, 0.48f, 0.1f, 0.9f, 1f, isUlt = true)
                    )
                }
            }
            ChampionType.MOSSBACK -> {
                // Bloom Quake: massive self-heal + thick shield + shockwave slam
                val heal = c.maxHp * 0.38f
                c.hp = (c.hp + heal).coerceAtMost(c.maxHp)
                c.shield = (c.shield + 320f).coerceAtMost(c.maxHp * 0.6f)
                addFloatingText("+${heal.toInt()} HP", c.x, 2.8f, c.z, 0xFF2EE68A, isLarge = true)
            }
        }

        // Instant AoE damage & knockback around champion
        for (other in champions) {
            if (!other.alive || other.id == c.id) continue
            val d = dist(c.x, c.z, other.x, other.z)
            if (d <= blastRadius) {
                applyDamage(other, baseDmg * 0.8f, c)
                if (d > 0.1f) {
                    other.x += ((other.x - c.x) / d) * 2.1f
                    other.z += ((other.z - c.z) / d) * 2.1f
                }
            }
        }
        for (m in wildMobs) {
            if (!m.alive) continue
            if (dist(c.x, c.z, m.x, m.z) <= blastRadius) {
                damageMob(m, baseDmg, c)
            }
        }
        for (cr in crates) {
            if (!cr.alive) continue
            if (dist(c.x, c.z, cr.x, cr.z) <= blastRadius) {
                damageCrate(cr, baseDmg, c)
            }
        }

        if (c.isPlayer || (champions.firstOrNull { it.isPlayer }?.let { dist(c.x, c.z, it.x, it.z) < 16f } == true)) {
            sound.playUltimate()
            screenShake = maxOf(screenShake, if (c.isPlayer) 0.58f else 0.25f)
        }
    }

    private fun updateOrbs(dt: Float) {
        val iter = orbs.iterator()
        while (iter.hasNext()) {
            val o = iter.next()
            o.age += dt
            if (o.y > 0.55f || o.vy != 0f) {
                o.vy -= 18f * dt
                o.y += o.vy * dt
                if (o.y < 0.55f) {
                    o.y = 0.55f
                    o.vy = if (kotlin.math.abs(o.vy) > 2f) -o.vy * 0.35f else 0f
                }
            }
            for (c in champions) {
                if (!c.alive) continue
                val d = dist(c.x, c.z, o.x, o.z)
                // Magnetic pull when close!
                if (d < 3.4f && d > 0.05f) {
                    o.x += ((c.x - o.x) / d) * 11f * dt
                    o.z += ((c.z - o.z) / d) * 11f * dt
                }
                if (d < c.radius + 0.72f) {
                    o.collected = true
                    c.heldOrbs += o.value
                    gainXp(c, o.value)
                    c.hp = (c.hp + 45f * o.value).coerceAtMost(c.maxHp)
                    spawnBurst(o.x, o.y, o.z, 6, 1f, 0.88f, 0.2f, 4f)
                    if (c.isPlayer) sound.playOrbCollect(c.heldOrbs)
                    iter.remove()
                    break
                }
            }
        }
    }

    private fun gainXp(c: ChampionEntity, amount: Int) {
        c.xp += amount
        val prevLevel = c.level
        val newLevel = when {
            c.xp >= 12 -> 4 // APEX EVOLUTION!
            c.xp >= 7 -> 3
            c.xp >= 3 -> 2
            else -> 1
        }
        if (newLevel > prevLevel) {
            c.level = newLevel
            val hpGain = if (newLevel == 4) 360f else 180f
            c.maxHp += hpGain
            c.hp = (c.hp + hpGain * 1.1f).coerceAtMost(c.maxHp)
            c.evolveFlash = 1f
            shockwaves.add(Shockwave(c.x, c.z, 0.6f, if (newLevel == 4) 6.5f else 4.2f, 0.6f, 0.6f, 1f, 0.86f, 0.16f))
            skyBeams.add(SkyBeam(c.x, c.z, if (newLevel == 4) 1.5f else 0.9f, if (newLevel == 4) 1.5f else 0.9f, if (newLevel == 4) 1.8f else 1.1f, 22f, 1f, 0.86f, 0.22f))
            spawnBurst(c.x, 1.2f, c.z, if (newLevel == 4) 28 else 14, 1f, 0.88f, 0.25f, 8f)
            val label = if (newLevel == 4) "APEX EVOLVE!" else "LV $newLevel!"
            addFloatingText(label, c.x, 2.7f, c.z, 0xFFFFD54F, isLarge = true)
            if (c.isPlayer) {
                if (newLevel == 4) evolveBannerTimer = 2.6f
                sound.playEvolve()
                screenShake = maxOf(screenShake, 0.35f)
            }
        }
    }

    private fun updateProjectiles(dt: Float) {
        val iter = projectiles.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            val step = p.speed * dt
            p.x += p.dirX * step
            p.z += p.dirZ * step
            p.traveled += step
            // Crisp glowing projectile motion trail beads
            if (Random.nextFloat() < 0.45f && particles.size < 180) {
                particles.add(Particle(p.x, 0.95f, p.z, 0f, 0.2f, 0f, p.radius * 0.65f, 0.16f, 0.16f, p.r, p.g, p.b, 0f))
            }

            var hit = p.traveled >= p.maxDist || sqrt(p.x * p.x + p.z * p.z) > arenaRadius

            // Obstacles block projectiles
            if (!hit) {
                for (o in obstacles) {
                    val dx = p.x - o.x; val dz = p.z - o.z
                    if (dx * dx + dz * dz < (o.radius + p.radius) * (o.radius + p.radius)) {
                        spawnBurst(p.x, 0.9f, p.z, 5, p.r, p.g, p.b, 4.5f)
                        hit = true
                        break
                    }
                }
            }

            // Crates
            if (!hit && !p.isFromMob) {
                for (cr in crates) {
                    if (!cr.alive) continue
                    val dx = p.x - cr.x; val dz = p.z - cr.z
                    if (dx * dx + dz * dz < (cr.radius + p.radius) * (cr.radius + p.radius)) {
                        val owner = champions.firstOrNull { it.id == p.ownerId }
                        damageCrate(cr, p.damage, owner)
                        hit = true
                        break
                    }
                }
            }

            // Wild mobs
            if (!hit && !p.isFromMob) {
                for (m in wildMobs) {
                    if (!m.alive) continue
                    val dx = p.x - m.x; val dz = p.z - m.z
                    if (dx * dx + dz * dz < (m.radius + p.radius) * (m.radius + p.radius)) {
                        val owner = champions.firstOrNull { it.id == p.ownerId }
                        damageMob(m, p.damage, owner)
                        hit = true
                        break
                    }
                }
            }

            // Champions
            if (!hit) {
                for (c in champions) {
                    if (!c.alive || c.id == p.ownerId) continue
                    val dx = p.x - c.x; val dz = p.z - c.z
                    if (dx * dx + dz * dz < (c.radius + p.radius) * (c.radius + p.radius)) {
                        val owner = champions.firstOrNull { it.id == p.ownerId }
                        applyDamage(c, p.damage, owner)
                        spawnBurst(p.x, 0.9f, p.z, 7, p.r, p.g, p.b, 5.5f)
                        hit = true
                        break
                    }
                }
            }

            if (hit) iter.remove()
        }
    }

    private fun damageCrate(cr: Crate, amount: Float, attacker: ChampionEntity?) {
        cr.hp -= amount
        cr.hurtFlash = 1f
        spawnBurst(cr.x, 0.8f, cr.z, 6, 0.95f, 0.72f, 0.25f, 4.5f)
        if (cr.hp <= 0f) {
            cr.alive = false
            dropOrbs(cr.x, cr.z, count = 2, golden = false)
            spawnBurst(cr.x, 0.9f, cr.z, 14, 1f, 0.82f, 0.22f, 7f)
            shockwaves.add(Shockwave(cr.x, cr.z, 0.4f, 2.8f, 0.35f, 0.35f, 1f, 0.84f, 0.2f))
            if (attacker?.isPlayer == true) sound.playCrateBreak()
        } else if (attacker?.isPlayer == true) {
            sound.playHit(false)
        }
    }

    private fun damageMob(m: WildMob, amount: Float, attacker: ChampionEntity?) {
        m.hp -= amount
        m.hurtFlash = 1f
        if (attacker != null) m.targetChampionId = attacker.id
        spawnBurst(m.x, 0.9f, m.z, 6, 0.9f, 0.9f, 0.4f, 5f)
        if (attacker?.isPlayer == true) {
            addFloatingText("-${amount.toInt()}", m.x, 2.1f, m.z, 0xFFFFEA70)
            sound.playHit(m.kind == WildMobKind.ALPHA_TITAN)
        }
        if (m.hp <= 0f) {
            m.alive = false
            val isBoss = m.kind == WildMobKind.ALPHA_TITAN
            dropOrbs(m.x, m.z, count = m.orbDrop, golden = isBoss)
            shockwaves.add(Shockwave(m.x, m.z, 0.6f, if (isBoss) 8.5f else 3.5f, 0.6f, 0.6f, 1f, 0.35f, 0.9f))
            spawnBurst(m.x, 1.2f, m.z, if (isBoss) 28 else 14, 1f, 0.45f, 0.9f, 8.5f)
            if (isBoss && attacker != null) {
                attacker.shield = attacker.maxHp * 0.6f
                attacker.hp = attacker.maxHp
                addFloatingText("TITAN SLAIN!", m.x, 3.0f, m.z, 0xFFFFD54F, isLarge = true)
                killFeed.add(0, KillFeedEntry(nextId++, attacker.name, "ALPHA TITAN", attacker.isPlayer, 4.5f))
                if (attacker.isPlayer) {
                    sound.playEvolve()
                    screenShake = maxOf(screenShake, 0.65f)
                }
            }
        }
    }

    private fun applyDamage(target: ChampionEntity, amount: Float, attacker: ChampionEntity?, isStorm: Boolean = false) {
        if (!target.alive) return
        var rem = amount
        if (!isStorm && target.shield > 0f) {
            val absorbed = minOf(target.shield, rem)
            target.shield -= absorbed
            rem -= absorbed
        }
        target.hp -= rem
        if (!isStorm) {
            target.hurtFlash = 1f
            target.revealedTimer = 1.4f
            if (attacker != null) attacker.damageDealt += amount
            if (attacker?.isPlayer == true || target.isPlayer) {
                val color = if (target.isPlayer) 0xFFFF5252 else 0xFFFFFFFF
                addFloatingText("-${amount.toInt()}", target.x, 2.3f, target.z, color, isLarge = amount > 200f)
                sound.playHit(amount > 160f)
                if (target.isPlayer) screenShake = maxOf(screenShake, 0.16f)
            }
        }

        if (target.hp <= 0f) {
            target.hp = 0f
            target.alive = false
            val dropCount = (2 + target.heldOrbs / 2).coerceAtMost(7)
            dropOrbs(target.x, target.z, count = dropCount, golden = true)
            val col = target.type.rgbPrimary
            spawnBurst(target.x, 1.0f, target.z, 26, col[0], col[1], col[2], 9.5f)
            shockwaves.add(Shockwave(target.x, target.z, 0.6f, 5.2f, 0.55f, 0.55f, col[0], col[1], col[2]))
            val killerName = attacker?.name ?: "STORM"
            if (attacker != null) {
                attacker.kos += 1
                attacker.hp = (attacker.hp + attacker.maxHp * 0.25f).coerceAtMost(attacker.maxHp)
                gainXp(attacker, 3)
                if (attacker.isPlayer) {
                    comboCount += 1
                    comboResetTimer = 7.5f
                    if (comboCount >= 2) {
                        comboBannerText = when (comboCount) {
                            2 -> "DOUBLE KO!"
                            3 -> "TRIPLE KO!"
                            else -> "UNSTOPPABLE x$comboCount!"
                        }
                        comboBannerTimer = 2.4f
                    }
                    sound.playKo()
                    screenShake = maxOf(screenShake, 0.48f)
                    skyBeams.add(SkyBeam(target.x, target.z, 0.85f, 0.85f, 1.2f, 18f, col[0], col[1], col[2]))
                    addFloatingText("KO! +3 XP", target.x, 2.9f, target.z, 0xFFFFD54F, isLarge = true)
                }
            }
            killFeed.add(0, KillFeedEntry(nextId++, killerName, target.name, attacker?.isPlayer == true || target.isPlayer, 4.2f))
            if (killFeed.size > 3) killFeed.removeAt(killFeed.lastIndex)
        }
    }

    private fun dropOrbs(x: Float, z: Float, count: Int, golden: Boolean) {
        for (i in 0 until count) {
            val ang = (2.0 * PI * i / count).toFloat() + Random.nextFloat() * 0.5f
            val r = 0.9f + Random.nextFloat() * 1.4f
            orbs.add(
                EnergyOrb(
                    id = nextId++,
                    x = x + cos(ang) * r,
                    z = z + sin(ang) * r,
                    y = 1.2f,
                    vy = 4.2f + Random.nextFloat() * 2.5f,
                    value = if (golden) 2 else 1,
                    isGolden = golden
                )
            )
        }
    }

    private fun spawnBurst(x: Float, y: Float, z: Float, count: Int, r: Float, g: Float, b: Float, speed: Float) {
        for (i in 0 until count) {
            val ang = Random.nextFloat() * (2f * PI.toFloat())
            val spd = speed * (0.35f + Random.nextFloat() * 0.75f)
            particles.add(
                Particle(
                    x = x, y = y, z = z,
                    vx = cos(ang) * spd,
                    vy = 2.5f + Random.nextFloat() * speed * 0.7f,
                    vz = sin(ang) * spd,
                    size = 0.16f + Random.nextFloat() * 0.22f,
                    life = 0.38f + Random.nextFloat() * 0.32f,
                    maxLife = 0.70f,
                    r = r, g = g, b = b
                )
            )
        }
    }

    private fun updateParticles(dt: Float) {
        val iter = particles.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.life -= dt
            if (p.life <= 0f) { iter.remove(); continue }
            p.vy -= p.gravity * dt
            p.x += p.vx * dt
            p.y = (p.y + p.vy * dt).coerceAtLeast(0.08f)
            p.z += p.vz * dt
        }
    }

    private fun updateShockwaves(dt: Float) {
        val iter = shockwaves.iterator()
        while (iter.hasNext()) {
            val sw = iter.next()
            sw.life -= dt
            if (sw.life <= 0f) { iter.remove(); continue }
            val prog = 1f - (sw.life / sw.maxLife)
            sw.radius = sw.maxRadius * (0.15f + 0.85f * prog)
        }
    }

    private fun updateSkyBeams(dt: Float) {
        val iter = skyBeams.iterator()
        while (iter.hasNext()) {
            val sb = iter.next()
            sb.life -= dt
            if (sb.life <= 0f) iter.remove()
        }
    }

    private fun addFloatingText(text: String, x: Float, y: Float, z: Float, argb: Long, isLarge: Boolean = false) {
        floatingTexts.add(FloatingText(nextId++, text, x, y, z, if (isLarge) 1.15f else 0.78f, if (isLarge) 1.15f else 0.78f, argb, isLarge))
        if (floatingTexts.size > 24) floatingTexts.removeAt(0)
    }

    private fun updateFloatingTexts(dt: Float) {
        val iter = floatingTexts.iterator()
        while (iter.hasNext()) {
            val ft = iter.next()
            ft.life -= dt
            ft.y += dt * 1.9f
            if (ft.life <= 0f) iter.remove()
        }
    }

    private fun updateKillFeed(dt: Float) {
        val iter = killFeed.iterator()
        while (iter.hasNext()) {
            val kf = iter.next()
            val next = kf.copy(remainingLife = kf.remainingLife - dt)
            if (next.remainingLife <= 0f) {
                iter.remove()
            } else {
                val idx = killFeed.indexOf(kf)
                if (idx >= 0) killFeed[idx] = next
            }
        }
    }

    private fun isClearForSpawn(x: Float, z: Float, minGap: Float): Boolean {
        if (x * x + z * z < (waterRadius + 2.5f) * (waterRadius + 2.5f)) return false
        for (o in obstacles) {
            if (dist(x, z, o.x, o.z) < o.radius + minGap) return false
        }
        for (g in runeGoals) {
            if (dist(x, z, g.x, g.z) < g.radius + minGap) return false
        }
        return true
    }

    private fun dist(x1: Float, z1: Float, x2: Float, z2: Float): Float {
        val dx = x2 - x1; val dz = z2 - z1
        return sqrt(dx * dx + dz * dz)
    }

    fun buildHudSnapshot(vpMatrix: FloatArray, width: Int, height: Int): HudSnapshot {
        synchronized(lock) {
            val player = champions.firstOrNull { it.isPlayer }
            val aliveCount = champions.count { it.alive }
            val bars = ArrayList<ProjectedBar>(16)
            val texts = ArrayList<ProjectedText>(16)
            val dots = ArrayList<MinimapDot>(24)

            if (width > 0 && height > 0) {
                for (c in champions) {
                    if (!c.alive) continue
                    val hiddenFromPlayer = !c.isPlayer && c.isStealthed &&
                        (player == null || dist(player.x, player.z, c.x, c.z) > 6.5f)
                    if (hiddenFromPlayer) continue

                    val pt = project(vpMatrix, c.x, 2.35f * c.scale, c.z, width, height)
                    if (pt != null) {
                        bars.add(
                            ProjectedBar(
                                id = c.id,
                                screenX = pt.first,
                                screenY = pt.second,
                                hpFraction = (c.hp / c.maxHp).coerceIn(0f, 1f),
                                shieldFraction = (c.shield / c.maxHp).coerceIn(0f, 1f),
                                level = c.level,
                                heldOrbs = c.heldOrbs,
                                label = c.name,
                                isPlayer = c.isPlayer,
                                isMob = false,
                                isBoss = false,
                                isApex = c.isApex
                            )
                        )
                    }
                    dots.add(
                        MinimapDot(
                            normX = (c.x / arenaRadius).coerceIn(-1f, 1f),
                            normZ = (c.z / arenaRadius).coerceIn(-1f, 1f),
                            kind = if (c.isPlayer) MinimapDotKind.PLAYER else MinimapDotKind.ENEMY
                        )
                    )
                }

                for (m in wildMobs) {
                    if (!m.alive) continue
                    val isBoss = m.kind == WildMobKind.ALPHA_TITAN
                    val pt = project(vpMatrix, m.x, if (isBoss) 3.9f else 1.75f, m.z, width, height)
                    if (pt != null) {
                        bars.add(
                            ProjectedBar(
                                id = m.id,
                                screenX = pt.first,
                                screenY = pt.second,
                                hpFraction = (m.hp / m.maxHp).coerceIn(0f, 1f),
                                shieldFraction = 0f,
                                level = if (isBoss) 9 else 1,
                                heldOrbs = 0,
                                label = if (isBoss) "ALPHA TITAN" else "",
                                isPlayer = false,
                                isMob = true,
                                isBoss = isBoss,
                                isApex = false
                            )
                        )
                    }
                    if (isBoss) {
                        dots.add(
                            MinimapDot(
                                normX = (m.x / arenaRadius).coerceIn(-1f, 1f),
                                normZ = (m.z / arenaRadius).coerceIn(-1f, 1f),
                                kind = MinimapDotKind.BOSS
                            )
                        )
                    }
                }

                for (g in runeGoals) {
                    dots.add(MinimapDot(g.x / arenaRadius, g.z / arenaRadius, MinimapDotKind.GOAL))
                }
                for (b in berries) {
                    if (b.active) dots.add(MinimapDot(b.x / arenaRadius, b.z / arenaRadius, MinimapDotKind.BERRY))
                }

                for (ft in floatingTexts) {
                    val pt = project(vpMatrix, ft.x, ft.y, ft.z, width, height)
                    if (pt != null) {
                        texts.add(
                            ProjectedText(
                                id = ft.id,
                                text = ft.text,
                                screenX = pt.first,
                                screenY = pt.second,
                                alpha = (ft.life / ft.maxLife).coerceIn(0f, 1f),
                                argb = ft.argb,
                                isLarge = ft.isLarge
                            )
                        )
                    }
                }
            }

            val xpProg = if (player == null) 0f else when (player.level) {
                1 -> (player.xp / 3f).coerceIn(0f, 1f)
                2 -> ((player.xp - 3f) / 4f).coerceIn(0f, 1f)
                3 -> ((player.xp - 7f) / 5f).coerceIn(0f, 1f)
                else -> 1f
            }

            val pDist = if (player != null) sqrt(player.x * player.x + player.z * player.z) else 0f
            val stormPhase = when {
                matchTime < 25f -> "PHASE 1"
                matchTime < 60f -> "PHASE 2"
                else -> "FINAL ZONE"
            }

            return HudSnapshot(
                aliveCount = aliveCount,
                totalCount = champions.size.coerceAtLeast(10),
                playerHp = player?.hp ?: 0f,
                playerMaxHp = player?.maxHp ?: 1000f,
                playerShield = player?.shield ?: 0f,
                playerLevel = player?.level ?: 1,
                playerXpProgress = xpProg,
                playerHeldOrbs = player?.heldOrbs ?: 0,
                playerBankedOrbs = player?.orbsBanked ?: 0,
                playerKos = player?.kos ?: 0,
                comboCount = comboCount,
                comboBannerText = comboBannerText,
                comboBannerTimer = comboBannerTimer,
                dashCooldownFraction = if (player != null && player.type.dashCooldown > 0f) (player.dashTimer / player.type.dashCooldown).coerceIn(0f, 1f) else 0f,
                ultCooldownFraction = if (player != null && player.type.ultCooldown > 0f) (player.ultTimer / player.type.ultCooldown).coerceIn(0f, 1f) else 0f,
                playerInBush = player?.inBush == true,
                playerStealthed = player?.isStealthed == true,
                playerInStorm = pDist > stormRadius,
                playerIsApex = player?.isApex == true,
                bankingProgress = player?.bankingProgress ?: 0f,
                stormRadiusNorm = (stormRadius / arenaRadius).coerceIn(0.15f, 1f),
                stormWarning = pDist > stormRadius - 3.5f,
                bossAlertTimer = bossAlertTimer,
                evolveBannerTimer = evolveBannerTimer,
                matchTimeSeconds = matchTime.toInt(),
                stormPhaseLabel = stormPhase,
                bars = bars,
                floatingTexts = texts,
                minimapDots = dots,
                killFeed = killFeed.toList(),
                isAiming = isAiming
            )
        }
    }

    private fun project(vp: FloatArray, x: Float, y: Float, z: Float, w: Int, h: Int): Pair<Float, Float>? {
        tmpVec[0] = x; tmpVec[1] = y; tmpVec[2] = z; tmpVec[3] = 1f
        Matrix.multiplyMV(tmpOut, 0, vp, 0, tmpVec, 0)
        val cw = tmpOut[3]
        if (cw <= 0.1f) return null
        val ndcX = tmpOut[0] / cw
        val ndcY = tmpOut[1] / cw
        if (ndcX < -1.15f || ndcX > 1.15f || ndcY < -1.15f || ndcY > 1.15f) return null
        val sx = (ndcX * 0.5f + 0.5f) * w
        val sy = (1f - (ndcY * 0.5f + 0.5f)) * h
        return sx to sy
    }
}
