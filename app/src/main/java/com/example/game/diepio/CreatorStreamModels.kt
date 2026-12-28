package com.example.game.diepio

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.os.Environment
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.log10
import kotlin.math.sqrt

enum class StreamPlatform(
    val label: String,
    val shortLabel: String,
    val defaultRtmpUrl: String,
    val defaultBitrateMbps: Int,
    val accentHex: Long,
    val oauthNote: String
) {
    YOUTUBE(
        label = "YouTube Live",
        shortLabel = "YouTube",
        defaultRtmpUrl = "rtmps://a.rtmps.youtube.com/live2",
        defaultBitrateMbps = 12,
        accentHex = 0xFFFF3D3D,
        oauthNote = "Google OAuth streaming scopes not configured — use your YouTube Studio stream key."
    ),
    TWITCH(
        label = "Twitch",
        shortLabel = "Twitch",
        defaultRtmpUrl = "rtmps://live.twitch.tv/app",
        defaultBitrateMbps = 8,
        accentHex = 0xFFA970FF,
        oauthNote = "Twitch OAuth client not configured — paste your primary stream key from Twitch Dashboard."
    ),
    KICK(
        label = "Kick",
        shortLabel = "Kick",
        defaultRtmpUrl = "rtmps://fa723fc1b171.global-contribute.live-video.net/app",
        defaultBitrateMbps = 8,
        accentHex = 0xFF53FC18,
        oauthNote = "Kick OAuth API not configured — copy the ingest URL & stream key from Kick Creator Dashboard."
    ),
    TIKTOK(
        label = "TikTok Live",
        shortLabel = "TikTok",
        defaultRtmpUrl = "rtmps://push-rtmp-l11-sg01.tiktokcdn.com/game",
        defaultBitrateMbps = 6,
        accentHex = 0xFF00F2EA,
        oauthNote = "TikTok Live OAuth requires partner access — paste your Live Studio server URL & key."
    ),
    FACEBOOK(
        label = "Facebook Gaming",
        shortLabel = "Facebook",
        defaultRtmpUrl = "rtmps://live-api-s.facebook.com:443/rtmp",
        defaultBitrateMbps = 8,
        accentHex = 0xFF2D88FF,
        oauthNote = "Meta OAuth app not configured — use your Facebook Live Producer persistent stream key."
    );

    companion object {
        fun fromStored(name: String?): StreamPlatform =
            entries.firstOrNull { it.name == name } ?: YOUTUBE
    }
}

enum class StreamAspectRatio(
    val label: String,
    val ratio: Float,
    val subtitle: String
) {
    LANDSCAPE_16_9("16:9", 16f / 9f, "YouTube Live · Twitch · Kick"),
    VERTICAL_9_16("9:16", 9f / 16f, "YouTube Shorts · TikTok"),
    SQUARE_1_1("1:1", 1f, "Social Feed · Square"),
    CLASSIC_4_3("4:3", 4f / 3f, "Retro · Classic");

    fun next(): StreamAspectRatio {
        val list = entries
        return list[(ordinal + 1) % list.size]
    }

    companion object {
        fun fromStored(name: String?): StreamAspectRatio =
            entries.firstOrNull { it.name == name } ?: LANDSCAPE_16_9
    }
}

enum class StreamResolution(
    val label: String,
    val shortSidePx: Int,
    val minBitrateMbps: Int,
    val maxBitrateMbps: Int,
    val defaultBitrateMbps: Int
) {
    HD_720P("720p", 720, 2, 12, 5),
    FHD_1080P("1080p", 1080, 4, 24, 10),
    UHD_4K("4K", 2160, 12, 50, 28);

    fun dimensionsFor(aspect: StreamAspectRatio): Pair<Int, Int> {
        val shortSide = shortSidePx
        return when {
            aspect.ratio >= 1f -> {
                val width = (shortSide * aspect.ratio).toInt()
                evenPx(width) to evenPx(shortSide)
            }
            else -> {
                val height = (shortSide / aspect.ratio).toInt()
                evenPx(shortSide) to evenPx(height)
            }
        }
    }

    private fun evenPx(v: Int): Int = if (v % 2 == 0) v else v + 1

    companion object {
        fun fromStored(name: String?): StreamResolution =
            entries.firstOrNull { it.name == name } ?: FHD_1080P
    }
}

enum class StreamFrameRate(val fps: Int, val label: String) {
    FPS_30(30, "30 fps"),
    FPS_60(60, "60 fps");

    companion object {
        fun fromStored(name: String?): StreamFrameRate =
            entries.firstOrNull { it.name == name } ?: FPS_60
    }
}

data class AudioInputDeviceInfo(
    val id: Int,
    val label: String,
    val typeLabel: String,
    val isExternal: Boolean
)

data class CreatorStreamConfig(
    val platform: StreamPlatform = StreamPlatform.YOUTUBE,
    val customRtmpUrl: String = StreamPlatform.YOUTUBE.defaultRtmpUrl,
    val streamKey: String = "",
    val aspectRatio: StreamAspectRatio = StreamAspectRatio.LANDSCAPE_16_9,
    val resolution: StreamResolution = StreamResolution.FHD_1080P,
    val frameRate: StreamFrameRate = StreamFrameRate.FPS_60,
    val bitrateMbps: Int = StreamResolution.FHD_1080P.defaultBitrateMbps,
    val micVolume: Float = 0.85f,
    val gameVolume: Float = 0.80f,
    val micMuted: Boolean = false,
    val noiseSuppression: Boolean = true,
    val selectedMicDeviceId: Int = -1,
    val showAspectGuide: Boolean = true
) {
    val effectiveRtmpUrl: String
        get() = customRtmpUrl.trim().ifBlank { platform.defaultRtmpUrl }

    val hasValidStreamKey: Boolean
        get() = streamKey.trim().length >= 6

    val outputDimensionsLabel: String
        get() {
            val (w, h) = resolution.dimensionsFor(aspectRatio)
            return "${w}×${h} @ ${frameRate.fps}fps"
        }

    fun clamped(): CreatorStreamConfig {
        val clampedBitrate = bitrateMbps.coerceIn(resolution.minBitrateMbps, resolution.maxBitrateMbps)
        return copy(
            bitrateMbps = clampedBitrate,
            micVolume = micVolume.coerceIn(0f, 1f),
            gameVolume = gameVolume.coerceIn(0f, 1f)
        )
    }
}

data class CreatorStreamSessionState(
    val isLive: Boolean = false,
    val isPaused: Boolean = false,
    val elapsedSec: Int = 0,
    val savedClipsCount: Int = 0,
    val lastClipMessage: String? = null,
    val micRmsNormalized: Float = 0f,
    val hasMicPermission: Boolean = false,
    val noiseSuppressorHardwareAvailable: Boolean = false,
    val noiseSuppressorActive: Boolean = false,
    val availableMics: List<AudioInputDeviceInfo> = emptyList(),
    val micActive: Boolean = false,
    val statusNotice: String? = null,
    val barVisible: Boolean = false
) {
    val formattedElapsed: String
        get() {
            val hrs = elapsedSec / 3600
            val mins = (elapsedSec % 3600) / 60
            val secs = elapsedSec % 60
            return if (hrs > 0) {
                "%d:%02d:%02d".format(hrs, mins, secs)
            } else {
                "%d:%02d".format(mins, secs)
            }
        }
}

object CreatorAudioDeviceScanner {
    fun hasRecordAudioPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

    fun scanInputDevices(context: Context): List<AudioInputDeviceInfo> {
        val result = mutableListOf(
            AudioInputDeviceInfo(
                id = -1,
                label = "Auto / Default Mic",
                typeLabel = "System",
                isExternal = false
            )
        )
        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return result
            val inputs = am.getDevices(AudioManager.GET_DEVICES_INPUTS)
            for (device in inputs) {
                val (typeLabel, isExternal) = when (device.type) {
                    AudioDeviceInfo.TYPE_BUILTIN_MIC -> "Built-in" to false
                    AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired Headset" to true
                    AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> "USB Mic" to true
                    AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth Mic" to true
                    else -> {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                            device.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                        ) {
                            "BLE Headset" to true
                        } else {
                            continue
                        }
                    }
                }
                val product = device.productName?.toString()?.trim().orEmpty()
                val label = if (product.isNotBlank() && isExternal) "$product ($typeLabel)" else typeLabel
                if (result.none { it.id == device.id }) {
                    result.add(
                        AudioInputDeviceInfo(
                            id = device.id,
                            label = label,
                            typeLabel = typeLabel,
                            isExternal = isExternal
                        )
                    )
                }
            }
        }
        return result
    }
}

/**
 * Real Android AudioRecord microphone monitor with optional hardware NoiseSuppressor
 * and software noise-gate fallback. Routes preferred external USB/Bluetooth/wired mics.
 */
class CreatorMicMonitor(
    private val context: Context,
    private val onLevelUpdate: (rmsNormalized: Float, active: Boolean, hwNsActive: Boolean) -> Unit
) {
    @Volatile private var running = false
    @Volatile private var worker: Thread? = null
    @Volatile private var micVolume: Float = 0.85f
    @Volatile private var micMuted: Boolean = false
    @Volatile private var noiseSuppression: Boolean = true
    @Volatile private var preferredDeviceId: Int = -1
    @Volatile private var activeDeviceId: Int = -1
    @Volatile private var activeNsSetting: Boolean = true

    fun updateSettings(
        volume: Float,
        muted: Boolean,
        noiseSuppressionEnabled: Boolean,
        deviceId: Int
    ) {
        micVolume = volume.coerceIn(0f, 1f)
        micMuted = muted
        noiseSuppression = noiseSuppressionEnabled
        preferredDeviceId = deviceId
        if (running && (deviceId != activeDeviceId || noiseSuppressionEnabled != activeNsSetting)) {
            stop()
            start()
        }
    }

    @SuppressLint("MissingPermission")
    fun start() {
        if (running) return
        if (!CreatorAudioDeviceScanner.hasRecordAudioPermission(context)) {
            onLevelUpdate(0f, false, false)
            return
        }
        running = true
        activeDeviceId = preferredDeviceId
        activeNsSetting = noiseSuppression
        worker = thread(name = "CreatorMicMonitor", isDaemon = true) {
            val sampleRate = 16000
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) {
                running = false
                onLevelUpdate(0f, false, false)
                return@thread
            }
            var record: AudioRecord? = null
            var suppressor: NoiseSuppressor? = null
            var hwNsEnabled = false
            try {
                val source = if (noiseSuppression) {
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION
                } else {
                    MediaRecorder.AudioSource.MIC
                }
                record = AudioRecord(
                    source,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    (minBuf * 2).coerceAtLeast(2048)
                )
                if (record.state != AudioRecord.STATE_INITIALIZED) {
                    record.release()
                    running = false
                    onLevelUpdate(0f, false, false)
                    return@thread
                }
                if (activeDeviceId >= 0) {
                    val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                    val target = am?.getDevices(AudioManager.GET_DEVICES_INPUTS)
                        ?.firstOrNull { it.id == activeDeviceId }
                    if (target != null) {
                        runCatching { record.setPreferredDevice(target) }
                    }
                }
                if (activeNsSetting && NoiseSuppressor.isAvailable()) {
                    suppressor = runCatching {
                        NoiseSuppressor.create(record.audioSessionId)?.apply {
                            enabled = true
                        }
                    }.getOrNull()
                    hwNsEnabled = suppressor?.enabled == true
                }
                record.startRecording()
                val buf = ShortArray(1024)
                while (running) {
                    val read = record.read(buf, 0, buf.size)
                    if (read > 0) {
                        if (micMuted || micVolume <= 0.005f) {
                            onLevelUpdate(0f, true, hwNsEnabled)
                        } else {
                            var sumSq = 0.0
                            for (i in 0 until read) {
                                val s = buf[i].toDouble() / 32768.0
                                sumSq += s * s
                            }
                            var rms = sqrt(sumSq / read).toFloat() * micVolume
                            // Software noise gate fallback when hardware NS isn't active
                            if (noiseSuppression && !hwNsEnabled && rms < 0.018f) {
                                rms = 0f
                            }
                            val db = if (rms > 1e-5f) 20f * log10(rms) else -60f
                            val normalized = ((db + 52f) / 48f).coerceIn(0f, 1f)
                            onLevelUpdate(normalized, true, hwNsEnabled)
                        }
                    }
                }
            } catch (_: Throwable) {
                // Mic unavailable (e.g. emulator without input device or permission revoked)
            } finally {
                runCatching { suppressor?.release() }
                runCatching {
                    record?.stop()
                    record?.release()
                }
                running = false
                onLevelUpdate(0f, false, false)
            }
        }
    }

    fun stop() {
        running = false
        val t = worker
        worker = null
        if (t != null && t != Thread.currentThread()) {
            runCatching { t.join(250L) }
        }
    }
}

object CreatorClipSaver {
    data class ClipResult(val fileName: String, val totalClips: Int)

    fun saveHighlightClip(
        context: Context,
        config: CreatorStreamConfig,
        hud: DiepHudSnapshot,
        elapsedSec: Int
    ): ClipResult {
        val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
        val clipsDir = File(baseDir, "PolyClashClips").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "polyclash_${config.aspectRatio.label.replace(':', 'x')}_$stamp.json"
        val outFile = File(clipsDir, fileName)
        val (w, h) = config.resolution.dimensionsFor(config.aspectRatio)
        val json = JSONObject().apply {
            put("app", "Poly Clash")
            put("savedAtEpochMs", System.currentTimeMillis())
            put("platform", config.platform.label)
            put("aspectRatio", config.aspectRatio.label)
            put("resolution", "${w}x${h}")
            put("frameRate", config.frameRate.fps)
            put("bitrateMbps", config.bitrateMbps)
            put("streamElapsedSec", elapsedSec)
            put("tankClass", hud.tankClass.displayName)
            put("level", hud.level)
            put("score", hud.score)
            put("kills", hud.kills)
            put("replayFramesBuffered", hud.creatorRecordedFrames)
            put("micMuted", config.micMuted)
            put("micVolumePct", (config.micVolume * 100).toInt())
            put("gameVolumePct", (config.gameVolume * 100).toInt())
            put("noiseSuppression", config.noiseSuppression)
        }
        outFile.writeText(json.toString(2))
        val total = clipsDir.listFiles { f -> f.isFile && f.name.endsWith(".json") }?.size ?: 1
        return ClipResult(fileName = fileName, totalClips = total)
    }

    fun countSavedClips(context: Context): Int {
        val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
        val clipsDir = File(baseDir, "PolyClashClips")
        return clipsDir.listFiles { f -> f.isFile && f.name.endsWith(".json") }?.size ?: 0
    }
}
