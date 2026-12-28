package com.example.game.diepio

import android.content.Context
import android.graphics.Canvas as AndroidCanvas
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.game.security.OWNER_DISPLAY_NAME
import com.example.game.session.BotArchetype
import com.example.game.session.BotBehavior
import com.example.game.session.OfflineSandboxConfig
import com.example.ui.theme.FredokaFont
import com.example.ui.theme.TitanOneFont
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Hardware-accelerated native View driving an adaptive 30–144 FPS diep.io arena loop
 * with deterministic physics sub-stepping for zero-lag play from old to flagship phones.
 */
class DiepCanvasView(
    context: Context,
    private val engine: DiepEngine,
    private val hardwareMaxHz: Int = 60
) : View(context) {
    private var lastFrameNs = System.nanoTime()
    private var frameCount = 0
    private var fpsWindowStartNs = lastFrameNs
    private var currentFps = 60
    private var stepAccumSec = 0f
    private var smoothedDt = FIXED_SIM_DT
    private var lastBgColor = engine.arenaTheme.outerBg
    private var attached = false

    init {
        setWillNotDraw(false)
        setBackgroundColor(lastBgColor)
    }

    override fun isOpaque(): Boolean = true

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        attached = true
        lastFrameNs = System.nanoTime()
        fpsWindowStartNs = lastFrameNs
        frameCount = 0
        postInvalidateOnAnimation()
    }

    override fun onDetachedFromWindow() {
        attached = false
        super.onDetachedFromWindow()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE && attached) {
            lastFrameNs = System.nanoTime()
            postInvalidateOnAnimation()
        }
    }

    override fun onDraw(canvas: AndroidCanvas) {
        val now = System.nanoTime()
        val rawDt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, MAX_FRAME_DT)
        lastFrameNs = now

        val bg = engine.arenaTheme.outerBg
        if (bg != lastBgColor) {
            lastBgColor = bg
            setBackgroundColor(bg)
        }

        val currentPhase = engine.phase
        val targetHz = engine.graphicsConfig.fpsTarget.targetHz
        val isUnlimited = engine.graphicsConfig.fpsTarget == FpsTarget.MAX
        val saveCount = canvas.save()
        try {
            if (currentPhase == DiepPhase.PAUSED) {
                stepAccumSec = 0f
            } else if (isUnlimited) {
                // VSync-aligned smooth dt damping avoids micro-stutter on variable refresh displays
                stepAccumSec = 0f
                smoothedDt = if (rawDt > smoothedDt * 2.2f) {
                    smoothedDt + (rawDt - smoothedDt) * 0.35f
                } else {
                    smoothedDt + (rawDt - smoothedDt) * 0.65f
                }
                engine.step(smoothedDt.coerceIn(0.001f, MAX_FRAME_DT))
            } else {
                // Fixed-timestep accumulator when user explicitly chooses a capped FPS mode
                val maxSubsteps = if (currentPhase == DiepPhase.TITLE) 1 else 3
                stepAccumSec = (stepAccumSec + rawDt).coerceAtMost(FIXED_SIM_DT * maxSubsteps)
                var subSteps = 0
                while (stepAccumSec >= FIXED_SIM_DT && subSteps < maxSubsteps) {
                    engine.step(FIXED_SIM_DT)
                    stepAccumSec -= FIXED_SIM_DT
                    subSteps++
                }
                if (subSteps >= maxSubsteps) {
                    stepAccumSec = 0f
                }
            }
            engine.draw(canvas, width, height)
        } catch (_: Throwable) {
            // Keep screen solid on restricted GPUs instead of flashing a blank buffer
            canvas.drawColor(bg)
        } finally {
            canvas.restoreToCount(saveCount)
        }

        // Zero-allocation rolling FPS meter (uncapped readout; reports to engine every ~500 ms)
        frameCount++
        val elapsedNs = now - fpsWindowStartNs
        if (elapsedNs >= 500_000_000L) {
            val measured = ((frameCount * 1_000_000_000L) / elapsedNs).toInt().coerceAtLeast(1)
            currentFps = ((currentFps * 0.35f) + (measured * 0.65f)).roundToInt().coerceAtLeast(1)
            val refHz = if (targetHz > 0) targetHz else hardwareMaxHz.coerceAtLeast(30)
            engine.reportFrameTiming(currentFps, refHz)
            frameCount = 0
            fpsWindowStartNs = now
        }

        if (attached && windowVisibility == VISIBLE) {
            if (currentPhase == DiepPhase.PAUSED) {
                postInvalidateDelayed(250L)
            } else {
                // Align every active frame with Choreographer VSync (DisplayRefreshHelper unlocks max Hz natively)
                postInvalidateOnAnimation()
            }
        }
    }
}

@Composable
fun DiepScreen(
    engine: DiepEngine,
    phase: DiepPhase,
    hud: DiepHudSnapshot,
    gameMode: GameMode,
    preferredTeam: TeamColor,
    startLevel: Int,
    activeSkill: ActiveSkill,
    arenaTheme: ArenaTheme,
    squadRole: SquadRole,
    scrap: Int,
    trophies: Int,
    equippedChassis: GarageChassis,
    equippedTurret: GarageTurret,
    equippedGadget: GarageGadget,
    unlockedParts: Set<String>,
    selectedClan: ClanId,
    clanPoints: Map<ClanId, Int>,
    dailyKills: Int,
    playerName: String,
    soundMuted: Boolean,
    deathReport: DeathReport?,
    unlockedAchievements: Set<String>,
    onSelectMode: (GameMode) -> Unit,
    onSelectTeam: (TeamColor) -> Unit,
    onSelectStartLevel: (Int) -> Unit,
    onSelectSkill: (ActiveSkill) -> Unit,
    onSelectTheme: (ArenaTheme) -> Unit,
    onSelectSquadRole: (SquadRole) -> Unit,
    onSelectChassis: (GarageChassis) -> Unit,
    onSelectTurret: (GarageTurret) -> Unit,
    onSelectGadget: (GarageGadget) -> Unit,
    onSelectClan: (ClanId) -> Unit,
    onNameChange: (String) -> Unit,
    onPlay: () -> Unit,
    onTogglePause: () -> Unit,
    onReturnTitle: () -> Unit,
    onToggleMute: () -> Unit,
    onMoveInput: (Float, Float) -> Unit,
    onAimFire: (Boolean, Float, Float) -> Unit,
    onUpgradeStat: (StatKind) -> Unit,
    onQueueMaxStat: (StatKind) -> Unit,
    onUpgradeClass: (TankClass) -> Unit,
    onSelectBodyUpgrade: (BodyUpgrade) -> Unit,
    onSelectLv60Pet: (PetTankType?) -> Unit = {},
    onPickModifier: (AmmoModifier) -> Unit,
    onTriggerSkill: () -> Unit,
    onToggleAutoFire: () -> Unit,
    onToggleAutoSpin: () -> Unit,
    onToggleDroneRepel: () -> Unit,
    onToggleCreatorMode: () -> Unit = {},
    onStartCreatorMode: () -> Unit = {},
    onOpenCreatorRewards: () -> Unit = {},
    creatorProfile: CreatorProfile = CreatorProfile(),
    showCreatorVerifyPrompt: Boolean = false,
    onVerifyCreator: (CreatorPlatform, String, Int) -> String? = { _, _, _ -> null },
    onUnlinkCreator: () -> Unit = {},
    onDismissCreatorPrompt: () -> Unit = {},
    onOpenStreamStudio: () -> Unit = {},
    isStreamLive: Boolean = false,
    onSandboxSelectTank: (TankClass) -> Unit,
    onSandboxCycleTank: (Int) -> Unit,
    onSandboxToggleGodMode: () -> Unit,
    onSandboxToggleCelestial: () -> Unit,
    onSandboxRollMods: () -> Unit,
    onSandboxMaxStats: () -> Unit,
    onSandboxResetStats: () -> Unit,
    onSandboxSelectColor: (TeamColor) -> Unit,
    onSandboxSpawnBot: () -> Unit,
    onSandboxSpawnBoss: () -> Unit,
    onSandboxSelfDestruct: () -> Unit,
    onSandboxSpawnAlpha: () -> Unit,
    onSandboxClearBots: () -> Unit,
    sandboxConfig: OfflineSandboxConfig = OfflineSandboxConfig(),
    onSandboxBotCountChange: (Int) -> Unit = {},
    onSandboxDifficultyChange: (BotArchetype) -> Unit = {},
    onSandboxBehaviorChange: (BotBehavior) -> Unit = {},
    onSandboxUnlimitedHealthChange: (Boolean) -> Unit = {},
    onSandboxSpeedMultiplierChange: (Float) -> Unit = {},
    onSandboxBulletPowerChange: (Float) -> Unit = {},
    onSandboxResetDefaults: () -> Unit = {},
    onShareChallenge: (Int, Int) -> Unit,
    isSignedIn: Boolean = false,
    activeRoomCode: String = "",
    onOpenMultiplayer: () -> Unit = {},
    onOpenCloudSave: () -> Unit = {},
    guestNotice: String? = null,
    graphicsConfig: GraphicsConfig = GraphicsConfig(),
    hardwareInfo: DeviceHardwareInfo? = null,
    onSelectGraphicsQuality: (GraphicsQuality) -> Unit = {},
    onSelectFpsTarget: (FpsTarget) -> Unit = {},
    onSelectRenderClarity: (RenderClarity) -> Unit = {},
    onToggleShowFps: () -> Unit = {},
    onAutoTuneGraphics: () -> Unit = {},
    selectedCountry: CountryInfo = CountryDirectory.findByCode("IN"),
    botPool: CountryBotPool? = null,
    onSelectCountry: (CountryInfo) -> Unit = {},
    chatMessages: List<TeamChatMessage> = emptyList(),
    onSendChatMessage: (String) -> Unit = {},
    chatRosterPeers: List<com.example.game.multiplayer.ChatPeer> = emptyList(),
    activeDmPeer: com.example.game.multiplayer.ChatPeer? = null,
    directChatMessages: List<TeamChatMessage> = emptyList(),
    isVoiceUploading: Boolean = false,
    chatError: String? = null,
    onClearChatError: () -> Unit = {},
    onOpenDirectChat: (com.example.game.multiplayer.ChatPeer) -> Unit = {},
    onCloseDirectChat: () -> Unit = {},
    onSendDirectMessage: (String) -> Unit = {},
    onSendVoiceClip: (com.example.game.multiplayer.RecordedVoiceClip) -> Unit = { clip -> runCatching { clip.file.delete() } },
    onSendDirectVoiceClip: (com.example.game.multiplayer.RecordedVoiceClip) -> Unit = { clip -> runCatching { clip.file.delete() } },
    activeLevelPass: ActiveLevelPassState = ActiveLevelPassState(),
    respawnAdState: RespawnAdState = RespawnAdState(),
    onPurchaseLevelPass: (LevelPassPlan) -> Unit = {},
    onClearLevelPass: () -> Unit = {},
    onRespawnWithPenalty: () -> Unit = {},
    onRespawnKeepLevelPaid: () -> Unit = {},
    onWatchAdOrRespawnSameLevel: () -> Unit = {},
    isOwner: Boolean = false,
    openSecurityAlertCount: Int = 0,
    onOpenSecurityCenter: () -> Unit = {},
    onOpenOwnerInbox: () -> Unit = {},
    activePet: ActivePetState = ActivePetState(),
    petAdState: PetAdWatchState = PetAdWatchState(),
    onBuyPet: (PetTankType) -> Unit = {},
    onBuyAllPets: () -> Unit = {},
    onToggleEquipPet: (PetTankType) -> Boolean = { false },
    onWatchPetAd: (PetTankType) -> Unit = {},
    onClearPet: () -> Unit = {},
    worldCoins: Int = 0,
    isOnline: Boolean = true,
    onUnlockPetWithCoins: (PetTankType) -> Boolean = { false },
    onTriggerPetSkill: () -> Unit = {},
    seasonalState: SeasonalState = SeasonalState(),
    onSelectSeasonalMode: (GameMode) -> Unit = {},
    onStartSeasonalMatch: (GameMode) -> Unit = {},
    onClaimSeasonalReward: () -> Unit = {},
    friendParty: FriendPartyState = FriendPartyState(),
    onJoinFriendByUid: (String) -> Boolean = { false },
    onLeaveFriendParty: () -> Unit = {},
    onRemoveSavedFriend: (String) -> Unit = {},
    onShareUidInvite: (String?) -> Unit = {},
    onClearFriendFeedback: () -> Unit = {},
    lowDataMode: Boolean = false,
    onToggleLowDataMode: () -> Unit = {},
    controlConfig: ControlConfig = ControlConfig(),
    inputStatus: ConnectedInputStatus = ConnectedInputStatus(),
    usingMemoryFallback: Boolean = false,
    migrationMessage: String? = null,
    onSelectInputMode: (InputMode) -> Unit = {},
    onSelectTvControlMethod: (TvControlMethod) -> Unit = {},
    onSensitivityChange: (Float) -> Unit = {},
    onDeadzoneChange: (Float) -> Unit = {},
    onJoystickScaleChange: (Float) -> Unit = {},
    onJoystickOpacityChange: (Float) -> Unit = {},
    onToggleControlAutoFire: () -> Unit = {},
    onToggleRepositionTouch: () -> Unit = {},
    onResetJoystickPositions: () -> Unit = {},
    onMoveJoystickOffset: (Float, Float) -> Unit = { _, _ -> },
    onAimJoystickOffset: (Float, Float) -> Unit = { _, _ -> },
    onToggleTvLargeUi: () -> Unit = {},
    onRebindKey: (ControlAction, Int) -> Unit = { _, _ -> },
    onRebindGamepad: (ControlAction, Int) -> Unit = { _, _ -> },
    onResetControlDefaults: () -> Unit = {},
    onToggleCompatibilityMode: () -> Unit = {},
    onReloadLatestState: () -> Unit = {},
    onRebindingStateChanged: (Boolean) -> Unit = {},
    upgradeTreeToggleSignal: Int = 0
) {
    var showGarage by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx -> DiepCanvasView(ctx, engine, hardwareInfo?.maxRefreshHz ?: 60) },
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(phase, hud.creatorMode, controlConfig.inputMode, controlConfig.tvControlMethod, controlConfig.autoFireEnabled, inputStatus.detectedMode) {
                    if (phase == DiepPhase.PLAYING && !hud.creatorMode && controlConfig.usesMouse(inputStatus.detectedMode)) {
                        awaitPointerEventScope {
                            var lastRight = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull() ?: continue
                                if (change.type == androidx.compose.ui.input.pointer.PointerType.Mouse) {
                                    val cx = size.width * 0.5f
                                    val cy = size.height * 0.5f
                                    val dx = change.position.x - cx
                                    val dy = change.position.y - cy
                                    if (dx * dx + dy * dy > 16f) {
                                        val len = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                                        engine.aimX = dx / len
                                        engine.aimY = dy / len
                                    }
                                    val leftDown = event.buttons.isPrimaryPressed || change.pressed
                                    val rightDown = event.buttons.isSecondaryPressed
                                    engine.isFiringInput = leftDown || controlConfig.autoFireEnabled
                                    if (rightDown && !lastRight) onTriggerSkill()
                                    lastRight = rightDown
                                }
                            }
                        }
                    }
                }
        )

        when (phase) {
            DiepPhase.TITLE -> TitleOverlay(
                playerName = playerName,
                gameMode = gameMode,
                preferredTeam = preferredTeam,
                startLevel = startLevel,
                activeSkill = activeSkill,
                arenaTheme = arenaTheme,
                squadRole = squadRole,
                scrap = scrap,
                trophies = trophies,
                equippedChassis = equippedChassis,
                equippedTurret = equippedTurret,
                equippedGadget = equippedGadget,
                unlockedParts = unlockedParts,
                selectedClan = selectedClan,
                clanPoints = clanPoints,
                dailyKills = dailyKills,
                bestScore = hud.bestScore,
                matchSeed = hud.matchSeed,
                soundMuted = soundMuted,
                unlockedAchievements = unlockedAchievements,
                onSelectMode = onSelectMode,
                onSelectTeam = onSelectTeam,
                onSelectStartLevel = onSelectStartLevel,
                onSelectSkill = onSelectSkill,
                onSelectTheme = onSelectTheme,
                onSelectSquadRole = onSelectSquadRole,
                onSelectChassis = onSelectChassis,
                onSelectTurret = onSelectTurret,
                onSelectGadget = onSelectGadget,
                onOpenGarage = { showGarage = true },
                onSelectClan = onSelectClan,
                onNameChange = onNameChange,
                onPlay = onPlay,
                onStartCreatorMode = onStartCreatorMode,
                onOpenCreatorRewards = onOpenCreatorRewards,
                creatorVerified = creatorProfile.isEligible,
                onOpenStreamStudio = onOpenStreamStudio,
                isStreamLive = isStreamLive,
                onToggleMute = onToggleMute,
                onShareChallenge = onShareChallenge,
                isSignedIn = isSignedIn,
                activeRoomCode = activeRoomCode,
                onOpenMultiplayer = onOpenMultiplayer,
                onOpenCloudSave = onOpenCloudSave,
                guestNotice = guestNotice,
                graphicsConfig = graphicsConfig,
                hardwareInfo = hardwareInfo,
                onSelectGraphicsQuality = onSelectGraphicsQuality,
                onSelectFpsTarget = onSelectFpsTarget,
                onSelectRenderClarity = onSelectRenderClarity,
                onToggleShowFps = onToggleShowFps,
                onAutoTuneGraphics = onAutoTuneGraphics,
                selectedCountry = selectedCountry,
                botPool = botPool,
                activeLevelPass = activeLevelPass,
                onPurchaseLevelPass = onPurchaseLevelPass,
                onClearLevelPass = onClearLevelPass,
                isOwner = isOwner,
                openSecurityAlertCount = openSecurityAlertCount,
                onOpenSecurityCenter = onOpenSecurityCenter,
                onOpenOwnerInbox = onOpenOwnerInbox,
                activePet = activePet,
                petAdState = petAdState,
                onBuyPet = onBuyPet,
                onBuyAllPets = onBuyAllPets,
                onToggleEquipPet = onToggleEquipPet,
                onWatchPetAd = onWatchPetAd,
                onClearPet = onClearPet,
                worldCoins = worldCoins,
                isOnline = isOnline,
                onUnlockPetWithCoins = onUnlockPetWithCoins,
                seasonalState = seasonalState,
                onSelectSeasonalMode = onSelectSeasonalMode,
                onStartSeasonalMatch = onStartSeasonalMatch,
                onClaimSeasonalReward = onClaimSeasonalReward,
                friendParty = friendParty,
                onJoinFriendByUid = onJoinFriendByUid,
                onLeaveFriendParty = onLeaveFriendParty,
                onRemoveSavedFriend = onRemoveSavedFriend,
                onShareUidInvite = onShareUidInvite,
                onClearFriendFeedback = onClearFriendFeedback,
                lowDataMode = lowDataMode,
                isLowNetwork = hud.lowNetworkMode,
                onToggleLowDataMode = onToggleLowDataMode,
                controlConfig = controlConfig,
                inputStatus = inputStatus,
                usingMemoryFallback = usingMemoryFallback,
                migrationMessage = migrationMessage,
                onSelectInputMode = onSelectInputMode,
                onSelectTvControlMethod = onSelectTvControlMethod,
                onSensitivityChange = onSensitivityChange,
                onDeadzoneChange = onDeadzoneChange,
                onJoystickScaleChange = onJoystickScaleChange,
                onJoystickOpacityChange = onJoystickOpacityChange,
                onToggleControlAutoFire = onToggleControlAutoFire,
                onToggleRepositionTouch = onToggleRepositionTouch,
                onResetJoystickPositions = onResetJoystickPositions,
                onToggleTvLargeUi = onToggleTvLargeUi,
                onRebindKey = onRebindKey,
                onRebindGamepad = onRebindGamepad,
                onResetControlDefaults = onResetControlDefaults,
                onToggleCompatibilityMode = onToggleCompatibilityMode,
                onReloadLatestState = onReloadLatestState,
                onRebindingStateChanged = onRebindingStateChanged,
                onSelectCountry = onSelectCountry
            )
            DiepPhase.PLAYING, DiepPhase.PAUSED -> {
                PlayingHud(
                    hud = hud,
                    soundMuted = soundMuted,
                    isPaused = phase == DiepPhase.PAUSED,
                    onTogglePause = onTogglePause,
                    onToggleMute = onToggleMute,
                    onReturnTitle = onReturnTitle,
                    onMoveInput = onMoveInput,
                    onAimFire = onAimFire,
                    onUpgradeStat = onUpgradeStat,
                    onQueueMaxStat = onQueueMaxStat,
                    onUpgradeClass = onUpgradeClass,
                    onSelectBodyUpgrade = onSelectBodyUpgrade,
                    onSelectLv60Pet = onSelectLv60Pet,
                    onPickModifier = onPickModifier,
                    onTriggerSkill = onTriggerSkill,
                    onTriggerPetSkill = onTriggerPetSkill,
                    onToggleAutoFire = onToggleAutoFire,
                    onToggleAutoSpin = onToggleAutoSpin,
                    onToggleDroneRepel = onToggleDroneRepel,
                    onToggleCreatorMode = onToggleCreatorMode,
                    onOpenGarage = { showGarage = true },
                    onOpenStreamStudio = onOpenStreamStudio,
                    isStreamLive = isStreamLive,
                    onSandboxSelectTank = onSandboxSelectTank,
                    onSandboxCycleTank = onSandboxCycleTank,
                    onSandboxToggleGodMode = onSandboxToggleGodMode,
                    onSandboxToggleCelestial = onSandboxToggleCelestial,
                    onSandboxRollMods = onSandboxRollMods,
                    onSandboxMaxStats = onSandboxMaxStats,
                    onSandboxResetStats = onSandboxResetStats,
                    onSandboxSelectColor = onSandboxSelectColor,
                    onSandboxSpawnBot = onSandboxSpawnBot,
                    onSandboxSpawnBoss = onSandboxSpawnBoss,
                    onSandboxSelfDestruct = onSandboxSelfDestruct,
                    onSandboxSpawnAlpha = onSandboxSpawnAlpha,
                    onSandboxClearBots = onSandboxClearBots,
                    sandboxConfig = sandboxConfig,
                    onSandboxBotCountChange = onSandboxBotCountChange,
                    onSandboxDifficultyChange = onSandboxDifficultyChange,
                    onSandboxBehaviorChange = onSandboxBehaviorChange,
                    onSandboxUnlimitedHealthChange = onSandboxUnlimitedHealthChange,
                    onSandboxSpeedMultiplierChange = onSandboxSpeedMultiplierChange,
                    onSandboxBulletPowerChange = onSandboxBulletPowerChange,
                    onSandboxResetDefaults = onSandboxResetDefaults,
                    graphicsConfig = graphicsConfig,
                    hardwareInfo = hardwareInfo,
                    onSelectGraphicsQuality = onSelectGraphicsQuality,
                    onSelectFpsTarget = onSelectFpsTarget,
                    onSelectRenderClarity = onSelectRenderClarity,
                    onToggleShowFps = onToggleShowFps,
                    onAutoTuneGraphics = onAutoTuneGraphics,
                    selectedCountry = selectedCountry,
                    botPool = botPool,
                    onSelectCountry = onSelectCountry,
                    chatMessages = chatMessages,
                    onSendChatMessage = onSendChatMessage,
                    chatRosterPeers = chatRosterPeers,
                    activeDmPeer = activeDmPeer,
                    directChatMessages = directChatMessages,
                    isVoiceUploading = isVoiceUploading,
                    chatError = chatError,
                    onClearChatError = onClearChatError,
                    onOpenDirectChat = onOpenDirectChat,
                    onCloseDirectChat = onCloseDirectChat,
                    onSendDirectMessage = onSendDirectMessage,
                    onSendVoiceClip = onSendVoiceClip,
                    onSendDirectVoiceClip = onSendDirectVoiceClip,
                    controlConfig = controlConfig,
                    inputStatus = inputStatus,
                    usingMemoryFallback = usingMemoryFallback,
                    migrationMessage = migrationMessage,
                    onSelectInputMode = onSelectInputMode,
                    onSelectTvControlMethod = onSelectTvControlMethod,
                    onSensitivityChange = onSensitivityChange,
                    onDeadzoneChange = onDeadzoneChange,
                    onJoystickScaleChange = onJoystickScaleChange,
                    onJoystickOpacityChange = onJoystickOpacityChange,
                    onToggleControlAutoFire = onToggleControlAutoFire,
                    onToggleRepositionTouch = onToggleRepositionTouch,
                    onResetJoystickPositions = onResetJoystickPositions,
                    onMoveJoystickOffset = onMoveJoystickOffset,
                    onAimJoystickOffset = onAimJoystickOffset,
                    onToggleTvLargeUi = onToggleTvLargeUi,
                    onRebindKey = onRebindKey,
                    onRebindGamepad = onRebindGamepad,
                    onResetControlDefaults = onResetControlDefaults,
                    onToggleCompatibilityMode = onToggleCompatibilityMode,
                    onReloadLatestState = onReloadLatestState,
                    onRebindingStateChanged = onRebindingStateChanged,
                    lowDataMode = lowDataMode,
                    isOnline = isOnline,
                    onToggleLowDataMode = onToggleLowDataMode,
                    upgradeTreeToggleSignal = upgradeTreeToggleSignal
                )
            }
            DiepPhase.DEAD -> if (deathReport != null) {
                DeathOverlay(
                    report = deathReport,
                    bestScore = hud.bestScore,
                    isSandbox = hud.isSandbox,
                    adState = respawnAdState,
                    onRespawnPenalty = if (hud.isSandbox || deathReport.victory) onPlay else onRespawnWithPenalty,
                    onRespawnPaidKeepLevel = onRespawnKeepLevelPaid,
                    onWatchAdKeepLevel = onWatchAdOrRespawnSameLevel,
                    onTitle = onReturnTitle,
                    onShareChallenge = onShareChallenge
                )
                if (respawnAdState.isPlayingAd) {
                    TestRewardedAdOverlay(
                        adState = respawnAdState,
                        deathLevel = deathReport.level
                    )
                }
            }
        }
        if (showCreatorVerifyPrompt) {
            CreatorVerificationDialog(
                profile = creatorProfile,
                onVerify = onVerifyCreator,
                onUnlink = onUnlinkCreator,
                onStartCreatorMode = {
                    if (phase == DiepPhase.PLAYING) {
                        onDismissCreatorPrompt()
                        onToggleCreatorMode()
                    } else {
                        onStartCreatorMode()
                    }
                },
                onOpenStreamStudio = {
                    onDismissCreatorPrompt()
                    onOpenStreamStudio()
                },
                isStreamLive = isStreamLive,
                onDismiss = onDismissCreatorPrompt
            )
        }
        val watchingPet = petAdState.watchingPet
        if (watchingPet != null) {
            androidx.compose.ui.window.Dialog(
                onDismissRequest = {},
                properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
            ) {
                PetTestAdOverlay(
                    pet = watchingPet,
                    adsWatchedBefore = petAdState.countFor(watchingPet),
                    countdownSec = petAdState.adCountdownSec
                )
            }
        }
        if (showGarage) {
            GarageDialog(
                scrap = scrap,
                equippedChassis = equippedChassis,
                equippedTurret = equippedTurret,
                equippedGadget = equippedGadget,
                unlockedParts = unlockedParts,
                onSelectChassis = onSelectChassis,
                onSelectTurret = onSelectTurret,
                onSelectGadget = onSelectGadget,
                onDismiss = { showGarage = false }
            )
        }
    }
}

@Composable
private fun TitleOverlay(
    playerName: String,
    gameMode: GameMode,
    preferredTeam: TeamColor,
    startLevel: Int,
    activeSkill: ActiveSkill,
    arenaTheme: ArenaTheme,
    squadRole: SquadRole,
    scrap: Int,
    trophies: Int,
    equippedChassis: GarageChassis,
    equippedTurret: GarageTurret,
    equippedGadget: GarageGadget,
    unlockedParts: Set<String>,
    selectedClan: ClanId,
    clanPoints: Map<ClanId, Int>,
    dailyKills: Int,
    bestScore: Int,
    matchSeed: Int,
    soundMuted: Boolean,
    unlockedAchievements: Set<String>,
    onSelectMode: (GameMode) -> Unit,
    onSelectTeam: (TeamColor) -> Unit,
    onSelectStartLevel: (Int) -> Unit,
    onSelectSkill: (ActiveSkill) -> Unit,
    onSelectTheme: (ArenaTheme) -> Unit,
    onSelectSquadRole: (SquadRole) -> Unit,
    onSelectChassis: (GarageChassis) -> Unit,
    onSelectTurret: (GarageTurret) -> Unit,
    onSelectGadget: (GarageGadget) -> Unit,
    onOpenGarage: () -> Unit = {},
    onSelectClan: (ClanId) -> Unit,
    onNameChange: (String) -> Unit,
    onPlay: () -> Unit,
    onStartCreatorMode: () -> Unit = {},
    onOpenCreatorRewards: () -> Unit = {},
    creatorVerified: Boolean = false,
    onOpenStreamStudio: () -> Unit = {},
    isStreamLive: Boolean = false,
    onToggleMute: () -> Unit,
    onShareChallenge: (Int, Int) -> Unit,
    isSignedIn: Boolean = false,
    activeRoomCode: String = "",
    onOpenMultiplayer: () -> Unit = {},
    onOpenCloudSave: () -> Unit = {},
    guestNotice: String? = null,
    graphicsConfig: GraphicsConfig = GraphicsConfig(),
    hardwareInfo: DeviceHardwareInfo? = null,
    onSelectGraphicsQuality: (GraphicsQuality) -> Unit = {},
    onSelectFpsTarget: (FpsTarget) -> Unit = {},
    onSelectRenderClarity: (RenderClarity) -> Unit = {},
    onToggleShowFps: () -> Unit = {},
    onAutoTuneGraphics: () -> Unit = {},
    selectedCountry: CountryInfo = CountryDirectory.findByCode("IN"),
    botPool: CountryBotPool? = null,
    onSelectCountry: (CountryInfo) -> Unit = {},
    activeLevelPass: ActiveLevelPassState = ActiveLevelPassState(),
    onPurchaseLevelPass: (LevelPassPlan) -> Unit = {},
    onClearLevelPass: () -> Unit = {},
    isOwner: Boolean = false,
    openSecurityAlertCount: Int = 0,
    onOpenSecurityCenter: () -> Unit = {},
    onOpenOwnerInbox: () -> Unit = {},
    activePet: ActivePetState = ActivePetState(),
    petAdState: PetAdWatchState = PetAdWatchState(),
    onBuyPet: (PetTankType) -> Unit = {},
    onBuyAllPets: () -> Unit = {},
    onToggleEquipPet: (PetTankType) -> Boolean = { false },
    onWatchPetAd: (PetTankType) -> Unit = {},
    onClearPet: () -> Unit = {},
    worldCoins: Int = 0,
    isOnline: Boolean = true,
    onUnlockPetWithCoins: (PetTankType) -> Boolean = { false },
    seasonalState: SeasonalState = SeasonalState(),
    onSelectSeasonalMode: (GameMode) -> Unit = {},
    onStartSeasonalMatch: (GameMode) -> Unit = {},
    onClaimSeasonalReward: () -> Unit = {},
    friendParty: FriendPartyState = FriendPartyState(),
    onJoinFriendByUid: (String) -> Boolean = { false },
    onLeaveFriendParty: () -> Unit = {},
    onRemoveSavedFriend: (String) -> Unit = {},
    onShareUidInvite: (String?) -> Unit = {},
    onClearFriendFeedback: () -> Unit = {},
    lowDataMode: Boolean = false,
    isLowNetwork: Boolean = false,
    onToggleLowDataMode: () -> Unit = {},
    controlConfig: ControlConfig = ControlConfig(),
    inputStatus: ConnectedInputStatus = ConnectedInputStatus(),
    usingMemoryFallback: Boolean = false,
    migrationMessage: String? = null,
    onSelectInputMode: (InputMode) -> Unit = {},
    onSelectTvControlMethod: (TvControlMethod) -> Unit = {},
    onSensitivityChange: (Float) -> Unit = {},
    onDeadzoneChange: (Float) -> Unit = {},
    onJoystickScaleChange: (Float) -> Unit = {},
    onJoystickOpacityChange: (Float) -> Unit = {},
    onToggleControlAutoFire: () -> Unit = {},
    onToggleRepositionTouch: () -> Unit = {},
    onResetJoystickPositions: () -> Unit = {},
    onToggleTvLargeUi: () -> Unit = {},
    onRebindKey: (ControlAction, Int) -> Unit = { _, _ -> },
    onRebindGamepad: (ControlAction, Int) -> Unit = { _, _ -> },
    onResetControlDefaults: () -> Unit = {},
    onToggleCompatibilityMode: () -> Unit = {},
    onReloadLatestState: () -> Unit = {},
    onRebindingStateChanged: (Boolean) -> Unit = {}
) {
    var showAchievements by remember { mutableStateOf(false) }
    var showLeague by remember { mutableStateOf(false) }
    var showGraphics by remember { mutableStateOf(false) }
    var showCountryPicker by remember { mutableStateOf(false) }
    var showPlansDialog by remember { mutableStateOf(false) }
    var showPetsDialog by remember { mutableStateOf(false) }
    var showSeasonalDialog by remember { mutableStateOf(false) }
    var showFriendsDialog by remember { mutableStateOf(false) }
    var showLegalDialog by remember { mutableStateOf(false) }
    val hasActivePet = activePet.isActive()
    val hasActivePass = activeLevelPass.isActive()
    val activePassPlan = activeLevelPass.activePlan
    val isWorldSelected = CountryDirectory.isWorld(selectedCountry.code)
    val countryStatus = remember(selectedCountry.code, botPool, showCountryPicker) {
        botPool?.getStatus(selectedCountry.code)
            ?: CountryPopulationStatus(selectedCountry.code, CountryDirectory.BOTS_PER_COUNTRY, 0, 0)
    }
    val playingInCountry = if (isWorldSelected) {
        (botPool?.totalActiveBotsGlobal() ?: 0) + 1
    } else {
        countryStatus.activeBots + 1
    }
    val leagueTier = remember(trophies) { LeagueTier.forTrophies(trophies) }
    val activeTeams = gameMode.activeTeams()
    val isSandboxSelected = gameMode == GameMode.SANDBOX
    val pickerTeams = if (isSandboxSelected) TeamColor.entries else activeTeams
    val playBtnColor = when {
        isSandboxSelected -> Color(0xFFFF9F1C)
        else -> Color(gameMode.accentColor)
    }
    val playBtnBorder = when {
        isSandboxSelected -> Color(0xFFB86D00)
        else -> Color(0xFF1F2937)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x28000000))
    ) {
        // Top-Left: Top bar row (SQUAD, COUNTRY, CLOUD, SEC) with compact Friends/UID and AUTO NET stacked underneath SQUAD
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(14.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = if (activeRoomCode.isNotEmpty()) Color(0xDD00838F) else Color(0xCC1A2438),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(2.dp, if (isSignedIn) Color(0xFF43FF91) else Color(0xFF00E5FF)),
                    modifier = Modifier
                        .height(48.dp)
                        .clickable(onClick = onOpenMultiplayer)
                        .testTag("multiplayer_lobby_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Groups,
                            contentDescription = "Multiplayer Lobby",
                            tint = if (isSignedIn) Color(0xFF43FF91) else Color(0xFF00E5FF),
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            text = if (activeRoomCode.isNotEmpty()) "ROOM $activeRoomCode" else "SQUAD",
                            fontFamily = TitanOneFont,
                            fontSize = 12.sp,
                            color = Color.White
                        )
                        if (isSignedIn) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF43FF91))
                            )
                        }
                    }
                }

                Surface(
                    color = if (isWorldSelected) Color(0xCC2B2106) else Color(0xCC14262E),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(2.dp, if (isWorldSelected) Color(0xFFFFC107) else Color(0xFF43FF91)),
                    modifier = Modifier
                        .height(48.dp)
                        .clickable { showCountryPicker = true }
                        .testTag("country_selector_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(text = selectedCountry.flagEmoji, fontSize = 16.sp)
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (isWorldSelected) Color(0xFFFFC107) else Color(0xFF43FF91))
                        )
                        Text(
                            text = if (isWorldSelected) {
                                "WORLD · +COINS"
                            } else {
                                "${selectedCountry.code} · $playingInCountry PLAYING"
                            },
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = if (isWorldSelected) Color(0xFFFFE082) else Color.White
                        )
                    }
                }

                Surface(
                    color = if (isSignedIn) Color(0xCC123026) else Color(0xCC1A2438),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        1.5.dp,
                        if (isSignedIn) Color(0xFF43FF91) else Color(0xFF00E5FF)
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .clickable(onClick = onOpenCloudSave)
                        .testTag("cloud_save_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (isSignedIn) Icons.Filled.CloudDone else Icons.Filled.CloudUpload,
                            contentDescription = "Cloud Save",
                            tint = if (isSignedIn) Color(0xFF43FF91) else Color(0xFF00E5FF),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isSignedIn) "CLOUD" else "GUEST · SAVE",
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = Color.White
                        )
                    }
                }

                if (isOwner) {
                    Surface(
                        color = if (openSecurityAlertCount > 0) Color(0xDD4A1419) else Color(0xCC112630),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(
                            2.dp,
                            if (openSecurityAlertCount > 0) Color(0xFFFF5252) else Color(0xFF00E5FF)
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .clickable(onClick = onOpenSecurityCenter)
                            .testTag("owner_security_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = "Owner Security Center",
                                tint = if (openSecurityAlertCount > 0) Color(0xFFFF8A80) else Color(0xFF00E5FF),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (openSecurityAlertCount > 0) "SEC ($openSecurityAlertCount)" else "SEC",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // Compact Friends / UID pill aligned directly underneath SQUAD (8.dp visual gap, 48.dp touch target)
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clickable {
                        onClearFriendFeedback()
                        showFriendsDialog = true
                    }
                    .testTag("friends_uid_button")
            ) {
                Surface(
                    color = if (friendParty.isInFriendParty) Color(0xCC10352A) else Color(0xCC1B2436),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        1.25.dp,
                        if (friendParty.isInFriendParty) Color(0xFF43FF91) else Color(0xFFFFD54F)
                    ),
                    modifier = Modifier.height(32.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GroupAdd,
                            contentDescription = "Friends / UID",
                            tint = if (friendParty.isInFriendParty) Color(0xFF43FF91) else Color(0xFFFFD54F),
                            modifier = Modifier.size(13.dp)
                        )
                        if (friendParty.isInFriendParty) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF43FF91))
                            )
                        }
                        Text(
                            text = if (friendParty.isInFriendParty) "PARTY" else "FRIENDS / UID",
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            color = if (friendParty.isInFriendParty) Color(0xFF8CFFBE) else Color(0xFFFFE082)
                        )
                    }
                }
            }

            // Compact Auto Network switch pill aligned directly underneath Friends / UID (8.dp visual gap, 48.dp touch target)
            Box(
                contentAlignment = Alignment.TopStart,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clickable(onClick = onToggleLowDataMode)
                    .testTag("title_low_data_toggle")
            ) {
                Surface(
                    color = when {
                        lowDataMode -> Color(0xDD3A2608)
                        isLowNetwork -> Color(0xDD3B220A)
                        else -> Color(0xCC1B2436)
                    },
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        1.25.dp,
                        if (lowDataMode || isLowNetwork) Color(0xFFFFB74D) else Color(0xFF6CF0EC)
                    ),
                    modifier = Modifier.height(32.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SignalCellularAlt,
                            contentDescription = "Low Network Data Mode",
                            tint = if (lowDataMode || isLowNetwork) Color(0xFFFFD54F) else Color(0xFF6CF0EC),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = when {
                                lowDataMode -> "LOW DATA"
                                isLowNetwork -> "LOW NET"
                                else -> "AUTO NET"
                            },
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            color = if (lowDataMode || isLowNetwork) Color(0xFFFFE082) else Color.White
                        )
                    }
                }
            }
        }

        if (!guestNotice.isNullOrBlank()) {
            Surface(
                color = Color(0xEB1B2838),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.5.dp, Color(0xFFFFD54F)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 68.dp, start = 16.dp, end = 16.dp)
                    .testTag("guest_notice_banner")
            ) {
                Text(
                    text = guestNotice,
                    fontFamily = FredokaFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    color = Color(0xFFFFD54F),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = if (hasActivePass && activePassPlan != null) Color(activePassPlan.accentHex) else Color(0xCC3B2E0D),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.5.dp, Color(0xFFFFD54F)),
                modifier = Modifier
                    .height(48.dp)
                    .clickable { showPlansDialog = true }
                    .testTag("open_plans_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.WorkspacePremium,
                        contentDescription = "Level Pass Plans",
                        tint = if (hasActivePass) Color(0xFF141B24) else Color(0xFFFFD54F),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (hasActivePass && activePassPlan != null) {
                            "LV ${activePassPlan.targetLevel} · ${activeLevelPass.remainingLabel()}"
                        } else {
                            "PASS"
                        },
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        color = if (hasActivePass) Color(0xFF141B24) else Color(0xFFFFE869)
                    )
                }
            }
            Surface(
                color = Color(0xCC3A3A3A),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.5.dp, Color(0xFF43FF91)),
                modifier = Modifier
                    .height(48.dp)
                    .clickable { onOpenGarage() }
                    .testTag("garage_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Filled.Build, contentDescription = "Garage", tint = Color(0xFF43FF91), modifier = Modifier.size(16.dp))
                    Text(
                        text = "$scrap",
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = Color.White
                    )
                }
            }
            Surface(
                color = Color(0xCC3A3A3A),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.5.dp, Color(leagueTier.colorInt)),
                modifier = Modifier
                    .height(48.dp)
                    .clickable { showLeague = true }
                    .testTag("league_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(Color(leagueTier.colorInt))
                    )
                    Text(
                        text = "${leagueTier.label.take(3).uppercase()} $trophies",
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = Color.White
                    )
                }
            }
            Surface(
                color = Color(0xCC3A3A3A),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.5.dp, Color(0xFFFFE869)),
                modifier = Modifier
                    .height(48.dp)
                    .clickable { showAchievements = true }
                    .testTag("achievements_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Filled.EmojiEvents, contentDescription = "Achievements", tint = Color(0xFFFFE869), modifier = Modifier.size(17.dp))
                    Text(
                        text = "${unlockedAchievements.size}/${AchievementDef.entries.size}",
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = Color.White
                    )
                }
            }
            IconButton(
                onClick = { showLegalDialog = true },
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0xAA3A3A3A))
                    .border(1.5.dp, Color(0xFF9DF6FF), CircleShape)
                    .testTag("title_legal_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Policy,
                    contentDescription = "Privacy, Terms, and Legal Notice",
                    tint = Color(0xFF9DF6FF),
                    modifier = Modifier.size(21.dp)
                )
            }
            IconButton(
                onClick = { showGraphics = true },
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0xAA3A3A3A))
                    .border(1.5.dp, Color(0xFF00E5FF), CircleShape)
                    .testTag("title_graphics_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Tune,
                    contentDescription = "Graphics and FPS",
                    tint = Color(0xFF00E5FF),
                    modifier = Modifier.size(21.dp)
                )
            }
            IconButton(
                onClick = onToggleMute,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0xAA3A3A3A))
                    .testTag("title_mute_button")
            ) {
                Icon(
                    imageVector = if (soundMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = "Mute toggle",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            WildClashAnimatedLogo(quality = graphicsConfig.quality)
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(196.dp)
                        .height(46.dp)
                        .background(Color.White, RoundedCornerShape(4.dp))
                        .border(3.dp, Color(0xFF444444), RoundedCornerShape(4.dp))
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (playerName.isEmpty()) {
                        Text(
                            text = "Enter your name",
                            color = Color(0xFF999999),
                            fontFamily = FredokaFont,
                            fontSize = 15.sp
                        )
                    }
                    BasicTextField(
                        value = playerName,
                        onValueChange = onNameChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            color = Color(0xFF222222),
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        ),
                        cursorBrush = SolidColor(playBtnColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("name_input")
                    )
                }

                val playPulse = rememberInfiniteTransition(label = "play_pulse")
                val playScale by playPulse.animateFloat(
                    initialValue = 1.0f,
                    targetValue = 1.045f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(950, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "play_btn_scale"
                )
                Button(
                    onClick = onPlay,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = playBtnColor,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(3.dp, playBtnBorder),
                    modifier = Modifier
                        .height(48.dp)
                        .scale(if (graphicsConfig.quality == GraphicsQuality.LOW) 1f else playScale)
                        .testTag("play_button")
                ) {
                    Text(
                        text = if (isSandboxSelected) "TRY" else "PLAY",
                        fontFamily = TitanOneFont,
                        fontSize = 18.sp,
                        color = Color.White
                    )
                }
                Button(
                    onClick = onOpenCreatorRewards,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF0E172E),
                        contentColor = if (creatorVerified) Color(0xFF43FF91) else Color(0xFFFFD54F)
                    ),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(
                        2.5.dp,
                        if (creatorVerified) Color(0xFF43FF91) else Color(0xFFFFD54F)
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("creator_mode_start_button")
                ) {
                    Text(
                        text = if (creatorVerified) "CREATOR" else "CREATOR 🔒",
                        fontFamily = TitanOneFont,
                        fontSize = 12.sp,
                        color = if (creatorVerified) Color(0xFF43FF91) else Color(0xFFFFD54F)
                    )
                }
                Button(
                    onClick = onOpenStreamStudio,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isStreamLive) Color(0xFFD92638) else Color(0xFF151232),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(
                        2.5.dp,
                        if (isStreamLive) Color(0xFFFF8A80) else Color(0xFF00E5FF)
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("creator_go_live_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.LiveTv,
                        contentDescription = "Open Go Live Studio",
                        tint = if (isStreamLive) Color.White else Color(0xFFFF5252),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (isStreamLive) "LIVE" else "GO LIVE",
                        fontFamily = TitanOneFont,
                        fontSize = 12.sp,
                        color = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Scrollable Mode Selector covering all 9 Diep.io Modes!
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
            ) {
                for (mode in GameMode.entries) {
                    val selected = mode == gameMode
                    Surface(
                        color = if (selected) Color(mode.accentColor) else Color(0xCC4A4A4A),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(
                            width = 2.dp,
                            color = if (selected) Color.White else Color(0xFF2E2E2E)
                        ),
                        modifier = Modifier
                            .height(34.dp)
                            .clickable { onSelectMode(mode) }
                            .testTag("mode_${mode.name.lowercase()}")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.label,
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = if (selected) Color(0xFF1A1A1A) else Color.White
                            )
                        }
                    }
                }
            }

            if (isSandboxSelected) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "All ${TankClass.entries.size} tanks unlocked • Level 60 Apex • God Mode • Bosses",
                    fontFamily = FredokaFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = Color(0xFFFFE869),
                    style = TextStyle(shadow = Shadow(Color(0xFF2A2A2A), Offset(0f, 1.5f), 2f))
                )
            }

            // Sandbox cosmetic hull color picker ONLY — manual team selection is completely removed in all Team modes.
            if (isSandboxSelected) {
                Spacer(modifier = Modifier.height(7.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "COLOR:",
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = Color.White,
                        style = TextStyle(shadow = Shadow(Color(0xFF333333), Offset(0f, 1.5f), 2f))
                    )
                    for (team in pickerTeams) {
                        val isPicked = team == preferredTeam
                        Surface(
                            color = Color(team.fillColor),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(
                                width = if (isPicked) 3.dp else 1.5.dp,
                                color = if (isPicked) Color.White else Color(team.strokeColor)
                            ),
                            modifier = Modifier
                                .height(30.dp)
                                .clickable { onSelectTeam(team) }
                                .testTag("sandbox_color_${team.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (isPicked) "★ ${team.label}" else team.label,
                                    fontFamily = FredokaFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = Color.White,
                                    style = TextStyle(shadow = Shadow(Color(0xFF333333), Offset(0f, 1f), 1.5f))
                                )
                            }
                        }
                    }
                }
            } else if (activeTeams.isNotEmpty()) {
                Spacer(modifier = Modifier.height(7.dp))
                Surface(
                    color = Color(0xCC132032),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        1.dp,
                        if (friendParty.isInFriendParty) Color(0xFF43FF91) else Color(0x8800E5FF)
                    ),
                    modifier = Modifier.testTag("auto_balance_notice_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = "Auto-balanced teams",
                            tint = if (friendParty.isInFriendParty) Color(0xFF43FF91) else Color(0xFF80F3FF),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (friendParty.isInFriendParty && friendParty.activeFriendUid != null) {
                                "Teams are auto-balanced for fair play. • Party locked with UID ${formatUidForDisplay(friendParty.activeFriendUid)}"
                            } else {
                                "Teams are auto-balanced for fair play."
                            },
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            color = if (friendParty.isInFriendParty) Color(0xFF8CFFBE) else Color(0xFFE0F7FA)
                        )
                    }
                }
            }

            // Quick-Start Level + Active Skill + Theme compact row
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isSandboxSelected) {
                    val passAccent = if (hasActivePass && activePassPlan != null) Color(activePassPlan.accentHex) else Color(0xFFFFE869)
                    val passBadgeText = if (hasActivePass && activePassPlan != null) {
                        "LV ${activePassPlan.targetLevel} PASS • ${activeLevelPass.remainingLabel()}"
                    } else {
                        "LV 0 START • GET PASS"
                    }
                    Surface(
                        color = passAccent,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.5.dp, Color.White),
                        modifier = Modifier
                            .height(26.dp)
                            .clickable { showPlansDialog = true }
                            .testTag("start_lv_0_badge")
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 9.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = passBadgeText,
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = Color(0xFF182028)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Spacer(modifier = Modifier.width(6.dp))
                for (th in ArenaTheme.entries) {
                    val sel = arenaTheme == th
                    Surface(
                        color = if (sel) Color(th.arenaBg) else Color(0xB83C3C3C),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(if (sel) 2.dp else 1.5.dp, if (sel) Color(0xFF00E5FF) else Color(0xFF282828)),
                        modifier = Modifier
                            .height(26.dp)
                            .clickable { onSelectTheme(th) }
                            .testTag("theme_pick_${th.name.lowercase()}")
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = th.label,
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = if (sel && (th == ArenaTheme.CLASSIC || th == ArenaTheme.RETRO)) Color(0xFF222222) else Color.White
                            )
                        }
                    }
                }
            }

            // Squad Role picker for Boss Raid & Team Modes
            if (gameMode == GameMode.BOSS_RAID || activeTeams.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ROLE:",
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = Color.White,
                        style = TextStyle(shadow = Shadow(Color(0xFF333333), Offset(0f, 1.5f), 2f))
                    )
                    for (role in SquadRole.entries) {
                        val isRolePicked = role == squadRole
                        Surface(
                            color = if (isRolePicked) Color(role.colorInt) else Color(0xB83C3C3C),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(
                                width = if (isRolePicked) 2.5.dp else 1.5.dp,
                                color = if (isRolePicked) Color.White else Color(0xFF282828)
                            ),
                            modifier = Modifier
                                .height(26.dp)
                                .clickable { onSelectSquadRole(role) }
                                .testTag("role_pick_${role.name.lowercase()}")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = role.label.uppercase(),
                                    fontFamily = FredokaFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = if (isRolePicked) Color(0xFF1A1A1A) else Color.White
                                )
                            }
                        }
                    }
                }
            }

            if (bestScore > 0) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color(0x99303030),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "BEST SCORE: %,d".format(bestScore),
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = Color(0xFFFFE869),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                        )
                    }
                    Surface(
                        color = Color(0xCC00B2E1),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.5.dp, Color.White),
                        modifier = Modifier
                            .height(26.dp)
                            .clickable { onShareChallenge(bestScore, matchSeed) }
                            .testTag("title_share_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "Share challenge", tint = Color.White, modifier = Modifier.size(12.dp))
                            Text(
                                text = "SHARE",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        val titleResolvedMode = controlConfig.resolvedMode(inputStatus.detectedMode)
        if (inputStatus.isGamepadConnected || titleResolvedMode != InputMode.TOUCH) {
            Surface(
                color = if (inputStatus.isGamepadConnected) Color(0xCC163529) else Color(0xBB162230),
                shape = RoundedCornerShape(50),
                border = BorderStroke(
                    1.5.dp,
                    if (inputStatus.isGamepadConnected) Color(0xFF43FF91) else Color(0x8800E5FF)
                ),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp)
                    .height(48.dp)
                    .tvFocusGlow(Color(0xFF43FF91))
                    .clickable { showGraphics = true }
                    .testTag("input_status_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (inputStatus.isGamepadConnected) Color(0xFF43FF91) else Color(0xFF00E5FF))
                    )
                    Text(
                        text = when {
                            inputStatus.isGamepadConnected && titleResolvedMode == InputMode.GAMEPAD -> "PAD: ${inputStatus.gamepadName?.take(14)}"
                            else -> controlConfig.badgeLabel(inputStatus.detectedMode)
                        },
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        color = Color.White
                    )
                }
            }
        }

        val ownedPetsCount = activePet.activeOwnedPets().size
        val equippedPetsList = activePet.equippedPets()
        val allPetsOn = activePet.hasAllPetsActive()
        val badgeColor = when {
            allPetsOn -> Color(0xFF43FF91)
            equippedPetsList.isNotEmpty() -> Color(equippedPetsList.first().bodyColorHex)
            hasActivePet && activePet.pet != null -> Color(activePet.pet!!.bodyColorHex)
            else -> Color(0xE0241D35)
        }
        val badgeText = when {
            allPetsOn -> "PETS ${equippedPetsList.size}/$MAX_EQUIPPED_PETS · ALL ${PetTankType.entries.size} ON"
            ownedPetsCount > 1 -> "PETS ${equippedPetsList.size}/$MAX_EQUIPPED_PETS · $ownedPetsCount ON"
            hasActivePet && activePet.pet != null -> {
                if (equippedPetsList.isNotEmpty()) {
                    "${activePet.pet!!.displayName.uppercase()} · ${activePet.remainingLabel()}"
                } else {
                    "PETS 0/$MAX_EQUIPPED_PETS · 1 ON"
                }
            }
            else -> "PETS (${PetTankType.entries.size})"
        }
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = badgeColor,
                shape = RoundedCornerShape(50),
                border = BorderStroke(2.dp, if (hasActivePet) Color.White else Color(0xFFFFB74D)),
                modifier = Modifier
                    .height(48.dp)
                    .clickable { showPetsDialog = true }
                    .testTag("open_pets_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Pets,
                        contentDescription = "Pet Tanks",
                        tint = if (hasActivePet) Color(0xFF141B24) else Color(0xFFFFB74D),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = badgeText,
                        fontFamily = TitanOneFont,
                        fontSize = 11.5.sp,
                        color = if (hasActivePet) Color(0xFF141B24) else Color(0xFFFFE0B2)
                    )
                }
            }
            Surface(
                color = Color(0xE0261D06),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.5.dp, Color(0xFFFFC107)),
                modifier = Modifier
                    .height(48.dp)
                    .clickable { showPetsDialog = true }
                    .testTag("title_world_coins_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Public,
                        contentDescription = "World Match Coins",
                        tint = Color(0xFFFFC107),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "%,d".format(worldCoins),
                        fontFamily = TitanOneFont,
                        fontSize = 12.sp,
                        color = Color(0xFFFFE082),
                        style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                    )
                }
            }
            Surface(
                color = if (seasonalState.isUnlocked) Color(0xE0112A24) else Color(0xE02A181C),
                shape = RoundedCornerShape(50),
                border = BorderStroke(
                    2.dp,
                    if (seasonalState.isUnlocked) Color(0xFF00E5FF) else Color(0xFFFF8A65)
                ),
                modifier = Modifier
                    .height(48.dp)
                    .clickable { showSeasonalDialog = true }
                    .testTag("open_seasonal_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (seasonalState.isUnlocked) Icons.Filled.EmojiEvents else Icons.Filled.Lock,
                        contentDescription = "Seasonal Mode",
                        tint = if (seasonalState.isUnlocked) Color(0xFFFFD54F) else Color(0xFFFFAB91),
                        modifier = Modifier.size(16.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (seasonalState.isUnlocked) {
                                if (seasonalState.pendingRewardCoins > 0) "SEASONAL • CLAIM!" else "SEASONAL"
                            } else {
                                "SEASONAL • 40K REQ"
                            },
                            fontFamily = TitanOneFont,
                            fontSize = 10.5.sp,
                            color = if (seasonalState.isUnlocked) Color(0xFF80F3FF) else Color(0xFFFFCCBC),
                            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                        )
                        if (!seasonalState.isUnlocked) {
                            Box(
                                modifier = Modifier
                                    .width(88.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0x44FFFFFF))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(seasonalState.unlockProgressFrac.coerceIn(0f, 1f))
                                        .background(Color(0xFFFFB74D))
                                )
                            }
                        } else {
                            Text(
                                text = "%,d / %,d • S${seasonalState.seasonNumber}".format(
                                    seasonalState.regularScoreEarned.coerceAtLeast(SEASONAL_ENTRY_SCORE_REQUIRED),
                                    SEASONAL_ENTRY_SCORE_REQUIRED
                                ),
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 8.sp,
                                color = Color(0xFF43FF91),
                                style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                    }
                }
            }
        }

        var ownerTapCount by remember { mutableIntStateOf(0) }
        var lastOwnerTapMs by remember { mutableLongStateOf(0L) }
        Surface(
            color = Color(0x991A222E),
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, Color(0x55FFFFFF)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    val now = System.currentTimeMillis()
                    ownerTapCount = if (now - lastOwnerTapMs < 1_800L) ownerTapCount + 1 else 1
                    lastOwnerTapMs = now
                    if (ownerTapCount >= 5) {
                        ownerTapCount = 0
                        onOpenOwnerInbox()
                    }
                }
                .testTag("game_owner_badge")
        ) {
            Text(
                text = "Owner: $OWNER_DISPLAY_NAME",
                fontFamily = FredokaFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.5.sp,
                color = Color(0xFFE2E8F0),
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
            )
        }

        if (showAchievements) {
            AchievementsDialog(
                unlocked = unlockedAchievements,
                dailyKills = dailyKills,
                onDismiss = { showAchievements = false }
            )
        }
        if (showLeague) {
            LeagueClanDialog(
                trophies = trophies,
                selectedClan = selectedClan,
                clanPoints = clanPoints,
                onSelectClan = onSelectClan,
                onDismiss = { showLeague = false }
            )
        }
        if (showPlansDialog) {
            LevelPassStoreDialog(
                activePass = activeLevelPass,
                onPurchasePlan = onPurchaseLevelPass,
                onDismiss = { showPlansDialog = false }
            )
        }
        if (showPetsDialog) {
            PetTankStoreDialog(
                activePet = activePet,
                petAdState = petAdState,
                isSignedIn = isSignedIn,
                onBuyPet = onBuyPet,
                onBuyAllPets = onBuyAllPets,
                onToggleEquipPet = onToggleEquipPet,
                onWatchPetAd = onWatchPetAd,
                worldCoins = worldCoins,
                isOnline = isOnline,
                onUnlockPetWithCoins = onUnlockPetWithCoins,
                onDismiss = { showPetsDialog = false }
            )
        }
        if (showSeasonalDialog) {
            SeasonalModeDialog(
                state = seasonalState,
                worldCoins = worldCoins,
                preferredTeam = preferredTeam,
                onSelectMode = onSelectSeasonalMode,
                onSelectTeam = onSelectTeam,
                onStartSeasonalMatch = { mode ->
                    showSeasonalDialog = false
                    onStartSeasonalMatch(mode)
                },
                onClaimPendingReward = onClaimSeasonalReward,
                onDismiss = { showSeasonalDialog = false }
            )
        }
        if (showFriendsDialog) {
            FriendsUidDialog(
                state = friendParty,
                gameMode = gameMode,
                isSignedIn = isSignedIn,
                activeRoomCode = activeRoomCode,
                onJoinFriend = onJoinFriendByUid,
                onLeaveParty = onLeaveFriendParty,
                onRemoveFriend = onRemoveSavedFriend,
                onShareInvite = onShareUidInvite,
                onPlayWithParty = {
                    showFriendsDialog = false
                    onPlay()
                },
                onOpenSquadRooms = onOpenMultiplayer,
                onDismiss = { showFriendsDialog = false }
            )
        }
        if (showLegalDialog) {
            LegalComplianceDialog(onDismiss = { showLegalDialog = false })
        }
        if (showGraphics) {
            GraphicsSettingsDialog(
                config = graphicsConfig,
                hardwareInfo = hardwareInfo,
                effectiveQualityLabel = graphicsConfig.quality.shortLabel,
                liveFps = 0,
                onSelectQuality = onSelectGraphicsQuality,
                onSelectFps = onSelectFpsTarget,
                onSelectClarity = onSelectRenderClarity,
                onToggleShowFps = onToggleShowFps,
                onAutoTune = onAutoTuneGraphics,
                onDismiss = { showGraphics = false },
                controlConfig = controlConfig,
                inputStatus = inputStatus,
                usingMemoryFallback = usingMemoryFallback,
                migrationMessage = migrationMessage,
                onSelectInputMode = onSelectInputMode,
                onSelectTvControlMethod = onSelectTvControlMethod,
                onSensitivityChange = onSensitivityChange,
                onDeadzoneChange = onDeadzoneChange,
                onJoystickScaleChange = onJoystickScaleChange,
                onJoystickOpacityChange = onJoystickOpacityChange,
                onToggleControlAutoFire = onToggleControlAutoFire,
                onToggleRepositionTouch = onToggleRepositionTouch,
                onResetJoystickPositions = onResetJoystickPositions,
                onToggleTvLargeUi = onToggleTvLargeUi,
                onRebindKey = onRebindKey,
                onRebindGamepad = onRebindGamepad,
                onResetControlDefaults = onResetControlDefaults,
                onToggleCompatibilityMode = onToggleCompatibilityMode,
                onReloadLatestState = onReloadLatestState,
                onRebindingStateChanged = onRebindingStateChanged
            )
        }
        if (showCountryPicker && botPool != null) {
            CountryPickerDialog(
                selectedCountryCode = selectedCountry.code,
                botPool = botPool,
                remotePlayersCount = 0,
                onSelectCountry = onSelectCountry,
                onDismiss = { showCountryPicker = false }
            )
        }
    }
}

@Composable
private fun PlayingHud(
    hud: DiepHudSnapshot,
    soundMuted: Boolean,
    isPaused: Boolean,
    onTogglePause: () -> Unit,
    onToggleMute: () -> Unit,
    onReturnTitle: () -> Unit,
    onMoveInput: (Float, Float) -> Unit,
    onAimFire: (Boolean, Float, Float) -> Unit,
    onUpgradeStat: (StatKind) -> Unit,
    onQueueMaxStat: (StatKind) -> Unit,
    onUpgradeClass: (TankClass) -> Unit,
    onSelectBodyUpgrade: (BodyUpgrade) -> Unit,
    onSelectLv60Pet: (PetTankType?) -> Unit = {},
    onPickModifier: (AmmoModifier) -> Unit,
    onTriggerSkill: () -> Unit,
    onTriggerPetSkill: () -> Unit = {},
    onToggleAutoFire: () -> Unit,
    onToggleAutoSpin: () -> Unit,
    onToggleDroneRepel: () -> Unit,
    onToggleCreatorMode: () -> Unit = {},
    onOpenGarage: () -> Unit = {},
    onOpenStreamStudio: () -> Unit = {},
    isStreamLive: Boolean = false,
    onSandboxSelectTank: (TankClass) -> Unit,
    onSandboxCycleTank: (Int) -> Unit,
    onSandboxToggleGodMode: () -> Unit,
    onSandboxToggleCelestial: () -> Unit,
    onSandboxRollMods: () -> Unit,
    onSandboxMaxStats: () -> Unit,
    onSandboxResetStats: () -> Unit,
    onSandboxSelectColor: (TeamColor) -> Unit,
    onSandboxSpawnBot: () -> Unit,
    onSandboxSpawnBoss: () -> Unit,
    onSandboxSelfDestruct: () -> Unit,
    onSandboxSpawnAlpha: () -> Unit,
    onSandboxClearBots: () -> Unit,
    sandboxConfig: OfflineSandboxConfig = OfflineSandboxConfig(),
    onSandboxBotCountChange: (Int) -> Unit = {},
    onSandboxDifficultyChange: (BotArchetype) -> Unit = {},
    onSandboxBehaviorChange: (BotBehavior) -> Unit = {},
    onSandboxUnlimitedHealthChange: (Boolean) -> Unit = {},
    onSandboxSpeedMultiplierChange: (Float) -> Unit = {},
    onSandboxBulletPowerChange: (Float) -> Unit = {},
    onSandboxResetDefaults: () -> Unit = {},
    graphicsConfig: GraphicsConfig = GraphicsConfig(),
    hardwareInfo: DeviceHardwareInfo? = null,
    onSelectGraphicsQuality: (GraphicsQuality) -> Unit = {},
    onSelectFpsTarget: (FpsTarget) -> Unit = {},
    onSelectRenderClarity: (RenderClarity) -> Unit = {},
    onToggleShowFps: () -> Unit = {},
    onAutoTuneGraphics: () -> Unit = {},
    selectedCountry: CountryInfo = CountryDirectory.findByCode("IN"),
    botPool: CountryBotPool? = null,
    onSelectCountry: (CountryInfo) -> Unit = {},
    chatMessages: List<TeamChatMessage> = emptyList(),
    onSendChatMessage: (String) -> Unit = {},
    chatRosterPeers: List<com.example.game.multiplayer.ChatPeer> = emptyList(),
    activeDmPeer: com.example.game.multiplayer.ChatPeer? = null,
    directChatMessages: List<TeamChatMessage> = emptyList(),
    isOnline: Boolean = true,
    isVoiceUploading: Boolean = false,
    chatError: String? = null,
    onClearChatError: () -> Unit = {},
    onOpenDirectChat: (com.example.game.multiplayer.ChatPeer) -> Unit = {},
    onCloseDirectChat: () -> Unit = {},
    onSendDirectMessage: (String) -> Unit = {},
    onSendVoiceClip: (com.example.game.multiplayer.RecordedVoiceClip) -> Unit = { clip -> runCatching { clip.file.delete() } },
    onSendDirectVoiceClip: (com.example.game.multiplayer.RecordedVoiceClip) -> Unit = { clip -> runCatching { clip.file.delete() } },
    controlConfig: ControlConfig = ControlConfig(),
    inputStatus: ConnectedInputStatus = ConnectedInputStatus(),
    usingMemoryFallback: Boolean = false,
    migrationMessage: String? = null,
    onSelectInputMode: (InputMode) -> Unit = {},
    onSelectTvControlMethod: (TvControlMethod) -> Unit = {},
    onSensitivityChange: (Float) -> Unit = {},
    onDeadzoneChange: (Float) -> Unit = {},
    onJoystickScaleChange: (Float) -> Unit = {},
    onJoystickOpacityChange: (Float) -> Unit = {},
    onToggleControlAutoFire: () -> Unit = {},
    onToggleRepositionTouch: () -> Unit = {},
    onResetJoystickPositions: () -> Unit = {},
    onMoveJoystickOffset: (Float, Float) -> Unit = { _, _ -> },
    onAimJoystickOffset: (Float, Float) -> Unit = { _, _ -> },
    onToggleTvLargeUi: () -> Unit = {},
    onRebindKey: (ControlAction, Int) -> Unit = { _, _ -> },
    onRebindGamepad: (ControlAction, Int) -> Unit = { _, _ -> },
    onResetControlDefaults: () -> Unit = {},
    onToggleCompatibilityMode: () -> Unit = {},
    onReloadLatestState: () -> Unit = {},
    onRebindingStateChanged: (Boolean) -> Unit = {},
    lowDataMode: Boolean = false,
    onToggleLowDataMode: () -> Unit = {},
    upgradeTreeToggleSignal: Int = 0
) {
    var showTankGallery by remember { mutableStateOf(false) }
    var showSandboxStats by remember { mutableStateOf(false) }
    var showSandboxCustom by remember { mutableStateOf(false) }
    var showUpgradeTree by remember { mutableStateOf(false) }
    var lastTreeSignal by remember { mutableIntStateOf(upgradeTreeToggleSignal) }
    LaunchedEffect(upgradeTreeToggleSignal) {
        if (upgradeTreeToggleSignal != lastTreeSignal) {
            lastTreeSignal = upgradeTreeToggleSignal
            showUpgradeTree = !showUpgradeTree
        }
    }
    val sandboxActive = hud.isSandbox || hud.offlineFallbackActive
    var showBodyDialog by remember { mutableStateOf(false) }
    var showGraphics by remember { mutableStateOf(false) }
    var showCountryPicker by remember { mutableStateOf(false) }
    var showTeamChat by remember { mutableStateOf(false) }
    var lastSeenChatCount by remember { mutableIntStateOf(chatMessages.size) }
    var toastMsg by remember { mutableStateOf<TeamChatMessage?>(null) }

    LaunchedEffect(chatMessages.size, showTeamChat) {
        if (showTeamChat) {
            lastSeenChatCount = chatMessages.size
            toastMsg = null
        } else if (chatMessages.size > lastSeenChatCount) {
            val newest = chatMessages.lastOrNull()
            if (newest != null && !newest.isMine) {
                toastMsg = newest
                kotlinx.coroutines.delay(3400L)
                if (toastMsg?.id == newest.id) toastMsg = null
            } else {
                lastSeenChatCount = chatMessages.size
            }
        }
    }
    val unreadChatCount = if (showTeamChat) 0 else (chatMessages.size - lastSeenChatCount).coerceAtLeast(0)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        // ---- TOP HUD: NON-OVERLAPPING STRUCTURED TWO-ROW LAYOUT ----
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // ROW 1: LEFT SWITCHER | CENTER SCROLLABLE TOGGLE CHIPS | PINNED RIGHT (CHAT / MUTE / PAUSE)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (sandboxActive) {
                    SandboxQuickSwitcher(
                        currentTank = hud.tankClass,
                        fillColor = hud.playerFillColor,
                        strokeColor = hud.playerStrokeColor,
                        onPrev = { onSandboxCycleTank(-1) },
                        onNext = { onSandboxCycleTank(1) },
                        onOpenGallery = { showTankGallery = true }
                    )
                }

                // Ordered gameplay controls (scrolls cleanly on narrow screens, zero overlap!)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DiepToggleChip(
                        label = "AUTO FIRE",
                        active = hud.autoFire,
                        activeColor = Color(0xFF43FF91),
                        icon = Icons.Filled.AutoAwesome,
                        onClick = onToggleAutoFire,
                        testTag = "auto_fire_toggle"
                    )
                    DiepToggleChip(
                        label = "SPIN",
                        active = hud.autoSpin,
                        activeColor = Color(0xFF6CF0EC),
                        icon = Icons.Filled.Sync,
                        onClick = onToggleAutoSpin,
                        testTag = "auto_spin_toggle"
                    )
                    if (hud.tankClass.maxDrones > 0) {
                        DiepToggleChip(
                            label = "REPEL",
                            active = hud.droneRepel,
                            activeColor = Color(0xFFFF7A90),
                            icon = Icons.Filled.OpenWith,
                            onClick = onToggleDroneRepel,
                            testTag = "drone_repel_toggle"
                        )
                    }
                    DiepToggleChip(
                        label = "TREE",
                        active = showUpgradeTree,
                        activeColor = Color(0xFFFFE869),
                        icon = Icons.Filled.AccountTree,
                        onClick = { showUpgradeTree = true },
                        testTag = "upgrade_tree_toggle"
                    )
                    if (hud.isSandbox || hud.level >= 60) {
                        DiepToggleChip(
                            label = when {
                                hud.bodyUpgrade != BodyUpgrade.NONE -> hud.bodyUpgrade.label.take(7).uppercase()
                                hud.level >= 60 -> "LV60 FIT"
                                else -> "FIT"
                            },
                            active = hud.bodyUpgrade != BodyUpgrade.NONE || hud.level >= 60,
                            activeColor = if (hud.bodyUpgrade != BodyUpgrade.NONE) Color(hud.bodyUpgrade.colorInt) else Color(0xFFFFD54F),
                            icon = Icons.Filled.Shield,
                            onClick = { showBodyDialog = true },
                            testTag = "body_upgrade_toggle"
                        )
                    }
                    DiepToggleChip(
                        label = when {
                            hud.creatorMode -> "CREATOR ON"
                            hud.creatorVerified -> "CREATOR"
                            else -> "CREATOR"
                        },
                        active = hud.creatorMode,
                        activeColor = if (hud.creatorVerified) Color(0xFF43FF91) else Color(0xFFFFD54F),
                        icon = if (hud.creatorVerified) Icons.Filled.PlayArrow else Icons.Filled.Lock,
                        onClick = onToggleCreatorMode,
                        testTag = "creator_mode_toggle"
                    )
                    DiepToggleChip(
                        label = if (isStreamLive) "LIVE" else "GO LIVE",
                        active = isStreamLive,
                        activeColor = Color(0xFFFF4D4D),
                        icon = Icons.Filled.LiveTv,
                        onClick = onOpenStreamStudio,
                        testTag = "hud_go_live_button"
                    )
                }

                // Always-visible utility controls pinned cleanly to the top-right
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TeamChatToggleButton(
                        unreadCount = unreadChatCount,
                        teamColorInt = hud.playerTeam?.fillColor ?: 0xFF00E5FF.toInt(),
                        isOpen = showTeamChat,
                        onClick = {
                            showTeamChat = !showTeamChat
                            if (showTeamChat) lastSeenChatCount = chatMessages.size
                        }
                    )
                    Surface(
                        color = Color(0xCC3C3C3C),
                        shape = CircleShape,
                        border = BorderStroke(1.5.dp, Color(0xFF262626)),
                        modifier = Modifier
                            .size(34.dp)
                            .clickable(onClick = onToggleMute)
                            .testTag("hud_mute_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (soundMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Mute",
                                tint = Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                    Surface(
                        color = Color(0xCC3C3C3C),
                        shape = CircleShape,
                        border = BorderStroke(1.5.dp, Color(0xFF262626)),
                        modifier = Modifier
                            .size(34.dp)
                            .clickable(onClick = onTogglePause)
                            .testTag("pause_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                contentDescription = "Pause",
                                tint = Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }

            // ROW 2: LEFT UPGRADE CARDS | CENTER STATUS/BANNERS | RIGHT SANDBOX TOOLS OR LEADERBOARD
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Left slot: Upgrade Wheel cards (only in normal modes when upgrades are unlocked)
                if (!sandboxActive && hud.classUpgrades.isNotEmpty()) {
                    val nextTier = hud.classUpgrades.firstOrNull()?.tier ?: hud.level
                    val isApexOffer = nextTier >= 60
                    Column(modifier = Modifier.widthIn(max = 260.dp)) {
                        Text(
                            text = if (isApexOffer) "APEX EVOLUTION · LV 60" else "Upgrades · Lv $nextTier",
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = if (isApexOffer) Color(0xFFFFE869) else Color.White,
                            style = TextStyle(shadow = Shadow(Color(0xFF424242), Offset(0f, 1.5f), 2f))
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (cls in hud.classUpgrades) {
                                TankUpgradeCard(
                                    tankClass = cls,
                                    tankFillColor = hud.playerTeam?.fillColor ?: 0xFF00B2E1.toInt(),
                                    tankStrokeColor = hud.playerTeam?.strokeColor ?: 0xFF0085A8.toInt(),
                                    onClick = { onUpgradeClass(cls) }
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .width(66.dp)
                                    .height(78.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xE6222C38))
                                    .border(2.5.dp, Color(0xFF43FF91), RoundedCornerShape(8.dp))
                                    .clickable(onClick = onOpenGarage)
                                    .testTag("upgrade_custom_garage_button"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Build,
                                    contentDescription = "Open Custom Tank Builder",
                                    tint = Color(0xFF43FF91),
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "CUSTOM",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FredokaFont,
                                    color = Color(0xFF43FF91),
                                    maxLines = 1
                                )
                                Text(
                                    text = "SLOT",
                                    fontSize = 7.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = FredokaFont,
                                    color = Color(0xFFB2DFDB),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Center slot: objective strip, player count, mode badges & banners
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {

            // Live Objective Strip (Domination turrets, Tag counts, CTF flags, Team Scores, Boss HP bar)
            if (!hud.isSandbox) {
                ModeObjectiveStrip(hud)
            } else if (hud.bossActive) {
                ModeObjectiveStrip(hud)
            }

            // Live Country Players Playing + 5-min Bot Respawn Counter Pill
            Surface(
                color = Color(0xCC16242E),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.2.dp, Color(0xFF43FF91).copy(alpha = 0.78f)),
                modifier = Modifier
                    .padding(top = 4.dp)
                    .testTag("hud_players_playing_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(text = hud.countryFlag, fontSize = 11.sp)
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF43FF91))
                    )
                    Text(
                        text = buildString {
                            append("${hud.countryPlayingCount} PLAYING")
                            if (hud.countryBotsRespawning > 0) {
                                append("  ·  ${hud.countryBotsRespawning} respawn ${formatRespawnCountdown(hud.nextBotRespawnSec)}")
                            }
                        },
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        color = if (hud.countryBotsRespawning > 0) Color(0xFFFFD54F) else Color(0xFF8CFFBE)
                    )
                }
            }

            if (hud.isSeasonalMatch) {
                Surface(
                    color = Color(0xE0112A36),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, Color(0xFF00E5FF)),
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .testTag("hud_seasonal_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = "Seasonal Mode",
                            tint = Color(0xFFFFD54F),
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "SEASONAL · ${hud.gameMode.label} • RANKED",
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            color = Color(0xFF80F3FF)
                        )
                    }
                }
            }

            if (hud.isWorldMatch) {
                Surface(
                    color = Color(0xE0261D06),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, Color(0xFFFFC107)),
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .testTag("hud_world_coins_pill")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Public,
                                contentDescription = "World Match",
                                tint = Color(0xFFFFC107),
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = buildString {
                                    append("WORLD · ${hud.gameMode.label} • %,d COINS".format(hud.worldCoins))
                                    if (hud.worldMatchCoinsEarnedThisMatch > 0) {
                                        append(" (+${hud.worldMatchCoinsEarnedThisMatch})")
                                    }
                                },
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                color = Color(0xFFFFE082),
                                style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(136.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color(0x55FFFFFF))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(hud.nextCoinProgressFrac.coerceIn(0f, 1f))
                                    .background(Color(0xFFFFC107))
                            )
                        }
                        Text(
                            text = "%,d pts to +$WORLD_MATCH_COINS_PER_STEP • 24K×24K • ${hud.worldMatchEasyBots}E/${hud.worldMatchNormalBots}N/${hud.worldMatchHardBots}H (${hud.worldMatchHumansCount}P)".format(hud.scoreToNextCoin),
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.Medium,
                            fontSize = 8.sp,
                            color = Color(0xFFFFD54F),
                            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                }
            }

            if (hud.offlineFallbackActive) {
                Surface(
                    color = Color(0xDD3A220A),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.5.dp, Color(0xFFFFB74D)),
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .testTag("offline_fallback_badge")
                ) {
                    Text(
                        text = "OFFLINE SANDBOX · ${hud.dummyCount} BOTS · ${sandboxConfig.botDifficulty.label.uppercase()} · ${sandboxConfig.botBehavior.label.uppercase()}",
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = Color(0xFFFFD54F),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                    )
                }
            } else if (hud.isMultiplayer && hud.multiplayerRoomCode.isNotEmpty()) {
                val isLowNet = hud.lowNetworkMode || lowDataMode
                Surface(
                    color = if (isLowNet) Color(0xDD3A2608) else Color(0xDD0D2436),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        1.5.dp,
                        if (isLowNet) Color(0xFFFFB74D) else Color(0xFF00E5FF)
                    ),
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .height(48.dp)
                        .clickable(onClick = onToggleLowDataMode)
                        .testTag("online_room_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SignalCellularAlt,
                            contentDescription = "Toggle Low Data Mode",
                            tint = if (isLowNet) Color(0xFFFFD54F) else Color(0xFF6CF0EC),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isLowNet) {
                                "LIVE ROOM ${hud.multiplayerRoomCode} · LOW NET"
                            } else {
                                "LIVE ROOM ${hud.multiplayerRoomCode} · ONLINE"
                            },
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = if (isLowNet) Color(0xFFFFD54F) else Color(0xFF6CF0EC)
                        )
                    }
                }
            } else if (hud.lowNetworkMode || lowDataMode) {
                Surface(
                    color = Color(0xDD3A2608),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.5.dp, Color(0xFFFFB74D)),
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .height(48.dp)
                        .clickable(onClick = onToggleLowDataMode)
                        .testTag("low_network_hud_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SignalCellularAlt,
                            contentDescription = "Low Network Mode Active",
                            tint = Color(0xFFFFD54F),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (lowDataMode) "LOW DATA · SMOOTH LOCAL" else "LOW NET · SMOOTH LOCAL",
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = Color(0xFFFFD54F)
                        )
                    }
                }
            }

            TeamChatPreviewToast(
                message = if (!showTeamChat) toastMsg else null,
                onTap = {
                    showTeamChat = true
                    lastSeenChatCount = chatMessages.size
                    toastMsg = null
                },
                modifier = Modifier.padding(top = 4.dp)
            )

            if (hud.activePowerUp != null || hud.inBushStealth) {
                Row(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    hud.activePowerUp?.let { p ->
                        Surface(
                            color = Color(p.colorInt).copy(alpha = 0.92f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.5.dp, Color.White)
                        ) {
                            Text(
                                text = "${p.label} ${hud.powerUpTimer.roundToInt().coerceAtLeast(1)}s",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = Color(0xFF1A1A1A),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (hud.inBushStealth) {
                        Surface(
                            color = Color(0xDD1E3A2F),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.5.dp, Color(0xFF43FF91))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Filled.VisibilityOff, contentDescription = "Hidden in stealth", tint = Color(0xFF43FF91), modifier = Modifier.size(12.dp))
                                Text(
                                    text = "STEALTH",
                                    fontFamily = FredokaFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = Color(0xFF43FF91)
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = hud.bannerTimer > 0f, enter = fadeIn(), exit = fadeOut()) {
                Surface(
                    color = Color(0xDD323232),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    Text(
                        text = hud.bannerText,
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = Color(0xFFFFE869),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                    )
                }
            }
                } // end Center slot

                // Right slot: Sandbox tools OR Leaderboard neatly positioned below Chat/Mute/Pause
                if (sandboxActive) {
                    SandboxActionStrip(
                        godMode = hud.sandboxGodMode,
                        isCelestial = hud.isCelestial,
                        showStats = showSandboxStats,
                        dummyCount = hud.dummyCount,
                        onToggleGodMode = onSandboxToggleGodMode,
                        onToggleCelestial = onSandboxToggleCelestial,
                        onRollMods = onSandboxRollMods,
                        onToggleStats = { showSandboxStats = !showSandboxStats },
                        onMaxStats = onSandboxMaxStats,
                        onResetStats = onSandboxResetStats,
                        onSpawnBot = onSandboxSpawnBot,
                        onSpawnAlpha = onSandboxSpawnAlpha,
                        onSpawnBoss = onSandboxSpawnBoss,
                        onSelfDestruct = onSandboxSelfDestruct,
                        onClearBots = onSandboxClearBots,
                        onOpenCustomize = { showSandboxCustom = true }
                    )
                } else {
                    DiepLeaderboard(entries = hud.leaderboard)
                }
            } // end ROW 2
        } // end TOP HUD Column

        // ---- BOTTOM-RIGHT: LIVE FPS PILL + AUTHENTIC SQUARE MINIMAP ----
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 12.dp, bottom = 10.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (hud.creatorMode) {
                Surface(
                    color = Color(0xCC2A0E16),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.2.dp, Color(0xFFFF5252)),
                    modifier = Modifier.testTag("creator_recording_pill")
                ) {
                    Text(
                        text = "● REC • CREATOR • ${hud.creatorElapsedSec}s (${hud.creatorRecordedFrames}f)",
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = Color(0xFFFF8A80),
                        maxLines = 1,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            if (hud.showFpsHud) {
                val fpsColor = when {
                    hud.liveFps >= 50 -> Color(0xFF43FF91)
                    hud.liveFps >= 30 -> Color(0xFFFFD54F)
                    else -> Color(0xFFFF5252)
                }
                val fpsModeLabel = when (graphicsConfig.fpsTarget) {
                    FpsTarget.MAX -> "UNL"
                    FpsTarget.AUTO -> "AUTO"
                    else -> "${graphicsConfig.fpsTarget.targetHz}"
                }
                Surface(
                    color = Color(0xCC182030),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, fpsColor.copy(alpha = 0.7f)),
                    modifier = Modifier.testTag("live_fps_pill")
                ) {
                    Text(
                        text = "${hud.liveFps} FPS · $fpsModeLabel · ${hud.effectiveQualityLabel}",
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.5.sp,
                        color = fpsColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            DiepMinimap(hud = hud)
        }

        // ---- BOTTOM-CENTER: AUTHENTIC SCORE & LV X TANK PROGRESS BAR ----
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp)
                .width(240.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (hud.equippedModifiers.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .padding(bottom = 3.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for ((mod, stacks) in hud.equippedModifiers) {
                        Surface(
                            color = Color(0xDD1A1F2E),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, Color(mod.colorInt))
                        ) {
                            Text(
                                text = if (stacks > 1) "${mod.shortTag}×$stacks" else mod.shortTag,
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 8.5.sp,
                                color = Color(mod.colorInt),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
            Text(
                text = hud.playerName,
                fontFamily = TitanOneFont,
                fontSize = 17.sp,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(shadow = Shadow(Color(0xFF333333), Offset(0f, 2f), 2f))
            )
            if (sandboxActive) {
                DiepBar(
                    text = if (hud.sandboxGodMode) "SANDBOX • GOD MODE" else "SANDBOX MODE",
                    progress = 1f,
                    fillColor = if (hud.sandboxGodMode) Color(0xFF43FF91) else Color(0xFFFF9F1C),
                    heightDp = 15
                )
            } else {
                // Score bar (green)
                DiepBar(
                    text = "Score: %,d".format(hud.score),
                    progress = (hud.score.toFloat() / 24000f).coerceIn(0.08f, 1f),
                    fillColor = Color(0xFF43FF91),
                    heightDp = 15
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            // Level progress bar (yellow or radiant gold when Celestial)
            DiepBar(
                text = when {
                    hud.isCelestial && hud.bodyUpgrade != BodyUpgrade.NONE ->
                        "★ Lvl ${hud.level} ${hud.tankClass.displayName} • ${hud.bodyUpgrade.label}"
                    hud.isCelestial ->
                        "★ Lvl ${hud.level} CELESTIAL ${hud.tankClass.displayName}"
                    else ->
                        "Lvl ${hud.level} ${hud.tankClass.displayName}"
                },
                progress = hud.levelProgress,
                fillColor = if (hud.isCelestial) Color(0xFFFFD54F) else Color(0xFFFFE869),
                heightDp = 18
            )
        }

        // ---- LEFT SIDE: MOVE JOYSTICK + 8-STAT UPGRADE BARS (customizable size/opacity/drag) ----
        val joyRadiusMove = (46f * controlConfig.joystickScale).roundToInt().coerceIn(34, 68)
        val joyRadiusAim = (48f * controlConfig.joystickScale).roundToInt().coerceIn(36, 70)
        val resolvedMode = controlConfig.resolvedMode(inputStatus.detectedMode)
        val isLargeHud = controlConfig.isLargeTvHud(inputStatus.detectedMode)
        val showTouchSticks = controlConfig.usesTouch(inputStatus.detectedMode) || controlConfig.repositionTouchMode

        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, bottom = 10.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (showTouchSticks) {
                DiepJoystick(
                    radiusDp = joyRadiusMove,
                    knobColor = Color(0xCCFFFFFF).copy(alpha = controlConfig.joystickOpacity),
                    ringColor = Color(0x77555555).copy(alpha = controlConfig.joystickOpacity),
                    label = if (controlConfig.repositionTouchMode) "DRAG" else "MOVE",
                    testTag = "move_joystick",
                    repositionMode = controlConfig.repositionTouchMode,
                    offsetX = controlConfig.moveJoyOffsetX,
                    offsetY = controlConfig.moveJoyOffsetY,
                    onOffsetChange = onMoveJoystickOffset,
                    onInput = { _, x, y -> onMoveInput(x * controlConfig.sensitivity, y * controlConfig.sensitivity) }
                )
            }

            // Show rainbow 8-stat bars when player has points (normal) OR toggled open (Sandbox)
            if ((sandboxActive && showSandboxStats) || (!sandboxActive && hud.statPoints > 0)) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (hud.statPoints > 0) "x${hud.statPoints}" else "MAX",
                        fontFamily = TitanOneFont,
                        fontSize = if (isLargeHud) 15.sp else 13.sp,
                        color = if (hud.statPoints > 0) Color.White else Color(0xFF43FF91),
                        style = TextStyle(shadow = Shadow(Color(0xFF333333), Offset(0f, 1.5f), 2f)),
                        modifier = Modifier.align(Alignment.End)
                    )
                    for (stat in StatKind.entries) {
                        val value = hud.stats.getOrNull(stat.ordinal) ?: 0
                        StatUpgradeBar(
                            stat = stat,
                            value = value,
                            canUpgrade = hud.statPoints > 0 && value < 7,
                            isQueuedMax = hud.queuedMaxStat == stat.ordinal,
                            onUpgrade = { onUpgradeStat(stat) },
                            onToggleQueueMax = { onQueueMaxStat(stat) }
                        )
                    }
                }
            }
        }

        // Compact Cross-Platform Control Hint Strip (Bottom Center)
        if (!isPaused && (resolvedMode != InputMode.TOUCH || controlConfig.repositionTouchMode)) {
            Surface(
                color = Color(0xB8111824),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, if (inputStatus.isGamepadConnected) Color(0xFF43FF91) else Color(0x5500E5FF)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
            ) {
                Text(
                    text = if (controlConfig.repositionTouchMode) "Drag joysticks to move • Turn off DRAG STICKS in Settings when done" else controlConfig.hintText(inputStatus.detectedMode),
                    fontFamily = FredokaFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = if (isLargeHud) 11.5.sp else 9.5.sp,
                    color = Color(0xFFE2E8F0),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                )
            }
        }

        // ---- RIGHT SIDE: ACTIVE SKILL BUTTON + AIM & FIRE JOYSTICK ----
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 118.dp, bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val apexAbility = hud.tankClass.ability
            if (apexAbility.cooldownSec > 0f && apexAbility.label.isNotBlank()) {
                val cdSec = (hud.skillCooldownFrac * apexAbility.cooldownSec).coerceAtLeast(0f)
                Surface(
                    color = if (hud.skillReady) Color(0xE6301B4D) else Color(0xCC1E242E),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        2.dp,
                        if (hud.skillReady) Color(0xFFE040FB) else Color(0x66FFFFFF)
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .clickable { onTriggerSkill() }
                        .testTag("apex_ability_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = apexAbility.label,
                            tint = if (hud.skillReady) Color(0xFFEA80FC) else Color(0xFF94A3B8),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (hud.skillReady) apexAbility.label.uppercase() else "${"%.1f".format(cdSec)}s",
                            fontFamily = TitanOneFont,
                            fontSize = 11.sp,
                            color = if (hud.skillReady) Color(0xFFF3E5F5) else Color(0xFFCBD5E1)
                        )
                    }
                }
            }
            if (hud.activePetsInMatchCount > 0) {
                Surface(
                    color = if (hud.petSkillReady) Color(0xE63D2B00) else Color(0xB81E242E),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        1.8.dp,
                        if (hud.petSkillReady) Color(0xFFFFC107) else Color(0x66FFFFFF)
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .clickable { onTriggerPetSkill() }
                        .testTag("pet_skill_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Pets,
                            contentDescription = "Activate Pet Boost",
                            tint = if (hud.petSkillReady) Color(0xFFFFD54F) else Color(0xFF94A3B8),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (hud.petSkillReady) "PET ×${hud.activePetsInMatchCount}" else "WAIT",
                            fontFamily = TitanOneFont,
                            fontSize = 10.5.sp,
                            color = if (hud.petSkillReady) Color(0xFFFFE082) else Color(0xFFCBD5E1)
                        )
                    }
                }
            }
            if (showTouchSticks) {
                DiepJoystick(
                    radiusDp = joyRadiusAim,
                    knobColor = Color(hud.playerFillColor).copy(alpha = (0.8f * controlConfig.joystickOpacity).coerceIn(0.3f, 1f)),
                    ringColor = Color(hud.playerStrokeColor).copy(alpha = (0.65f * controlConfig.joystickOpacity).coerceIn(0.25f, 1f)),
                    label = if (controlConfig.repositionTouchMode) "DRAG" else "AIM",
                    testTag = "aim_fire_joystick",
                    repositionMode = controlConfig.repositionTouchMode,
                    offsetX = controlConfig.aimJoyOffsetX,
                    offsetY = controlConfig.aimJoyOffsetY,
                    onOffsetChange = onAimJoystickOffset,
                    onInput = { active, x, y -> onAimFire(active, x * controlConfig.sensitivity, y * controlConfig.sensitivity) }
                )
            }
        }

        // ---- COLLAPSIBLE TEAM CHAT PANEL (left edge, clear of joysticks & minimap) ----
        val mergedRosterPeers = remember(chatRosterPeers, hud.squadTeammates) {
            val merged = LinkedHashMap<String, com.example.game.multiplayer.ChatPeer>()
            for (peer in chatRosterPeers) {
                if (peer.uid.isNotBlank()) merged[peer.uid] = peer
            }
            for (mate in hud.squadTeammates) {
                if (mate.id.isNotBlank() && !merged.containsKey(mate.id)) {
                    merged[mate.id] = com.example.game.multiplayer.ChatPeer(
                        uid = mate.id,
                        name = if (mate.isRemoteHuman) mate.name else "${mate.name} (Lv.${mate.level})",
                        team = mate.teamName
                    )
                }
            }
            merged.values.toList()
        }
        TeamChatPanel(
            visible = showTeamChat && !isPaused,
            messages = chatMessages,
            team = hud.playerTeam,
            isOnlineRoom = hud.isMultiplayer && hud.multiplayerRoomCode.isNotEmpty(),
            isOnlineMatch = isOnline || hud.isMultiplayer || hud.gameMode.activeTeams().isNotEmpty(),
            roomCode = hud.multiplayerRoomCode,
            onSendMessage = { text -> onSendChatMessage(text) },
            onClose = { showTeamChat = false },
            rosterPeers = mergedRosterPeers,
            activeDmPeer = activeDmPeer,
            directMessages = directChatMessages,
            isVoiceUploading = isVoiceUploading,
            chatError = chatError,
            onClearChatError = onClearChatError,
            onOpenDirectChat = onOpenDirectChat,
            onCloseDirectChat = onCloseDirectChat,
            onSendDirectMessage = onSendDirectMessage,
            onSendVoiceClip = onSendVoiceClip,
            onSendDirectVoiceClip = onSendDirectVoiceClip,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 12.dp)
        )

        // ---- ALL TANKS GALLERY MODAL (Sandbox / Offline Fallback) ----
        if (sandboxActive && showTankGallery) {
            SandboxTankGallery(
                currentTank = hud.tankClass,
                fillColor = hud.playerFillColor,
                strokeColor = hud.playerStrokeColor,
                onSelectTank = onSandboxSelectTank,
                onSelectColor = onSandboxSelectColor,
                onDismiss = { showTankGallery = false }
            )
        }

        // ---- OFFLINE SANDBOX CUSTOMIZATION MENU ----
        if (sandboxActive && showSandboxCustom) {
            SandboxCustomizationDialog(
                config = sandboxConfig,
                activeBotCount = hud.dummyCount,
                currentTank = hud.tankClass,
                isCelestial = hud.isCelestial,
                onBotCountChange = onSandboxBotCountChange,
                onDifficultyChange = onSandboxDifficultyChange,
                onBehaviorChange = onSandboxBehaviorChange,
                onUnlimitedHealthChange = onSandboxUnlimitedHealthChange,
                onSpeedMultiplierChange = onSandboxSpeedMultiplierChange,
                onBulletPowerChange = onSandboxBulletPowerChange,
                onOpenTankEvolution = { showTankGallery = true },
                onMaxStats = onSandboxMaxStats,
                onToggleCelestial = onSandboxToggleCelestial,
                onResetStats = onSandboxResetStats,
                onResetDefaults = onSandboxResetDefaults,
                onDismiss = { showSandboxCustom = false }
            )
        }

        // ---- UPGRADE TREE VIEWER MODAL (Y) ----
        if (showUpgradeTree) {
            UpgradeTreeDialog(
                currentTank = hud.tankClass,
                fillColor = hud.playerFillColor,
                strokeColor = hud.playerStrokeColor,
                onDismiss = { showUpgradeTree = false }
            )
        }

        // ---- BODY UPGRADE PICKER MODAL ----
        if (showBodyDialog) {
            BodyUpgradeDialog(
                currentBody = hud.bodyUpgrade,
                onSelect = onSelectBodyUpgrade,
                selectedLv60Pet = hud.selectedLv60Pet,
                onSelectLv60Pet = onSelectLv60Pet,
                onDismiss = { showBodyDialog = false }
            )
        }

        // ---- ROGUELIKE 1-OF-3 AMMO MODIFIER PICKER ----
        if (hud.pendingModifiers.isNotEmpty() && !isPaused) {
            ModifierPickDialog(
                choices = hud.pendingModifiers,
                equipped = hud.equippedModifiers,
                onPick = onPickModifier
            )
        }

        // ---- PAUSE MODAL ----
        if (isPaused) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x88000000)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = Color(0xF0EFEFEF),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(3.dp, Color(0xFF555555)),
                    modifier = Modifier.width(260.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("PAUSED", fontFamily = TitanOneFont, fontSize = 24.sp, color = Color(0xFF333333))
                        Button(
                            onClick = onTogglePause,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00B2E1)),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.fillMaxWidth().height(46.dp).testTag("resume_button")
                        ) {
                            Text("RESUME", fontFamily = TitanOneFont, fontSize = 16.sp, color = Color.White)
                        }
                        val isWorldSelectedHud = CountryDirectory.isWorld(selectedCountry.code)
                        Button(
                            onClick = { showCountryPicker = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isWorldSelectedHud) Color(0xFF33280B) else Color(0xFF1F3832)
                            ),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(
                                1.5.dp,
                                if (isWorldSelectedHud) Color(0xFFFFC107) else Color(0xFF43FF91)
                            ),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_country_button")
                        ) {
                            Icon(
                                Icons.Filled.Public,
                                contentDescription = null,
                                tint = if (isWorldSelectedHud) Color(0xFFFFC107) else Color(0xFF43FF91),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (isWorldSelectedHud) {
                                    "🌐 WORLD · +COINS (${hud.countryPlayingCount})"
                                } else {
                                    "${selectedCountry.flagEmoji} ${selectedCountry.name.uppercase().take(12)} (${hud.countryPlayingCount})"
                                },
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                color = if (isWorldSelectedHud) Color(0xFFFFE082) else Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = { showGraphics = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF28344B)),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.5.dp, Color(0xFF00E5FF)),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_graphics_button")
                        ) {
                            Icon(Icons.Filled.Tune, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("GRAPHICS & FPS", fontFamily = FredokaFont, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                        Button(
                            onClick = onReturnTitle,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF14E54)),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("exit_title_button")
                        ) {
                            Text("QUIT TO TITLE", fontFamily = FredokaFont, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        }

        if (showGraphics) {
            GraphicsSettingsDialog(
                config = graphicsConfig,
                hardwareInfo = hardwareInfo,
                effectiveQualityLabel = hud.effectiveQualityLabel,
                liveFps = hud.liveFps,
                onSelectQuality = onSelectGraphicsQuality,
                onSelectFps = onSelectFpsTarget,
                onSelectClarity = onSelectRenderClarity,
                onToggleShowFps = onToggleShowFps,
                onAutoTune = onAutoTuneGraphics,
                onDismiss = { showGraphics = false },
                controlConfig = controlConfig,
                inputStatus = inputStatus,
                usingMemoryFallback = usingMemoryFallback,
                migrationMessage = migrationMessage,
                onSelectInputMode = onSelectInputMode,
                onSelectTvControlMethod = onSelectTvControlMethod,
                onSensitivityChange = onSensitivityChange,
                onDeadzoneChange = onDeadzoneChange,
                onJoystickScaleChange = onJoystickScaleChange,
                onJoystickOpacityChange = onJoystickOpacityChange,
                onToggleControlAutoFire = onToggleControlAutoFire,
                onToggleRepositionTouch = onToggleRepositionTouch,
                onResetJoystickPositions = onResetJoystickPositions,
                onToggleTvLargeUi = onToggleTvLargeUi,
                onRebindKey = onRebindKey,
                onRebindGamepad = onRebindGamepad,
                onResetControlDefaults = onResetControlDefaults,
                onToggleCompatibilityMode = onToggleCompatibilityMode,
                onReloadLatestState = onReloadLatestState,
                onRebindingStateChanged = onRebindingStateChanged
            )
        }
        if (showCountryPicker && botPool != null) {
            CountryPickerDialog(
                selectedCountryCode = selectedCountry.code,
                botPool = botPool,
                remotePlayersCount = (hud.countryPlayingCount - hud.countryBotsActive - 1).coerceAtLeast(0),
                onSelectCountry = onSelectCountry,
                onDismiss = { showCountryPicker = false }
            )
        }
    }
}

@Composable
private fun TankUpgradeCard(
    tankClass: TankClass,
    tankFillColor: Int,
    tankStrokeColor: Int,
    onClick: () -> Unit
) {
    val isApex = tankClass.tier >= 60
    val isOriginal = tankClass.lineage.isOriginal
    val borderColor = when {
        isApex -> Color(0xFFFFD54F)
        isOriginal -> Color(tankClass.lineage.accentHex)
        else -> Color(0xFF3A3A3A)
    }
    Column(
        modifier = Modifier
            .width(72.dp)
            .height(80.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(tankClass.cardColor))
            .border(if (isApex || isOriginal) 2.8.dp else 2.dp, borderColor, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp)
            .testTag("upgrade_${tankClass.name.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = when {
                isApex && isOriginal -> "APEX · ${tankClass.lineage.label.uppercase()}"
                isApex -> "APEX 60"
                isOriginal -> "NEW · ${tankClass.lineage.label.uppercase()}"
                else -> "LV ${tankClass.tier}"
            },
            fontSize = 6.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FredokaFont,
            color = if (isApex) Color(0xFF4E342E) else Color(0xDD1A1A1A),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
        Canvas(modifier = Modifier.size(38.dp)) {
            drawIntoCanvas { c ->
                drawTankPreviewOnCompose(
                    canvas = c.nativeCanvas,
                    cx = size.width * 0.48f,
                    cy = size.height * 0.5f,
                    radius = size.minDimension * 0.22f,
                    tankClass = tankClass,
                    angleDeg = -22f,
                    tankColor = tankFillColor,
                    strokeColor = tankStrokeColor
                )
            }
        }
        Text(
            text = tankClass.displayName,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FredokaFont,
            color = Color(0xFF1A1A1A),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
        Text(
            text = tankClass.roleTag,
            fontSize = 6.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FredokaFont,
            color = Color(0xCC222222),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
    }
}

@Composable
private fun StatUpgradeBar(
    stat: StatKind,
    value: Int,
    canUpgrade: Boolean,
    isQueuedMax: Boolean,
    onUpgrade: () -> Unit,
    onToggleQueueMax: () -> Unit
) {
    Row(
        modifier = Modifier
            .width(172.dp)
            .height(20.dp)
            .clip(RoundedCornerShape(50))
            .background(Color(0xCC3A3A3A))
            .border(1.5.dp, if (isQueuedMax) Color(0xFFFFE869) else Color(0xFF262626), RoundedCornerShape(50))
            .clickable(enabled = canUpgrade, onClick = onUpgrade)
            .padding(start = 7.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stat.label,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FredokaFont,
            color = Color.White,
            modifier = Modifier.width(68.dp),
            maxLines = 1
        )
        // 7 pip slots
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(1.5.dp)
        ) {
            for (i in 0 until 7) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(9.dp)
                        .background(
                            if (i < value) stat.color else Color(0x44FFFFFF),
                            RoundedCornerShape(2.dp)
                        )
                )
            }
        }
        Spacer(modifier = Modifier.width(3.dp))
        // Auto-Max (M) Queue Toggle
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(if (isQueuedMax) Color(0xFFFFE869) else Color(0xFF555555))
                .clickable(onClick = onToggleQueueMax),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "M",
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FredokaFont,
                color = if (isQueuedMax) Color(0xFF222222) else Color.White
            )
        }
        Spacer(modifier = Modifier.width(2.dp))
        Box(
            modifier = Modifier
                .size(16.dp)
                .background(if (canUpgrade) stat.color else Color(0xFF666666), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = "Upgrade ${stat.label}",
                tint = Color(0xFF222222),
                modifier = Modifier.size(11.dp)
            )
        }
    }
}

@Composable
private fun DiepLeaderboard(entries: List<LeaderboardEntry>, modifier: Modifier = Modifier) {
    val maxScore = entries.firstOrNull()?.score?.coerceAtLeast(100) ?: 100
    val shown = entries.take(7)
    Column(
        modifier = modifier.width(168.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.5.dp)
    ) {
        Text(
            text = "Scoreboard",
            fontFamily = FredokaFont,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            color = Color.White,
            style = TextStyle(shadow = Shadow(Color(0xFF000000), Offset(0f, 1.5f), 2.5f))
        )
        shown.forEachIndexed { idx, entry ->
            val isPinnedSelf = idx == 6 && entry.isPlayer && entry.rank > 7
            val frac = (entry.score.toFloat() / maxScore).coerceIn(0.08f, 1f)
            val borderColor = if (entry.isPlayer) Color(0xFF00E5FF) else Color(0xFF2B3445)
            val borderWidth = if (entry.isPlayer) 1.3.dp else 0.9.dp
            if (isPinnedSelf) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .height(1.dp)
                        .background(Color(0x9900E5FF))
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Transparent rank badge on the far left outside the score bar with bold #000000 text
                Box(
                    modifier = Modifier
                        .width(26.dp)
                        .height(14.dp)
                        .background(Color.Transparent),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Text(
                        text = "#${entry.rank}",
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FredokaFont,
                        color = Color(0xFF000000),
                        maxLines = 1,
                        textAlign = androidx.compose.ui.text.style.TextAlign.End
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (entry.isPlayer) Color(0xDD102642) else Color(0xCC2C3442))
                        .border(borderWidth, borderColor, RoundedCornerShape(50)),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(frac)
                            .fillMaxHeight()
                            .background(
                                Color(entry.barColor).copy(alpha = if (entry.isPlayer) 0.95f else 0.85f),
                                RoundedCornerShape(50)
                            )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = entry.name,
                            fontSize = 8.sp,
                            fontWeight = if (entry.isPlayer) FontWeight.ExtraBold else FontWeight.Bold,
                            fontFamily = FredokaFont,
                            color = if (entry.isPlayer) Color(0xFFE0FAFF) else Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(shadow = Shadow(Color(0xFF1A1A1A), Offset(0f, 1f), 1.5f)),
                            modifier = Modifier.weight(1f).padding(end = 3.dp)
                        )
                        Text(
                            text = formatScoreShort(entry.score),
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FredokaFont,
                            color = if (entry.isPlayer) Color(0xFFE0FAFF) else Color.White,
                            maxLines = 1,
                            style = TextStyle(shadow = Shadow(Color(0xFF1A1A1A), Offset(0f, 1f), 1.5f))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiepMinimap(hud: DiepHudSnapshot, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(86.dp)
            .background(Color(0xBBCDCDCD))
            .border(3.dp, Color(0xFF555555))
            .clipToBounds()
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Colored Team Base Zones on Minimap!
            for (b in hud.minimapBases) {
                drawRect(
                    color = Color(b.colorInt).copy(alpha = 0.52f),
                    topLeft = Offset(b.normLeft * size.width, b.normTop * size.height),
                    size = Size(
                        (b.normRight - b.normLeft) * size.width,
                        (b.normBottom - b.normTop) * size.height
                    )
                )
            }
            // Central Pentagon Nest hint
            drawCircle(
                color = Color(0x66F177DD),
                radius = size.minDimension * 0.14f,
                center = Offset(size.width * 0.5f, size.height * 0.5f)
            )
            // Battle Royale shrinking storm safe zone ring
            if (hud.gameMode == GameMode.BATTLE_ROYALE || hud.stormRadiusPct < 100) {
                val stormNorm = (hud.stormRadiusPct / 100f).coerceIn(0.05f, 1f)
                val safeR = size.minDimension * 0.66f * stormNorm
                drawCircle(
                    color = Color(0xCCFF5722),
                    radius = safeR,
                    center = Offset(size.width * 0.5f, size.height * 0.5f),
                    style = Stroke(width = 3.2f)
                )
                drawCircle(
                    color = Color(0xAAFFEB3B),
                    radius = (safeR - 2.2f).coerceAtLeast(2f),
                    center = Offset(size.width * 0.5f, size.height * 0.5f),
                    style = Stroke(width = 1.2f)
                )
            }
            // Teammate, Leader, Boss, Flag & Dominator blips
            for (blip in hud.minimapBlips) {
                if (blip.isSquare) {
                    val s = 8f
                    drawRect(
                        color = Color(blip.colorInt),
                        topLeft = Offset(blip.normX * size.width - s / 2f, blip.normY * size.height - s / 2f),
                        size = Size(s, s)
                    )
                } else {
                    drawCircle(
                        color = Color(blip.colorInt),
                        radius = if (blip.isLeader) 4.4f else 2.8f,
                        center = Offset(blip.normX * size.width, blip.normY * size.height)
                    )
                }
            }
            // Player directional triangle arrow (authentic diep.io!)
            val px = hud.playerNormX * size.width
            val py = hud.playerNormY * size.height
            val a = hud.playerAngleRad
            val tipR = 8f
            val wingR = 5.5f
            val path = Path().apply {
                moveTo(px + cos(a) * tipR, py + sin(a) * tipR)
                lineTo(px + cos(a + 2.4f) * wingR, py + sin(a + 2.4f) * wingR)
                lineTo(px + cos(a - 2.4f) * wingR, py + sin(a - 2.4f) * wingR)
                close()
            }
            drawPath(path, color = Color(0xFF222222))
        }
    }
}

@Composable
private fun DiepBar(text: String, progress: Float, fillColor: Color, heightDp: Int) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(RoundedCornerShape(50))
            .background(Color(0xCC3B3B3B))
            .border(1.5.dp, Color(0xFF2B2B2B), RoundedCornerShape(50)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth(progress.coerceIn(0.06f, 1f))
                .fillMaxHeight()
                .background(fillColor, RoundedCornerShape(50))
        )
        Text(
            text = text,
            fontSize = if (heightDp >= 18) 10.sp else 9.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FredokaFont,
            color = Color.White,
            maxLines = 1,
            style = TextStyle(
                fontFeatureSettings = "tnum",
                shadow = Shadow(Color(0xFF222222), Offset(0f, 1f), 2f)
            )
        )
    }
}

@Composable
private fun DiepToggleChip(
    label: String,
    active: Boolean,
    activeColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        color = if (active) activeColor else Color(0xAA444444),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.5.dp, Color(0xFF2E2E2E)),
        modifier = Modifier
            .height(34.dp)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) Color(0xFF222222) else Color.White,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FredokaFont,
                color = if (active) Color(0xFF222222) else Color.White
            )
        }
    }
}

@Composable
private fun DiepJoystick(
    radiusDp: Int,
    knobColor: Color,
    ringColor: Color,
    testTag: String,
    label: String = "",
    repositionMode: Boolean = false,
    offsetX: Float = 0f,
    offsetY: Float = 0f,
    onOffsetChange: (Float, Float) -> Unit = { _, _ -> },
    onInput: (Boolean, Float, Float) -> Unit
) {
    val maxRadiusPx = with(LocalDensity.current) { (radiusDp * 0.72f).dp.toPx() }
    var knobX by remember { mutableStateOf(0f) }
    var knobY by remember { mutableStateOf(0f) }
    var isActive by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            .size((radiusDp * 2).dp)
            .clip(CircleShape)
            .background(if (repositionMode) Color(0x6600E5FF) else if (isActive) Color(0x55222222) else Color(0x33444444))
            .border(
                if (repositionMode || isActive) 3.dp else 2.5.dp,
                if (repositionMode) Color(0xFF00E5FF) else if (isActive) knobColor.copy(alpha = 0.9f) else ringColor,
                CircleShape
            )
            .pointerInput(repositionMode, offsetX, offsetY, maxRadiusPx) {
                awaitPointerEventScope {
                    while (true) {
                        val down = awaitPointerEvent().changes.firstOrNull { it.pressed } ?: continue
                        val pointerId = down.id
                        if (repositionMode) {
                            var startPos = down.position
                            var curOx = offsetX
                            var curOy = offsetY
                            isActive = true
                            down.consume()
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull { it.id == pointerId } ?: break
                                if (!ch.pressed) { ch.consume(); break }
                                val delta = ch.position - startPos
                                curOx += delta.x
                                curOy += delta.y
                                startPos = ch.position
                                onOffsetChange(curOx, curOy)
                                ch.consume()
                            }
                            isActive = false
                        } else {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            isActive = true
                            fun update(pos: Offset) {
                                var nx = pos.x - center.x
                                var ny = pos.y - center.y
                                val dist = sqrt(nx * nx + ny * ny)
                                if (dist > maxRadiusPx) {
                                    nx = (nx / dist) * maxRadiusPx
                                    ny = (ny / dist) * maxRadiusPx
                                }
                                knobX = nx
                                knobY = ny
                                onInput(true, nx / maxRadiusPx, ny / maxRadiusPx)
                            }
                            update(down.position)
                            down.consume()
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull { it.id == pointerId } ?: break
                                if (!ch.pressed) { ch.consume(); break }
                                update(ch.position)
                                ch.consume()
                            }
                            isActive = false
                            knobX = 0f; knobY = 0f
                            onInput(false, 0f, 0f)
                        }
                    }
                }
            }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        if (label.isNotEmpty() && !isActive) {
            Text(
                text = label,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FredokaFont,
                color = Color.White.copy(alpha = 0.6f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 7.dp)
            )
        }
        Box(
            modifier = Modifier
                .offset { IntOffset(knobX.roundToInt(), knobY.roundToInt()) }
                .size((radiusDp * 0.88f).dp)
                .clip(CircleShape)
                .background(knobColor)
                .border(if (isActive) 3.dp else 2.5.dp, Color(0xFF444444), CircleShape)
        )
    }
}

@Composable
private fun DeathOverlay(
    report: DeathReport,
    bestScore: Int,
    isSandbox: Boolean,
    adState: RespawnAdState,
    onRespawnPenalty: () -> Unit,
    onRespawnPaidKeepLevel: () -> Unit,
    onWatchAdKeepLevel: () -> Unit,
    onTitle: () -> Unit,
    onShareChallenge: (Int, Int) -> Unit
) {
    val showKeepLevelOptions = !report.victory && !isSandbox && report.level > 0
    val penaltyLevel = computePenaltyRespawnLevel(report.level)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99000000)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color(0xF5EFEFEF),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(3.dp, if (report.victory) Color(0xFFFFD54F) else Color(0xFF555555)),
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth(0.94f)
                .padding(8.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        if (report.victory) {
                            Text("VICTORY!", fontFamily = TitanOneFont, fontSize = 22.sp, color = Color(0xFFE09F00))
                        } else {
                            Text("You were killed by:", fontFamily = FredokaFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color(0xFF555555))
                            Text(report.killer, fontFamily = TitanOneFont, fontSize = 19.sp, color = Color(0xFFF14E54))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        DeathStat("Score", "%,d".format(report.score))
                        DeathStat("Level", "${report.level}")
                        DeathStat("Kills", "${report.kills}")
                        DeathStat("Best", "%,d".format(bestScore))
                    }
                }
                if (report.replayFrames.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    KillCamCanvas(
                        frames = report.replayFrames,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (showKeepLevelOptions) 76.dp else 104.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(2.dp, Color(0xFF333333), RoundedCornerShape(8.dp))
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (report.scrapEarned > 0) {
                        Surface(color = Color(0xFF1E3A2F), shape = RoundedCornerShape(50)) {
                            Text(
                                text = "+${report.scrapEarned} SCRAP",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = Color(0xFF43FF91),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (report.trophiesEarned > 0) {
                        Surface(color = Color(0xFF3D3214), shape = RoundedCornerShape(50)) {
                            Text(
                                text = "+${report.trophiesEarned} TROPHIES",
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = Color(0xFFFFD54F),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Surface(color = Color(0xFFDDDDDD), shape = RoundedCornerShape(50)) {
                        Text(
                            text = "SEED #${report.matchSeed}",
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = Color(0xFF333333),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                        )
                    }
                }

                if (showKeepLevelOptions) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onRespawnPaidKeepLevel,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFB300)),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(2.dp, Color(0xFFC68400)),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("respawn_paid_button")
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "$RESPAWN_KEEP_LEVEL_PRICE KEEP LV ${report.level}",
                                    fontFamily = TitanOneFont,
                                    fontSize = 11.5.sp,
                                    color = Color(0xFF1A1A1A)
                                )
                                Text(
                                    text = "Instant • Same Level",
                                    fontFamily = FredokaFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 8.5.sp,
                                    color = Color(0xFF332600)
                                )
                            }
                        }
                        Button(
                            onClick = onWatchAdKeepLevel,
                            enabled = !adState.isPlayingAd,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (adState.unlockedKeepLevel) Color(0xFF43FF91) else Color(0xFF0097A7)
                            ),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(
                                2.dp,
                                if (adState.unlockedKeepLevel) Color(0xFF1FA858) else Color(0xFF006978)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("respawn_ad_button")
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (adState.unlockedKeepLevel) {
                                        "RESPAWN LV ${report.level}"
                                    } else {
                                        "WATCH AD (${adState.adsWatched}/${adState.adsRequired})"
                                    },
                                    fontFamily = TitanOneFont,
                                    fontSize = 11.sp,
                                    color = if (adState.unlockedKeepLevel) Color(0xFF112018) else Color.White
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    repeat(adState.adsRequired) { idx ->
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (idx < adState.adsWatched) {
                                                        if (adState.unlockedKeepLevel) Color(0xFF112018) else Color(0xFFFFE869)
                                                    } else {
                                                        Color(0x66FFFFFF)
                                                    }
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "Test Checkout & Ad Preview • Connect Play Billing & AdMob for live mode",
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.Medium,
                        fontSize = 8.5.sp,
                        color = Color(0xFF666666)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onRespawnPenalty,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00B2E1)),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(2.5.dp, Color(0xFF0085A8)),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("respawn_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = when {
                                    report.victory || isSandbox -> "PLAY AGAIN"
                                    report.level > 0 -> "RESPAWN LV $penaltyLevel"
                                    else -> "RESPAWN LV 0"
                                },
                                fontFamily = TitanOneFont,
                                fontSize = 12.5.sp,
                                color = Color.White
                            )
                            if (showKeepLevelOptions) {
                                Text(
                                    text = if (report.level >= RESPAWN_HIGH_LEVEL_FLOOR) {
                                        "Free (${report.level}→$RESPAWN_HIGH_LEVEL_FLOOR)"
                                    } else {
                                        "Free (${report.level}−$RESPAWN_LEVEL_PENALTY=$penaltyLevel)"
                                    },
                                    fontFamily = FredokaFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 8.5.sp,
                                    color = Color(0xFFE0F7FA)
                                )
                            }
                        }
                    }
                    Button(
                        onClick = onTitle,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF666666)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(48.dp).testTag("death_title_button")
                    ) {
                        Text("LOBBY", fontFamily = FredokaFont, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = Color.White)
                    }
                    IconButton(
                        onClick = { onShareChallenge(report.score, report.matchSeed) },
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFFF9F1C))
                            .testTag("share_challenge_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "Share challenge", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun DeathStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontFamily = TitanOneFont, fontSize = 18.sp, color = Color(0xFF222222))
        Text(label, fontFamily = FredokaFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color(0xFF666666))
    }
}

@Composable
private fun ActiveSkillButton(
    skill: ActiveSkill,
    gadget: GarageGadget,
    cooldownFrac: Float,
    ready: Boolean,
    onClick: () -> Unit
) {
    val isMine = gadget == GarageGadget.MINE_POD
    val accent = if (isMine) Color(gadget.colorInt) else Color(skill.colorInt)
    val activeLabel = if (isMine) "MINE" else skill.label
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(if (ready) accent.copy(alpha = 0.92f) else Color(0xBB3A3A3A))
            .border(
                width = if (ready) 3.dp else 2.dp,
                color = if (ready) Color.White else Color(0xFF666666),
                shape = CircleShape
            )
            .clickable(enabled = ready, onClick = onClick)
            .testTag("active_skill_button"),
        contentAlignment = Alignment.Center
    ) {
        if (!ready && cooldownFrac > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(1f - cooldownFrac.coerceIn(0f, 1f))
                    .background(accent.copy(alpha = 0.38f))
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = if (skill == ActiveSkill.SHIELD && !isMine) Icons.Filled.Shield else Icons.Filled.Bolt,
                contentDescription = activeLabel,
                tint = if (ready) Color(0xFF1A1A1A) else Color.White.copy(alpha = 0.7f),
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = if (ready) activeLabel else "${(cooldownFrac * skill.cooldownSec).roundToInt()}s",
                fontFamily = FredokaFont,
                fontWeight = FontWeight.Bold,
                fontSize = 8.5.sp,
                color = if (ready) Color(0xFF1A1A1A) else Color.White
            )
        }
    }
}

private fun formatScoreShort(score: Int): String = when {
    score >= 1000 -> "%.1fk".format(score / 1000f)
    else -> score.toString()
}
