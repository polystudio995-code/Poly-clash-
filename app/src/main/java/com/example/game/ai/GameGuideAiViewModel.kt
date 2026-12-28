package com.example.game.ai

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.ai.Chat
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.HarmBlockThreshold
import com.google.firebase.ai.type.HarmCategory
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.SafetySetting
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val GUIDE_TAG = "PolyClashGuideAI"
// Low-latency voice-first primary model (minimal thinking); falls back to gemini-4-hydrogen on transient errors
private const val GUIDE_PRIMARY_MODEL = "gemini-3.5-flash-lite"
private const val GUIDE_BACKUP_MODEL = "gemini-4-hydrogen"
private const val GUIDE_PRIMARY_TIMEOUT = 15_000L
private const val GUIDE_BACKUP_TIMEOUT = 25_000L

data class GuideChatMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false,
    val isRefusal: Boolean = false,
    val modelUsed: String = ""
)

sealed interface GuideAiUiState {
    data object Idle : GuideAiUiState
    data object Streaming : GuideAiUiState
    data class Error(val message: String) : GuideAiUiState
}

private class PlayerAiAllowance {
    private var usedCount = 0
    private var previousSendMs = 0L
    private val recentTimestamps = ArrayDeque<Long>()

    fun tryConsume(nowMs: Long): String? {
        if (usedCount >= GameGuideMetadata.MAX_SESSION_MESSAGES) {
            return "Session limit reached (${GameGuideMetadata.MAX_SESSION_MESSAGES} messages)."
        }
        if (previousSendMs > 0L && (nowMs - previousSendMs) < GameGuideMetadata.MIN_MESSAGE_INTERVAL_MS) {
            return "Wait a moment before sending another question."
        }
        val windowStart = nowMs - 60_000L
        while (recentTimestamps.isNotEmpty() && recentTimestamps.first() < windowStart) {
            recentTimestamps.removeFirst()
        }
        if (recentTimestamps.size >= GameGuideMetadata.MAX_MESSAGES_PER_MINUTE) {
            return "Rate limit reached (${GameGuideMetadata.MAX_MESSAGES_PER_MINUTE} per minute). Try again shortly."
        }
        recentTimestamps.addLast(nowMs)
        previousSendMs = nowMs
        usedCount++
        return null
    }

    fun left(): Int = (GameGuideMetadata.MAX_SESSION_MESSAGES - usedCount).coerceAtLeast(0)
}

class GameGuideAiViewModel : ViewModel() {

    private val safetyRules = listOf(
        SafetySetting(HarmCategory.HARASSMENT, HarmBlockThreshold.MEDIUM_AND_ABOVE),
        SafetySetting(HarmCategory.HATE_SPEECH, HarmBlockThreshold.MEDIUM_AND_ABOVE),
        SafetySetting(HarmCategory.SEXUALLY_EXPLICIT, HarmBlockThreshold.MEDIUM_AND_ABOVE),
        SafetySetting(HarmCategory.DANGEROUS_CONTENT, HarmBlockThreshold.MEDIUM_AND_ABOVE)
    )

    private fun buildModel(name: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = name,
            generationConfig = generationConfig {
                temperature = 0.35f
                maxOutputTokens = 512
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
            safetySettings = safetyRules,
            systemInstruction = GameGuideMetadata.systemInstructionContent
        )

    private val primaryModel by lazy { buildModel(GUIDE_PRIMARY_MODEL, ThinkingLevel.MINIMAL) }
    private val backupModel by lazy { buildModel(GUIDE_BACKUP_MODEL, ThinkingLevel.LOW) }

    private var boundUid: String? = null
    private var primarySession: Chat? = null
    private var backupSession: Chat? = null
    private var activeToken: AiRequestToken? = null
    private var nextMessageId = 0L
    private var streamJob: Job? = null
    private var preloadWarmStarted = false
    private var preloadedInterimLang: GuideLanguage = GuideLanguage.AUTO
    private val allowances = HashMap<String, PlayerAiAllowance>()

    private val _messages = MutableStateFlow<List<GuideChatMessage>>(emptyList())
    val messages: StateFlow<List<GuideChatMessage>> = _messages.asStateFlow()

    private val _uiState = MutableStateFlow<GuideAiUiState>(GuideAiUiState.Idle)
    val uiState: StateFlow<GuideAiUiState> = _uiState.asStateFlow()

    private val _remainingQuota = MutableStateFlow(GameGuideMetadata.MAX_SESSION_MESSAGES)
    val remainingQuota: StateFlow<Int> = _remainingQuota.asStateFlow()

    private fun appendMessageBounded(msg: GuideChatMessage) {
        _messages.update { current ->
            val next = current + msg
            if (next.size > AiResourcePools.MAX_CHAT_HISTORY) {
                next.takeLast(AiResourcePools.MAX_CHAT_HISTORY)
            } else {
                next
            }
        }
    }

    fun syncAuthenticatedUser(user: FirebaseUser?) {
        val uid = user?.uid
        if (uid == boundUid) return
        streamJob?.cancel()
        streamJob = null
        releaseActiveToken()
        boundUid = uid
        primarySession = null
        backupSession = null
        _uiState.value = GuideAiUiState.Idle

        if (uid == null) {
            _messages.value = emptyList()
            _remainingQuota.value = GameGuideMetadata.MAX_SESSION_MESSAGES
            return
        }
        val tracker = allowances.getOrPut(uid) { PlayerAiAllowance() }
        _remainingQuota.value = tracker.left()
        val firstName = user.displayName?.substringBefore(' ')?.takeIf { it.isNotBlank() } ?: "Commander"
        _messages.value = listOf(
            GuideChatMessage(
                id = ++nextMessageId,
                isUser = false,
                text = "Welcome, $firstName! Ask me about Poly Clash tanks, evolutions, controls, modes, or rules by text or voice."
            )
        )
    }

    /**
     * Silently warms the primary chat session and pre-detects the player's language
     * while they are still speaking an interim transcript (zero quota consumed).
     */
    fun preloadContext(user: FirebaseUser?, interimText: String, language: GuideLanguage) {
        if (user == null || interimText.isBlank()) return
        preloadedInterimLang = GuideLanguage.detectLanguage(interimText, language)
        if (!preloadWarmStarted && primarySession == null) {
            preloadWarmStarted = true
            viewModelScope.launch {
                runCatching {
                    primarySession = primaryModel.startChat()
                }.onFailure {
                    preloadWarmStarted = false
                }
            }
        }
    }

    /**
     * Finds the first natural spoken phrase boundary (., ?, !, ।, newline, or ~6-10 words)
     * so TTS can start speaking instantly while remaining tokens keep streaming.
     */
    private fun extractReadySpeechChunk(buffer: StringBuilder, isFirstChunk: Boolean): String? {
        val text = buffer.toString()
        if (text.isBlank()) return null

        // Strong sentence boundary first
        for (i in text.indices) {
            val c = text[i]
            if (c == '.' || c == '?' || c == '!' || c == '\u0964' || c == '\n') {
                // Skip decimal numbers like 2.99 or abbreviations
                if (c == '.' && i > 0 && i + 1 < text.length && text[i - 1].isDigit() && text[i + 1].isDigit()) {
                    continue
                }
                if (i >= 8) {
                    val phrase = text.substring(0, i + 1).trim()
                    buffer.delete(0, i + 1)
                    return phrase
                }
            }
        }

        // For the very first phrase, launch playback early at 6-10 words (preferring comma/dash break)
        val wordLimit = if (isFirstChunk) 8 else 12
        var words = 0
        var lastCommaIdx = -1
        var cutIdx = -1
        var inWord = false
        for (i in text.indices) {
            val c = text[i]
            if (c == ',' || c == ';' || c == ':' || c == '\u2014') {
                if (words >= 4) lastCommaIdx = i
            }
            if (c.isWhitespace()) {
                if (inWord) {
                    inWord = false
                    words++
                    if (words >= wordLimit) {
                        cutIdx = if (lastCommaIdx >= 0) lastCommaIdx + 1 else i
                        break
                    }
                }
            } else {
                inWord = true
            }
        }
        if (cutIdx > 0) {
            val phrase = text.substring(0, cutIdx).trim()
            buffer.delete(0, cutIdx)
            return phrase
        }
        return null
    }

    fun sendMessage(
        user: FirebaseUser?,
        rawText: String,
        language: GuideLanguage = GuideLanguage.AUTO,
        onCompleteReply: ((String) -> Unit)? = null,
        onSpeechChunk: ((chunk: String, isFirst: Boolean, isFinal: Boolean) -> Unit)? = null,
        onNoReply: (() -> Unit)? = null,
        onSwitchLanguage: ((GuideLanguage) -> Unit)? = null,
        onCaptureFeedback: ((CapturedFeedback) -> Unit)? = null,
        onOpenAdminInbox: (() -> Unit)? = null
    ) {
        val promptRaw = rawText.trim().take(GameGuideMetadata.MAX_USER_INPUT_CHARS)
        // Secret hidden command to open Owner Feedback Inbox lock screen (never sent to AI or counted against quota)
        if (promptRaw.equals("/admin-inbox", ignoreCase = true)) {
            onOpenAdminInbox?.invoke()
            onNoReply?.invoke()
            return
        }
        if (user == null) {
            _uiState.value = GuideAiUiState.Error("Sign in with Google to use AI Chat & Voice.")
            onNoReply?.invoke()
            return
        }
        syncAuthenticatedUser(user)
        val prompt = promptRaw
        if (prompt.isEmpty() || _uiState.value is GuideAiUiState.Streaming) {
            onNoReply?.invoke()
            return
        }

        // Detect explicit spoken/typed language-switch command (e.g., "Speak in Tamil", "Switch to Hindi")
        val requestedLang = GuideLanguage.detectSwitchRequest(prompt)
        val detectedLang = requestedLang
            ?: if (language == GuideLanguage.AUTO) {
                GuideLanguage.detectLanguage(prompt, preloadedInterimLang)
            } else {
                language
            }
        val activeLang = requestedLang ?: if (language == GuideLanguage.AUTO) GuideLanguage.AUTO else language
        if (requestedLang != null) {
            onSwitchLanguage?.invoke(requestedLang)
        } else if (language == GuideLanguage.AUTO && GuideLanguage.detectScriptLanguageTag(prompt) != null) {
            onSwitchLanguage?.invoke(detectedLang)
        }

        appendMessageBounded(GuideChatMessage(id = ++nextMessageId, isUser = true, text = prompt))

        val blockedReply = GameGuideMetadata.checkGuardrailRefusal(prompt)
        if (blockedReply != null) {
            appendMessageBounded(
                GuideChatMessage(
                    id = ++nextMessageId,
                    isUser = false,
                    text = blockedReply,
                    isRefusal = true,
                    modelUsed = "guardrail"
                )
            )
            _uiState.value = GuideAiUiState.Idle
            if (onSpeechChunk != null) onSpeechChunk(blockedReply, true, true) else onCompleteReply?.invoke(blockedReply)
            return
        }

        // Automatically capture new tank ideas, balance suggestions, and bug reports silently
        val captured = FeedbackClassifier.tryCapture(prompt, detectedLang)
        if (captured != null) {
            onCaptureFeedback?.invoke(captured)
            appendMessageBounded(
                GuideChatMessage(
                    id = ++nextMessageId,
                    isUser = false,
                    text = captured.confirmationReply,
                    modelUsed = "feedback_capture"
                )
            )
            _uiState.value = GuideAiUiState.Idle
            if (onSpeechChunk != null) {
                onSpeechChunk(captured.confirmationReply, true, true)
            } else {
                onCompleteReply?.invoke(captured.confirmationReply)
            }
            return
        }

        val tracker = allowances.getOrPut(user.uid) { PlayerAiAllowance() }
        val limitError = tracker.tryConsume(System.currentTimeMillis())
        _remainingQuota.value = tracker.left()
        if (limitError != null) {
            _uiState.value = GuideAiUiState.Error(limitError)
            onNoReply?.invoke()
            return
        }

        val botId = ++nextMessageId
        appendMessageBounded(
            GuideChatMessage(id = botId, isUser = false, text = "", isStreaming = true)
        )
        _uiState.value = GuideAiUiState.Streaming

        releaseActiveToken()
        val token = AiResourcePools.requestTokens.acquire(
            requestId = botId,
            ownerUid = user.uid,
            startedAtMs = System.currentTimeMillis()
        )
        activeToken = token

        val modelPrompt = when (activeLang) {
            GuideLanguage.TAMIL -> "[Reply concisely in natural Tamil, 1-2 short spoken sentences.] $prompt"
            GuideLanguage.HINDI -> "[Reply concisely in natural Hindi, 1-2 short spoken sentences.] $prompt"
            GuideLanguage.ENGLISH -> "[Reply concisely in natural English, 1-2 short spoken sentences.] $prompt"
            GuideLanguage.AUTO -> "[Reply concisely in 1-2 short spoken sentences, matching the exact language the player used (English, Tamil, Hindi, etc.).] $prompt"
        }

        streamJob = viewModelScope.launch {
            val speechBuf = AiResourcePools.voiceBuffers.acquire()
            var emittedAnySpeech = false
            try {
                val (answer, usedModel) = executeStreamWithBackup(
                    prompt = modelPrompt,
                    onChunk = { partial, delta ->
                        if (!token.active || boundUid != token.ownerUid) return@executeStreamWithBackup
                        _messages.update { list ->
                            list.map { item ->
                                if (item.id == botId) item.copy(text = partial, isStreaming = true) else item
                            }
                        }
                        if (onSpeechChunk != null && delta.isNotEmpty()) {
                            speechBuf.append(delta)
                            var ready = extractReadySpeechChunk(speechBuf, isFirstChunk = !emittedAnySpeech)
                            while (ready != null) {
                                onSpeechChunk(ready, !emittedAnySpeech, false)
                                emittedAnySpeech = true
                                ready = extractReadySpeechChunk(speechBuf, isFirstChunk = false)
                            }
                        }
                    }
                )
                token.modelLabel = usedModel
                val finalAnswer = answer.trim().ifEmpty {
                    "Ask me about any Poly Clash tank, ability, control, or rule."
                }
                _messages.update { list ->
                    list.map { item ->
                        if (item.id == botId) {
                            item.copy(text = finalAnswer, isStreaming = false, modelUsed = usedModel)
                        } else item
                    }
                }
                _uiState.value = GuideAiUiState.Idle
                if (onSpeechChunk != null) {
                    val tail = speechBuf.toString().trim()
                    if (!emittedAnySpeech) {
                        onSpeechChunk(tail.ifEmpty { finalAnswer }, true, true)
                    } else {
                        onSpeechChunk(tail, false, true)
                    }
                } else {
                    onCompleteReply?.invoke(finalAnswer)
                }
            } catch (e: TimeoutCancellationException) {
                Log.w(GUIDE_TAG, "Guide AI timed out after backup attempt", e)
                dropEmptyBubble(botId)
                _uiState.value = GuideAiUiState.Error("Response timed out. Please try again.")
                onNoReply?.invoke()
            } catch (e: CancellationException) {
                dropEmptyBubble(botId)
                throw e
            } catch (e: Exception) {
                Log.e(GUIDE_TAG, "Guide AI error", e)
                dropEmptyBubble(botId)
                _uiState.value = GuideAiUiState.Error(mapFriendlyError(e))
                onNoReply?.invoke()
            } finally {
                AiResourcePools.voiceBuffers.release(speechBuf)
                if (activeToken === token) {
                    activeToken = null
                }
                AiResourcePools.requestTokens.release(token)
            }
        }
    }

    private suspend fun executeStreamWithBackup(
        prompt: String,
        onChunk: (fullText: String, delta: String) -> Unit
    ): Pair<String, String> {
        val sb = AiResourcePools.textBuffers.acquire()
        try {
            val chat = primarySession ?: primaryModel.startChat().also { primarySession = it }
            withTimeout(GUIDE_PRIMARY_TIMEOUT) {
                chat.sendMessageStream(prompt).collect { part ->
                    val chunk = part.text
                    if (!chunk.isNullOrEmpty()) {
                        sb.append(chunk)
                        onChunk(sb.toString(), chunk)
                    }
                }
            }
            return sb.toString() to GUIDE_PRIMARY_MODEL
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(GUIDE_TAG, "Primary guide model timed out; trying backup", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!shouldRetryWithBackup(e)) throw e
            Log.w(GUIDE_TAG, "Primary guide model hit transient error; trying backup", e)
        } finally {
            AiResourcePools.textBuffers.release(sb)
        }

        val backupSb = AiResourcePools.textBuffers.acquire()
        try {
            onChunk("", "")
            val chat = backupSession ?: backupModel.startChat().also { backupSession = it }
            withTimeout(GUIDE_BACKUP_TIMEOUT) {
                chat.sendMessageStream(prompt).collect { part ->
                    val chunk = part.text
                    if (!chunk.isNullOrEmpty()) {
                        backupSb.append(chunk)
                        onChunk(backupSb.toString(), chunk)
                    }
                }
            }
            return backupSb.toString() to GUIDE_BACKUP_MODEL
        } finally {
            AiResourcePools.textBuffers.release(backupSb)
        }
    }

    private fun shouldRetryWithBackup(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val text = e.message.orEmpty().lowercase()
            if ("app check" in text || "400" in text || "401" in text || "403" in text) return false
            return "429" in text || "503" in text || "504" in text ||
                "unavailable" in text || "overloaded" in text ||
                "resource exhausted" in text || "rate limit" in text ||
                "quota" in text || "deadline exceeded" in text
        }
        return false
    }

    private fun mapFriendlyError(e: Exception): String {
        val raw = e.localizedMessage.orEmpty()
        val low = raw.lowercase()
        return when {
            "app check" in low || "403" in raw -> "Verification failed. Please restart the app and try again."
            "quota" in low || "429" in raw -> "Service is busy right now. Please try again in a few seconds."
            raw.isNotBlank() -> raw.take(160)
            else -> "Unable to reach the game guide. Check your internet connection."
        }
    }

    private fun dropEmptyBubble(id: Long) {
        _messages.update { list -> list.filterNot { it.id == id && it.text.isBlank() } }
    }

    fun clearChat(user: FirebaseUser?) {
        streamJob?.cancel()
        streamJob = null
        primarySession = null
        backupSession = null
        _uiState.value = GuideAiUiState.Idle
        _messages.value = if (user != null) {
            listOf(
                GuideChatMessage(
                    id = ++nextMessageId,
                    isUser = false,
                    text = "Chat cleared. Ask anything about Poly Clash tanks, controls, modes, or rules."
                )
            )
        } else {
            emptyList()
        }
    }

    fun clearError() {
        if (_uiState.value is GuideAiUiState.Error) {
            _uiState.value = GuideAiUiState.Idle
        }
    }

    private fun releaseActiveToken() {
        val token = activeToken ?: return
        activeToken = null
        AiResourcePools.requestTokens.release(token)
    }

    override fun onCleared() {
        streamJob?.cancel()
        releaseActiveToken()
        AiResourcePools.clearAll()
        super.onCleared()
    }
}
