package com.example.game.engine

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.data.GamePhase
import com.example.game.model.HudSnapshot
import com.example.game.model.ObstacleKind
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * High-fidelity OpenGL ES 2.0 3D renderer featuring:
 * - Procedural high-res textures (grass, wildflowers, flagstone, water caustics, crates, rune pillars, hex storm)
 * - Atmospheric golden-teal horizon fog blending the floating sky island into drifting clouds
 * - True additive bloom halos (orbs, projectiles, goals, speed pads, berries, sky beams)
 * - Rotating target lock-on reticle & cinematic interactive sanctuary lobby pedestal
 */
class ArenaGLRenderer(
    private val sim: GameSimulation,
    private val onHudSnapshot: (HudSnapshot) -> Unit
) : GLSurfaceView.Renderer {

    private lateinit var litShader: LitShaderProgram
    private lateinit var unlitShader: UnlitShaderProgram
    private lateinit var rigRenderer: CreatureRigRenderer
    private val textures = TextureManager()

    private lateinit var sphere: MeshData
    private lateinit var cube: MeshData
    private lateinit var cylinder: MeshData
    private lateinit var openCylinder: MeshData
    private lateinit var cone: MeshData
    private lateinit var disc: MeshData
    private lateinit var quadXZ: MeshData
    private lateinit var ring: MeshData
    private lateinit var torus: MeshData
    private lateinit var crystal: MeshData

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var surfaceW = 1
    private var surfaceH = 1
    private var lastTimeNs = System.nanoTime()
    private var hudEmitAccum = 0f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDisable(GLES20.GL_CULL_FACE)

        textures.init()
        litShader = LitShaderProgram()
        unlitShader = UnlitShaderProgram()

        sphere = MeshBuilder.createSphere(14, 20)
        cube = MeshBuilder.createCube()
        cylinder = MeshBuilder.createCylinder(20)
        openCylinder = MeshBuilder.createOpenCylinder(56)
        cone = MeshBuilder.createCone(16)
        disc = MeshBuilder.createDisc(40)
        quadXZ = MeshBuilder.createQuadXZ()
        ring = MeshBuilder.createRing(0.80f, 1.0f, 40)
        torus = MeshBuilder.createTorus(0.5f, 0.13f, 24, 10)
        crystal = MeshBuilder.createCrystal()

        rigRenderer = CreatureRigRenderer(litShader, sphere, cube, cone, cylinder, crystal, torus)
        lastTimeNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceW = width.coerceAtLeast(1)
        surfaceH = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, surfaceW, surfaceH)
        val aspect = surfaceW.toFloat() / surfaceH.toFloat()
        val fov = if (aspect < 0.8f) 56f else 48f
        Matrix.perspectiveM(projMatrix, 0, fov, aspect, 0.5f, 210f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastTimeNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastTimeNs = now

        sim.step(dt)

        if (sim.phase == GamePhase.LOBBY) {
            renderLobbyShowcase()
        } else {
            renderBattleArena()
            hudEmitAccum += dt
            if (hudEmitAccum >= 0.032f) {
                hudEmitAccum = 0f
                onHudSnapshot(sim.buildHudSnapshot(vpMatrix, surfaceW, surfaceH))
            }
        }
    }

    private fun renderLobbyShowcase() {
        // Rich twilight-sapphire sanctuary sky backdrop
        GLES20.glClearColor(0.05f, 0.11f, 0.24f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        val t = sim.worldTime
        val aspect = surfaceW.toFloat() / surfaceH.toFloat()
        val camDist = if (aspect < 0.8f) 8.6f else 6.9f
        val camX = sin(t * 0.22f) * 0.9f
        val camY = (if (aspect < 0.8f) 3.45f else 2.85f) + sin(t * 0.4f) * 0.18f
        val lookY = if (aspect < 0.8f) 1.38f else 1.18f

        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camDist, 0f, lookY, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        val champ = sim.selectedChampion
        val sec = champ.rgbSecondary
        val pri = champ.rgbPrimary

        // Interactive leap-spin flourish animation!
        val fl = sim.lobbyFlourishTimer
        val flourishProgress = if (fl > 0f) 1f - (fl / 0.72f) else 0f
        val jumpY = if (fl > 0f) sin(flourishProgress * PI.toFloat()) * 1.15f else 0f
        val spinBoost = if (fl > 0f) flourishProgress * 360f else 0f

        litShader.use()
        GLES20.glUniform3f(litShader.uLightDir, 0.55f, 0.88f, 0.72f)
        GLES20.glUniform3f(litShader.uCamPos, camX, camY, camDist)
        GLES20.glUniform3f(litShader.uFogColor, 0.07f, 0.15f, 0.30f)
        GLES20.glUniform1f(litShader.uFogStart, 14f)
        GLES20.glUniform1f(litShader.uFogEnd, 42f)
        GLES20.glUniform3f(litShader.uRimColor, sec[0], sec[1], sec[2])
        GLES20.glUniform1f(litShader.uRimStrength, 0.88f)
        GLES20.glUniform3f(litShader.uEmissive, 0f, 0f, 0f)
        GLES20.glUniform1f(litShader.uAlpha, 1f)

        // Textured stone sanctuary island pedestal
        litShader.bindTexture(textures.pillarTex, 1f, 1f)
        drawLit(cylinder, 0f, -0.55f, 0f, 6.4f, 1.0f, 6.4f, 0.55f, 0.65f, 0.85f)
        litShader.bindTexture(textures.stonePathTex, 2f, 2f)
        drawLit(cylinder, 0f, 0.04f, 0f, 4.1f, 0.22f, 4.1f, 0.82f, 0.88f, 1.0f)
        litShader.unbindTexture()

        // Shimmering water moat around hero pedestal
        litShader.bindTexture(textures.waterTex, 3f, 3f, t * 0.05f, -t * 0.04f)
        GLES20.glUniform3f(litShader.uEmissive, sec[0] * 0.14f, sec[1] * 0.20f, sec[2] * 0.26f)
        drawLit(disc, 0f, -0.02f, 0f, 3.05f, 1f, 3.05f, 0.9f, 0.95f, 1f)
        litShader.unbindTexture()
        GLES20.glUniform3f(litShader.uEmissive, 0f, 0f, 0f)

        // Flanking carved ancient sanctuary pillars
        litShader.bindTexture(textures.pillarTex, 1f, 1.6f)
        for (side in floatArrayOf(-1f, 1f)) {
            drawLit(cylinder, side * 3.4f, 1.9f, -2.9f, 0.95f, 4.4f, 0.95f, 0.72f, 0.78f, 0.92f)
            drawLit(cube, side * 3.4f, 4.15f, -2.9f, 1.25f, 0.36f, 1.25f, 0.85f, 0.88f, 0.96f)
        }
        litShader.unbindTexture()

        // Rotating floating rune halo behind the hero!
        GLES20.glUniform3f(litShader.uEmissive, pri[0] * 0.45f, pri[1] * 0.42f, pri[2] * 0.35f)
        drawLit(torus, 0f, 1.65f, -1.9f, 3.4f, 3.4f, 3.4f, pri[0], pri[1], pri[2], rotX = 90f, rotZ = t * 28f)
        GLES20.glUniform3f(litShader.uEmissive, sec[0] * 0.45f, sec[1] * 0.45f, sec[2] * 0.45f)
        drawLit(torus, 0f, 1.65f, -1.9f, 4.3f, 4.3f, 4.3f, sec[0], sec[1], sec[2], rotX = 90f, rotZ = -t * 18f)

        // Orbiting crystal shards
        for (i in 0 until 6) {
            val ang = t * 0.55f + i * (PI.toFloat() * 2f / 6f)
            val cx = cos(ang) * 3.7f
            val cz = sin(ang) * 3.7f
            val cy = 1.05f + sin(t * 2.2f + i) * 0.38f
            drawLit(crystal, cx, cy, cz, 0.36f, 0.78f, 0.36f, sec[0], sec[1], sec[2], rotY = t * 80f + i * 35f)
        }
        GLES20.glUniform3f(litShader.uEmissive, 0f, 0f, 0f)

        // Draw hero on glowing center ring
        unlitShader.use()
        val pulse = 1.95f + sin(t * 3.0f) * 0.12f
        drawUnlit(disc, 0f, 0.16f, 0f, 1.05f, 1f, 1.05f, 0.02f, 0.04f, 0.08f, 0.52f)
        drawUnlit(ring, 0f, 0.18f, 0f, pulse, 1f, pulse, sec[0], sec[1], sec[2], 0.90f)

        litShader.use()
        GLES20.glUniform3f(litShader.uLightDir, 0.55f, 0.88f, 0.72f)
        GLES20.glUniform3f(litShader.uCamPos, camX, camY, camDist)
        rigRenderer.drawChampion(
            vpMatrix = vpMatrix,
            type = champ,
            x = 0f, y = 0.15f + jumpY, z = 0f,
            facingDeg = sin(t * 0.75f) * 26f + t * 20f + spinBoost,
            scale = 1.42f,
            walkCycle = t * 3.6f,
            speedRatio = if (fl > 0f) 0.95f else 0.18f,
            hurtFlash = 0f,
            evolveFlash = (fl * 0.65f).coerceIn(0f, 1f),
            attackRecoil = if (fl > 0f) sin(flourishProgress * PI.toFloat()) * 0.45f else 0f,
            isDashing = false,
            isApex = true,
            hasShield = false,
            alpha = 1f,
            time = t
        )

        // Additive glow aura particles & central bloom behind the hero!
        setAdditiveBlend(true)
        GLES20.glDepthMask(false)
        unlitShader.use()
        unlitShader.bindTexture(textures.glowTex)
        drawUnlit(quadXZ, 0f, 0.22f, 0f, 5.2f, 1f, 5.2f, sec[0], sec[1], sec[2], 0.38f)
        synchronized(sim.lock) {
            for (pt in sim.particles) {
                val alpha = (pt.life / pt.maxLife).coerceIn(0f, 1f)
                drawUnlit(quadXZ, pt.x, pt.y, pt.z, pt.size * 3.4f, 1f, pt.size * 3.4f, pt.r, pt.g, pt.b, alpha * 0.85f)
            }
        }
        unlitShader.unbindTexture()
        GLES20.glDepthMask(true)
        setAdditiveBlend(false)
    }

    private fun renderBattleArena() {
        // Bright sunlit azure sky horizon
        GLES20.glClearColor(0.24f, 0.66f, 0.92f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        val aspect = surfaceW.toFloat() / surfaceH.toFloat()
        val shake = sim.screenShake
        val shakeX = if (shake > 0f) (Random.nextFloat() - 0.5f) * shake * 1.15f else 0f
        val shakeZ = if (shake > 0f) (Random.nextFloat() - 0.5f) * shake * 1.15f else 0f

        val baseDist = if (aspect < 0.8f) 24.5f else 19.5f
        val camDist = baseDist * sim.camZoom
        val camHeight = (if (aspect < 0.8f) 27.5f else 22.0f) * sim.camZoom
        val camX = sim.camX + shakeX
        val camZ = sim.camZ + camDist + shakeZ
        val lookX = sim.camX + shakeX
        val lookZ = sim.camZ + shakeZ

        Matrix.setLookAtM(viewMatrix, 0, camX, camHeight, camZ, lookX, 0.6f, lookZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        synchronized(sim.lock) {
            val t = sim.worldTime
            val player = sim.champions.firstOrNull { it.isPlayer }

            // ---- DRIFTING SKY-SEA CLOUDS & FLOATING SKY MONOLITHS BELOW ISLAND ----
            unlitShader.use()
            GLES20.glDepthMask(false)
            unlitShader.bindTexture(textures.cloudTex)
            for (i in 0 until 14) {
                val ang = i * (2f * PI.toFloat() / 14f) + t * 0.015f
                val rad = sim.arenaRadius + 10f + (i % 3) * 8f
                val cx = cos(ang) * rad
                val cz = sin(ang) * rad
                val sc = 22f + (i % 4) * 7f
                drawUnlit(quadXZ, cx, -8.5f - (i % 3) * 2.5f, cz, sc, 1f, sc, 0.94f, 0.98f, 1f, 0.58f)
            }
            unlitShader.unbindTexture()
            GLES20.glDepthMask(true)

            // ---- TEXTURED OPAQUE LIT WORLD ----
            litShader.use()
            GLES20.glUniform3f(litShader.uLightDir, 0.52f, 0.88f, 0.44f)
            GLES20.glUniform3f(litShader.uCamPos, camX, camHeight, camZ)
            GLES20.glUniform3f(litShader.uFogColor, 0.34f, 0.72f, 0.94f)
            GLES20.glUniform1f(litShader.uFogStart, 42f)
            GLES20.glUniform1f(litShader.uFogEnd, 118f)
            GLES20.glUniform3f(litShader.uRimColor, 0.92f, 0.98f, 1f)
            GLES20.glUniform1f(litShader.uRimStrength, 0.25f)
            GLES20.glUniform3f(litShader.uEmissive, 0f, 0f, 0f)
            GLES20.glUniform1f(litShader.uAlpha, 1f)

            // Floating Sky Island cliff underside + warm earthen rock strata
            drawLit(cone, 0f, -11.5f, 0f, sim.arenaRadius * 2.02f, 22f, sim.arenaRadius * 2.02f, 0.38f, 0.30f, 0.26f, rotX = 180f)
            drawLit(cylinder, 0f, -2.3f, 0f, sim.arenaRadius * 2.06f, 4.4f, sim.arenaRadius * 2.06f, 0.54f, 0.40f, 0.26f)

            // Lush tiled meadow grass with clover & wildflowers!
            litShader.bindTexture(textures.grassTex, 10f, 10f)
            drawLit(disc, 0f, 0f, 0f, sim.arenaRadius * 1.01f, 1f, sim.arenaRadius * 1.01f, 0.98f, 1.0f, 0.94f)

            // Sunlit inner sanctuary grass ring
            litShader.bindTexture(textures.grassTex, 7f, 7f)
            drawLit(disc, 0f, 0.02f, 0f, sim.arenaRadius * 0.66f, 1f, sim.arenaRadius * 0.66f, 1.05f, 1.08f, 0.96f)

            // Warm sandy lagoon beach
            litShader.bindTexture(textures.sandTex, 4f, 4f)
            drawLit(disc, 0f, 0.03f, 0f, sim.waterRadius + 2.8f, 1f, sim.waterRadius + 2.8f, 1.0f, 0.96f, 0.88f)

            // Carved mossy flagstone diagonal battle avenues!
            litShader.bindTexture(textures.stonePathTex, 1.4f, 12f)
            drawLit(cube, 0f, 0.025f, 0f, 4.2f, 0.03f, sim.arenaRadius * 1.86f, 1f, 0.98f, 0.92f, rotY = 45f)
            drawLit(cube, 0f, 0.025f, 0f, 4.2f, 0.03f, sim.arenaRadius * 1.86f, 1f, 0.98f, 0.92f, rotY = -45f)

            // Sparkling animated turquoise water lagoon!
            litShader.bindTexture(textures.waterTex, 3.2f, 3.2f, t * 0.06f, -t * 0.04f)
            GLES20.glUniform3f(litShader.uEmissive, 0.04f, 0.22f, 0.28f)
            drawLit(disc, 0f, 0.045f, 0f, sim.waterRadius, 1f, sim.waterRadius, 0.95f, 1f, 1f)
            GLES20.glUniform3f(litShader.uEmissive, 0f, 0f, 0f)
            litShader.unbindTexture()

            // Floating crystal monoliths orbiting around the sky island edge!
            for (i in 0 until 6) {
                val ang = i * (2f * PI.toFloat() / 6f) + t * 0.03f
                val mx = cos(ang) * (sim.arenaRadius + 13f)
                val mz = sin(ang) * (sim.arenaRadius + 13f)
                val my = 2f + sin(t * 1.4f + i) * 1.5f
                GLES20.glUniform3f(litShader.uEmissive, 0.14f, 0.34f, 0.56f)
                drawLit(crystal, mx, my, mz, 3.4f, 7.2f, 3.4f, 0.26f, 0.80f, 1f, rotY = t * 18f + i * 30f)
            }
            GLES20.glUniform3f(litShader.uEmissive, 0f, 0f, 0f)

            // Textured stone pillars, pine trees, and glowing crystal outcrops
            for (o in sim.obstacles) {
                when (o.kind) {
                    ObstacleKind.STONE_PILLAR -> {
                        litShader.bindTexture(textures.pillarTex, 1f, 1.4f)
                        drawLit(cylinder, o.x, o.height * 0.45f, o.z, o.radius * 1.78f, o.height, o.radius * 1.78f, 0.94f, 0.96f, 1f)
                        litShader.bindTexture(textures.stonePathTex, 1f, 1f)
                        drawLit(cube, o.x, o.height * 0.92f, o.z, o.radius * 2.08f, 0.46f, o.radius * 2.08f, 0.96f, 0.94f, 0.88f, rotY = o.yaw)
                        drawLit(cube, o.x, 0.25f, o.z, o.radius * 2.1f, 0.52f, o.radius * 2.1f, 0.72f, 0.78f, 0.82f, rotY = o.yaw)
                        litShader.unbindTexture()
                    }
                    ObstacleKind.PINE_TREE -> {
                        drawLit(cylinder, o.x, 1.15f, o.z, 0.92f, 2.3f, 0.92f, 0.44f, 0.28f, 0.16f)
                        litShader.bindTexture(textures.leafTex, 2f, 2f)
                        drawLit(cone, o.x, 2.85f, o.z, 3.4f, 2.7f, 3.4f, 0.72f, 0.92f, 0.72f)
                        drawLit(cone, o.x, 4.15f, o.z, 2.55f, 2.3f, 2.55f, 0.86f, 1.0f, 0.78f)
                        drawLit(cone, o.x, 5.25f, o.z, 1.68f, 1.8f, 1.68f, 0.98f, 1.08f, 0.86f)
                        litShader.unbindTexture()
                    }
                    ObstacleKind.CRYSTAL_ROCK -> {
                        litShader.bindTexture(textures.stonePathTex, 1.5f, 1.5f)
                        drawLit(sphere, o.x, 0.7f, o.z, o.radius * 2.15f, 1.55f, o.radius * 1.95f, 0.62f, 0.66f, 0.76f)
                        litShader.unbindTexture()
                        GLES20.glUniform3f(litShader.uEmissive, 0.12f, 0.36f, 0.58f)
                        drawLit(crystal, o.x + 0.3f, 1.9f, o.z - 0.1f, 1.08f, 1.95f, 1.08f, 0.22f, 0.84f, 1f, rotZ = 14f, rotY = o.yaw)
                        drawLit(crystal, o.x - 0.45f, 1.38f, o.z + 0.35f, 0.74f, 1.3f, 0.74f, 0.76f, 0.38f, 1f, rotZ = -22f)
                        GLES20.glUniform3f(litShader.uEmissive, 0f, 0f, 0f)
                    }
                }
            }

            // Beveled textured golden supply crates!
            litShader.bindTexture(textures.crateTex, 1f, 1f)
            for (cr in sim.crates) {
                if (!cr.alive) continue
                val flash = cr.hurtFlash
                val wobble = if (flash > 0f) sin(t * 50f) * 6f * flash else 0f
                GLES20.glUniform3f(litShader.uEmissive, flash * 0.8f, flash * 0.6f, flash * 0.2f)
                drawLit(cube, cr.x, 0.82f, cr.z, 1.62f, 1.62f, 1.62f, 1f, 1f, 1f, rotY = wobble)
            }
            litShader.unbindTexture()
            GLES20.glUniform3f(litShader.uEmissive, 0f, 0f, 0f)

            // Glowing floating energy orbs
            for (o in sim.orbs) {
                val bob = sin((t * 4.5f + o.id).toDouble()).toFloat() * 0.16f
                val sc = if (o.isGolden) 0.65f else 0.48f
                val g = if (o.isGolden) 0.88f else 0.72f
                val b = if (o.isGolden) 0.14f else 0.26f
                GLES20.glUniform3f(litShader.uEmissive, 0.62f, g * 0.56f, b * 0.28f)
                drawLit(crystal, o.x, o.y + bob, o.z, sc, sc * 1.28f, sc, 1f, g, b, rotY = t * 155f + o.id * 25f)
            }
            GLES20.glUniform3f(litShader.uEmissive, 0f, 0f, 0f)

            // Healing berries
            for (b in sim.berries) {
                if (!b.active) continue
                val bob = sin(b.phase.toDouble()).toFloat() * 0.14f
                GLES20.glUniform3f(litShader.uEmissive, 0.10f, 0.48f, 0.24f)
                drawLit(sphere, b.x, 0.74f + bob, b.z, 0.82f, 0.76f, 0.82f, 0.18f, 0.96f, 0.54f)
                drawLit(cube, b.x, 0.74f + bob, b.z + 0.39f, 0.42f, 0.14f, 0.10f, 1f, 1f, 1f)
                drawLit(cube, b.x, 0.74f + bob, b.z + 0.39f, 0.14f, 0.42f, 0.10f, 1f, 1f, 1f)
            }
            GLES20.glUniform3f(litShader.uEmissive, 0f, 0f, 0f)

            // ---- FLOOR DECALS, SHADOWS, TARGET LOCK, GOALS ----
            unlitShader.use()

            // Animated shoreline foam ring
            val foamScale = sim.waterRadius + 0.15f + sin(t * 2.6f) * 0.28f
            drawUnlit(ring, 0f, 0.055f, 0f, foamScale, 1f, foamScale, 0.92f, 0.99f, 1f, 0.52f)

            // Rune Goals
            for (g in sim.runeGoals) {
                val active = g.cooldown <= 0f
                val pulse = 1f + sin(g.pulsePhase.toDouble()).toFloat() * 0.09f
                val gr = if (active) 1f else 0.45f
                val gg = if (active) 0.86f else 0.50f
                val gb = if (active) 0.16f else 0.62f
                drawUnlit(disc, g.x, 0.06f, g.z, g.radius, 1f, g.radius, gr, gg, gb, if (active) 0.20f else 0.08f)
                drawUnlit(ring, g.x, 0.08f, g.z, g.radius * pulse, 1f, g.radius * pulse, gr, gg, gb, if (active) 0.94f else 0.35f)
            }

            // Speed Pads
            for (sp in sim.speedPads) {
                val pulse = 0.78f + (sin(sp.phase.toDouble()).toFloat() * 0.22f)
                drawUnlit(disc, sp.x, 0.055f, sp.z, sp.radius, 1f, sp.radius, 0.08f, 0.94f, 1f, 0.28f)
                drawUnlit(ring, sp.x, 0.075f, sp.z, sp.radius * pulse, 1f, sp.radius * pulse, 0.25f, 1f, 0.96f, 0.92f)
            }

            // Auto-aim glowing Target Lock-On Ring!
            if (sim.hasTargetLock && !sim.isAiming) {
                val lr = sim.targetLockRadius * (1f + sin(t * 9f) * 0.12f)
                drawUnlit(ring, sim.targetLockX, 0.10f, sim.targetLockZ, lr, 1f, lr, 1f, 0.26f, 0.32f, 0.92f, rotY = t * 90f)
            }

            // Contact drop shadows & player selection aura
            for (c in sim.champions) {
                if (!c.alive) continue
                val hidden = !c.isPlayer && c.isStealthed && (player == null || dist(player.x, player.z, c.x, c.z) > 6.5f)
                if (hidden) continue
                drawUnlit(disc, c.x, 0.052f, c.z, c.radius * 1.15f, 1f, c.radius * 1.15f, 0f, 0f, 0f, 0.36f)
                if (c.isPlayer) {
                    val col = c.type.rgbSecondary
                    drawUnlit(ring, c.x, 0.075f, c.z, c.radius * 1.48f, 1f, c.radius * 1.48f, col[0], col[1], col[2], 0.88f)
                }
            }
            for (m in sim.wildMobs) {
                if (!m.alive) continue
                drawUnlit(disc, m.x, 0.052f, m.z, m.radius * 1.15f, 1f, m.radius * 1.15f, 0f, 0f, 0f, 0.38f)
            }

            // Player 3D Aim Arrow when dragging attack stick
            if (player != null && player.alive && sim.isAiming) {
                val ax = sim.aimInputX
                val az = sim.aimInputZ
                val mag = sqrt(ax * ax + az * az)
                if (mag > 0.12f) {
                    val angDeg = kotlin.math.atan2(ax, az) * 57.2958f
                    val len = player.type.attackRange * 0.78f
                    val col = player.type.rgbSecondary
                    drawUnlit(cube, player.x + (ax / mag) * (len * 0.5f), 0.16f, player.z + (az / mag) * (len * 0.5f), 0.58f, 0.04f, len, col[0], col[1], col[2], 0.62f, rotY = angDeg)
                }
            }

            // Shockwave rings
            for (sw in sim.shockwaves) {
                val alpha = (sw.life / sw.maxLife).coerceIn(0f, 1f) * 0.90f
                drawUnlit(ring, sw.x, sw.yOffset, sw.z, sw.radius, 1f, sw.radius, sw.r, sw.g, sw.b, alpha)
            }

            // ---- CHAMPIONS & WILD MOBS ----
            litShader.use()
            GLES20.glUniform3f(litShader.uLightDir, 0.52f, 0.88f, 0.44f)
            GLES20.glUniform3f(litShader.uCamPos, camX, camHeight, camZ)

            for (m in sim.wildMobs) {
                if (!m.alive) continue
                rigRenderer.drawWildMob(vpMatrix, m.kind, m.x, m.z, m.facingAngle, m.animTime, m.hurtFlash)
            }

            for (c in sim.champions) {
                if (!c.alive) continue
                val hidden = !c.isPlayer && c.isStealthed && (player == null || dist(player.x, player.z, c.x, c.z) > 6.5f)
                if (hidden) continue
                val spd = sqrt(c.vx * c.vx + c.vz * c.vz)
                val spdRatio = (spd / c.type.baseSpeed).coerceIn(0f, 1.2f)
                val alpha = if (c.isPlayer && c.inBush) 0.62f else 1f
                rigRenderer.drawChampion(
                    vpMatrix = vpMatrix,
                    type = c.type,
                    x = c.x, y = 0f, z = c.z,
                    facingDeg = c.facingAngle,
                    scale = c.scale,
                    walkCycle = c.walkCycle,
                    speedRatio = spdRatio,
                    hurtFlash = c.hurtFlash,
                    evolveFlash = c.evolveFlash,
                    attackRecoil = c.attackRecoil,
                    isDashing = c.dashActiveTimer > 0f,
                    isApex = c.isApex,
                    hasShield = c.shield > 5f,
                    alpha = alpha,
                    time = t
                )
            }

            // ---- PROJECTILES ----
            for (p in sim.projectiles) {
                val sz = p.radius * 2.15f
                GLES20.glUniform3f(litShader.uEmissive, p.r * 0.82f, p.g * 0.82f, p.b * 0.82f)
                GLES20.glUniform1f(litShader.uAlpha, 1f)
                drawLit(sphere, p.x, 0.95f, p.z, sz, sz, sz, p.r, p.g, p.b)
            }
            GLES20.glUniform3f(litShader.uEmissive, 0f, 0f, 0f)
            GLES20.glUniform1f(litShader.uAlpha, 1f)

            // ---- TEXTURED SWAYING STEALTH BUSHES ----
            litShader.bindTexture(textures.leafTex, 2f, 2f)
            for (b in sim.bushes) {
                val playerInside = player != null && player.alive &&
                    dist(player.x, player.z, b.x, b.z) < b.radius + 0.6f
                val alpha = if (playerInside) 0.42f else 0.97f
                val sway = sin((t * 2.1f + b.phaseOffset).toDouble()).toFloat() * 0.12f
                GLES20.glUniform1f(litShader.uAlpha, alpha)
                GLES20.glUniform3f(litShader.uRimColor, 0.56f, 0.98f, 0.48f)
                GLES20.glUniform1f(litShader.uRimStrength, 0.36f)
                drawLit(sphere, b.x + sway, 0.86f, b.z, b.radius * 1.48f, 1.88f, b.radius * 1.48f, 0.72f, 0.94f, 0.72f)
                drawLit(sphere, b.x + b.radius * 0.48f + sway, 0.72f, b.z + 0.5f, b.radius * 0.94f, 1.48f, b.radius * 0.94f, 0.86f, 1.04f, 0.78f)
                drawLit(sphere, b.x - b.radius * 0.48f + sway, 0.72f, b.z - 0.5f, b.radius * 0.94f, 1.48f, b.radius * 0.94f, 0.78f, 0.98f, 0.76f)
            }
            litShader.unbindTexture()
            GLES20.glUniform1f(litShader.uAlpha, 1f)

            // ---- ADDITIVE BLOOM GLOW LAYER (orbs, goals, projectiles, particles, sky beams!) ----
            setAdditiveBlend(true)
            GLES20.glDepthMask(false)
            unlitShader.use()
            unlitShader.bindTexture(textures.glowTex)

            for (o in sim.orbs) {
                val sc = if (o.isGolden) 2.2f else 1.55f
                drawUnlit(quadXZ, o.x, 0.12f, o.z, sc, 1f, sc, 1f, 0.86f, 0.24f, 0.52f)
            }
            for (g in sim.runeGoals) {
                if (g.cooldown <= 0f) {
                    drawUnlit(quadXZ, g.x, 0.14f, g.z, g.radius * 2.15f, 1f, g.radius * 2.15f, 1f, 0.84f, 0.20f, 0.34f)
                }
            }
            for (b in sim.berries) {
                if (b.active) {
                    drawUnlit(quadXZ, b.x, 0.14f, b.z, 2.3f, 1f, 2.3f, 0.2f, 1f, 0.56f, 0.44f)
                }
            }
            for (p in sim.projectiles) {
                val sz = p.radius * 4.8f
                drawUnlit(quadXZ, p.x, 0.95f, p.z, sz, 1f, sz, p.r, p.g, p.b, 0.58f)
            }
            for (pt in sim.particles) {
                val alpha = (pt.life / pt.maxLife).coerceIn(0f, 1f)
                val sz = pt.size * 3.8f
                drawUnlit(quadXZ, pt.x, pt.y, pt.z, sz, 1f, sz, pt.r, pt.g, pt.b, alpha * 0.78f)
            }

            // Towering vertical Sky Beams (Evolution / KO / Alpha Titan!)
            unlitShader.unbindTexture()
            for (sb in sim.skyBeams) {
                val alpha = (sb.life / sb.maxLife).coerceIn(0f, 1f) * 0.52f
                val rad = sb.radius * (0.65f + (1f - alpha) * 0.45f)
                drawUnlit(openCylinder, sb.x, 0f, sb.z, rad, sb.height, rad, sb.r, sb.g, sb.b, alpha)
            }

            // ---- ANIMATED HEXAGONAL PLASMA STORM WALL ----
            setAdditiveBlend(false)
            unlitShader.bindTexture(textures.stormTex, 1f, 1f, t * 0.18f, -t * 0.24f)
            val stormPulse = 0.54f + sin((t * 4.2f).toDouble()).toFloat() * 0.12f
            drawUnlit(openCylinder, 0f, 0f, 0f, sim.stormRadius, 14.0f, sim.stormRadius, 0.92f, 0.42f, 1f, stormPulse)
            unlitShader.unbindTexture()
            drawUnlit(ring, 0f, 0.22f, 0f, sim.stormRadius, 1f, sim.stormRadius, 1f, 0.28f, 0.80f, 0.96f)
            GLES20.glDepthMask(true)
        }
    }

    private fun setAdditiveBlend(enabled: Boolean) {
        if (enabled) {
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        } else {
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        }
    }

    private fun drawLit(
        mesh: MeshData,
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        rotX: Float = 0f, rotY: Float = 0f, rotZ: Float = 0f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (rotY != 0f) Matrix.rotateM(modelMatrix, 0, rotY, 0f, 1f, 0f)
        if (rotX != 0f) Matrix.rotateM(modelMatrix, 0, rotX, 1f, 0f, 0f)
        if (rotZ != 0f) Matrix.rotateM(modelMatrix, 0, rotZ, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(litShader.uModel, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(litShader.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(litShader.uColor, r, g, b)
        litShader.drawMesh(mesh)
    }

    private fun drawUnlit(
        mesh: MeshData,
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float, a: Float,
        rotY: Float = 0f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (rotY != 0f) Matrix.rotateM(modelMatrix, 0, rotY, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(unlitShader.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform4f(unlitShader.uColor, r, g, b, a)
        unlitShader.drawMesh(mesh)
    }

    private fun dist(x1: Float, z1: Float, x2: Float, z2: Float): Float {
        val dx = x2 - x1; val dz = z2 - z1
        return sqrt(dx * dx + dz * dz)
    }
}
