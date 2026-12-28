package com.example.game.ai

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

/**
 * Strict 4-state Finite State Machine for hands-free voice control.
 * Prevents InvalidStateError lockups, mic-echo feedback loops, and stuck UI states.
 */
enum class VoicePhase {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING
}

/**
 * Extensible language configuration for Poly Clash AI Guide.
 * Add a new entry here to support additional voice & reply languages cleanly.
 */
enum class GuideLanguage(
    val label: String,
    val displayLabel: String,
    val tag: String,
    val speechRate: Float = 1.05f
) {
    AUTO("Auto", "Auto", "auto", 1.05f),
    TAMIL("தமிழ்", "தமிழ் (ta-IN)", "ta-IN", 1.05f),
    ENGLISH("English", "English (en-US)", "en-US", 1.05f),
    HINDI("हिन्दी", "हिन्दी (hi-IN)", "hi-IN", 1.05f);

    fun shortCode(): String = when (this) {
        TAMIL -> "ta"
        HINDI -> "hi"
        ENGLISH -> "en"
        AUTO -> "auto"
    }

    fun resolveSpeechTag(sampleText: String = ""): String = when (this) {
        ENGLISH -> {
            val sys = Locale.getDefault()
            if (sys.country.equals("IN", ignoreCase = true)) "en-IN" else "en-US"
        }
        TAMIL -> "ta-IN"
        HINDI -> "hi-IN"
        AUTO -> {
            detectScriptLanguageTag(sampleText)
                ?: when {
                    Locale.getDefault().language.equals("ta", ignoreCase = true) -> "ta-IN"
                    Locale.getDefault().language.equals("hi", ignoreCase = true) -> "hi-IN"
                    Locale.getDefault().country.equals("IN", ignoreCase = true) -> "en-IN"
                    else -> "en-US"
                }
        }
    }

    companion object {
        fun containsTamilScript(text: String): Boolean = text.any { it in '\u0B80'..'\u0BFF' }

        fun detectScriptLanguageTag(text: String): String? {
            for (ch in text) {
                when (ch) {
                    in '\u0B80'..'\u0BFF' -> return "ta-IN"
                    in '\u0900'..'\u097F' -> return "hi-IN"
                    in '\u0C00'..'\u0C7F' -> return "te-IN"
                    in '\u0D00'..'\u0D7F' -> return "ml-IN"
                    in '\u0C80'..'\u0CFF' -> return "kn-IN"
                    in '\u0600'..'\u06FF' -> return "ar-SA"
                }
            }
            return null
        }

        fun detectSwitchRequest(text: String): GuideLanguage? {
            val low = text.lowercase(Locale.US)
            return when {
                low.contains("speak in tamil") || low.contains("talk in tamil") ||
                    low.contains("switch to tamil") || low.contains("reply in tamil") ||
                    text.contains("தமிழில் பேசு") || text.contains("தமிழ்ல பேசு") -> TAMIL
                low.contains("speak in hindi") || low.contains("talk in hindi") ||
                    low.contains("switch to hindi") || low.contains("reply in hindi") ||
                    text.contains("हिंदी में बोलो") || text.contains("हिन्दी में बोलो") -> HINDI
                low.contains("speak in english") || low.contains("talk in english") ||
                    low.contains("switch to english") || low.contains("reply in english") -> ENGLISH
                else -> null
            }
        }

        fun detectLanguage(text: String, selected: GuideLanguage): GuideLanguage {
            detectSwitchRequest(text)?.let { return it }
            if (selected != AUTO) return selected
            val tag = detectScriptLanguageTag(text)
            return when {
                tag?.startsWith("ta") == true -> TAMIL
                tag?.startsWith("hi") == true -> HINDI
                else -> {
                    val sys = Locale.getDefault().language.lowercase(Locale.US)
                    when {
                        sys.startsWith("ta") -> TAMIL
                        sys.startsWith("hi") -> HINDI
                        else -> ENGLISH
                    }
                }
            }
        }
    }
}

data class GuideVoiceState(
    val phase: VoicePhase = VoicePhase.IDLE,
    val liveMode: Boolean = false,
    val micConfirmedReady: Boolean = false,
    val ttsReady: Boolean = false,
    val ttsError: Boolean = false,
    val noSpeechHint: Boolean = false,
    val autoSpeakEnabled: Boolean = true,
    val recognitionAvailable: Boolean = true,
    val micPermissionGranted: Boolean = false,
    val micLevel: Float = 0f,
    val language: GuideLanguage = GuideLanguage.AUTO,
    val effectiveLangTag: String = GuideLanguage.AUTO.resolveSpeechTag(),
    val partialTranscript: String = "",
    val diagnosticNote: String = "",
    val error: String? = null,
    val switchToTextFallbackSeq: Int = 0
) {
    val isListening: Boolean get() = phase == VoicePhase.LISTENING
    val isThinking: Boolean get() = phase == VoicePhase.THINKING
    val isSpeaking: Boolean get() = phase == VoicePhase.SPEAKING
}

/**
 * Low-latency, strict 4-state SpeechRecognizer + streaming TextToSpeech controller.
 * - Strict FSM (IDLE | LISTENING | THINKING | SPEAKING): never double-starts SpeechRecognizer.
 * - Service discovery fallback: finds installed RecognitionService explicitly when default check fails.
 * - Preload-while-speaking: streams partial transcripts live without cutting the player off.
 * - Smart silence endpointing: resets an 880ms silence timer on every detected word before
 *   finalizing the turn, plus a 14s LISTENING safety watchdog.
 * - Queued TTS warm-up: buffers early phrases if TTS is still initializing, retries Google TTS engine
 *   if the default engine fails, and uses rate=1.05 / volume=1.0 with safe voice fallback.
 */
class GameGuideVoiceController(
    context: Context,
    private val onInterimTranscript: (String, GuideLanguage) -> Unit = { _, _ -> },
    private val onFinalTranscript: (String, GuideLanguage) -> Unit
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var activeTranscriptBuffer: StringBuilder? = null

    private val loudTtsParams = Bundle().apply {
        putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
    }
    private val silentPrimerParams = Bundle().apply {
        putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 0.0f)
    }

    private var released = false
    private var phase: VoicePhase = VoicePhase.IDLE
    private var recognizerActive = false
    private var permissionDenied = false
    private var retryDelayMs = BASE_RESTART_DELAY_MS
    private var consecutiveHardErrors = 0
    private var utteranceSeq = 0L
    private var replySeq = 0L
    private var ttsPrimed = false
    private var ttsRetriedGoogleEngine = false
    private var pendingInitSpeech: String? = null

    // Endpointing & streaming TTS coordination
    private var lastInterimText = ""
    private var streamReplyActive = false
    private val pendingUtteranceIds = HashSet<String>()

    private val restartRunnable = Runnable {
        if (!released && _state.value.liveMode && phase == VoicePhase.LISTENING && !permissionDenied) {
            startListening()
        }
    }

    private val endpointSilenceRunnable = Runnable {
        finalizeTurnFromBuffer(sourceText = null)
    }

    private val listeningWatchdogRunnable = Runnable {
        if (released || !_state.value.liveMode || phase != VoicePhase.LISTENING) return@Runnable
        if (lastInterimText.isNotBlank()) {
            finalizeTurnFromBuffer(sourceText = lastInterimText)
        } else {
            Log.d(VOICE_TAG, "LISTENING watchdog reset; refreshing recognizer cleanly")
            stopRecognizerSafely()
            scheduleRestart(BASE_RESTART_DELAY_MS)
        }
    }

    private val ttsSafetyRunnable = Runnable {
        if (!released && phase == VoicePhase.SPEAKING) {
            Log.d(VOICE_TAG, "TTS safety timeout fired; returning cleanly to loop")
            finishSpeakingCycle()
        }
    }

    private val _state = MutableStateFlow(
        GuideVoiceState(
            recognitionAvailable = isAnyRecognizerAvailable(),
            micPermissionGranted = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    )
    val state: StateFlow<GuideVoiceState> = _state.asStateFlow()

    init {
        initTts(enginePackage = null)
        refreshDiagnostics()
    }

    private fun resolveRecognitionComponent(): ComponentName? {
        return runCatching {
            val pm = appContext.packageManager
            val query = Intent(RecognitionService.SERVICE_INTERFACE)
            val services = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentServices(query, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentServices(query, 0)
            }
            val preferred = services.firstOrNull {
                val pkg = it.serviceInfo.packageName.lowercase(Locale.US)
                pkg.contains("google") || pkg.contains("tts") || pkg.contains("speech")
            } ?: services.firstOrNull()
            preferred?.serviceInfo?.let { ComponentName(it.packageName, it.name) }
        }.getOrNull()
    }

    private fun isAnyRecognizerAvailable(): Boolean {
        return SpeechRecognizer.isRecognitionAvailable(appContext) || resolveRecognitionComponent() != null
    }

    private fun initTts(enginePackage: String?) {
        runCatching {
            val listener = TextToSpeech.OnInitListener { status ->
                mainHandler.post {
                    if (released) return@post
                    if (status == TextToSpeech.SUCCESS) {
                        val engine = tts
                        applyTtsLocale(engine, _state.value.effectiveLangTag)
                        engine?.setSpeechRate(DEFAULT_SPEECH_RATE)
                        engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {
                                if (utteranceId == PRIMER_UTTERANCE_ID) return
                                mainHandler.post {
                                    if (released || (phase == VoicePhase.IDLE && !_state.value.liveMode)) return@post
                                    setPhase(VoicePhase.SPEAKING)
                                    _state.update { it.copy(ttsError = false) }
                                }
                            }

                            override fun onDone(utteranceId: String?) {
                                if (utteranceId == PRIMER_UTTERANCE_ID) return
                                mainHandler.post { handleUtteranceComplete(utteranceId) }
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) {
                                if (utteranceId == PRIMER_UTTERANCE_ID) return
                                mainHandler.post {
                                    _state.update { it.copy(ttsError = true) }
                                    handleUtteranceComplete(utteranceId)
                                }
                            }

                            override fun onError(utteranceId: String?, errorCode: Int) {
                                if (utteranceId == PRIMER_UTTERANCE_ID) return
                                mainHandler.post {
                                    _state.update { it.copy(ttsError = errorCode != TextToSpeech.SUCCESS) }
                                    handleUtteranceComplete(utteranceId)
                                }
                            }
                        })
                        _state.update { it.copy(ttsReady = true, ttsError = false) }
                        val queued = pendingInitSpeech
                        pendingInitSpeech = null
                        if (!queued.isNullOrBlank() && _state.value.autoSpeakEnabled) {
                            speakChunk(queued, isFirstChunk = true, isFinalChunk = true)
                        }
                    } else if (!ttsRetriedGoogleEngine && enginePackage != GOOGLE_TTS_PACKAGE) {
                        ttsRetriedGoogleEngine = true
                        runCatching { tts?.shutdown() }
                        tts = null
                        initTts(enginePackage = GOOGLE_TTS_PACKAGE)
                    } else {
                        _state.update {
                            it.copy(
                                ttsReady = false,
                                ttsError = true,
                                diagnosticNote = "Speaker engine unavailable. Install Google Speech Services."
                            )
                        }
                    }
                }
            }
            tts = if (enginePackage != null) {
                TextToSpeech(appContext, listener, enginePackage)
            } else {
                TextToSpeech(appContext, listener)
            }
        }.onFailure { err ->
            Log.w(VOICE_TAG, "TextToSpeech init unavailable", err)
            if (!ttsRetriedGoogleEngine && enginePackage != GOOGLE_TTS_PACKAGE) {
                ttsRetriedGoogleEngine = true
                initTts(enginePackage = GOOGLE_TTS_PACKAGE)
            } else {
                _state.update { it.copy(ttsReady = false, ttsError = true) }
            }
        }
    }

    private fun primeTts() {
        val engine = tts ?: return
        if (ttsPrimed || !_state.value.ttsReady || phase == VoicePhase.SPEAKING) return
        runCatching {
            engine.speak("", TextToSpeech.QUEUE_FLUSH, silentPrimerParams, PRIMER_UTTERANCE_ID)
            ttsPrimed = true
        }
    }

    private fun setPhase(next: VoicePhase) {
        if (next != VoicePhase.LISTENING) {
            mainHandler.removeCallbacks(endpointSilenceRunnable)
            mainHandler.removeCallbacks(listeningWatchdogRunnable)
        }
        if (next != VoicePhase.SPEAKING) {
            mainHandler.removeCallbacks(ttsSafetyRunnable)
        }
        phase = next
        _state.update {
            it.copy(
                phase = next,
                micLevel = if (next == VoicePhase.LISTENING) it.micLevel else 0f
            )
        }
    }

    private fun armListeningWatchdog() {
        mainHandler.removeCallbacks(listeningWatchdogRunnable)
        if (!released && _state.value.liveMode && phase == VoicePhase.LISTENING) {
            mainHandler.postDelayed(listeningWatchdogRunnable, LISTENING_WATCHDOG_MS)
        }
    }

    private fun stopRecognizerSafely() {
        mainHandler.removeCallbacks(restartRunnable)
        mainHandler.removeCallbacks(endpointSilenceRunnable)
        mainHandler.removeCallbacks(listeningWatchdogRunnable)
        runCatching { speechRecognizer?.cancel() }
        recognizerActive = false
    }

    private fun handleUtteranceComplete(utteranceId: String?) {
        if (utteranceId != null) {
            if (!utteranceId.startsWith("guide_r${replySeq}_")) return
            pendingUtteranceIds.remove(utteranceId)
        } else {
            pendingUtteranceIds.clear()
        }
        if (pendingUtteranceIds.isEmpty() && !streamReplyActive) {
            finishSpeakingCycle()
        }
    }

    fun detectLanguage(text: String): GuideLanguage =
        GuideLanguage.detectLanguage(text, _state.value.language)

    private fun applyTtsLocale(engine: TextToSpeech?, langTag: String) {
        if (engine == null) return
        val locale = Locale.forLanguageTag(langTag)
        runCatching {
            val voices = engine.voices
            if (!voices.isNullOrEmpty()) {
                val exact = voices.firstOrNull {
                    it.locale.language.equals(locale.language, ignoreCase = true) &&
                        it.locale.country.equals(locale.country, ignoreCase = true)
                }
                val prefix = voices.firstOrNull {
                    it.locale.language.equals(locale.language, ignoreCase = true)
                }
                val chosen = exact ?: prefix ?: engine.defaultVoice ?: voices.firstOrNull()
                if (chosen != null) {
                    engine.voice = chosen
                    return@runCatching
                }
            }
            engine.language = locale
        }
    }

    private fun ensureRecognizer(): SpeechRecognizer? {
        if (released) return null
        val available = isAnyRecognizerAvailable()
        if (!available) {
            _state.update {
                it.copy(
                    recognitionAvailable = false,
                    liveMode = false,
                    micConfirmedReady = false,
                    noSpeechHint = true,
                    diagnosticNote = "Live voice needs an installed APK or Chrome. Switched to text chat.",
                    error = "Live voice isn't available here — run as an installed APK or in Chrome. Switched to text chat.",
                    switchToTextFallbackSeq = it.switchToTextFallbackSeq + 1
                )
            }
            setPhase(VoicePhase.IDLE)
            return null
        }
        val existing = speechRecognizer
        if (existing != null) return existing

        val useDefault = SpeechRecognizer.isRecognitionAvailable(appContext)
        val serviceComponent = if (!useDefault) resolveRecognitionComponent() else null

        return runCatching {
            val sr = if (serviceComponent != null) {
                SpeechRecognizer.createSpeechRecognizer(appContext, serviceComponent)
            } else {
                SpeechRecognizer.createSpeechRecognizer(appContext)
            }
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    if (phase != VoicePhase.LISTENING) {
                        stopRecognizerSafely()
                        return
                    }
                    recognizerActive = true
                    lastInterimText = ""
                    consecutiveHardErrors = 0
                    retryDelayMs = BASE_RESTART_DELAY_MS
                    armListeningWatchdog()
                    _state.update {
                        it.copy(
                            micConfirmedReady = true,
                            micLevel = 0.08f,
                            noSpeechHint = false,
                            diagnosticNote = "Listening live — speak naturally while playing.",
                            error = null
                        )
                    }
                }

                override fun onBeginningOfSpeech() {
                    armListeningWatchdog()
                }

                override fun onRmsChanged(rmsdB: Float) {
                    if (phase != VoicePhase.LISTENING) return
                    val level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    if (kotlin.math.abs(level - _state.value.micLevel) > 0.06f) {
                        _state.update { it.copy(micLevel = level) }
                    }
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    recognizerActive = false
                    _state.update { it.copy(micLevel = 0f) }
                }

                override fun onError(error: Int) {
                    recognizerActive = false
                    mainHandler.removeCallbacks(endpointSilenceRunnable)
                    mainHandler.removeCallbacks(listeningWatchdogRunnable)

                    if (phase == VoicePhase.LISTENING && lastInterimText.isNotBlank() &&
                        (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
                    ) {
                        finalizeTurnFromBuffer(sourceText = lastInterimText)
                        return
                    }
                    releaseTranscriptBuffer()
                    lastInterimText = ""

                    if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                        onPermissionDenied()
                        return
                    }

                    val isNoSpeech = error == SpeechRecognizer.ERROR_NO_MATCH ||
                        error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT

                    if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                        error == SpeechRecognizer.ERROR_CLIENT ||
                        error == SpeechRecognizer.ERROR_AUDIO ||
                        error == SpeechRecognizer.ERROR_SERVER
                    ) {
                        consecutiveHardErrors += 1
                        if (consecutiveHardErrors >= 3) {
                            runCatching { speechRecognizer?.destroy() }
                            speechRecognizer = null
                        }
                        if (consecutiveHardErrors >= 5) {
                            consecutiveHardErrors = 0
                            _state.update {
                                it.copy(
                                    liveMode = false,
                                    micConfirmedReady = false,
                                    micLevel = 0f,
                                    partialTranscript = "",
                                    diagnosticNote = "Live voice unavailable — switched to text chat.",
                                    error = mapSpeechErrorMessage(error),
                                    switchToTextFallbackSeq = it.switchToTextFallbackSeq + 1
                                )
                            }
                            setPhase(VoicePhase.IDLE)
                            return
                        }
                    } else if (!isNoSpeech) {
                        consecutiveHardErrors = 0
                    }

                    if (_state.value.liveMode && phase == VoicePhase.LISTENING) {
                        val note = mapSpeechErrorNote(error)
                        _state.update {
                            it.copy(
                                micLevel = 0f,
                                partialTranscript = "",
                                noSpeechHint = isNoSpeech,
                                diagnosticNote = note,
                                error = null
                            )
                        }
                        val backoff = when (error) {
                            SpeechRecognizer.ERROR_NETWORK,
                            SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                            SpeechRecognizer.ERROR_AUDIO,
                            SpeechRecognizer.ERROR_SERVER -> {
                                retryDelayMs = (retryDelayMs * 3 / 2).coerceAtMost(MAX_RESTART_DELAY_MS)
                                retryDelayMs
                            }
                            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 650L
                            else -> BASE_RESTART_DELAY_MS
                        }
                        scheduleRestart(backoff)
                        return
                    }

                    _state.update {
                        it.copy(
                            micLevel = 0f,
                            partialTranscript = "",
                            error = null
                        )
                    }
                }

                override fun onResults(results: Bundle?) {
                    recognizerActive = false
                    mainHandler.removeCallbacks(endpointSilenceRunnable)
                    mainHandler.removeCallbacks(listeningWatchdogRunnable)
                    if (phase != VoicePhase.LISTENING) return
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull().orEmpty().trim()
                    val resolved = best.ifEmpty { lastInterimText }
                    finalizeTurnFromBuffer(sourceText = resolved)
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    if (released || phase != VoicePhase.LISTENING) return
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val partial = matches?.firstOrNull().orEmpty().trim()
                    if (partial.isEmpty() || partial == lastInterimText) return

                    val buf = activeTranscriptBuffer ?: AiResourcePools.voiceBuffers.acquire()
                        .also { activeTranscriptBuffer = it }
                    buf.setLength(0)
                    buf.append(partial)
                    lastInterimText = buf.toString()

                    val detectedTag = _state.value.language.resolveSpeechTag(lastInterimText)
                    _state.update {
                        it.copy(
                            partialTranscript = lastInterimText,
                            effectiveLangTag = detectedTag,
                            noSpeechHint = false
                        )
                    }

                    onInterimTranscript(lastInterimText, detectLanguage(lastInterimText))

                    armListeningWatchdog()
                    mainHandler.removeCallbacks(endpointSilenceRunnable)
                    mainHandler.postDelayed(endpointSilenceRunnable, ENDPOINT_SILENCE_MS)
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            speechRecognizer = sr
            sr
        }.getOrElse { err ->
            Log.w(VOICE_TAG, "Unable to create SpeechRecognizer", err)
            _state.update {
                it.copy(
                    recognitionAvailable = false,
                    liveMode = false,
                    micConfirmedReady = false,
                    diagnosticNote = "Live voice unavailable — switched to text chat.",
                    error = "Live voice isn't available here — run as an installed APK or in Chrome. Switched to text chat.",
                    switchToTextFallbackSeq = it.switchToTextFallbackSeq + 1
                )
            }
            setPhase(VoicePhase.IDLE)
            null
        }
    }

    private fun mapSpeechErrorNote(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_NO_MATCH,
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech heard — listening again…"
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network hiccup — reconnecting live mic…"
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Mic busy — resetting cleanly…"
        SpeechRecognizer.ERROR_AUDIO -> "Audio input issue — retrying mic…"
        SpeechRecognizer.ERROR_SERVER -> "Speech server busy — retrying…"
        else -> "Listening live…"
    }

    private fun mapSpeechErrorMessage(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_AUDIO -> "Microphone audio input isn't responding on this device. Tap Voice Pop-up or type below."
        SpeechRecognizer.ERROR_SERVER -> "Speech recognition server failed to respond. Try Voice Pop-up or check internet."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Voice recognizer is busy in another app. Close it and tap Live Voice again."
        else -> "Live voice service hit an error on this device. Tap Voice Pop-up or type below."
    }

    private fun finalizeTurnFromBuffer(sourceText: String?) {
        mainHandler.removeCallbacks(endpointSilenceRunnable)
        mainHandler.removeCallbacks(listeningWatchdogRunnable)
        if (released || phase != VoicePhase.LISTENING) return

        val spokenText = (sourceText ?: lastInterimText).trim()
        lastInterimText = ""
        releaseTranscriptBuffer()
        _state.update { it.copy(partialTranscript = "", noSpeechHint = false, error = null) }

        if (spokenText.isEmpty()) {
            if (_state.value.liveMode && !permissionDenied) {
                scheduleRestart(BASE_RESTART_DELAY_MS)
            } else {
                setPhase(VoicePhase.IDLE)
            }
            return
        }

        stopRecognizerSafely()
        retryDelayMs = BASE_RESTART_DELAY_MS
        setPhase(VoicePhase.THINKING)

        val detectedLang = detectLanguage(spokenText)
        val langTag = if (_state.value.language == GuideLanguage.AUTO) {
            GuideLanguage.detectScriptLanguageTag(spokenText) ?: detectedLang.resolveSpeechTag(spokenText)
        } else {
            _state.value.language.resolveSpeechTag(spokenText)
        }
        _state.update { it.copy(effectiveLangTag = langTag) }
        onFinalTranscript(spokenText, _state.value.language)
    }

    private fun scheduleRestart(delayMs: Long) {
        mainHandler.removeCallbacks(restartRunnable)
        if (released || !_state.value.liveMode || phase != VoicePhase.LISTENING || permissionDenied) return
        mainHandler.postDelayed(restartRunnable, delayMs.coerceAtLeast(BASE_RESTART_DELAY_MS))
    }

    private fun transitionToListeningOrIdle() {
        mainHandler.removeCallbacks(restartRunnable)
        mainHandler.removeCallbacks(endpointSilenceRunnable)
        mainHandler.removeCallbacks(ttsSafetyRunnable)
        pendingUtteranceIds.clear()
        streamReplyActive = false
        lastInterimText = ""
        releaseTranscriptBuffer()
        if (_state.value.liveMode && !permissionDenied && !released) {
            setPhase(VoicePhase.LISTENING)
            scheduleRestart(BASE_RESTART_DELAY_MS)
        } else {
            setPhase(VoicePhase.IDLE)
        }
    }

    private fun finishSpeakingCycle() {
        transitionToListeningOrIdle()
    }

    /**
     * Call before dispatching a manually typed or pop-up voice message so the FSM pauses
     * recognition cleanly while the AI streams the reply and hands off into SPEAKING.
     */
    fun beginThinking() {
        mainHandler.post {
            if (released) return@post
            primeTts()
            if (phase == VoicePhase.LISTENING) {
                stopRecognizerSafely()
                lastInterimText = ""
                releaseTranscriptBuffer()
                _state.update { it.copy(partialTranscript = "", noSpeechHint = false) }
            }
            if (phase != VoicePhase.SPEAKING) {
                setPhase(VoicePhase.THINKING)
            }
        }
    }

    fun hasMicPermission(): Boolean = ContextCompat.checkSelfPermission(
        appContext,
        Manifest.permission.RECORD_AUDIO
    ) == PackageManager.PERMISSION_GRANTED

    fun refreshDiagnostics() {
        val granted = hasMicPermission()
        val available = isAnyRecognizerAvailable()
        val note = when {
            !granted -> "Tap Allow Mic to turn on hands-free Live AI."
            !available -> "Live mic service unavailable — tap Voice Pop-up or type."
            _state.value.ttsError -> "Speaker error detected — check media volume or TTS engine."
            !_state.value.ttsReady -> "Voice speaker is still warming up…"
            else -> "Mic, speech engine & speaker are all ready."
        }
        if (granted) permissionDenied = false
        _state.update {
            it.copy(
                micPermissionGranted = granted,
                recognitionAvailable = available,
                diagnosticNote = note
            )
        }
    }

    fun runVoiceSelfTest() {
        mainHandler.post {
            primeTts()
            refreshDiagnostics()
            val cur = _state.value
            if (!cur.micPermissionGranted) {
                _state.update { it.copy(error = "Allow microphone permission first to test Live AI.") }
                return@post
            }
            val testLine = when (cur.language) {
                GuideLanguage.TAMIL -> "மைக் மற்றும் குரல் தயாராக உள்ளது. விளையாடும்போது பேசுங்கள்!"
                GuideLanguage.HINDI -> "माइक और आवाज़ तैयार है। खेलते समय बोलें!"
                else -> "Live voice and speaker are working. Keep playing and ask me anything!"
            }
            if (!cur.recognitionAvailable) {
                if (cur.ttsReady && cur.autoSpeakEnabled) speak(testLine)
                _state.update {
                    it.copy(
                        error = "Continuous live mic service isn't installed here. Speaker test ran — tap Voice Pop-up or type below."
                    )
                }
                return@post
            }
            _state.update {
                it.copy(
                    liveMode = true,
                    error = null,
                    noSpeechHint = false,
                    diagnosticNote = if (cur.ttsReady) "Test passed! Starting hands-free listening…" else "Mic ready! Warming up speaker…"
                )
            }
            if (cur.autoSpeakEnabled) {
                speak(testLine)
            } else {
                transitionToListeningOrIdle()
            }
        }
    }

    fun startLiveMode() {
        mainHandler.post {
            if (released) return@post
            primeTts()
            val granted = hasMicPermission()
            val available = isAnyRecognizerAvailable()
            if (!granted) {
                onPermissionDenied()
                return@post
            }
            if (!available) {
                _state.update {
                    it.copy(
                        micPermissionGranted = true,
                        recognitionAvailable = false,
                        liveMode = false,
                        micConfirmedReady = false,
                        diagnosticNote = "Live voice needs an installed APK or Chrome. Switched to text chat.",
                        error = "Live voice isn't available here — run as an installed APK or in Chrome. Switched to text chat.",
                        switchToTextFallbackSeq = it.switchToTextFallbackSeq + 1
                    )
                }
                setPhase(VoicePhase.IDLE)
                return@post
            }
            permissionDenied = false
            consecutiveHardErrors = 0
            retryDelayMs = BASE_RESTART_DELAY_MS
            _state.update {
                it.copy(
                    liveMode = true,
                    micConfirmedReady = false,
                    micPermissionGranted = true,
                    recognitionAvailable = true,
                    noSpeechHint = false,
                    diagnosticNote = "Opening microphone…",
                    error = null
                )
            }
            if (phase == VoicePhase.IDLE) {
                setPhase(VoicePhase.LISTENING)
                startListening()
            }
        }
    }

    fun stopLiveMode() {
        mainHandler.post {
            replySeq += 1
            pendingInitSpeech = null
            stopRecognizerSafely()
            pendingUtteranceIds.clear()
            streamReplyActive = false
            lastInterimText = ""
            releaseTranscriptBuffer()
            stopSpeakingInternal()
            _state.update {
                it.copy(
                    liveMode = false,
                    micConfirmedReady = false,
                    micLevel = 0f,
                    partialTranscript = "",
                    noSpeechHint = false,
                    error = null
                )
            }
            setPhase(VoicePhase.IDLE)
        }
    }

    fun onPermissionDenied() {
        mainHandler.post {
            permissionDenied = true
            stopRecognizerSafely()
            _state.update {
                it.copy(
                    liveMode = false,
                    micConfirmedReady = false,
                    micPermissionGranted = false,
                    micLevel = 0f,
                    diagnosticNote = "Mic blocked — switched to text chat.",
                    error = "Microphone access blocked. Allow mic in Settings (or installed APK/Chrome). Switched to text chat.",
                    switchToTextFallbackSeq = it.switchToTextFallbackSeq + 1
                )
            }
            setPhase(VoicePhase.IDLE)
        }
    }

    fun startListening() {
        if (released || !_state.value.liveMode || permissionDenied) return
        if (phase == VoicePhase.THINKING || phase == VoicePhase.SPEAKING) return
        if (recognizerActive) return
        if (!hasMicPermission()) {
            onPermissionDenied()
            return
        }
        stopSpeakingInternal()
        val sr = ensureRecognizer() ?: return
        releaseTranscriptBuffer()
        lastInterimText = ""
        activeTranscriptBuffer = AiResourcePools.voiceBuffers.acquire()
        val langTag = _state.value.language.resolveSpeechTag()
        _state.update { it.copy(effectiveLangTag = langTag, micPermissionGranted = true) }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, langTag)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 950L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 800L)
        }
        setPhase(VoicePhase.LISTENING)
        recognizerActive = true
        armListeningWatchdog()
        runCatching {
            sr.startListening(intent)
        }.onFailure { err ->
            Log.w(VOICE_TAG, "startListening failed", err)
            recognizerActive = false
            releaseTranscriptBuffer()
            _state.update { it.copy(diagnosticNote = "Retrying live microphone…") }
            if (_state.value.liveMode && phase == VoicePhase.LISTENING && !permissionDenied) {
                scheduleRestart(BASE_RESTART_DELAY_MS)
            }
        }
    }

    fun stopListening() {
        stopLiveMode()
    }

    fun setLanguage(language: GuideLanguage) {
        mainHandler.post {
            val tag = language.resolveSpeechTag()
            _state.update { it.copy(language = language, effectiveLangTag = tag) }
            applyTtsLocale(tts, tag)
            if (_state.value.liveMode && phase == VoicePhase.LISTENING) {
                stopRecognizerSafely()
                _state.update { it.copy(partialTranscript = "") }
                scheduleRestart(BASE_RESTART_DELAY_MS)
            }
        }
    }

    fun toggleAutoSpeak() {
        mainHandler.post {
            val next = !_state.value.autoSpeakEnabled
            _state.update { it.copy(autoSpeakEnabled = next) }
            if (next) {
                primeTts()
            } else {
                replySeq += 1
                pendingInitSpeech = null
                stopSpeakingInternal()
                if (phase == VoicePhase.SPEAKING) {
                    transitionToListeningOrIdle()
                }
            }
        }
    }

    fun onAiReplySkipped() {
        mainHandler.post {
            if (phase == VoicePhase.THINKING) {
                transitionToListeningOrIdle()
            }
        }
    }

    fun speakChunk(phrase: String, isFirstChunk: Boolean, isFinalChunk: Boolean) {
        mainHandler.post {
            val cleaned = phrase.replace(Regex("[*_`#]+"), "").trim()
            if (released || !_state.value.autoSpeakEnabled) {
                if (isFinalChunk) transitionToListeningOrIdle()
                return@post
            }
            if (!_state.value.ttsReady) {
                // Buffer early phrase while TTS finishes binding instead of dropping audio
                if (cleaned.isNotEmpty() && isFirstChunk) {
                    pendingInitSpeech = cleaned
                } else if (cleaned.isNotEmpty()) {
                    pendingInitSpeech = ((pendingInitSpeech ?: "") + " " + cleaned).trim()
                }
                if (isFinalChunk) transitionToListeningOrIdle()
                return@post
            }

            if (isFirstChunk) {
                replySeq += 1
                pendingInitSpeech = null
                pendingUtteranceIds.clear()
                streamReplyActive = !isFinalChunk
                stopRecognizerSafely()
                releaseTranscriptBuffer()
                lastInterimText = ""
                runCatching { tts?.stop() }

                val replyLangTag = _state.value.language.resolveSpeechTag(cleaned.ifEmpty { _state.value.effectiveLangTag })
                applyTtsLocale(tts, replyLangTag)
                tts?.setSpeechRate(DEFAULT_SPEECH_RATE)
                setPhase(VoicePhase.SPEAKING)
                _state.update {
                    it.copy(
                        partialTranscript = "",
                        effectiveLangTag = replyLangTag,
                        ttsError = false
                    )
                }
            } else {
                streamReplyActive = !isFinalChunk
            }

            if (cleaned.isEmpty()) {
                if (isFinalChunk && pendingUtteranceIds.isEmpty()) {
                    finishSpeakingCycle()
                }
                return@post
            }

            val id = "guide_r${replySeq}_${++utteranceSeq}"
            pendingUtteranceIds.add(id)
            setPhase(VoicePhase.SPEAKING)
            mainHandler.removeCallbacks(ttsSafetyRunnable)
            val safetyMs = (cleaned.length * 130L + (pendingUtteranceIds.size - 1) * 3_500L)
                .coerceIn(5_000L, 25_000L)
            mainHandler.postDelayed(ttsSafetyRunnable, safetyMs)

            val queueMode = if (isFirstChunk) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val result = runCatching {
                tts?.speak(cleaned, queueMode, loudTtsParams, id) ?: TextToSpeech.ERROR
            }.getOrElse { err ->
                Log.w(VOICE_TAG, "TTS speakChunk failed", err)
                TextToSpeech.ERROR
            }
            if (result == TextToSpeech.ERROR) {
                _state.update { it.copy(ttsError = true) }
                handleUtteranceComplete(id)
            }
        }
    }

    fun speak(text: String) {
        speakChunk(phrase = text, isFirstChunk = true, isFinalChunk = true)
    }

    fun stopSpeaking() {
        mainHandler.post {
            replySeq += 1
            pendingInitSpeech = null
            stopSpeakingInternal()
            if (phase == VoicePhase.SPEAKING) {
                transitionToListeningOrIdle()
            }
        }
    }

    private fun stopSpeakingInternal() {
        mainHandler.removeCallbacks(ttsSafetyRunnable)
        pendingUtteranceIds.clear()
        streamReplyActive = false
        runCatching { tts?.stop() }
    }

    fun clearError() {
        _state.update { it.copy(error = null, ttsError = false) }
    }

    private fun releaseTranscriptBuffer() {
        val buf = activeTranscriptBuffer
        activeTranscriptBuffer = null
        if (buf != null) {
            AiResourcePools.voiceBuffers.release(buf)
        }
    }

    fun release() {
        if (released) return
        released = true
        replySeq += 1
        pendingInitSpeech = null
        stopRecognizerSafely()
        mainHandler.removeCallbacks(ttsSafetyRunnable)
        pendingUtteranceIds.clear()
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
        releaseTranscriptBuffer()
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        tts = null
    }

    private companion object {
        const val VOICE_TAG = "PolyClashVoice"
        const val GOOGLE_TTS_PACKAGE = "com.google.android.tts"
        const val PRIMER_UTTERANCE_ID = "guide_primer_silent"
        const val BASE_RESTART_DELAY_MS = 300L
        const val ENDPOINT_SILENCE_MS = 880L
        const val LISTENING_WATCHDOG_MS = 14_000L
        const val MAX_RESTART_DELAY_MS = 2_400L
        const val DEFAULT_SPEECH_RATE = 1.05f
    }
}
