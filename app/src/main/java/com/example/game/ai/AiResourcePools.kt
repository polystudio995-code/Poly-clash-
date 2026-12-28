package com.example.game.ai

import java.util.ArrayDeque

/**
 * Lightweight, bounded object pools for AI streaming buffers, voice transcript buffers,
 * and request tracking tokens to minimize GC churn and prevent unbounded memory growth.
 */
class AiBufferPool(
    private val maxPooled: Int = 8,
    private val initialCapacity: Int = 256,
    private val maxRetainedCapacity: Int = 4096
) {
    private val lock = Any()
    private val pool = ArrayDeque<StringBuilder>(maxPooled)

    fun acquire(): StringBuilder {
        val sb = synchronized(lock) { pool.pollFirst() } ?: StringBuilder(initialCapacity)
        sb.setLength(0)
        return sb
    }

    fun release(sb: StringBuilder?) {
        if (sb == null) return
        sb.setLength(0)
        if (sb.capacity() > maxRetainedCapacity) {
            sb.trimToSize()
        }
        synchronized(lock) {
            if (pool.size < maxPooled) {
                pool.addLast(sb)
            }
        }
    }

    fun clear() {
        synchronized(lock) { pool.clear() }
    }
}

class AiRequestToken(
    var requestId: Long = 0L,
    var ownerUid: String = "",
    var startedAtMs: Long = 0L,
    var modelLabel: String = "",
    var active: Boolean = false
) {
    fun reset(requestId: Long, ownerUid: String, startedAtMs: Long) {
        this.requestId = requestId
        this.ownerUid = ownerUid
        this.startedAtMs = startedAtMs
        this.modelLabel = ""
        this.active = true
    }

    fun clear() {
        this.requestId = 0L
        this.ownerUid = ""
        this.startedAtMs = 0L
        this.modelLabel = ""
        this.active = false
    }
}

class AiRequestTokenPool(private val maxPooled: Int = 6) {
    private val lock = Any()
    private val pool = ArrayDeque<AiRequestToken>(maxPooled)

    fun acquire(requestId: Long, ownerUid: String, startedAtMs: Long): AiRequestToken {
        val token = synchronized(lock) { pool.pollFirst() } ?: AiRequestToken()
        token.reset(requestId, ownerUid, startedAtMs)
        return token
    }

    fun release(token: AiRequestToken?) {
        if (token == null) return
        token.clear()
        synchronized(lock) {
            if (pool.size < maxPooled) {
                pool.addLast(token)
            }
        }
    }

    fun clear() {
        synchronized(lock) { pool.clear() }
    }
}

/**
 * Shared bounded pools for the in-game AI Guide chat & voice subsystem.
 */
object AiResourcePools {
    const val MAX_CHAT_HISTORY = 60
    val textBuffers = AiBufferPool(maxPooled = 8, initialCapacity = 256, maxRetainedCapacity = 4096)
    val voiceBuffers = AiBufferPool(maxPooled = 4, initialCapacity = 160, maxRetainedCapacity = 2048)
    val requestTokens = AiRequestTokenPool(maxPooled = 6)

    fun clearAll() {
        textBuffers.clear()
        voiceBuffers.clear()
        requestTokens.clear()
    }
}
