package com.example.game.engine

import android.opengl.GLES20
import android.opengl.Matrix
import com.example.game.data.ChampionType
import com.example.game.model.WildMobKind
import kotlin.math.abs
import kotlin.math.sin

/**
 * Renders stylized articulated 3D creature rigs for all 4 playable elemental champions,
 * wild arena cubs, and the towering Alpha Titan boss.
 */
class CreatureRigRenderer(
    private val shader: LitShaderProgram,
    private val sphere: MeshData,
    private val cube: MeshData,
    private val cone: MeshData,
    private val cylinder: MeshData,
    private val crystal: MeshData,
    private val torus: MeshData
) {
    private val tmpModel = FloatArray(16)
    private val tmpMvp = FloatArray(16)
    private val baseMat = FloatArray(16)

    fun drawChampion(
        vpMatrix: FloatArray,
        type: ChampionType,
        x: Float,
        y: Float,
        z: Float,
        facingDeg: Float,
        scale: Float,
        walkCycle: Float,
        speedRatio: Float,
        hurtFlash: Float,
        evolveFlash: Float,
        attackRecoil: Float,
        isDashing: Boolean,
        isApex: Boolean,
        hasShield: Boolean,
        alpha: Float,
        time: Float
    ) {
        val bob = abs(sin(walkCycle.toDouble())).toFloat() * 0.14f * speedRatio
        val idleBreath = sin((time * 3.4f).toDouble()).toFloat() * 0.03f
        val stretchY = if (isDashing) 0.85f else (1f + idleBreath - attackRecoil * 0.12f)
        val squashXZ = 1f / kotlin.math.sqrt(stretchY)
        val leanForward = if (isDashing) 26f else (speedRatio * 10f - attackRecoil * 14f)

        val p = type.rgbPrimary
        val s = type.rgbSecondary
        val a = type.rgbAccent

        val emR = (hurtFlash * 0.85f + evolveFlash * 0.9f).coerceIn(0f, 1f)
        val emG = (hurtFlash * 0.25f + evolveFlash * 0.78f).coerceIn(0f, 1f)
        val emB = (hurtFlash * 0.25f + evolveFlash * 0.2f).coerceIn(0f, 1f)

        Matrix.setIdentityM(baseMat, 0)
        Matrix.translateM(baseMat, 0, x, y + bob, z)
        Matrix.rotateM(baseMat, 0, facingDeg, 0f, 1f, 0f)
        Matrix.rotateM(baseMat, 0, leanForward, 1f, 0f, 0f)
        Matrix.scaleM(baseMat, 0, scale * squashXZ, scale * stretchY, scale * squashXZ)

        val legSwing = sin(walkCycle.toDouble()).toFloat() * 0.28f * speedRatio
        val armSwing = -legSwing * 0.85f

        // Set common rim light
        GLES20.glUniform3f(shader.uRimColor, s[0], s[1], s[2])
        GLES20.glUniform1f(shader.uRimStrength, if (isApex) 1.0f else 0.55f)
        GLES20.glUniform1f(shader.uAlpha, alpha)
        GLES20.glUniform3f(shader.uEmissive, emR, emG, emB)

        // Feet / Legs
        drawPart(vpMatrix, sphere, -0.28f, 0.18f, legSwing, 0.30f, 0.36f, 0.42f, a[0], a[1], a[2])
        drawPart(vpMatrix, sphere, 0.28f, 0.18f, -legSwing, 0.30f, 0.36f, 0.42f, a[0], a[1], a[2])

        // Torso
        drawPart(vpMatrix, sphere, 0f, 0.68f, 0f, 0.92f, 0.96f, 0.84f, p[0], p[1], p[2])
        // Belly patch
        drawPart(vpMatrix, sphere, 0f, 0.62f, 0.28f, 0.56f, 0.62f, 0.38f, 0.98f, 0.95f, 0.86f)

        // Arms / Paws
        drawPart(vpMatrix, sphere, -0.54f, 0.66f, armSwing, 0.26f, 0.46f, 0.26f, p[0], p[1], p[2], rotZ = 22f)
        drawPart(vpMatrix, sphere, 0.54f, 0.66f, -armSwing, 0.26f, 0.46f, 0.26f, p[0], p[1], p[2], rotZ = -22f)

        // Head
        val headY = 1.28f
        val headSize = if (type == ChampionType.MOSSBACK) 0.86f else 0.80f
        drawPart(vpMatrix, sphere, 0f, headY, 0.06f, headSize * 1.06f, headSize * 0.96f, headSize, p[0], p[1], p[2])

        // Snout / muzzle
        drawPart(vpMatrix, sphere, 0f, headY - 0.10f, 0.42f, 0.36f, 0.24f, 0.28f, 0.99f, 0.93f, 0.82f)
        // Nose
        drawPart(vpMatrix, sphere, 0f, headY - 0.03f, 0.56f, 0.12f, 0.09f, 0.09f, 0.12f, 0.12f, 0.16f)

        // Expressive eyes (white + dark pupil + dual specular catchlights + fierce determined brows!)
        for (side in floatArrayOf(-1f, 1f)) {
            drawPart(vpMatrix, sphere, side * 0.21f, headY + 0.09f, 0.37f, 0.19f, 0.21f, 0.12f, 0.99f, 0.99f, 1f)
            drawPart(vpMatrix, sphere, side * 0.21f, headY + 0.08f, 0.42f, 0.11f, 0.14f, 0.09f, 0.07f, 0.09f, 0.16f)
            drawPart(vpMatrix, sphere, side * 0.18f, headY + 0.13f, 0.46f, 0.05f, 0.05f, 0.04f, 1f, 1f, 1f)
            drawPart(vpMatrix, sphere, side * 0.24f, headY + 0.05f, 0.45f, 0.025f, 0.025f, 0.025f, s[0], s[1], s[2])
            // Fierce heroic brow
            drawPart(vpMatrix, cube, side * 0.21f, headY + 0.22f, 0.39f, 0.20f, 0.055f, 0.08f, a[0], a[1], a[2], rotZ = -side * 16f)
        }

        // Chest emblem crystal medallion!
        GLES20.glUniform3f(shader.uEmissive, s[0] * 0.45f, s[1] * 0.45f, s[2] * 0.45f)
        drawPart(vpMatrix, crystal, 0f, 0.72f, 0.44f, 0.18f, 0.24f, 0.10f, s[0], s[1], s[2])
        GLES20.glUniform3f(shader.uEmissive, emR, emG, emB)

        // Orbiting elemental spirit wisps around Apex champions!
        if (isApex) {
            GLES20.glUniform3f(shader.uEmissive, s[0] * 0.75f, s[1] * 0.75f, s[2] * 0.75f)
            for (w in 0 until 2) {
                val ang = time * 3.8f + w * 3.14159f
                val wx = kotlin.math.cos(ang) * 0.92f
                val wz = kotlin.math.sin(ang) * 0.92f
                val wy = 0.85f + sin((time * 5.2f + w * 2f).toDouble()).toFloat() * 0.25f
                drawPart(vpMatrix, crystal, wx, wy, wz, 0.14f, 0.22f, 0.14f, s[0], s[1], s[2], rotY = time * 140f)
            }
            GLES20.glUniform3f(shader.uEmissive, emR, emG, emB)
        }

        // Species-specific silhouette details!
        val tailWag = sin((time * 6.5f + walkCycle).toDouble()).toFloat() * 18f
        when (type) {
            ChampionType.VOLTFOX -> {
                // Scarf collar
                drawPart(vpMatrix, torus, 0f, 1.00f, 0.04f, 0.72f, 0.65f, 0.72f, a[0], a[1], a[2], rotX = 12f)
                // Tall lightning ears
                drawPart(vpMatrix, cone, -0.30f, headY + 0.48f, -0.02f, 0.26f, 0.66f, 0.22f, p[0], p[1], p[2], rotZ = 22f)
                drawPart(vpMatrix, cone, 0.30f, headY + 0.48f, -0.02f, 0.26f, 0.66f, 0.22f, p[0], p[1], p[2], rotZ = -22f)
                // Glowing cyan ear tips
                GLES20.glUniform3f(shader.uEmissive, emR + 0.1f, emG + 0.55f, emB + 0.7f)
                drawPart(vpMatrix, cone, -0.39f, headY + 0.66f, -0.02f, 0.16f, 0.30f, 0.16f, s[0], s[1], s[2], rotZ = 22f)
                drawPart(vpMatrix, cone, 0.39f, headY + 0.66f, -0.02f, 0.16f, 0.30f, 0.16f, s[0], s[1], s[2], rotZ = -22f)
                // Cheek sparks
                drawPart(vpMatrix, sphere, -0.40f, headY - 0.06f, 0.22f, 0.16f, 0.16f, 0.12f, s[0], s[1], s[2])
                drawPart(vpMatrix, sphere, 0.40f, headY - 0.06f, 0.22f, 0.16f, 0.16f, 0.12f, s[0], s[1], s[2])
                GLES20.glUniform3f(shader.uEmissive, emR, emG, emB)
                // Fluffy zigzag lightning tail
                drawPart(vpMatrix, cube, 0f, 0.62f, -0.58f, 0.22f, 0.54f, 0.22f, p[0], p[1], p[2], rotX = -42f, rotY = tailWag)
                drawPart(vpMatrix, cone, 0f, 0.94f, -0.82f, 0.30f, 0.56f, 0.24f, s[0], s[1], s[2], rotX = -20f, rotY = tailWag)
            }

            ChampionType.PYROFANG -> {
                // Curved obsidian horns
                drawPart(vpMatrix, cone, -0.28f, headY + 0.42f, -0.04f, 0.20f, 0.50f, 0.20f, a[0], a[1], a[2], rotZ = 34f, rotX = -14f)
                drawPart(vpMatrix, cone, 0.28f, headY + 0.42f, -0.04f, 0.20f, 0.50f, 0.20f, a[0], a[1], a[2], rotZ = -34f, rotX = -14f)
                // Mini dragon wings
                val wingFlap = sin((time * 8f).toDouble()).toFloat() * 14f
                drawPart(vpMatrix, cone, -0.56f, 0.92f, -0.34f, 0.52f, 0.68f, 0.10f, p[0], p[1], p[2], rotZ = 56f + wingFlap, rotY = -28f)
                drawPart(vpMatrix, cone, 0.56f, 0.92f, -0.34f, 0.52f, 0.68f, 0.10f, p[0], p[1], p[2], rotZ = -56f - wingFlap, rotY = 28f)
                // Blazing flame crest & tail tip
                GLES20.glUniform3f(shader.uEmissive, 0.85f, 0.36f, 0.04f)
                drawPart(vpMatrix, cone, 0f, headY + 0.50f, -0.06f, 0.36f, 0.48f, 0.32f, s[0], s[1], s[2])
                drawPart(vpMatrix, sphere, 0f, 0.58f, -0.60f, 0.24f, 0.24f, 0.56f, p[0], p[1], p[2], rotY = tailWag)
                drawPart(vpMatrix, cone, 0f, 0.82f, -0.92f, 0.30f, 0.46f, 0.30f, s[0], s[1], s[2], rotX = 12f, rotY = tailWag)
                GLES20.glUniform3f(shader.uEmissive, emR, emG, emB)
            }

            ChampionType.TIDEFIN -> {
                // Tall sapphire dorsal fin
                drawPart(vpMatrix, cone, 0f, headY + 0.52f, -0.08f, 0.18f, 0.64f, 0.50f, s[0], s[1], s[2], rotX = -20f)
                // Pearl forehead crest
                GLES20.glUniform3f(shader.uEmissive, emR + 0.2f, emG + 0.45f, emB + 0.55f)
                drawPart(vpMatrix, sphere, 0f, headY + 0.18f, 0.41f, 0.20f, 0.20f, 0.14f, a[0], a[1], a[2])
                GLES20.glUniform3f(shader.uEmissive, emR, emG, emB)
                // Cute round otter ears
                drawPart(vpMatrix, sphere, -0.34f, headY + 0.26f, -0.02f, 0.18f, 0.18f, 0.14f, s[0], s[1], s[2])
                drawPart(vpMatrix, sphere, 0.34f, headY + 0.26f, -0.02f, 0.18f, 0.18f, 0.14f, s[0], s[1], s[2])
                // Back fin & swimmer tail
                drawPart(vpMatrix, cone, 0f, 0.78f, -0.44f, 0.16f, 0.56f, 0.44f, s[0], s[1], s[2], rotX = -32f)
                drawPart(vpMatrix, cone, 0f, 0.42f, -0.68f, 0.30f, 0.22f, 0.74f, p[0], p[1], p[2], rotY = tailWag)
            }

            ChampionType.MOSSBACK -> {
                // Sturdy round bear ears
                drawPart(vpMatrix, sphere, -0.36f, headY + 0.34f, -0.02f, 0.26f, 0.26f, 0.18f, p[0], p[1], p[2])
                drawPart(vpMatrix, sphere, 0.36f, headY + 0.34f, -0.02f, 0.26f, 0.26f, 0.18f, p[0], p[1], p[2])
                // Mossy wooden shoulder armor plates
                drawPart(vpMatrix, cube, -0.52f, 0.96f, 0f, 0.34f, 0.26f, 0.48f, a[0], a[1], a[2], rotZ = 18f)
                drawPart(vpMatrix, cube, 0.52f, 0.96f, 0f, 0.34f, 0.26f, 0.48f, a[0], a[1], a[2], rotZ = -18f)
                // Big mossy turtle/beetle back shell
                drawPart(vpMatrix, sphere, 0f, 0.74f, -0.32f, 0.94f, 0.82f, 0.56f, a[0], a[1], a[2])
                drawPart(vpMatrix, sphere, 0f, 0.86f, -0.44f, 0.72f, 0.52f, 0.36f, s[0] * 0.65f, s[1] * 0.75f, s[2] * 0.5f)
                // Glowing forest crystal sprout on top of head
                GLES20.glUniform3f(shader.uEmissive, emR + 0.28f, emG + 0.65f, emB + 0.12f)
                drawPart(vpMatrix, crystal, 0f, headY + 0.64f, 0f, 0.30f, 0.44f, 0.30f, s[0], s[1], s[2], rotY = time * 60f)
                GLES20.glUniform3f(shader.uEmissive, emR, emG, emB)
            }
        }

        // Apex Evolution floating golden crown halo!
        if (isApex) {
            GLES20.glUniform3f(shader.uEmissive, 0.85f, 0.68f, 0.10f)
            drawPart(vpMatrix, torus, 0f, headY + 0.92f, 0f, 0.68f, 0.68f, 0.68f, 1f, 0.84f, 0.18f, rotY = time * 95f)
            drawPart(vpMatrix, crystal, 0f, headY + 1.15f, 0f, 0.18f, 0.24f, 0.18f, 1f, 0.94f, 0.45f, rotY = -time * 120f)
        }

        // Translucent energy shield sphere when shielded
        if (hasShield) {
            GLES20.glUniform3f(shader.uEmissive, 0.1f, 0.65f, 0.95f)
            GLES20.glUniform1f(shader.uAlpha, 0.24f)
            drawPart(vpMatrix, sphere, 0f, 0.85f, 0f, 2.05f, 2.15f, 2.05f, 0.2f, 0.9f, 1f)
            GLES20.glUniform1f(shader.uAlpha, 1f)
        }

        GLES20.glUniform3f(shader.uEmissive, 0f, 0f, 0f)
        GLES20.glUniform1f(shader.uAlpha, 1f)
    }

    fun drawWildMob(
        vpMatrix: FloatArray,
        kind: WildMobKind,
        x: Float,
        z: Float,
        facingDeg: Float,
        animTime: Float,
        hurtFlash: Float
    ) {
        val hop = abs(sin((animTime * 4.5f).toDouble())).toFloat() * if (kind == WildMobKind.ALPHA_TITAN) 0.18f else 0.22f
        val sc = when (kind) {
            WildMobKind.SPRIG_CUB -> 0.80f
            WildMobKind.CRYSTAL_MITE -> 0.92f
            WildMobKind.ALPHA_TITAN -> 1.85f
        }
        Matrix.setIdentityM(baseMat, 0)
        Matrix.translateM(baseMat, 0, x, hop, z)
        Matrix.rotateM(baseMat, 0, facingDeg, 0f, 1f, 0f)
        Matrix.scaleM(baseMat, 0, sc, sc, sc)

        GLES20.glUniform1f(shader.uAlpha, 1f)
        GLES20.glUniform3f(shader.uEmissive, hurtFlash * 0.85f, hurtFlash * 0.3f, hurtFlash * 0.3f)

        when (kind) {
            WildMobKind.SPRIG_CUB -> {
                GLES20.glUniform3f(shader.uRimColor, 0.7f, 1f, 0.35f)
                GLES20.glUniform1f(shader.uRimStrength, 0.55f)
                drawPart(vpMatrix, sphere, 0f, 0.45f, 0f, 0.95f, 0.84f, 0.95f, 0.42f, 0.88f, 0.36f)
                drawPart(vpMatrix, cone, 0f, 1.02f, 0f, 0.28f, 0.48f, 0.28f, 0.95f, 0.90f, 0.22f)
                drawPart(vpMatrix, sphere, -0.22f, 0.52f, 0.42f, 0.14f, 0.16f, 0.10f, 0.10f, 0.12f, 0.14f)
                drawPart(vpMatrix, sphere, 0.22f, 0.52f, 0.42f, 0.14f, 0.16f, 0.10f, 0.10f, 0.12f, 0.14f)
            }
            WildMobKind.CRYSTAL_MITE -> {
                GLES20.glUniform3f(shader.uRimColor, 0.3f, 0.9f, 1f)
                GLES20.glUniform1f(shader.uRimStrength, 0.8f)
                drawPart(vpMatrix, crystal, 0f, 0.58f, 0f, 0.95f, 0.98f, 0.95f, 0.22f, 0.72f, 0.98f, rotY = animTime * 40f)
                drawPart(vpMatrix, sphere, -0.20f, 0.56f, 0.38f, 0.15f, 0.15f, 0.10f, 1f, 0.95f, 0.2f)
                drawPart(vpMatrix, sphere, 0.20f, 0.56f, 0.38f, 0.15f, 0.15f, 0.10f, 1f, 0.95f, 0.2f)
            }
            WildMobKind.ALPHA_TITAN -> {
                // Towering golden-violet armored arena boss!
                GLES20.glUniform3f(shader.uRimColor, 1f, 0.55f, 0.95f)
                GLES20.glUniform1f(shader.uRimStrength, 0.95f)
                drawPart(vpMatrix, cube, -0.34f, 0.30f, 0f, 0.42f, 0.60f, 0.48f, 0.26f, 0.16f, 0.44f)
                drawPart(vpMatrix, cube, 0.34f, 0.30f, 0f, 0.42f, 0.60f, 0.48f, 0.26f, 0.16f, 0.44f)
                drawPart(vpMatrix, sphere, 0f, 0.95f, 0f, 1.32f, 1.18f, 1.12f, 0.42f, 0.20f, 0.72f)
                // Massive shoulder crystals
                GLES20.glUniform3f(shader.uEmissive, 0.55f + hurtFlash * 0.4f, 0.2f, 0.75f)
                drawPart(vpMatrix, crystal, -0.78f, 1.28f, 0f, 0.46f, 0.68f, 0.46f, 1f, 0.32f, 0.85f, rotZ = 28f)
                drawPart(vpMatrix, crystal, 0.78f, 1.28f, 0f, 0.46f, 0.68f, 0.46f, 1f, 0.32f, 0.85f, rotZ = -28f)
                drawPart(vpMatrix, crystal, 0f, 1.92f, 0f, 0.38f, 0.66f, 0.38f, 1f, 0.85f, 0.2f, rotY = animTime * 75f)
                // Glowing fierce visor eyes
                drawPart(vpMatrix, cube, -0.22f, 1.18f, 0.54f, 0.24f, 0.12f, 0.10f, 1f, 0.88f, 0.18f)
                drawPart(vpMatrix, cube, 0.22f, 1.18f, 0.54f, 0.24f, 0.12f, 0.10f, 1f, 0.88f, 0.18f)
                // Boss energy arms
                drawPart(vpMatrix, cylinder, -0.85f, 0.72f, 0.15f, 0.34f, 0.76f, 0.34f, 0.32f, 0.18f, 0.56f, rotZ = 16f)
                drawPart(vpMatrix, cylinder, 0.85f, 0.72f, 0.15f, 0.34f, 0.76f, 0.34f, 0.32f, 0.18f, 0.56f, rotZ = -16f)
            }
        }
        GLES20.glUniform3f(shader.uEmissive, 0f, 0f, 0f)
    }

    private fun drawPart(
        vpMatrix: FloatArray,
        mesh: MeshData,
        ox: Float,
        oy: Float,
        oz: Float,
        sx: Float,
        sy: Float,
        sz: Float,
        r: Float,
        g: Float,
        b: Float,
        rotX: Float = 0f,
        rotY: Float = 0f,
        rotZ: Float = 0f
    ) {
        System.arraycopy(baseMat, 0, tmpModel, 0, 16)
        Matrix.translateM(tmpModel, 0, ox, oy, oz)
        if (rotY != 0f) Matrix.rotateM(tmpModel, 0, rotY, 0f, 1f, 0f)
        if (rotX != 0f) Matrix.rotateM(tmpModel, 0, rotX, 1f, 0f, 0f)
        if (rotZ != 0f) Matrix.rotateM(tmpModel, 0, rotZ, 0f, 0f, 1f)
        Matrix.scaleM(tmpModel, 0, sx, sy, sz)
        Matrix.multiplyMM(tmpMvp, 0, vpMatrix, 0, tmpModel, 0)

        GLES20.glUniformMatrix4fv(shader.uModel, 1, false, tmpModel, 0)
        GLES20.glUniformMatrix4fv(shader.uMvp, 1, false, tmpMvp, 0)
        GLES20.glUniform3f(shader.uColor, r, g, b)
        shader.drawMesh(mesh)
    }
}
