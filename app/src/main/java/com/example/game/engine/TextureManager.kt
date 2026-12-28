package com.example.game.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.opengl.GLES20
import android.opengl.GLUtils
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Generates high-resolution seamless procedural OpenGL textures at startup
 * so every surface in WildClash looks rich, tactile, and painterly — zero flat plastic polygons!
 */
class TextureManager {
    var grassTex: Int = 0; private set
    var stonePathTex: Int = 0; private set
    var waterTex: Int = 0; private set
    var crateTex: Int = 0; private set
    var pillarTex: Int = 0; private set
    var stormTex: Int = 0; private set
    var glowTex: Int = 0; private set
    var sandTex: Int = 0; private set
    var leafTex: Int = 0; private set
    var cloudTex: Int = 0; private set

    fun init() {
        grassTex = upload(createGrassBitmap(), repeat = true)
        stonePathTex = upload(createStonePathBitmap(), repeat = true)
        waterTex = upload(createWaterCausticsBitmap(), repeat = true)
        crateTex = upload(createCrateBitmap(), repeat = false)
        pillarTex = upload(createPillarBitmap(), repeat = true)
        stormTex = upload(createStormHexBitmap(), repeat = true)
        glowTex = upload(createGlowBitmap(), repeat = false)
        sandTex = upload(createSandBitmap(), repeat = true)
        leafTex = upload(createLeafBitmap(), repeat = true)
        cloudTex = upload(createCloudBitmap(), repeat = false)
    }

    private fun upload(bitmap: Bitmap, repeat: Boolean): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val id = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        val wrap = if (repeat) GLES20.GL_REPEAT else GLES20.GL_CLAMP_TO_EDGE
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        bitmap.recycle()
        return id
    }

    private fun createGrassBitmap(): Bitmap {
        val sz = 256
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(66, 178, 78))
        val rng = Random(42)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // Soft sunlit dappled patches (wrapped cleanly across edges)
        for (i in 0 until 26) {
            val x = rng.nextFloat() * sz
            val y = rng.nextFloat() * sz
            val r = 24f + rng.nextFloat() * 34f
            val light = rng.nextBoolean()
            val col = if (light) Color.argb(65, 134, 224, 92) else Color.argb(55, 38, 128, 58)
            p.shader = RadialGradient(x, y, r, col, Color.TRANSPARENT, Shader.TileMode.CLAMP)
            c.drawCircle(x, y, r, p)
        }
        p.shader = null

        // Painted grass blade tufts
        p.strokeCap = Paint.Cap.ROUND
        for (i in 0 until 220) {
            val x = rng.nextFloat() * sz
            val y = rng.nextFloat() * sz
            val h = 7f + rng.nextFloat() * 11f
            p.strokeWidth = 1.6f + rng.nextFloat() * 1.4f
            p.color = when (i % 3) {
                0 -> Color.argb(110, 42, 138, 56)
                1 -> Color.argb(115, 126, 222, 86)
                else -> Color.argb(95, 92, 198, 74)
            }
            val lean = (rng.nextFloat() - 0.5f) * 6f
            c.drawLine(x, y, x + lean, y - h, p)
        }

        // Tiny sunny wildflowers
        for (i in 0 until 14) {
            val x = rng.nextFloat() * sz
            val y = rng.nextFloat() * sz
            p.color = when (i % 3) {
                0 -> Color.argb(210, 255, 240, 120)
                1 -> Color.argb(190, 255, 255, 255)
                else -> Color.argb(190, 255, 168, 214)
            }
            c.drawCircle(x, y, 2.4f, p)
            p.color = Color.argb(220, 255, 190, 40)
            c.drawCircle(x, y, 1.0f, p)
        }
        return bmp
    }

    private fun createStonePathBitmap(): Bitmap {
        val sz = 256
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(112, 126, 98)) // mossy mortar
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(101)
        val rows = 4
        val cols = 4
        val cellW = sz.toFloat() / cols
        val cellH = sz.toFloat() / rows
        for (r in 0 until rows) {
            val offX = if (r % 2 == 0) 0f else cellW * 0.5f
            for (k in -1..cols) {
                val x = k * cellW + offX + 4f
                val y = r * cellH + 4f
                val shade = rng.nextInt(-14, 16)
                p.color = Color.rgb(
                    (206 + shade).coerceIn(160, 235),
                    (194 + shade).coerceIn(150, 225),
                    (164 + shade).coerceIn(120, 200)
                )
                c.drawRoundRect(x, y, x + cellW - 8f, y + cellH - 8f, 10f, 10f, p)
                // Inner bevel highlight
                p.style = Paint.Style.STROKE
                p.strokeWidth = 2f
                p.color = Color.argb(75, 255, 250, 230)
                c.drawRoundRect(x + 2f, y + 2f, x + cellW - 10f, y + cellH - 10f, 8f, 8f, p)
                p.style = Paint.Style.FILL
            }
        }
        // Subtle moss flecks
        for (i in 0 until 28) {
            p.color = Color.argb(75, 76, 168, 72)
            c.drawCircle(rng.nextFloat() * sz, rng.nextFloat() * sz, 2f + rng.nextFloat() * 5f, p)
        }
        return bmp
    }

    private fun createWaterCausticsBitmap(): Bitmap {
        val sz = 256
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(18, 164, 214))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(77)
        // Soft deeper turquoise swirls
        for (i in 0 until 18) {
            val x = rng.nextFloat() * sz
            val y = rng.nextFloat() * sz
            val r = 28f + rng.nextFloat() * 38f
            p.shader = RadialGradient(x, y, r, Color.argb(90, 8, 114, 178), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            c.drawCircle(x, y, r, p)
        }
        // Bright dancing caustic ripple rings
        p.shader = null
        p.style = Paint.Style.STROKE
        for (i in 0 until 24) {
            val x = rng.nextFloat() * sz
            val y = rng.nextFloat() * sz
            val r = 14f + rng.nextFloat() * 24f
            p.strokeWidth = 2.6f
            p.color = Color.argb(95, 165, 248, 255)
            c.drawOval(x - r, y - r * 0.72f, x + r, y + r * 0.72f, p)
            p.strokeWidth = 1.2f
            p.color = Color.argb(120, 255, 255, 255)
            c.drawArc(x - r, y - r * 0.72f, x + r, y + r * 0.72f, 20f, 110f, false, p)
        }
        return bmp
    }

    private fun createCrateBitmap(): Bitmap {
        val sz = 256
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // Warm mahogany wood plank base
        p.shader = LinearGradient(0f, 0f, sz.toFloat(), sz.toFloat(), Color.rgb(196, 122, 42), Color.rgb(142, 78, 22), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, sz.toFloat(), sz.toFloat(), p)
        p.shader = null

        // Horizontal planks
        p.color = Color.argb(110, 84, 42, 12)
        p.strokeWidth = 4f
        for (y in 44 until sz step 44) {
            c.drawLine(0f, y.toFloat(), sz.toFloat(), y.toFloat(), p)
        }

        // Bold golden metal frame & corner rivets
        p.style = Paint.Style.STROKE
        p.strokeWidth = 28f
        p.color = Color.rgb(255, 206, 52)
        c.drawRect(14f, 14f, sz - 14f, sz - 14f, p)
        p.strokeWidth = 16f
        p.color = Color.rgb(255, 168, 22)
        c.drawLine(24f, 24f, sz - 24f, sz - 24f, p)
        p.style = Paint.Style.FILL

        // Corner bolts
        val boltPts = arrayOf(24f to 24f, sz - 24f to 24f, 24f to sz - 24f, sz - 24f to sz - 24f)
        for ((bx, by) in boltPts) {
            p.color = Color.rgb(120, 74, 10)
            c.drawCircle(bx, by, 9f, p)
            p.color = Color.rgb(255, 242, 160)
            c.drawCircle(bx - 2f, by - 2f, 5f, p)
        }

        // Glowing central star/lightning emblem
        p.shader = RadialGradient(sz / 2f, sz / 2f, 52f, Color.argb(230, 255, 248, 170), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawCircle(sz / 2f, sz / 2f, 52f, p)
        p.shader = null
        val path = Path().apply {
            moveTo(sz * 0.54f, sz * 0.28f)
            lineTo(sz * 0.36f, sz * 0.52f)
            lineTo(sz * 0.50f, sz * 0.52f)
            lineTo(sz * 0.44f, sz * 0.72f)
            lineTo(sz * 0.64f, sz * 0.46f)
            lineTo(sz * 0.50f, sz * 0.46f)
            close()
        }
        p.color = Color.rgb(255, 250, 210)
        c.drawPath(path, p)
        return bmp
    }

    private fun createPillarBitmap(): Bitmap {
        val sz = 256
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(198, 202, 210))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(55)
        // Carved masonry flutes
        for (x in 0 until sz step 32) {
            p.color = Color.argb(40, 90, 98, 118)
            c.drawRect(x.toFloat(), 0f, x + 10f, sz.toFloat(), p)
            p.color = Color.argb(55, 255, 255, 255)
            c.drawRect(x + 12f, 0f, x + 18f, sz.toFloat(), p)
        }
        // Horizontal band
        p.color = Color.argb(120, 128, 134, 150)
        c.drawRect(0f, sz * 0.44f, sz.toFloat(), sz * 0.54f, p)
        // Glowing ancient cyan rune dots
        p.color = Color.argb(190, 52, 224, 255)
        for (x in 16 until sz step 48) {
            c.drawCircle(x.toFloat(), sz * 0.49f, 5f, p)
        }
        // Subtle weathering
        for (i in 0 until 60) {
            p.color = Color.argb(30, 80, 90, 100)
            c.drawCircle(rng.nextFloat() * sz, rng.nextFloat() * sz, 2f + rng.nextFloat() * 5f, p)
        }
        return bmp
    }

    private fun createStormHexBitmap(): Bitmap {
        val sz = 256
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.argb(75, 168, 26, 255))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 3.2f

        val hexR = 26f
        val dx = hexR * 1.5f
        val dy = hexR * 1.732f
        val path = Path()
        for (col in -1..10) {
            for (row in -1..10) {
                val cx = col * dx
                val cy = row * dy + (if (col % 2 == 0) 0f else dy * 0.5f)
                path.reset()
                for (k in 0 until 6) {
                    val a = k * (PI / 3.0)
                    val px = cx + (cos(a) * hexR).toFloat()
                    val py = cy + (sin(a) * hexR).toFloat()
                    if (k == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                p.color = Color.argb(175, 255, 86, 210)
                c.drawPath(path, p)
            }
        }
        // Vertical lightning scan band
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(0f, 0f, 0f, sz.toFloat(), Color.argb(110, 255, 140, 255), Color.argb(20, 120, 0, 200), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, sz.toFloat(), sz.toFloat(), p)
        return bmp
    }

    private fun createGlowBitmap(): Bitmap {
        val sz = 128
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(
            sz / 2f, sz / 2f, sz / 2f,
            intArrayOf(
                Color.argb(255, 255, 255, 255),
                Color.argb(180, 255, 255, 255),
                Color.argb(48, 255, 255, 255),
                Color.argb(0, 255, 255, 255)
            ),
            floatArrayOf(0f, 0.28f, 0.65f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(sz / 2f, sz / 2f, sz / 2f, p)
        return bmp
    }

    private fun createSandBitmap(): Bitmap {
        val sz = 256
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(236, 214, 152))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(303)
        for (i in 0 until 260) {
            p.color = if (i % 2 == 0) Color.argb(55, 198, 164, 102) else Color.argb(65, 255, 244, 204)
            c.drawCircle(rng.nextFloat() * sz, rng.nextFloat() * sz, 1.5f + rng.nextFloat() * 3.5f, p)
        }
        return bmp
    }

    private fun createLeafBitmap(): Bitmap {
        val sz = 128
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(34, 146, 72))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(19)
        for (i in 0 until 95) {
            p.color = when (i % 3) {
                0 -> Color.argb(120, 20, 104, 48)
                1 -> Color.argb(135, 86, 206, 94)
                else -> Color.argb(110, 54, 174, 72)
            }
            c.drawCircle(rng.nextFloat() * sz, rng.nextFloat() * sz, 6f + rng.nextFloat() * 10f, p)
        }
        return bmp
    }

    private fun createCloudBitmap(): Bitmap {
        val sz = 128
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(sz / 2f, sz / 2f, sz / 2f, Color.argb(235, 255, 255, 255), Color.argb(0, 215, 236, 255), Shader.TileMode.CLAMP)
        c.drawCircle(sz / 2f, sz / 2f, sz / 2f, p)
        return bmp
    }
}
