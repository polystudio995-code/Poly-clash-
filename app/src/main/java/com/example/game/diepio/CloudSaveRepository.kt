package com.example.game.diepio

import androidx.annotation.Keep
import com.example.game.multiplayer.OperationType
import com.example.game.multiplayer.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class CloudSaveData(
    val uid: String = "",
    val playerName: String = "Player",
    val bestScore: Int = 0,
    val scrap: Int = 150,
    val trophies: Int = 60,
    val dailyKills: Int = 0,
    val dailyKey: Int = 0,
    val selectedClan: String = ClanId.NOVA.name,
    val equippedChassis: String = GarageChassis.STANDARD.name,
    val equippedTurret: String = GarageTurret.CLASSIC.name,
    val equippedGadget: String = GarageGadget.THRUSTER.name,
    val unlockedParts: List<String> = emptyList(),
    val achievements: List<String> = emptyList(),
    val equippedPetIds: List<String> = emptyList(),
    val ownedPetExpiryEntries: List<String> = emptyList(),
    val activePassPlan: String = "",
    val activePassExpiresAt: Long = 0L,
    val updatedAt: Timestamp? = null
)

class CloudSaveRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Sign in with Google is required for Cloud Save.")

    suspend fun saveProgress(data: CloudSaveData): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "cloudSaves/$uid"
        return try {
            val safePassPlan = data.activePassPlan.trim().take(48)
            val safePassExpiry = data.activePassExpiresAt.coerceIn(0L, 4_102_444_800_000L)
            val payload = hashMapOf<String, Any>(
                "uid" to uid,
                "playerName" to data.playerName.trim().ifEmpty { "Player" }.take(20),
                "bestScore" to data.bestScore.coerceIn(0, 10_000_000),
                "scrap" to data.scrap.coerceIn(0, 10_000_000),
                "trophies" to data.trophies.coerceIn(0, 10_000_000),
                "dailyKills" to data.dailyKills.coerceIn(0, 100_000),
                "dailyKey" to data.dailyKey.coerceIn(0, 9_999_999),
                "selectedClan" to data.selectedClan.take(32),
                "equippedChassis" to data.equippedChassis.take(32),
                "equippedTurret" to data.equippedTurret.take(32),
                "equippedGadget" to data.equippedGadget.take(32),
                "unlockedParts" to data.unlockedParts.distinct().take(64),
                "achievements" to data.achievements.distinct().take(64),
                "equippedPetIds" to data.equippedPetIds.distinct().take(MAX_EQUIPPED_PETS),
                "ownedPetExpiryEntries" to data.ownedPetExpiryEntries.distinct().take(PetTankType.entries.size),
                "activePassPlan" to safePassPlan,
                "activePassExpiresAt" to safePassExpiry,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("cloudSaves").document(uid).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(Exception(msg, e))
        }
    }

    suspend fun loadProgress(): Result<CloudSaveData?> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "cloudSaves/$uid"
        return try {
            val snap = db.collection("cloudSaves").document(uid).get().await()
            if (!snap.exists()) {
                Result.success(null)
            } else {
                val parsed = snap.toObject(CloudSaveData::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                val normalized = parsed?.copy(
                    activePassPlan = (snap.getString("activePassPlan") ?: parsed.activePassPlan).trim().take(48),
                    activePassExpiresAt = ((snap.get("activePassExpiresAt") as? Number)?.toLong() ?: parsed.activePassExpiresAt)
                        .coerceIn(0L, 4_102_444_800_000L)
                )
                Result.success(normalized)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = handleFirestoreError(e, OperationType.GET, path)
            Result.failure(Exception(msg, e))
        }
    }
}
