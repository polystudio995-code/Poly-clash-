package com.example.game.security

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentId

const val OWNER_ADMIN_EMAIL = "sureshsumi0382@gmail.com"
const val OWNER_DISPLAY_NAME = "S.Akilamuthan"

enum class SecuritySeverity(val label: String, val colorHex: Long) {
    LOW("LOW", 0xFF81D4FA),
    MEDIUM("MEDIUM", 0xFFFFD54F),
    HIGH("HIGH", 0xFFFF8A65),
    CRITICAL("CRITICAL", 0xFFFF5252)
}

data class SecurityReport(
    @DocumentId val id: String = "",
    val reportedUid: String = "",
    val reportedName: String = "",
    val reporterUid: String = "",
    val roomCode: String = "GLOBAL",
    val reason: String = "",
    val severity: String = SecuritySeverity.HIGH.name,
    val details: String = "",
    val status: String = "OPEN",
    val createdAt: Timestamp? = null
) {
    fun severityEnum(): SecuritySeverity =
        SecuritySeverity.entries.firstOrNull { it.name == severity } ?: SecuritySeverity.HIGH
}

data class BannedPlayer(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val reason: String = "",
    val bannedBy: String = "",
    val createdAt: Timestamp? = null
)

data class SecurityCheckItem(
    val title: String,
    val detail: String,
    val ok: Boolean
)

data class LocalThreatEvent(
    val reportedUid: String,
    val reportedName: String,
    val roomCode: String,
    val reason: String,
    val severity: SecuritySeverity,
    val details: String,
    val timestampMs: Long = System.currentTimeMillis()
)

fun isOwnerAccount(user: FirebaseUser?): Boolean =
    user != null &&
        user.isEmailVerified &&
        user.email.equals(OWNER_ADMIN_EMAIL, ignoreCase = true)
