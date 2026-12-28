package com.example.game.multiplayer

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.io.File
import java.util.Locale

const val MAX_VOICE_DURATION_MS = 45_000L
const val MIN_VOICE_DURATION_MS = 500L
const val MAX_VOICE_FILE_BYTES = 2L * 1024L * 1024L

data class RecordedVoiceClip(
    val file: File,
    val durationMs: Long
)

data class VoiceRecordingUiState(
    val isRecording: Boolean = false,
    val elapsedMs: Long = 0L,
    val maxDurationMs: Long = MAX_VOICE_DURATION_MS,
    val targetLabel: String = "",
    val error: String? = null
)

data class VoicePlaybackUiState(
    val activeMessageId: String? = null,
    val isPreparing: Boolean = false,
    val isPlaying: Boolean = false,
    val currentPosMs: Long = 0L,
    val durationMs: Long = 0L,
    val errorMessageId: String? = null,
    val errorText: String? = null
) {
    fun progressFor(messageId: String, fallbackDurationMs: Long): Float {
        if (activeMessageId != messageId) return 0f
        val total = if (durationMs > 0L) durationMs else fallbackDurationMs
        if (total <= 0L) return 0f
        return (currentPosMs.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }
}

fun formatVoiceDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", mins, secs)
}

class VoiceRecorder(context: Context) {
    private val appContext = context.applicationContext
    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null
    private var startTimeMs: Long = 0L
    private var timerJob: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(VoiceRecordingUiState())
    val state: StateFlow<VoiceRecordingUiState> = _state.asStateFlow()

    var onMaxDurationReached: ((RecordedVoiceClip) -> Unit)? = null

    fun startRecording(targetLabel: String): Result<Unit> {
        if (_state.value.isRecording) return Result.success(Unit)
        cleanupRecorderOnly()
        return try {
            val dir = File(appContext.cacheDir, "voice_cache").apply { mkdirs() }
            val outFile = File(dir, "rec_${System.currentTimeMillis()}.m4a")
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(appContext)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioSamplingRate(22_050)
            mr.setAudioChannels(1)
            mr.setAudioEncodingBitRate(32_000)
            mr.setMaxDuration(MAX_VOICE_DURATION_MS.toInt())
            mr.setOutputFile(outFile.absolutePath)
            mr.setOnInfoListener { _, what, _ ->
                if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) {
                    val clip = stopAndGetClip()
                    if (clip != null) {
                        onMaxDurationReached?.invoke(clip)
                    }
                }
            }
            mr.prepare()
            mr.start()

            recorder = mr
            currentFile = outFile
            startTimeMs = System.currentTimeMillis()
            _state.value = VoiceRecordingUiState(
                isRecording = true,
                elapsedMs = 0L,
                maxDurationMs = MAX_VOICE_DURATION_MS,
                targetLabel = targetLabel,
                error = null
            )

            timerJob?.cancel()
            timerJob = scope.launch {
                while (isActive && _state.value.isRecording) {
                    val elapsed = (System.currentTimeMillis() - startTimeMs).coerceAtMost(MAX_VOICE_DURATION_MS)
                    _state.value = _state.value.copy(elapsedMs = elapsed)
                    if (elapsed >= MAX_VOICE_DURATION_MS) {
                        val clip = stopAndGetClip()
                        if (clip != null) {
                            onMaxDurationReached?.invoke(clip)
                        }
                        break
                    }
                    delay(120L)
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to start voice recording", e)
            cleanupRecorderOnly()
            currentFile?.delete()
            currentFile = null
            _state.value = VoiceRecordingUiState(error = "Mic unavailable: ${e.localizedMessage ?: "error"}")
            Result.failure(e)
        }
    }

    fun stopAndGetClip(): RecordedVoiceClip? {
        if (!_state.value.isRecording) return null
        val elapsed = (System.currentTimeMillis() - startTimeMs).coerceIn(0L, MAX_VOICE_DURATION_MS)
        timerJob?.cancel()
        timerJob = null
        val file = currentFile
        currentFile = null
        val mr = recorder
        recorder = null
        var stopOk = false
        try {
            mr?.stop()
            stopOk = true
        } catch (e: RuntimeException) {
            Log.w(TAG, "MediaRecorder stop failed (clip likely too short)", e)
        } finally {
            runCatching { mr?.reset() }
            runCatching { mr?.release() }
        }
        if (!stopOk || file == null || !file.exists() || elapsed < MIN_VOICE_DURATION_MS || file.length() <= 128L) {
            file?.delete()
            _state.value = VoiceRecordingUiState(
                isRecording = false,
                error = if (elapsed < MIN_VOICE_DURATION_MS) "Hold a bit longer to send voice." else null
            )
            return null
        }
        if (file.length() > MAX_VOICE_FILE_BYTES) {
            file.delete()
            _state.value = VoiceRecordingUiState(
                isRecording = false,
                error = "Voice clip exceeded 2 MB limit."
            )
            return null
        }
        _state.value = VoiceRecordingUiState(isRecording = false)
        return RecordedVoiceClip(file = file, durationMs = elapsed)
    }

    fun cancelRecording() {
        timerJob?.cancel()
        timerJob = null
        cleanupRecorderOnly()
        currentFile?.delete()
        currentFile = null
        _state.value = VoiceRecordingUiState(isRecording = false, error = null)
    }

    fun clearError() {
        _state.value = _state.value.copy(error = null)
    }

    private fun cleanupRecorderOnly() {
        val mr = recorder ?: return
        recorder = null
        runCatching { mr.stop() }
        runCatching { mr.reset() }
        runCatching { mr.release() }
    }

    fun release() {
        cancelRecording()
        scope.cancel()
    }

    private companion object {
        const val TAG = "VoiceRecorder"
    }
}

class VoiceStorageUploader(
    private val storage: FirebaseStorage = FirebaseStorage.getInstance()
) {
    suspend fun uploadVoiceClip(
        chatId: String,
        messageId: String,
        clip: RecordedVoiceClip
    ): Result<String> {
        val safeChat = chatId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(260)
        val safeMsg = messageId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        return try {
            if (!clip.file.exists() || clip.file.length() <= 0L) {
                return Result.failure(IllegalStateException("Recorded audio file is missing."))
            }
            if (clip.file.length() > MAX_VOICE_FILE_BYTES) {
                return Result.failure(IllegalStateException("Voice clip exceeds 2 MB limit."))
            }
            val ref = storage.reference.child("voice_messages/$safeChat/$safeMsg.m4a")
            val metadata = StorageMetadata.Builder()
                .setContentType("audio/mp4")
                .build()
            val bytes = clip.file.readBytes()
            ref.putBytes(bytes, metadata).await()
            val downloadUrl = ref.downloadUrl.await().toString()
            Result.success(downloadUrl)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Voice upload failed for $safeChat/$safeMsg", e)
            val msg = e.localizedMessage.orEmpty()
            val friendly = when {
                msg.contains("404", ignoreCase = true) || msg.contains("Object does not exist", ignoreCase = true) ||
                    msg.contains("bucket", ignoreCase = true) ->
                    "Firebase Storage isn't enabled yet in Firebase Console."
                msg.contains("permission", ignoreCase = true) || msg.contains("403", ignoreCase = true) ->
                    "Storage permission denied. Deploy storage.rules."
                else -> "Voice upload failed: ${msg.ifEmpty { "network error" }}"
            }
            Result.failure(IllegalStateException(friendly, e))
        } finally {
            runCatching { clip.file.delete() }
        }
    }

    private companion object {
        const val TAG = "VoiceUploader"
    }
}

class VoicePlayerController {
    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(VoicePlaybackUiState())
    val state: StateFlow<VoicePlaybackUiState> = _state.asStateFlow()

    fun togglePlay(messageId: String, audioUrl: String, knownDurationMs: Long = 0L) {
        if (audioUrl.isBlank()) {
            _state.value = VoicePlaybackUiState(
                errorMessageId = messageId,
                errorText = "Audio link unavailable"
            )
            return
        }
        val current = _state.value
        if (current.activeMessageId == messageId) {
            if (current.isPlaying) {
                pauseCurrent()
                return
            }
            if (!current.isPreparing && mediaPlayer != null) {
                resumeCurrent()
                return
            }
        }
        startNewClip(messageId, audioUrl, knownDurationMs)
    }

    private fun startNewClip(messageId: String, audioUrl: String, knownDurationMs: Long) {
        stop()
        _state.value = VoicePlaybackUiState(
            activeMessageId = messageId,
            isPreparing = true,
            isPlaying = false,
            currentPosMs = 0L,
            durationMs = knownDurationMs
        )
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(audioUrl)
                setOnPreparedListener { player ->
                    if (_state.value.activeMessageId != messageId) {
                        runCatching { player.release() }
                        return@setOnPreparedListener
                    }
                    val actualDuration = player.duration.toLong().coerceAtLeast(knownDurationMs)
                    player.start()
                    _state.value = VoicePlaybackUiState(
                        activeMessageId = messageId,
                        isPreparing = false,
                        isPlaying = true,
                        currentPosMs = 0L,
                        durationMs = actualDuration
                    )
                    startProgressPolling(messageId, player)
                }
                setOnCompletionListener {
                    progressJob?.cancel()
                    _state.value = _state.value.copy(
                        isPlaying = false,
                        isPreparing = false,
                        currentPosMs = _state.value.durationMs
                    )
                    releasePlayerOnly()
                }
                setOnErrorListener { _, _, _ ->
                    progressJob?.cancel()
                    releasePlayerOnly()
                    _state.value = VoicePlaybackUiState(
                        errorMessageId = messageId,
                        errorText = "Playback failed"
                    )
                    true
                }
            }
            mediaPlayer = mp
            mp.prepareAsync()
        } catch (e: Exception) {
            Log.w(TAG, "Unable to play voice message $messageId", e)
            releasePlayerOnly()
            _state.value = VoicePlaybackUiState(
                errorMessageId = messageId,
                errorText = "Playback error"
            )
        }
    }

    private fun pauseCurrent() {
        val mp = mediaPlayer ?: return
        runCatching {
            if (mp.isPlaying) {
                mp.pause()
            }
        }
        progressJob?.cancel()
        _state.value = _state.value.copy(isPlaying = false)
    }

    private fun resumeCurrent() {
        val mp = mediaPlayer ?: return
        val id = _state.value.activeMessageId ?: return
        runCatching {
            mp.start()
            _state.value = _state.value.copy(isPlaying = true)
            startProgressPolling(id, mp)
        }.onFailure {
            stop()
            _state.value = VoicePlaybackUiState(
                errorMessageId = id,
                errorText = "Could not resume audio"
            )
        }
    }

    private fun startProgressPolling(messageId: String, player: MediaPlayer) {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive && _state.value.activeMessageId == messageId && _state.value.isPlaying) {
                val pos = runCatching { player.currentPosition.toLong() }.getOrDefault(0L)
                _state.value = _state.value.copy(currentPosMs = pos)
                delay(100L)
            }
        }
    }

    fun stop() {
        progressJob?.cancel()
        progressJob = null
        releasePlayerOnly()
        _state.value = VoicePlaybackUiState()
    }

    private fun releasePlayerOnly() {
        val mp = mediaPlayer ?: return
        mediaPlayer = null
        runCatching {
            if (mp.isPlaying) mp.stop()
        }
        runCatching { mp.reset() }
        runCatching { mp.release() }
    }

    fun release() {
        stop()
        scope.cancel()
    }

    private companion object {
        const val TAG = "VoicePlayer"
    }
}
