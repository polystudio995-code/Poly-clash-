package com.example.game.diepio

import kotlin.math.floor

/**
 * Fixed simulation timestep constants shared by the render loop and physics engine
 * so 30Hz, 60Hz, 90Hz, and 120Hz+ displays run at the exact same speed.
 */
const val FIXED_SIM_DT = 1f / 60f
const val MAX_FRAME_DT = 0.05f
const val MAX_SUBSTEPS_PER_FRAME = 5

/**
 * Lightweight zero-allocation object pool backed by a pre-sized ArrayList stack.
 */
class EntityPool<T>(
    private val maxSize: Int,
    private val factory: () -> T
) {
    private val pool = ArrayList<T>(maxSize.coerceAtMost(256))

    val pooledCount: Int get() = pool.size

    fun prewarm(count: Int) {
        val target = count.coerceAtMost(maxSize)
        while (pool.size < target) {
            pool.add(factory())
        }
    }

    fun acquire(): T {
        val lastIdx = pool.size - 1
        return if (lastIdx >= 0) {
            pool.removeAt(lastIdx)
        } else {
            factory()
        }
    }

    fun release(item: T) {
        if (pool.size < maxSize) {
            pool.add(item)
        }
    }

    fun clearToPool(list: ArrayList<T>) {
        for (i in 0 until list.size) {
            release(list[i])
        }
        list.clear()
    }
}

/**
 * In-place O(n) list compaction that returns dead items directly to their pool
 * without allocating lambdas, iterators, or temporary arrays.
 */
inline fun <T> compactAndRecycle(
    list: ArrayList<T>,
    pool: EntityPool<T>,
    keep: (T) -> Boolean
) {
    var writeIdx = 0
    val size = list.size
    for (readIdx in 0 until size) {
        val item = list[readIdx]
        if (keep(item)) {
            if (writeIdx != readIdx) {
                list[writeIdx] = item
            }
            writeIdx++
        } else {
            pool.release(item)
        }
    }
    while (list.size > writeIdx) {
        list.removeAt(list.size - 1)
    }
}

/**
 * Reusable hit/explosion/KO spark particle managed by particlePool.
 */
class ParticleEntity(
    var x: Float = 0f,
    var y: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var radius: Float = 4f,
    var colorInt: Int = 0xFFFFFFFF.toInt(),
    var life: Float = 0f,
    var maxLife: Float = 0.35f,
    var alive: Boolean = false
) {
    fun reset(
        x: Float,
        y: Float,
        vx: Float,
        vy: Float,
        radius: Float,
        colorInt: Int,
        maxLife: Float
    ) {
        this.x = x
        this.y = y
        this.vx = vx
        this.vy = vy
        this.radius = radius
        this.colorInt = colorInt
        this.life = maxLife
        this.maxLife = maxLife.coerceAtLeast(0.05f)
        this.alive = true
    }
}

/**
 * Zero-allocation uniform spatial hash grid over the playable arena.
 *
 * Each entity is inserted strictly into the single cell containing its center point,
 * and callers expand query radii/bounds by the maximum entity radius of that layer.
 * This guarantees every entity is visited at most once per query with zero HashSet overhead.
 */
class SpatialGrid<T>(private val cellSize: Float = 220f) {
    private var invCellSize: Float = 1f / cellSize
    private var cols = 1
    private var rows = 1
    private var buckets: Array<ArrayList<T>> = Array(1) { ArrayList(8) }
    private var activeIndices = IntArray(64)
    private var activeCount = 0

    fun configure(worldWidth: Float, worldHeight: Float) {
        val maxDim = maxOf(worldWidth, worldHeight)
        val activeCellSize = when {
            maxDim >= 20000f -> maxOf(cellSize, 600f)
            maxDim >= 10000f -> maxOf(cellSize, 420f)
            else -> cellSize
        }
        val newInv = 1f / activeCellSize
        val newCols = (floor(worldWidth * newInv).toInt() + 1).coerceAtLeast(1)
        val newRows = (floor(worldHeight * newInv).toInt() + 1).coerceAtLeast(1)
        if (newCols == cols && newRows == rows && buckets.size == newCols * newRows && invCellSize == newInv) return
        invCellSize = newInv
        cols = newCols
        rows = newRows
        val total = cols * rows
        buckets = Array(total) { ArrayList(6) }
        activeIndices = IntArray(total)
        activeCount = 0
    }

    fun clear() {
        for (i in 0 until activeCount) {
            buckets[activeIndices[i]].clear()
        }
        activeCount = 0
    }

    fun insert(item: T, x: Float, y: Float) {
        val cx = floor(x * invCellSize).toInt().coerceIn(0, cols - 1)
        val cy = floor(y * invCellSize).toInt().coerceIn(0, rows - 1)
        val idx = cy * cols + cx
        val bucket = buckets[idx]
        if (bucket.isEmpty()) {
            if (activeCount < activeIndices.size) {
                activeIndices[activeCount++] = idx
            }
        }
        bucket.add(item)
    }

    inline fun forEachInBounds(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        action: (T) -> Unit
    ) {
        val c0 = cellCol(left)
        val c1 = cellCol(right)
        val r0 = cellRow(top)
        val r1 = cellRow(bottom)
        for (r in r0..r1) {
            val rowOffset = r * gridCols()
            for (c in c0..c1) {
                val bucket = bucketAt(rowOffset + c)
                val size = bucket.size
                for (i in 0 until size) {
                    action(bucket[i])
                }
            }
        }
    }

    inline fun forEachInRadius(
        cx: Float,
        cy: Float,
        radius: Float,
        action: (T) -> Unit
    ) {
        forEachInBounds(cx - radius, cy - radius, cx + radius, cy + radius, action)
    }

    @PublishedApi
    internal fun gridCols(): Int = cols

    @PublishedApi
    internal fun cellCol(x: Float): Int = floor(x * invCellSize).toInt().coerceIn(0, cols - 1)

    @PublishedApi
    internal fun cellRow(y: Float): Int = floor(y * invCellSize).toInt().coerceIn(0, rows - 1)

    @PublishedApi
    internal fun bucketAt(index: Int): ArrayList<T> = buckets[index]
}
