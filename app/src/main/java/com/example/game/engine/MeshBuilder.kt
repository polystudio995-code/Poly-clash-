package com.example.game.engine

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class MeshData(
    val vertexBuffer: FloatBuffer,
    val normalBuffer: FloatBuffer,
    val uvBuffer: FloatBuffer,
    val indexBuffer: ShortBuffer,
    val indexCount: Int
)

object MeshBuilder {

    fun createSphere(stacks: Int = 14, slices: Int = 20): MeshData {
        val verts = ArrayList<Float>()
        val norms = ArrayList<Float>()
        val uvs = ArrayList<Float>()
        val indices = ArrayList<Short>()

        for (i in 0..stacks) {
            val v = i.toFloat() / stacks
            val phi = PI * i / stacks
            val sinP = sin(phi).toFloat()
            val cosP = cos(phi).toFloat()
            for (j in 0..slices) {
                val u = j.toFloat() / slices
                val theta = 2.0 * PI * j / slices
                val sinT = sin(theta).toFloat()
                val cosT = cos(theta).toFloat()
                val x = cosT * sinP
                val y = cosP
                val z = sinT * sinP
                verts.add(x * 0.5f); verts.add(y * 0.5f); verts.add(z * 0.5f)
                norms.add(x); norms.add(y); norms.add(z)
                uvs.add(u); uvs.add(v)
            }
        }
        val stride = slices + 1
        for (i in 0 until stacks) {
            for (j in 0 until slices) {
                val a = (i * stride + j).toShort()
                val b = ((i + 1) * stride + j).toShort()
                val c = ((i + 1) * stride + j + 1).toShort()
                val d = (i * stride + j + 1).toShort()
                indices.add(a); indices.add(b); indices.add(d)
                indices.add(b); indices.add(c); indices.add(d)
            }
        }
        return pack(verts, norms, uvs, indices)
    }

    fun createCube(): MeshData {
        val v = floatArrayOf(
            -0.5f, -0.5f, 0.5f,  0.5f, -0.5f, 0.5f,  0.5f, 0.5f, 0.5f,  -0.5f, 0.5f, 0.5f,
            0.5f, -0.5f, -0.5f, -0.5f, -0.5f, -0.5f, -0.5f, 0.5f, -0.5f,  0.5f, 0.5f, -0.5f,
            -0.5f, 0.5f, 0.5f,   0.5f, 0.5f, 0.5f,   0.5f, 0.5f, -0.5f,  -0.5f, 0.5f, -0.5f,
            -0.5f, -0.5f, -0.5f, 0.5f, -0.5f, -0.5f, 0.5f, -0.5f, 0.5f,  -0.5f, -0.5f, 0.5f,
            0.5f, -0.5f, 0.5f,   0.5f, -0.5f, -0.5f, 0.5f, 0.5f, -0.5f,   0.5f, 0.5f, 0.5f,
            -0.5f, -0.5f, -0.5f, -0.5f, -0.5f, 0.5f, -0.5f, 0.5f, 0.5f,  -0.5f, 0.5f, -0.5f
        )
        val n = floatArrayOf(
            0f, 0f, 1f,  0f, 0f, 1f,  0f, 0f, 1f,  0f, 0f, 1f,
            0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f,
            0f, 1f, 0f,  0f, 1f, 0f,  0f, 1f, 0f,  0f, 1f, 0f,
            0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f,
            1f, 0f, 0f,  1f, 0f, 0f,  1f, 0f, 0f,  1f, 0f, 0f,
            -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f
        )
        val uv = ArrayList<Float>(48)
        val idx = ArrayList<Short>(36)
        for (f in 0 until 6) {
            uv.add(0f); uv.add(1f)
            uv.add(1f); uv.add(1f)
            uv.add(1f); uv.add(0f)
            uv.add(0f); uv.add(0f)
            val base = (f * 4).toShort()
            idx.add(base); idx.add((base + 1).toShort()); idx.add((base + 2).toShort())
            idx.add(base); idx.add((base + 2).toShort()); idx.add((base + 3).toShort())
        }
        return pack(v.toList(), n.toList(), uv, idx)
    }

    fun createCylinder(slices: Int = 20): MeshData {
        val verts = ArrayList<Float>()
        val norms = ArrayList<Float>()
        val uvs = ArrayList<Float>()
        val indices = ArrayList<Short>()

        for (j in 0..slices) {
            val u = j.toFloat() / slices
            val theta = 2.0 * PI * j / slices
            val cx = cos(theta).toFloat()
            val cz = sin(theta).toFloat()
            verts.add(cx * 0.5f); verts.add(-0.5f); verts.add(cz * 0.5f)
            norms.add(cx); norms.add(0f); norms.add(cz)
            uvs.add(u * 2f); uvs.add(1f)
            verts.add(cx * 0.5f); verts.add(0.5f); verts.add(cz * 0.5f)
            norms.add(cx); norms.add(0f); norms.add(cz)
            uvs.add(u * 2f); uvs.add(0f)
        }
        for (j in 0 until slices) {
            val a = (j * 2).toShort()
            val b = (j * 2 + 1).toShort()
            val c = (j * 2 + 3).toShort()
            val d = (j * 2 + 2).toShort()
            indices.add(a); indices.add(d); indices.add(b)
            indices.add(b); indices.add(d); indices.add(c)
        }

        val topCenter = (verts.size / 3).toShort()
        verts.add(0f); verts.add(0.5f); verts.add(0f)
        norms.add(0f); norms.add(1f); norms.add(0f)
        uvs.add(0.5f); uvs.add(0.5f)
        val topStart = verts.size / 3
        for (j in 0..slices) {
            val theta = 2.0 * PI * j / slices
            val cx = cos(theta).toFloat()
            val cz = sin(theta).toFloat()
            verts.add(cx * 0.5f); verts.add(0.5f); verts.add(cz * 0.5f)
            norms.add(0f); norms.add(1f); norms.add(0f)
            uvs.add(cx * 0.5f + 0.5f); uvs.add(cz * 0.5f + 0.5f)
        }
        for (j in 0 until slices) {
            indices.add(topCenter)
            indices.add((topStart + j + 1).toShort())
            indices.add((topStart + j).toShort())
        }

        val botCenter = (verts.size / 3).toShort()
        verts.add(0f); verts.add(-0.5f); verts.add(0f)
        norms.add(0f); norms.add(-1f); norms.add(0f)
        uvs.add(0.5f); uvs.add(0.5f)
        val botStart = verts.size / 3
        for (j in 0..slices) {
            val theta = 2.0 * PI * j / slices
            val cx = cos(theta).toFloat()
            val cz = sin(theta).toFloat()
            verts.add(cx * 0.5f); verts.add(-0.5f); verts.add(cz * 0.5f)
            norms.add(0f); norms.add(-1f); norms.add(0f)
            uvs.add(cx * 0.5f + 0.5f); uvs.add(cz * 0.5f + 0.5f)
        }
        for (j in 0 until slices) {
            indices.add(botCenter)
            indices.add((botStart + j).toShort())
            indices.add((botStart + j + 1).toShort())
        }
        return pack(verts, norms, uvs, indices)
    }

    fun createOpenCylinder(slices: Int = 56): MeshData {
        val verts = ArrayList<Float>()
        val norms = ArrayList<Float>()
        val uvs = ArrayList<Float>()
        val indices = ArrayList<Short>()
        for (j in 0..slices) {
            val u = j.toFloat() / slices
            val theta = 2.0 * PI * j / slices
            val cx = cos(theta).toFloat()
            val cz = sin(theta).toFloat()
            verts.add(cx); verts.add(0f); verts.add(cz)
            norms.add(cx); norms.add(0f); norms.add(cz)
            uvs.add(u * 10f); uvs.add(1f)
            verts.add(cx); verts.add(1f); verts.add(cz)
            norms.add(cx); norms.add(0f); norms.add(cz)
            uvs.add(u * 10f); uvs.add(0f)
        }
        for (j in 0 until slices) {
            val a = (j * 2).toShort()
            val b = (j * 2 + 1).toShort()
            val c = (j * 2 + 3).toShort()
            val d = (j * 2 + 2).toShort()
            indices.add(a); indices.add(d); indices.add(b)
            indices.add(b); indices.add(d); indices.add(c)
        }
        return pack(verts, norms, uvs, indices)
    }

    fun createCone(slices: Int = 16): MeshData {
        val verts = ArrayList<Float>()
        val norms = ArrayList<Float>()
        val uvs = ArrayList<Float>()
        val indices = ArrayList<Short>()

        val invLen = 1f / sqrt(1.25f)
        for (j in 0..slices) {
            val u = j.toFloat() / slices
            val theta = 2.0 * PI * j / slices
            val cx = cos(theta).toFloat()
            val cz = sin(theta).toFloat()
            verts.add(cx * 0.5f); verts.add(-0.5f); verts.add(cz * 0.5f)
            norms.add(cx * invLen); norms.add(0.5f * invLen); norms.add(cz * invLen)
            uvs.add(u); uvs.add(1f)
            verts.add(0f); verts.add(0.5f); verts.add(0f)
            norms.add(cx * invLen); norms.add(0.5f * invLen); norms.add(cz * invLen)
            uvs.add(u); uvs.add(0f)
        }
        for (j in 0 until slices) {
            val a = (j * 2).toShort()
            val b = (j * 2 + 1).toShort()
            val d = (j * 2 + 2).toShort()
            indices.add(a); indices.add(d); indices.add(b)
        }

        val botCenter = (verts.size / 3).toShort()
        verts.add(0f); verts.add(-0.5f); verts.add(0f)
        norms.add(0f); norms.add(-1f); norms.add(0f)
        uvs.add(0.5f); uvs.add(0.5f)
        val botStart = verts.size / 3
        for (j in 0..slices) {
            val theta = 2.0 * PI * j / slices
            val cx = cos(theta).toFloat()
            val cz = sin(theta).toFloat()
            verts.add(cx * 0.5f); verts.add(-0.5f); verts.add(cz * 0.5f)
            norms.add(0f); norms.add(-1f); norms.add(0f)
            uvs.add(cx * 0.5f + 0.5f); uvs.add(cz * 0.5f + 0.5f)
        }
        for (j in 0 until slices) {
            indices.add(botCenter)
            indices.add((botStart + j).toShort())
            indices.add((botStart + j + 1).toShort())
        }
        return pack(verts, norms, uvs, indices)
    }

    fun createDisc(slices: Int = 36): MeshData {
        val verts = ArrayList<Float>()
        val norms = ArrayList<Float>()
        val uvs = ArrayList<Float>()
        val indices = ArrayList<Short>()
        verts.add(0f); verts.add(0f); verts.add(0f)
        norms.add(0f); norms.add(1f); norms.add(0f)
        uvs.add(0.5f); uvs.add(0.5f)
        for (j in 0..slices) {
            val theta = 2.0 * PI * j / slices
            val cx = cos(theta).toFloat()
            val cz = sin(theta).toFloat()
            verts.add(cx); verts.add(0f); verts.add(cz)
            norms.add(0f); norms.add(1f); norms.add(0f)
            uvs.add(cx * 0.5f + 0.5f); uvs.add(cz * 0.5f + 0.5f)
        }
        for (j in 0 until slices) {
            indices.add(0)
            indices.add((j + 2).toShort())
            indices.add((j + 1).toShort())
        }
        return pack(verts, norms, uvs, indices)
    }

    fun createQuadXZ(): MeshData {
        val v = floatArrayOf(-0.5f, 0f, 0.5f, 0.5f, 0f, 0.5f, 0.5f, 0f, -0.5f, -0.5f, 0f, -0.5f)
        val n = floatArrayOf(0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f)
        val uv = floatArrayOf(0f, 1f, 1f, 1f, 1f, 0f, 0f, 0f)
        val idx = listOf<Short>(0, 1, 2, 0, 2, 3)
        return pack(v.toList(), n.toList(), uv.toList(), idx)
    }

    fun createRing(innerRadius: Float = 0.78f, outerRadius: Float = 1.0f, slices: Int = 40): MeshData {
        val verts = ArrayList<Float>()
        val norms = ArrayList<Float>()
        val uvs = ArrayList<Float>()
        val indices = ArrayList<Short>()
        for (j in 0..slices) {
            val u = j.toFloat() / slices
            val theta = 2.0 * PI * j / slices
            val cx = cos(theta).toFloat()
            val cz = sin(theta).toFloat()
            verts.add(cx * innerRadius); verts.add(0f); verts.add(cz * innerRadius)
            norms.add(0f); norms.add(1f); norms.add(0f)
            uvs.add(u); uvs.add(0f)
            verts.add(cx * outerRadius); verts.add(0f); verts.add(cz * outerRadius)
            norms.add(0f); norms.add(1f); norms.add(0f)
            uvs.add(u); uvs.add(1f)
        }
        for (j in 0 until slices) {
            val a = (j * 2).toShort()
            val b = (j * 2 + 1).toShort()
            val c = (j * 2 + 3).toShort()
            val d = (j * 2 + 2).toShort()
            indices.add(a); indices.add(d); indices.add(b)
            indices.add(b); indices.add(d); indices.add(c)
        }
        return pack(verts, norms, uvs, indices)
    }

    fun createTorus(majorR: Float = 0.5f, minorR: Float = 0.12f, majorSeg: Int = 24, minorSeg: Int = 10): MeshData {
        val verts = ArrayList<Float>()
        val norms = ArrayList<Float>()
        val uvs = ArrayList<Float>()
        val indices = ArrayList<Short>()
        for (i in 0..majorSeg) {
            val uu = i.toFloat() / majorSeg
            val u = 2.0 * PI * i / majorSeg
            val cu = cos(u).toFloat()
            val su = sin(u).toFloat()
            for (j in 0..minorSeg) {
                val vv = j.toFloat() / minorSeg
                val v = 2.0 * PI * j / minorSeg
                val cv = cos(v).toFloat()
                val sv = sin(v).toFloat()
                val r = majorR + minorR * cv
                verts.add(r * cu); verts.add(minorR * sv); verts.add(r * su)
                norms.add(cv * cu); norms.add(sv); norms.add(cv * su)
                uvs.add(uu); uvs.add(vv)
            }
        }
        val stride = minorSeg + 1
        for (i in 0 until majorSeg) {
            for (j in 0 until minorSeg) {
                val a = (i * stride + j).toShort()
                val b = ((i + 1) * stride + j).toShort()
                val c = ((i + 1) * stride + j + 1).toShort()
                val d = (i * stride + j + 1).toShort()
                indices.add(a); indices.add(b); indices.add(d)
                indices.add(b); indices.add(c); indices.add(d)
            }
        }
        return pack(verts, norms, uvs, indices)
    }

    fun createCrystal(): MeshData {
        val pts = arrayOf(
            floatArrayOf(0f, 0.72f, 0f),
            floatArrayOf(0f, -0.72f, 0f),
            floatArrayOf(0.45f, 0f, 0f),
            floatArrayOf(0f, 0f, 0.45f),
            floatArrayOf(-0.45f, 0f, 0f),
            floatArrayOf(0f, 0f, -0.45f)
        )
        val tris = arrayOf(
            intArrayOf(0, 3, 2), intArrayOf(0, 4, 3), intArrayOf(0, 5, 4), intArrayOf(0, 2, 5),
            intArrayOf(1, 2, 3), intArrayOf(1, 3, 4), intArrayOf(1, 4, 5), intArrayOf(1, 5, 2)
        )
        val verts = ArrayList<Float>()
        val norms = ArrayList<Float>()
        val uvs = ArrayList<Float>()
        val indices = ArrayList<Short>()
        var k: Short = 0
        for (t in tris) {
            val a = pts[t[0]]
            val b = pts[t[1]]
            val c = pts[t[2]]
            val ux = b[0] - a[0]; val uy = b[1] - a[1]; val uz = b[2] - a[2]
            val vx = c[0] - a[0]; val vy = c[1] - a[1]; val vz = c[2] - a[2]
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
            nx /= len; ny /= len; nz /= len
            val faceUvs = arrayOf(0.5f to 0f, 0f to 1f, 1f to 1f)
            for (fi in 0..2) {
                val p = when (fi) { 0 -> a; 1 -> b; else -> c }
                verts.add(p[0]); verts.add(p[1]); verts.add(p[2])
                norms.add(nx); norms.add(ny); norms.add(nz)
                uvs.add(faceUvs[fi].first); uvs.add(faceUvs[fi].second)
                indices.add(k++)
            }
        }
        return pack(verts, norms, uvs, indices)
    }

    private fun pack(verts: List<Float>, norms: List<Float>, uvs: List<Float>, indices: List<Short>): MeshData {
        val vb = ByteBuffer.allocateDirect(verts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        for (f in verts) vb.put(f)
        vb.position(0)

        val nb = ByteBuffer.allocateDirect(norms.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        for (f in norms) nb.put(f)
        nb.position(0)

        val tb = ByteBuffer.allocateDirect(uvs.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        for (f in uvs) tb.put(f)
        tb.position(0)

        val ib = ByteBuffer.allocateDirect(indices.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer()
        for (s in indices) ib.put(s)
        ib.position(0)

        return MeshData(vb, nb, tb, ib, indices.size)
    }
}
