package com.example.game.diepio

import android.content.Context
import androidx.annotation.Keep
import com.example.R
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
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Firestore document model stored at `users/{uid}`.
 *
 * Uses nullable `Timestamp?` for server-managed timestamps so deserialization works
 * cleanly with `ServerTimestampBehavior.ESTIMATE` before server confirmation.
 */
@Keep
@IgnoreExtraProperties
data class PlayerUserData(
    val uid: String = "",
    val displayName: String = "Player",
    val bestScore: Int = 0,
    val level: Int = 1,
    val selectedTankClass: String = TankClass.TANK.name,
    val scrap: Int = 150,
    val trophies: Int = 60,
    val dailyKills: Int = 0,
    val selectedClan: String = ClanId.NOVA.name,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

/**
 * Repository for reading, saving, partially updating, and observing player data
 * in the Firestore `users` collection (`users/{uid}`).
 *
 * Always uses the project's named Firestore database via [create] (never the default DB).
 */
class UserProfileRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val usersCollection = db.collection(COLLECTION_USERS)

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Sign in with Google is required to access player data.")

    /**
     * Saves the signed-in player's profile data to `users/{uid}`.
     *
     * Creates the document with server-assigned `createdAt` and `updatedAt` on first save.
     * On subsequent saves, performs a partial `update()` so the immutable `createdAt` field
     * is preserved while updating mutable player fields and `updatedAt`.
     */
    suspend fun savePlayerData(data: PlayerUserData): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "$COLLECTION_USERS/$uid"
        return try {
            val docRef = usersCollection.document(uid)
            val safeName = data.displayName.trim().ifEmpty { "Player" }.take(20)
            val safeTankClass = sanitizeEnumToken(data.selectedTankClass, TankClass.TANK.name)
            val safeClan = sanitizeEnumToken(data.selectedClan, ClanId.NOVA.name)
            val existing = docRef.get().await()

            if (!existing.exists()) {
                val createPayload = hashMapOf<String, Any>(
                    "uid" to uid,
                    "displayName" to safeName,
                    "bestScore" to data.bestScore.coerceIn(0, 10_000_000),
                    "level" to data.level.coerceIn(0, 60),
                    "selectedTankClass" to safeTankClass,
                    "scrap" to data.scrap.coerceIn(0, 10_000_000),
                    "trophies" to data.trophies.coerceIn(0, 10_000_000),
                    "dailyKills" to data.dailyKills.coerceIn(0, 100_000),
                    "selectedClan" to safeClan,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            } else {
                val updatePayload = hashMapOf<String, Any>(
                    "displayName" to safeName,
                    "bestScore" to data.bestScore.coerceIn(0, 10_000_000),
                    "level" to data.level.coerceIn(0, 60),
                    "selectedTankClass" to safeTankClass,
                    "scrap" to data.scrap.coerceIn(0, 10_000_000),
                    "trophies" to data.trophies.coerceIn(0, 10_000_000),
                    "dailyKills" to data.dailyKills.coerceIn(0, 100_000),
                    "selectedClan" to safeClan,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(Exception(msg, e))
        }
    }

    /**
     * Reads the signed-in player's document from `users/{uid}`.
     * Returns `Result.success(null)` if the player has no profile document yet.
     */
    suspend fun readPlayerData(): Result<PlayerUserData?> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "$COLLECTION_USERS/$uid"
        return try {
            val snap = usersCollection.document(uid).get().await()
            if (!snap.exists()) {
                Result.success(null)
            } else {
                val parsed = snap.toObject(
                    PlayerUserData::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                Result.success(parsed)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = handleFirestoreError(e, OperationType.GET, path)
            Result.failure(Exception(msg, e))
        }
    }

    /**
     * Updates a subset of player fields on an existing `users/{uid}` document.
     * Null parameters are omitted so untouched fields remain unchanged.
     */
    suspend fun updatePlayerStats(
        displayName: String? = null,
        bestScore: Int? = null,
        level: Int? = null,
        selectedTankClass: String? = null,
        scrap: Int? = null,
        trophies: Int? = null,
        dailyKills: Int? = null,
        selectedClan: String? = null
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val fields = mutableMapOf<String, Any>()
        displayName?.let { fields["displayName"] = it.trim().ifEmpty { "Player" }.take(20) }
        bestScore?.let { fields["bestScore"] = it.coerceIn(0, 10_000_000) }
        level?.let { fields["level"] = it.coerceIn(0, 60) }
        selectedTankClass?.let { fields["selectedTankClass"] = sanitizeEnumToken(it, TankClass.TANK.name) }
        scrap?.let { fields["scrap"] = it.coerceIn(0, 10_000_000) }
        trophies?.let { fields["trophies"] = it.coerceIn(0, 10_000_000) }
        dailyKills?.let { fields["dailyKills"] = it.coerceIn(0, 100_000) }
        selectedClan?.let { fields["selectedClan"] = sanitizeEnumToken(it, ClanId.NOVA.name) }

        if (fields.isEmpty()) {
            return Result.success(Unit)
        }
        fields["updatedAt"] = FieldValue.serverTimestamp()

        val path = "$COLLECTION_USERS/$uid"
        return try {
            usersCollection.document(uid).update(fields).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(Exception(msg, e))
        }
    }

    /**
     * Observes real-time updates for `users/{uid}` as a cold [Flow].
     * Emits `null` when the UID is blank, the document does not exist, or access fails.
     */
    fun observePlayerData(uid: String): Flow<PlayerUserData?> = callbackFlow {
        if (uid.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val path = "$COLLECTION_USERS/$uid"
        val registration = usersCollection.document(uid).addSnapshotListener { snap, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.GET, path)
                trySend(null)
                return@addSnapshotListener
            }
            if (snap == null || !snap.exists()) {
                trySend(null)
            } else {
                val parsed = snap.toObject(
                    PlayerUserData::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                trySend(parsed)
            }
        }
        awaitClose { registration.remove() }
    }

    private fun sanitizeEnumToken(raw: String, fallback: String): String {
        val cleaned = raw.trim().uppercase().filter { it in 'A'..'Z' || it in '0'..'9' || it == '_' }.take(32)
        return cleaned.ifEmpty { fallback }
    }

    companion object {
        const val COLLECTION_USERS = "users"

        /**
         * Initializes [UserProfileRepository] bound to the project's named Firestore database.
         */
        fun create(context: Context): UserProfileRepository {
            val dbId = context.getString(R.string.firestore_database_id)
            return UserProfileRepository(FirebaseFirestore.getInstance(dbId))
        }
    }
}
