package com.example.game.multiplayer

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class RoomStatus { LOBBY, PLAYING, FINISHED }

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class MultiplayerRoom(
    @DocumentId val id: String = "",
    val hostUid: String = "",
    val hostName: String = "",
    val roomCode: String = "",
    val gameMode: String = "TEAMS_4",
    val status: String = RoomStatus.LOBBY.name,
    val matchSeed: Long = 1024L,
    val maxPlayers: Long = 4L,
    val memberUids: List<String> = emptyList(),
    val privateRoom: Boolean = true,
    val protocolVersion: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): RoomStatus =
        RoomStatus.entries.firstOrNull { it.name == status } ?: RoomStatus.LOBBY
}

@Keep
@IgnoreExtraProperties
data class RoomPlayer(
    @DocumentId val id: String = "",
    val uid: String = "",
    val hostUid: String = "",
    val displayName: String = "Player",
    val team: String = "BLUE",
    val squadRole: String = "DPS",
    val ready: Boolean = false,
    val tankClass: String = "TANK",
    val chassis: String = "STANDARD",
    val turret: String = "CLASSIC",
    val x: Double = 1000.0,
    val y: Double = 1000.0,
    val angle: Double = 0.0,
    val hp: Double = 100.0,
    val maxHp: Double = 100.0,
    val score: Long = 0L,
    val level: Long = 1L,
    val kills: Long = 0L,
    val firing: Boolean = false,
    val alive: Boolean = true,
    val visibleTo: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomChatMessage(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val senderName: String = "Player",
    val team: String = "BLUE",
    val text: String = "",
    val channel: String = "TEAM",
    val type: String = "text",
    val audioUrl: String = "",
    val durationMs: Long = 0L,
    val visibleTo: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DirectChatMessage(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "Player",
    val type: String = "text",
    val text: String = "",
    val audioUrl: String = "",
    val durationMs: Long = 0L,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val timestamp: Timestamp? = null
)

data class ChatPeer(
    val uid: String,
    val name: String,
    val team: String = "BLUE"
)

fun buildDirectChatId(uidA: String, uidB: String): String {
    val cleanA = uidA.trim()
    val cleanB = uidB.trim()
    return listOf(cleanA, cleanB).sorted().joinToString("_")
}

data class LocalSyncSnapshot(
    val x: Float,
    val y: Float,
    val angle: Float,
    val hp: Float,
    val maxHp: Float,
    val score: Int,
    val level: Int,
    val kills: Int,
    val tankClass: String,
    val firing: Boolean,
    val alive: Boolean
)
