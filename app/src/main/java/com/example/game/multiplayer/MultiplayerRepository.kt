package com.example.game.multiplayer

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class MultiplayerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing multiplayer rooms.")

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) { append(chars[Random.nextInt(chars.length)]) }
        }
    }

    private fun sanitizeName(raw: String): String =
        raw.trim().ifEmpty { "Player" }.take(20)

    private fun normalizeCode(raw: String): String =
        raw.trim().uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }.take(6)

    fun observeMyRooms(uid: String): Flow<List<MultiplayerRoom>> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "rooms"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(MultiplayerRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.statusEnum() != RoomStatus.FINISHED }
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val logErr = firestoreError ?: (error as? Exception)
                    if (logErr != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(logErr, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeRoom(roomCode: String, uid: String): Flow<MultiplayerRoom?> = flow {
        val code = normalizeCode(roomCode)
        require(code.length == 6) { "Invalid room code" }
        val path = "rooms/$code"
        emitAll(
            db.collection("rooms").document(code)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(MultiplayerRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val logErr = firestoreError ?: (error as? Exception)
                    if (logErr != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(logErr, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeRoomPlayers(roomCode: String, uid: String): Flow<List<RoomPlayer>> = flow {
        val code = normalizeCode(roomCode)
        require(code.length == 6 && uid.isNotBlank()) { "Invalid room code or UID" }
        val path = "rooms/$code/players"
        emitAll(
            db.collection("rooms").document(code).collection("players")
                .whereArrayContains("visibleTo", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(RoomPlayer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val logErr = firestoreError ?: (error as? Exception)
                    if (logErr != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(logErr, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createRoom(
        displayName: String,
        gameMode: String,
        team: String,
        squadRole: String,
        chassis: String,
        turret: String,
        maxPlayers: Int,
        privateRoom: Boolean
    ): Result<MultiplayerRoom> {
        var docPath = "rooms"
        return try {
            val uid = requireUserId()
            val cleanName = sanitizeName(displayName)
            val safeMax = maxPlayers.coerceIn(2, 8)
            var code = generateRoomCode()
            // Avoid rare room code collisions
            repeat(3) {
                val existing = db.collection("rooms").document(code).get().await()
                if (!existing.exists()) return@repeat
                code = generateRoomCode()
            }
            val seed = Random.nextInt(1000, 999999).toLong()
            val roomRef = db.collection("rooms").document(code)
            val playerRef = roomRef.collection("players").document(uid)
            docPath = roomRef.path

            val roomPayload = mapOf(
                "hostUid" to uid,
                "hostName" to cleanName,
                "roomCode" to code,
                "gameMode" to gameMode,
                "status" to RoomStatus.LOBBY.name,
                "matchSeed" to seed,
                "maxPlayers" to safeMax.toLong(),
                "memberUids" to listOf(uid),
                "privateRoom" to privateRoom,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val playerPayload = mapOf(
                "uid" to uid,
                "hostUid" to uid,
                "displayName" to cleanName,
                "team" to team,
                "squadRole" to squadRole,
                "ready" to true,
                "tankClass" to "TANK",
                "chassis" to chassis,
                "turret" to turret,
                "x" to 1600.0,
                "y" to 1600.0,
                "angle" to 0.0,
                "hp" to 100.0,
                "maxHp" to 100.0,
                "score" to 0L,
                "level" to 0L,
                "kills" to 0L,
                "firing" to false,
                "alive" to true,
                "visibleTo" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val batch = db.batch()
            batch.set(roomRef, roomPayload)
            batch.set(playerRef, playerPayload)
            batch.commit().await()

            Result.success(
                MultiplayerRoom(
                    id = code,
                    hostUid = uid,
                    hostName = cleanName,
                    roomCode = code,
                    gameMode = gameMode,
                    status = RoomStatus.LOBBY.name,
                    matchSeed = seed,
                    maxPlayers = safeMax.toLong(),
                    memberUids = listOf(uid),
                    privateRoom = privateRoom
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinRoom(
        rawCode: String,
        displayName: String,
        team: String,
        squadRole: String,
        chassis: String,
        turret: String
    ): Result<MultiplayerRoom> {
        val code = normalizeCode(rawCode)
        val docPath = "rooms/$code"
        return try {
            val uid = requireUserId()
            require(code.length == 6) { "Enter a 6-character room code." }
            val roomRef = db.collection("rooms").document(code)
            val snap = roomRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("Room $code not found."))
            }
            val room = snap.toObject(MultiplayerRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Unable to load room $code."))

            // Already a member — rejoin cleanly
            if (uid in room.memberUids) {
                return Result.success(room)
            }
            if (room.statusEnum() != RoomStatus.LOBBY) {
                return Result.failure(IllegalStateException("Match in $code already started."))
            }
            if (room.memberUids.size >= room.maxPlayers.toInt()) {
                return Result.failure(IllegalStateException("Room $code is full (${room.maxPlayers} max)."))
            }

            val updatedMembers = (room.memberUids + uid).distinct().take(8)
            val playerRef = roomRef.collection("players").document(uid)
            val cleanName = sanitizeName(displayName)

            val playerPayload = mapOf(
                "uid" to uid,
                "hostUid" to room.hostUid,
                "displayName" to cleanName,
                "team" to team,
                "squadRole" to squadRole,
                "ready" to false,
                "tankClass" to "TANK",
                "chassis" to chassis,
                "turret" to turret,
                "x" to 1600.0,
                "y" to 1600.0,
                "angle" to 0.0,
                "hp" to 100.0,
                "maxHp" to 100.0,
                "score" to 0L,
                "level" to 0L,
                "kills" to 0L,
                "firing" to false,
                "alive" to true,
                "visibleTo" to updatedMembers,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val batch = db.batch()
            batch.update(
                roomRef,
                mapOf(
                    "memberUids" to updatedMembers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(playerRef, playerPayload)
            batch.commit().await()

            Result.success(room.copy(memberUids = updatedMembers))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Called automatically by the host whenever memberUids changes so every player doc's
     * denormalized visibleTo array stays 1:1 with room membership (zero get() in allow list).
     */
    suspend fun syncPlayerVisibleTo(roomCode: String, members: List<String>, playerDocs: List<RoomPlayer>): Result<Unit> {
        val code = normalizeCode(roomCode)
        val path = "rooms/$code/players"
        return try {
            val uid = requireUserId()
            val bounded = members.distinct().take(8)
            val outOfSync = playerDocs.filter { it.hostUid == uid && it.visibleTo.toSet() != bounded.toSet() }
            if (outOfSync.isEmpty()) return Result.success(Unit)
            val batch = db.batch()
            for (p in outOfSync) {
                val pRef = db.collection("rooms").document(code).collection("players").document(p.uid)
                batch.update(
                    pRef,
                    mapOf(
                        "visibleTo" to bounded,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMyLobbyLoadout(
        roomCode: String,
        displayName: String,
        team: String,
        squadRole: String,
        ready: Boolean,
        chassis: String,
        turret: String
    ): Result<Unit> {
        val code = normalizeCode(roomCode)
        var path = "rooms/$code/players"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("rooms").document(code).collection("players").document(uid)
            path = docRef.path
            docRef.update(
                mapOf(
                    "displayName" to sanitizeName(displayName),
                    "team" to team,
                    "squadRole" to squadRole,
                    "ready" to ready,
                    "chassis" to chassis,
                    "turret" to turret,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateRoomSettings(
        roomCode: String,
        gameMode: String,
        maxPlayers: Int,
        privateRoom: Boolean
    ): Result<Unit> {
        val code = normalizeCode(roomCode)
        val path = "rooms/$code"
        return try {
            requireUserId()
            db.collection("rooms").document(code).update(
                mapOf(
                    "gameMode" to gameMode,
                    "maxPlayers" to maxPlayers.coerceIn(2, 8).toLong(),
                    "privateRoom" to privateRoom,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun startMatch(roomCode: String, matchSeed: Long): Result<Unit> {
        val code = normalizeCode(roomCode)
        val path = "rooms/$code"
        return try {
            requireUserId()
            db.collection("rooms").document(code).update(
                mapOf(
                    "status" to RoomStatus.PLAYING.name,
                    "matchSeed" to matchSeed.coerceIn(1L, 9999999L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun finishMatch(roomCode: String): Result<Unit> {
        val code = normalizeCode(roomCode)
        val path = "rooms/$code"
        return try {
            requireUserId()
            db.collection("rooms").document(code).update(
                mapOf(
                    "status" to RoomStatus.FINISHED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveRoom(roomCode: String, room: MultiplayerRoom): Result<Unit> {
        val code = normalizeCode(roomCode)
        val path = "rooms/$code"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(code)
            if (room.hostUid == uid) {
                // Host closes the room cleanly when leaving
                roomRef.collection("players").document(uid).delete().await()
                roomRef.delete().await()
            } else {
                val updated = room.memberUids.filter { it != uid }
                val batch = db.batch()
                batch.delete(roomRef.collection("players").document(uid))
                if (updated.isNotEmpty()) {
                    batch.update(
                        roomRef,
                        mapOf(
                            "memberUids" to updated,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun pushLiveState(roomCode: String, snapshot: LocalSyncSnapshot): Result<Unit> {
        val code = normalizeCode(roomCode)
        var path = "rooms/$code/players"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("rooms").document(code).collection("players").document(uid)
            path = docRef.path
            val safeMaxHp = snapshot.maxHp.toDouble().coerceIn(1.0, 3000.0)
            val safeHp = snapshot.hp.toDouble().coerceIn(0.0, safeMaxHp)
            docRef.update(
                mapOf(
                    "x" to snapshot.x.toDouble().coerceIn(0.0, 24500.0),
                    "y" to snapshot.y.toDouble().coerceIn(0.0, 24500.0),
                    "angle" to snapshot.angle.toDouble().coerceIn(-10.0, 10.0),
                    "hp" to safeHp,
                    "maxHp" to safeMaxHp,
                    "score" to snapshot.score.coerceIn(0, 1500000).toLong(),
                    "level" to snapshot.level.coerceIn(0, 60).toLong(),
                    "kills" to snapshot.kills.coerceIn(0, 500).toLong(),
                    "tankClass" to snapshot.tankClass.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' || it == '_' }.ifEmpty { "TANK" }.take(32),
                    "firing" to snapshot.firing,
                    "alive" to snapshot.alive,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeRoomMessages(roomCode: String, uid: String): Flow<List<RoomChatMessage>> = flow {
        val code = normalizeCode(roomCode)
        require(code.length == 6 && uid.isNotBlank()) { "Invalid room code or UID" }
        val path = "rooms/$code/messages"
        emitAll(
            db.collection("rooms").document(code).collection("messages")
                .whereArrayContains("visibleTo", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(RoomChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                        .takeLast(60)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val logErr = firestoreError ?: (error as? Exception)
                    if (logErr != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(logErr, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun newRoomMessageId(roomCode: String): String {
        val code = normalizeCode(roomCode)
        return db.collection("rooms").document(code).collection("messages").document().id
    }

    fun newDirectMessageId(chatId: String): String {
        return db.collection("direct_chats").document(chatId).collection("messages").document().id
    }

    suspend fun sendRoomMessage(
        roomCode: String,
        senderName: String,
        team: String,
        text: String,
        channel: String,
        visibleTo: List<String>,
        type: String = "text",
        audioUrl: String = "",
        durationMs: Long = 0L,
        presetMessageId: String? = null
    ): Result<Unit> {
        val code = normalizeCode(roomCode)
        val safeType = if (type == "voice") "voice" else "text"
        val cleanText = if (safeType == "voice") {
            text.trim().ifEmpty { "Voice message (${formatVoiceDuration(durationMs)})" }.take(140)
        } else {
            text.trim().take(140)
        }
        if (safeType == "text" && cleanText.isEmpty()) return Result.success(Unit)
        if (safeType == "voice" && audioUrl.isBlank()) {
            return Result.failure(IllegalArgumentException("Voice message URL is empty."))
        }
        var path = "rooms/$code/messages"
        return try {
            val uid = requireUserId()
            val safeChannel = if (channel == "ALL") "ALL" else "TEAM"
            val safeVisible = (visibleTo + uid).distinct().take(8)
            val safeTeam = if (team in listOf("BLUE", "RED", "PURPLE", "GREEN")) team else "BLUE"
            val safeDuration = if (safeType == "voice") durationMs.coerceIn(200L, 60_000L) else 0L
            val msgRef = if (!presetMessageId.isNullOrBlank()) {
                db.collection("rooms").document(code).collection("messages").document(presetMessageId)
            } else {
                db.collection("rooms").document(code).collection("messages").document()
            }
            path = msgRef.path
            val payload = mapOf(
                "senderUid" to uid,
                "senderName" to sanitizeName(senderName),
                "team" to safeTeam,
                "text" to cleanText,
                "channel" to safeChannel,
                "type" to safeType,
                "audioUrl" to if (safeType == "voice") audioUrl.take(1024) else "",
                "durationMs" to safeDuration,
                "visibleTo" to safeVisible,
                "createdAt" to FieldValue.serverTimestamp()
            )
            msgRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeDirectMessages(chatId: String, uid: String): Flow<List<DirectChatMessage>> = flow {
        require(chatId.isNotBlank() && uid.isNotBlank()) { "Invalid chatId or UID" }
        val path = "direct_chats/$chatId/messages"
        emitAll(
            db.collection("direct_chats").document(chatId).collection("messages")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(DirectChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.timestamp?.toDate()?.time ?: Long.MAX_VALUE }
                        .takeLast(80)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val logErr = firestoreError ?: (error as? Exception)
                    if (logErr != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(logErr, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun sendDirectMessage(
        peerUid: String,
        senderName: String,
        type: String = "text",
        text: String = "",
        audioUrl: String = "",
        durationMs: Long = 0L,
        presetMessageId: String? = null
    ): Result<Unit> {
        val safeType = if (type == "voice") "voice" else "text"
        val cleanText = if (safeType == "voice") {
            text.trim().ifEmpty { "Voice message (${formatVoiceDuration(durationMs)})" }.take(140)
        } else {
            text.trim().take(140)
        }
        if (safeType == "text" && cleanText.isEmpty()) return Result.success(Unit)
        if (safeType == "voice" && audioUrl.isBlank()) {
            return Result.failure(IllegalArgumentException("Voice message URL is empty."))
        }
        var path = "direct_chats"
        return try {
            val uid = requireUserId()
            val cleanPeer = peerUid.trim()
            require(cleanPeer.isNotEmpty() && cleanPeer != uid) { "Invalid direct chat recipient." }
            val chatId = buildDirectChatId(uid, cleanPeer)
            val members = listOf(uid, cleanPeer).sorted()
            val safeDuration = if (safeType == "voice") durationMs.coerceIn(200L, 60_000L) else 0L
            val msgRef = if (!presetMessageId.isNullOrBlank()) {
                db.collection("direct_chats").document(chatId).collection("messages").document(presetMessageId)
            } else {
                db.collection("direct_chats").document(chatId).collection("messages").document()
            }
            path = msgRef.path
            val payload = mapOf(
                "senderId" to uid,
                "senderName" to sanitizeName(senderName),
                "type" to safeType,
                "text" to cleanText,
                "audioUrl" to if (safeType == "voice") audioUrl.take(1024) else "",
                "durationMs" to safeDuration,
                "memberUids" to members,
                "timestamp" to FieldValue.serverTimestamp()
            )
            msgRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
