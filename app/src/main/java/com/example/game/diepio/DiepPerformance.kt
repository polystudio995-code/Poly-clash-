package com.example.game.diepio

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.view.Display
import android.view.Window
import kotlin.math.abs

enum class GraphicsQuality(val label: String, val shortLabel: String, val description: String) {
    AUTO("Auto", "AUTO", "Adapts live for zero lag"),
    LOW("Low", "LOW", "Old phones & max battery"),
    MEDIUM("Balanced", "MED", "Smooth on mid-range phones"),
    HIGH("High", "HIGH", "Trails, halos & rich detail"),
    ULTRA("Ultra", "ULTRA", "Max glow, rings & crispness")
}

enum class FpsTarget(val label: String, val targetHz: Int, val description: String) {
    AUTO("Auto", 0, "Matches your screen Hz"),
    FPS_30("30 FPS", 30, "Cool & stable on old phones"),
    FPS_60("60 FPS", 60, "Classic smooth standard"),
    FPS_90("90 FPS", 90, "High-refresh displays"),
    FPS_120("120 FPS", 120, "Ultra-smooth flagships"),
    MAX("Unlimited", 0, "No FPS cap or VSync lock")
}

enum class RenderClarity(
    val label: String,
    val strokeScale: Float,
    val textStrokeScale: Float,
    val description: String
) {
    STANDARD("Normal", 1.0f, 1.0f, "Soft balanced outlines"),
    CRISP("Crisp", 1.15f, 1.15f, "Cleaner vector silhouettes"),
    ULTRA_CLEAR("HD Sharp", 1.32f, 1.28f, "Bold ink outlines & sharp text")
}

data class GraphicsConfig(
    val quality: GraphicsQuality = GraphicsQuality.AUTO,
    val fpsTarget: FpsTarget = FpsTarget.MAX,
    val clarity: RenderClarity = RenderClarity.CRISP,
    val showFps: Boolean = true
)

data class QualityProfile(
    val maxShapes: Int,
    val maxSandboxShapes: Int,
    val maxShockwaves: Int,
    val maxFloatingTexts: Int,
    val maxLightningArcs: Int,
    val maxSplitBulletsCap: Int,
    val showBulletTrails: Boolean,
    val showModifierHalos: Boolean,
    val detailedBushes: Boolean,
    val doubleShockwaves: Boolean,
    val bulletSpecularDot: Boolean,
    val outlineFloatingText: Boolean,
    val showNestAura: Boolean,
    val hudEmitIntervalSec: Float,
    val maxShapeSpawnsPerTick: Int,
    val neonTrailMult: Float
)

object QualityProfiles {
    val LOW = QualityProfile(
        maxShapes = 76,
        maxSandboxShapes = 34,
        maxShockwaves = 6,
        maxFloatingTexts = 10,
        maxLightningArcs = 4,
        maxSplitBulletsCap = 135,
        showBulletTrails = false,
        showModifierHalos = false,
        detailedBushes = false,
        doubleShockwaves = false,
        bulletSpecularDot = false,
        outlineFloatingText = false,
        showNestAura = false,
        hudEmitIntervalSec = 0.10f,
        maxShapeSpawnsPerTick = 1,
        neonTrailMult = 0.55f
    )
    val MEDIUM = QualityProfile(
        maxShapes = 110,
        maxSandboxShapes = 46,
        maxShockwaves = 12,
        maxFloatingTexts = 18,
        maxLightningArcs = 8,
        maxSplitBulletsCap = 195,
        showBulletTrails = true,
        showModifierHalos = false,
        detailedBushes = false,
        doubleShockwaves = false,
        bulletSpecularDot = false,
        outlineFloatingText = true,
        showNestAura = true,
        hudEmitIntervalSec = 0.075f,
        maxShapeSpawnsPerTick = 1,
        neonTrailMult = 0.78f
    )
    val HIGH = QualityProfile(
        maxShapes = 145,
        maxSandboxShapes = 58,
        maxShockwaves = 20,
        maxFloatingTexts = 30,
        maxLightningArcs = 14,
        maxSplitBulletsCap = 260,
        showBulletTrails = true,
        showModifierHalos = true,
        detailedBushes = true,
        doubleShockwaves = false,
        bulletSpecularDot = true,
        outlineFloatingText = true,
        showNestAura = true,
        hudEmitIntervalSec = 0.055f,
        maxShapeSpawnsPerTick = 1,
        neonTrailMult = 1.0f
    )
    val ULTRA = QualityProfile(
        maxShapes = 165,
        maxSandboxShapes = 68,
        maxShockwaves = 30,
        maxFloatingTexts = 44,
        maxLightningArcs = 20,
        maxSplitBulletsCap = 320,
        showBulletTrails = true,
        showModifierHalos = true,
        detailedBushes = true,
        doubleShockwaves = true,
        bulletSpecularDot = true,
        outlineFloatingText = true,
        showNestAura = true,
        hudEmitIntervalSec = 0.045f,
        maxShapeSpawnsPerTick = 2,
        neonTrailMult = 1.25f
    )

    fun forQuality(q: GraphicsQuality): QualityProfile = when (q) {
        GraphicsQuality.LOW -> LOW
        GraphicsQuality.MEDIUM -> MEDIUM
        GraphicsQuality.HIGH -> HIGH
        GraphicsQuality.ULTRA -> ULTRA
        GraphicsQuality.AUTO -> MEDIUM
    }
}

data class DeviceHardwareInfo(
    val totalRamGb: Int,
    val cpuCores: Int,
    val maxRefreshHz: Int,
    val isLowRam: Boolean,
    val suggestedQuality: GraphicsQuality,
    val suggestedFps: FpsTarget
) {
    val summaryLabel: String
        get() = "${totalRamGb}GB · ${maxRefreshHz}Hz · ${suggestedQuality.label}"
}

object DeviceTierDetector {
    fun detect(context: Context): DeviceHardwareInfo {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val isLowRam = am?.isLowRamDevice == true
        val memInfo = ActivityManager.MemoryInfo()
        runCatching { am?.getMemoryInfo(memInfo) }
        val totalRamBytes = memInfo.totalMem.coerceAtLeast(1_000_000_000L)
        val totalRamGb = ((totalRamBytes + 536_870_912L) / 1_073_741_824L).toInt().coerceAtLeast(1)
        val cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val maxHz = detectMaxRefreshRate(context)

        val suggestedQuality = when {
            isLowRam || totalRamGb <= 2 || cpuCores <= 4 -> GraphicsQuality.LOW
            totalRamGb <= 4 || cpuCores <= 6 -> GraphicsQuality.MEDIUM
            totalRamGb >= 8 && maxHz >= 90 -> GraphicsQuality.ULTRA
            else -> GraphicsQuality.HIGH
        }

        val suggestedFps = when {
            isLowRam || totalRamGb <= 2 -> FpsTarget.FPS_30
            maxHz >= 115 -> FpsTarget.FPS_120
            maxHz >= 85 -> FpsTarget.FPS_90
            else -> FpsTarget.FPS_60
        }

        return DeviceHardwareInfo(
            totalRamGb = totalRamGb,
            cpuCores = cpuCores,
            maxRefreshHz = maxHz,
            isLowRam = isLowRam,
            suggestedQuality = suggestedQuality,
            suggestedFps = suggestedFps
        )
    }

    @Suppress("DEPRECATION")
    private fun detectMaxRefreshRate(context: Context): Int {
        return runCatching {
            val display: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                context.display
            } else {
                val wm = context.getSystemService(Context.WINDOW_SERVICE) as? android.view.WindowManager
                wm?.defaultDisplay
            }
            val modes = display?.supportedModes
            if (!modes.isNullOrEmpty()) {
                modes.maxOf { it.refreshRate }.toInt().coerceIn(30, 240)
            } else {
                display?.refreshRate?.toInt()?.coerceIn(30, 240) ?: 60
            }
        }.getOrDefault(60)
    }
}

object DisplayRefreshHelper {
    @Suppress("DEPRECATION")
    fun applyPreferredRefreshRate(window: Window, fpsTarget: FpsTarget) {
        runCatching {
            val params = window.attributes
            val display: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.context.display
            } else {
                window.windowManager.defaultDisplay
            }
            val modes = display?.supportedModes
            if (!modes.isNullOrEmpty()) {
                val current = display.mode
                // Keep native resolution to preserve maximum sharpness & clarity
                val sameResModes = modes.filter {
                    it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight
                }.ifEmpty { modes.toList() }

                val chosen = when (fpsTarget) {
                    FpsTarget.AUTO, FpsTarget.MAX -> sameResModes.maxByOrNull { it.refreshRate }
                    FpsTarget.FPS_30 -> sameResModes.minByOrNull { abs(it.refreshRate - 60f) } // pace 30 cleanly on 60Hz panel
                    else -> {
                        val desired = fpsTarget.targetHz.toFloat()
                        sameResModes.minByOrNull { abs(it.refreshRate - desired) }
                    }
                }
                if (chosen != null) {
                    params.preferredDisplayModeId = chosen.modeId
                    params.preferredRefreshRate = chosen.refreshRate
                }
            } else {
                params.preferredRefreshRate = if (fpsTarget.targetHz > 0) fpsTarget.targetHz.toFloat() else 0f
            }
            window.attributes = params
        }
    }
}
