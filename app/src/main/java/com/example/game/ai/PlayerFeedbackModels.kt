package com.example.game.ai

import android.content.Context
import android.util.Base64
import android.util.Log
import androidx.annotation.Keep
import com.example.game.security.isOwnerAccount
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

enum class FeedbackCategory(val firestoreValue: String, val label: String) {
    NEW_TANK_IDEA("NEW_TANK_IDEA", "New Tank Idea"),
    BALANCE_GAMEPLAY("BALANCE_GAMEPLAY", "Balance/Gameplay"),
    BUG_REPORT("BUG_REPORT", "Bug Report"),
    OTHER("OTHER", "Other");

    companion object {
        fun fromWire(value: String?): FeedbackCategory =
            entries.firstOrNull { it.firestoreValue.equals(value, ignoreCase = true) } ?: OTHER
    }
}

@Keep
@IgnoreExtraProperties
data class PlayerFeedbackItem(
    @DocumentId val id: String = "",
    val submitterUid: String = "",
    val playerName: String = "Guest",
    val language: String = "en",
    val category: String = FeedbackCategory.OTHER.firestoreValue,
    val rawMessage: String = "",
    val summary: String = "",
    val reviewed: Boolean = false,
    val createdAt: Timestamp? = null
) {
    fun categoryEnum(): FeedbackCategory = FeedbackCategory.fromWire(category)

    fun formattedDate(): String {
        val ms = createdAt?.toDate()?.time ?: System.currentTimeMillis()
        return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(ms))
    }

    fun toAiStudioPrompt(): String = buildString {
        appendLine("Implement the following player feedback for Poly Clash:")
        appendLine("- Category: ${categoryEnum().label}")
        appendLine("- Summary: $summary")
        appendLine("- Player note (${language.uppercase(Locale.US)}): \"$rawMessage\"")
        append("Preserve existing object pooling, controls, and mobile/TV responsiveness.")
    }
}

data class CapturedFeedback(
    val category: FeedbackCategory,
    val language: String,
    val rawMessage: String,
    val summary: String,
    val confirmationReply: String
)

object FeedbackClassifier {
    private val TANK_IDEA_EN = Regex(
        "\\b(new\\s+tank|add\\s+(a\\s+)?(new\\s+)?tank|tank\\s+idea|create\\s+(a\\s+)?tank|should\\s+have\\s+a\\s+tank|cool\\s+tank|custom\\s+tank|if\\s+it\\s+had\\s+.+would\\s+be\\s+cool)\\b",
        RegexOption.IGNORE_CASE
    )
    private val BUG_EN = Regex(
        "\\b(bug|glitch|crash|freezing|freeze|lagging|stuck|broken|not\\s+working|doesn'?t\\s+work|fix\\s+(this|the|a)\\s+(bug|glitch|issue)|error|passing\\s+through|hitbox\\s+broken)\\b",
        RegexOption.IGNORE_CASE
    )
    private val BALANCE_EN = Regex(
        "\\b(buff|nerf|too\\s+strong|too\\s+weak|overpowered|op\\b|underpowered|balance|rework|cooldown|damage\\s+should|speed\\s+should|add\\s+(a\\s+)?(new\\s+)?(mode|feature|map|boss|ability|skill|pet)|suggestion|idea|feedback|improve|make\\s+it)\\b",
        RegexOption.IGNORE_CASE
    )

    private val TANK_IDEA_TA = listOf("புதிய டேங்க்", "டேங்க் சேர்", "டேங்க் யோசனை", "tank சேர்")
    private val BUG_TA = listOf("பக்", "பிழை", "கிராஷ்", "லேக்", "சரி செய்", "வேலை செய்யவில்லை", "ஹேங்")
    private val BALANCE_TA = listOf("வலிமை", "குறை", "அதிகரி", "யோசனை", "பரிந்துரை", "மேம்படுத்து", "புதிய அம்சம்")

    private val TANK_IDEA_HI = listOf("नया टैंक", "टैंक जोड़ें", "टैंक आइडिया", "नया टेंक")
    private val BUG_HI = listOf("बग", "क्रैश", "लैग", "ठीक करें", "काम नहीं कर रहा", "एरर")
    private val BALANCE_HI = listOf("बफ", "नर्फ", "सुझाव", "आइडिया", "नया फीचर", "बैलेंस", "सुधार")

    fun detectLanguageCode(text: String, selected: GuideLanguage): String {
        val requested = GuideLanguage.detectSwitchRequest(text)
        if (requested != null) return requested.shortCode()
        for (ch in text) {
            when (ch) {
                in '\u0B80'..'\u0BFF' -> return "ta"
                in '\u0900'..'\u097F' -> return "hi"
                in '\u0C00'..'\u0C7F' -> return "te"
                in '\u0D00'..'\u0D7F' -> return "ml"
                in '\u0C80'..'\u0CFF' -> return "kn"
                in '\u0600'..'\u06FF' -> return "ar"
            }
        }
        return when (selected) {
            GuideLanguage.TAMIL -> "ta"
            GuideLanguage.HINDI -> "hi"
            GuideLanguage.ENGLISH -> "en"
            GuideLanguage.AUTO -> Locale.getDefault().language.lowercase(Locale.US).take(8).ifBlank { "en" }
        }
    }

    fun tryCapture(rawText: String, selectedLang: GuideLanguage): CapturedFeedback? {
        val clean = rawText.trim()
        if (clean.length < 8) return null
        val low = clean.lowercase(Locale.US)
        // Skip pure questions asking how existing mechanics work
        val startsLikeQuestion = low.startsWith("what ") || low.startsWith("how ") ||
            low.startsWith("who ") || low.startsWith("where ") || low.startsWith("which ")
        val explicitSuggest = low.contains("add ") || low.contains("fix ") ||
            low.contains("buff") || low.contains("nerf") || low.contains("bug") ||
            low.contains("idea") || low.contains("suggest") || low.contains("would be cool")

        if (startsLikeQuestion && !explicitSuggest) return null

        val category = when {
            TANK_IDEA_EN.containsMatchIn(clean) || TANK_IDEA_TA.any { clean.contains(it) } || TANK_IDEA_HI.any { clean.contains(it) } ->
                FeedbackCategory.NEW_TANK_IDEA
            BUG_EN.containsMatchIn(clean) || BUG_TA.any { clean.contains(it) } || BUG_HI.any { clean.contains(it) } ->
                FeedbackCategory.BUG_REPORT
            BALANCE_EN.containsMatchIn(clean) || BALANCE_TA.any { clean.contains(it) } || BALANCE_HI.any { clean.contains(it) } ->
                FeedbackCategory.BALANCE_GAMEPLAY
            else -> return null
        }

        val lang = detectLanguageCode(clean, selectedLang)
        val summary = buildSummary(clean, category)
        val reply = confirmationFor(category, lang)
        return CapturedFeedback(
            category = category,
            language = lang,
            rawMessage = clean.take(360),
            summary = summary,
            confirmationReply = reply
        )
    }

    private fun buildSummary(raw: String, category: FeedbackCategory): String {
        val singleLine = raw.replace(Regex("\\s+"), " ").trim()
        val clipped = if (singleLine.length <= 108) singleLine else singleLine.take(105).trimEnd() + "..."
        return "${category.label}: $clipped".take(140)
    }

    private fun confirmationFor(category: FeedbackCategory, lang: String): String = when (lang) {
        "ta" -> when (category) {
            FeedbackCategory.NEW_TANK_IDEA -> "நன்றி! உங்கள் புதிய டேங்க் யோசனையை டெவலப்பருக்கு நேரடியாக அனுப்பிவிட்டேன்."
            FeedbackCategory.BUG_REPORT -> "தகவலுக்கு நன்றி! இந்த பிழைப் புகாரை டெவலப்பருக்கு அனுப்பிவிட்டேன்."
            else -> "நன்றி! உங்கள் கருத்தை டெவலப்பருக்கு நேரடியாக அனுப்பிவிட்டேன்."
        }
        "hi" -> when (category) {
            FeedbackCategory.NEW_TANK_IDEA -> "शुक्रिया! मैंने आपका नया टैंक आइडिया सीधे डेवलपर को भेज दिया है।"
            FeedbackCategory.BUG_REPORT -> "बताने के लिए शुक्रिया! मैंने यह बग रिपोर्ट डेवलपर को भेज दी है।"
            else -> "शुक्रिया! मैंने आपका सुझाव सीधे डेवलपर को भेज दिया है।"
        }
        else -> when (category) {
            FeedbackCategory.NEW_TANK_IDEA -> "Got it! I've sent your tank idea directly to the developer."
            FeedbackCategory.BUG_REPORT -> "Thanks for reporting! I've sent that bug report directly to the developer."
            else -> "Got it! I've sent your gameplay feedback directly to the developer."
        }
    }
}

/**
 * Local salted PBKDF2-SHA256 PIN lock for the Owner Feedback Inbox (never stores plaintext).
 * Paired with strict server-side Firestore isOwner() authentication.
 */
object OwnerPinStore {
    private const val PREFS = "poly_clash_owner_inbox_lock"
    private const val KEY_HASH = "pin_hash_b64"
    private const val KEY_SALT = "pin_salt_b64"
    private const val ITERATIONS = 12_000

    fun isPinConfigured(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_HASH, null) != null

    fun setPin(context: Context, pin: String): Boolean {
        val clean = pin.trim()
        if (clean.length < 4 || clean.length > 24) return false
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = derive(clean, salt)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(KEY_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
            .apply()
        return true
    }

    fun verifyPin(context: Context, pin: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val saltB64 = prefs.getString(KEY_SALT, null) ?: return false
        val hashB64 = prefs.getString(KEY_HASH, null) ?: return false
        val salt = runCatching { Base64.decode(saltB64, Base64.NO_WRAP) }.getOrNull() ?: return false
        val expected = runCatching { Base64.decode(hashB64, Base64.NO_WRAP) }.getOrNull() ?: return false
        val candidate = derive(pin.trim(), salt)
        return MessageDigest.isEqual(expected, candidate)
    }

    private fun derive(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }
}

object FeedbackExporter {
    fun toJson(items: List<PlayerFeedbackItem>): String {
        val arr = JSONArray()
        for (item in items) {
            arr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("timestamp", item.formattedDate())
                    .put("playerName", item.playerName)
                    .put("language", item.language)
                    .put("category", item.categoryEnum().label)
                    .put("summary", item.summary)
                    .put("rawMessage", item.rawMessage)
                    .put("reviewed", item.reviewed)
            )
        }
        return arr.toString(2)
    }

    fun toCsv(items: List<PlayerFeedbackItem>): String = buildString {
        appendLine("id,timestamp,playerName,language,category,reviewed,summary,rawMessage")
        for (item in items) {
            append(csvCell(item.id)).append(',')
            append(csvCell(item.formattedDate())).append(',')
            append(csvCell(item.playerName)).append(',')
            append(csvCell(item.language)).append(',')
            append(csvCell(item.categoryEnum().label)).append(',')
            append(csvCell(if (item.reviewed) "true" else "false")).append(',')
            append(csvCell(item.summary)).append(',')
            appendLine(csvCell(item.rawMessage))
        }
    }

    private fun csvCell(raw: String): String {
        // Neutralize CSV formula injection in spreadsheet tools
        val safe = if (raw.isNotEmpty() && raw[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
            "'$raw"
        } else {
            raw
        }
        return "\"" + safe.replace("\"", "\"\"") + "\""
    }
}

class PlayerFeedbackRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    /**
     * Write-only submission for signed-in players (regular players can never read/list/delete).
     */
    suspend fun submitFeedback(
        playerName: String,
        captured: CapturedFeedback
    ): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Sign in required"))
        val docId = "fb_${System.currentTimeMillis()}_${(1000..9999).random()}"
        val cleanName = playerName.trim().ifBlank { "Guest" }.take(32)
        val safeLang = captured.language.trim().lowercase(Locale.US).ifBlank { "en" }.take(16)
        val payload = mapOf(
            "submitterUid" to user.uid,
            "playerName" to cleanName,
            "language" to safeLang,
            "category" to captured.category.firestoreValue,
            "rawMessage" to captured.rawMessage.take(360),
            "summary" to captured.summary.take(140),
            "reviewed" to false,
            "createdAt" to FieldValue.serverTimestamp()
        )
        return try {
            db.collection("playerFeedback").document(docId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("PlayerFeedback", "Failed to save feedback", e)
            Result.failure(e)
        }
    }

    fun observeAllForOwner(): Flow<List<PlayerFeedbackItem>> = flow {
        val user = auth.currentUser
        if (!isOwnerAccount(user)) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("playerFeedback")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PlayerFeedbackItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    Log.w("PlayerFeedback", "Owner feedback stream error", e)
                    emit(emptyList())
                }
        )
    }

    suspend fun setReviewed(id: String, reviewed: Boolean): Result<Unit> {
        val owner = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        if (!isOwnerAccount(owner)) return Result.failure(SecurityException("Owner access only"))
        return try {
            db.collection("playerFeedback").document(id)
                .update(mapOf("reviewed" to reviewed))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteFeedback(id: String): Result<Unit> {
        val owner = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        if (!isOwnerAccount(owner)) return Result.failure(SecurityException("Owner access only"))
        return try {
            db.collection("playerFeedback").document(id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
