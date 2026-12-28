package com.example.game.security

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SecurityRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    fun observeMyBanStatus(uid: String): Flow<BannedPlayer?> = flow {
        require(uid.isNotBlank())
        emitAll(
            db.collection("bannedPlayers").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(BannedPlayer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(null)
                }
        )
    }

    fun observeReportsForOwner(): Flow<List<SecurityReport>> = flow {
        emitAll(
            db.collection("securityReports")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SecurityReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(emptyList())
                }
        )
    }

    fun observeBannedPlayersForOwner(): Flow<List<BannedPlayer>> = flow {
        emitAll(
            db.collection("bannedPlayers")
                .snapshots()
                .map { snap ->
                    snap.toObjects(BannedPlayer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(emptyList())
                }
        )
    }

    suspend fun submitAntiCheatReport(threat: LocalThreatEvent): Result<Unit> {
        val reporter = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        if (threat.reportedUid.isBlank()) return Result.failure(IllegalArgumentException("Blank target UID"))
        val safeRoom = threat.roomCode.trim().uppercase().let {
            if (it.matches(Regex("^[A-Z0-9]{6}$"))) it else "GLOBAL"
        }
        val docId = "rep_${System.currentTimeMillis()}_${threat.reportedUid.take(6).filter { it.isLetterOrDigit() }}"
        return try {
            db.collection("securityReports").document(docId)
                .set(
                    mapOf(
                        "reportedUid" to threat.reportedUid.take(128),
                        "reportedName" to AppSecurityGuard.sanitizeDisplayText(threat.reportedName, 24).ifEmpty { "Player" },
                        "reporterUid" to reporter.uid,
                        "roomCode" to safeRoom,
                        "reason" to threat.reason.take(48),
                        "severity" to threat.severity.name,
                        "details" to AppSecurityGuard.sanitizeDisplayText(threat.details, 240).ifEmpty { "Suspicious activity" },
                        "status" to "OPEN",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun banAndKickPlayer(
        targetUid: String,
        targetName: String,
        reason: String,
        roomCode: String? = null,
        reportId: String? = null
    ): Result<Unit> {
        val owner = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        if (!isOwnerAccount(owner)) return Result.failure(SecurityException("Owner access only"))
        val cleanUid = targetUid.trim()
        if (!cleanUid.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) {
            return Result.failure(IllegalArgumentException("Invalid player UID"))
        }
        return try {
            val batch = db.batch()
            val banRef = db.collection("bannedPlayers").document(cleanUid)
            batch.set(
                banRef,
                mapOf(
                    "uid" to cleanUid,
                    "displayName" to AppSecurityGuard.sanitizeDisplayText(targetName, 24).ifEmpty { "Cheater" },
                    "reason" to AppSecurityGuard.sanitizeDisplayText(reason, 160).ifEmpty { "Cheating detected" },
                    "bannedBy" to owner.uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            if (!reportId.isNullOrBlank()) {
                val repRef = db.collection("securityReports").document(reportId)
                batch.update(repRef, mapOf("status" to "BANNED"))
            }
            if (!roomCode.isNullOrBlank() && roomCode.matches(Regex("^[A-Z0-9]{6}$"))) {
                val playerRef = db.collection("rooms").document(roomCode).collection("players").document(cleanUid)
                batch.delete(playerRef)
            }
            batch.commit().await()

            // Remove hacker from room memberUids if still listed
            if (!roomCode.isNullOrBlank() && roomCode.matches(Regex("^[A-Z0-9]{6}$"))) {
                runCatching {
                    val roomRef = db.collection("rooms").document(roomCode)
                    val snap = roomRef.get().await()
                    val members = (snap.get("memberUids") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                    if (cleanUid in members && members.size > 1) {
                        roomRef.update(
                            mapOf(
                                "memberUids" to members.filter { it != cleanUid },
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun dismissReport(reportId: String): Result<Unit> {
        val owner = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        if (!isOwnerAccount(owner)) return Result.failure(SecurityException("Owner access only"))
        return try {
            db.collection("securityReports").document(reportId)
                .update(mapOf("status" to "DISMISSED"))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun unbanPlayer(uid: String): Result<Unit> {
        val owner = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        if (!isOwnerAccount(owner)) return Result.failure(SecurityException("Owner access only"))
        return try {
            db.collection("bannedPlayers").document(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
