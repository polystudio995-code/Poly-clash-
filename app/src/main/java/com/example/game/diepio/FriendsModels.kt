package com.example.game.diepio

import java.security.SecureRandom
import kotlin.math.abs

const val PLAYER_UID_LENGTH = 8

/**
 * Generates a unique, permanent 8-digit numeric player UID (10000000..99999999).
 */
fun generatePermanentPlayerUid(): String {
    val rnd = SecureRandom()
    val num = 10_000_000 + rnd.nextInt(90_000_000)
    return num.toString()
}

/**
 * Normalizes user-typed UID strings by stripping spaces, dashes, and non-digit characters.
 */
fun sanitizePlayerUid(raw: String): String =
    raw.filter { it.isDigit() }.take(PLAYER_UID_LENGTH)

fun isValidFriendUid(uid: String): Boolean {
    val clean = sanitizePlayerUid(uid)
    return clean.length == PLAYER_UID_LENGTH && clean.all { it.isDigit() }
}

fun formatUidForDisplay(uid: String): String {
    val clean = sanitizePlayerUid(uid)
    return if (clean.length == PLAYER_UID_LENGTH) {
        "${clean.substring(0, 4)}-${clean.substring(4, 8)}"
    } else {
        clean
    }
}

/**
 * Deterministically computes a shared server/match seed and lobby tag for a pair of friend UIDs,
 * ensuring both players converge onto the exact same match server/lobby regardless of who enters
 * whose UID first.
 */
fun computeSharedFriendMatchSeed(uidA: String, uidB: String): Int {
    val first = minOf(uidA, uidB)
    val second = maxOf(uidA, uidB)
    val combined = "$first:$second"
    var hash = 1125899906842597L
    for (ch in combined) {
        hash = 31L * hash + ch.code.toLong()
    }
    return (abs(hash % 98_999L) + 1_000L).toInt()
}

fun computeSharedFriendRoomCode(uidA: String, uidB: String): String {
    val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    var hash = abs(computeSharedFriendMatchSeed(uidA, uidB).toLong() * 2654435761L)
    val chars = CharArray(6)
    for (i in 0 until 6) {
        chars[i] = alphabet[(hash % alphabet.length).toInt()]
        hash /= alphabet.length
        if (hash == 0L) hash = (i + 7L) * 7919L
    }
    return String(chars)
}

/**
 * Deterministically picks the shared starting team for a friend pair inside any team mode so
 * both players entering each other's UID always land on the exact same team color together.
 */
fun computeSharedFriendTeam(uidA: String, uidB: String, mode: GameMode): TeamColor? {
    val active = mode.activeTeams()
    if (active.isEmpty()) return null
    if (mode == GameMode.BOSS_RAID) return TeamColor.BLUE
    val seed = computeSharedFriendMatchSeed(uidA, uidB)
    return active[abs(seed) % active.size]
}

data class FriendEntry(
    val uid: String,
    val label: String = "Friend",
    val addedAtMillis: Long = System.currentTimeMillis()
)

data class FriendPartyState(
    val myUid: String = "",
    val isGuestUid: Boolean = true,
    val activeFriendUid: String? = null,
    val lockedTeam: TeamColor? = null,
    val sharedServerSeed: Int = 0,
    val sharedLobbyCode: String = "",
    val savedFriends: List<FriendEntry> = emptyList(),
    val statusMessage: String? = null,
    val errorMessage: String? = null
) {
    val isInFriendParty: Boolean get() = !activeFriendUid.isNullOrBlank()
}
