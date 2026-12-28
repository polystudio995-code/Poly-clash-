package com.example.game.diepio

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.audio.SoundEngine
import com.example.game.multiplayer.MultiplayerRoom
import com.example.game.multiplayer.RoomPlayer
import com.example.game.security.AppSecurityGuard
import com.example.game.session.BotArchetype
import com.example.game.session.BotBehavior
import com.example.game.session.NetworkReachability
import com.example.game.session.OfflineSandboxConfig
import com.example.game.session.SessionContext
import com.example.game.session.SessionHudStatus
import com.example.game.session.SessionSnapshot
import com.example.game.session.SessionStateMachine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import android.os.Handler
import android.os.Looper
import java.util.Calendar
import java.util.concurrent.atomic.AtomicReference
import kotlin.random.Random

data class DeathReport(
    val score: Int,
    val level: Int,
    val kills: Int,
    val killer: String,
    val survivalSeconds: Int,
    val scrapEarned: Int = 0,
    val trophiesEarned: Int = 0,
    val victory: Boolean = false,
    val matchSeed: Int = 1024,
    val replayFrames: List<ReplayFrame> = emptyList()
)

class DiepViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = SafePreferencesStore(application, "diep_arena_prefs").also {
        it.migrateIfNeeded()
    }
    private val initialInputStatus = detectInputDevices(application)
    private val initialControlConfig = prefs.loadControlConfig().copy(
        inputMode = InputMode.AUTO,
        tvControlMethod = if (initialInputStatus.isTvDevice) {
            initialInputStatus.suggestedTvMethod
        } else {
            prefs.loadControlConfig().tvControlMethod
        },
        repositionTouchMode = false
    )
    private val initialMuted = prefs.getBoolean("muted", false)
    private val initialLowDataMode = prefs.getBoolean("low_data_mode", false)
    private val initialName = prefs.getString("player_name", "Player") ?: "Player"
    private val initialBest = prefs.getInt("best_score", 0)
    private val initialMode = GameMode.entries.firstOrNull {
        it.name == prefs.getString("game_mode", GameMode.TEAMS_4.name)
    } ?: GameMode.TEAMS_4
    private val initialTeam = TeamColor.entries.firstOrNull {
        it.name == prefs.getString("team_color", TeamColor.BLUE.name)
    } ?: TeamColor.BLUE
    private val todayKey: Int = Calendar.getInstance().let { it.get(Calendar.YEAR) * 1000 + it.get(Calendar.DAY_OF_YEAR) }
    private val initialDailyKills = if (prefs.getInt("daily_key", -1) == todayKey) prefs.getInt("daily_kills", 0) else 0
    private val initialStartLevel = 0
    private val initialSkill = ActiveSkill.entries.firstOrNull {
        it.name == prefs.getString("active_skill", ActiveSkill.DASH.name)
    } ?: ActiveSkill.DASH
    private val initialTheme = ArenaTheme.entries.firstOrNull {
        it.name == prefs.getString("arena_theme", ArenaTheme.CLASSIC.name)
    } ?: ArenaTheme.CLASSIC
    private val initialRole = SquadRole.entries.firstOrNull {
        it.name == prefs.getString("squad_role", SquadRole.DPS.name)
    } ?: SquadRole.DPS
    private val initialChassis = GarageChassis.entries.firstOrNull {
        it.name == prefs.getString("garage_chassis", GarageChassis.STANDARD.name)
    } ?: GarageChassis.STANDARD
    private val initialTurret = GarageTurret.entries.firstOrNull {
        it.name == prefs.getString("garage_turret", GarageTurret.CLASSIC.name)
    } ?: GarageTurret.CLASSIC
    private val initialGadget = GarageGadget.entries.firstOrNull {
        it.name == prefs.getString("garage_gadget", GarageGadget.THRUSTER.name)
    } ?: GarageGadget.THRUSTER
    private val initialClan = ClanId.entries.firstOrNull {
        it.name == prefs.getString("selected_clan", ClanId.NOVA.name)
    } ?: ClanId.NOVA
    private val initialUnlockedParts = prefs.getStringSet("garage_unlocked", emptySet())?.toSet() ?: emptySet()
    private val initialScrap = prefs.getInt("scrap_coins", 150)
    private val initialTrophies = prefs.getInt("trophies", 60)
    private val initialUnlocked = prefs.getStringSet("achievements", emptySet())?.toSet() ?: emptySet()

    private val detectedHardware = DeviceTierDetector.detect(application)
    private val initialGfxQuality = GraphicsQuality.entries.firstOrNull {
        it.name == prefs.getString("gfx_quality", GraphicsQuality.AUTO.name)
    } ?: GraphicsQuality.AUTO
    private val initialFpsTarget = FpsTarget.entries.firstOrNull {
        it.name == prefs.getString("gfx_fps", FpsTarget.MAX.name)
    } ?: FpsTarget.MAX
    private val initialClarity = RenderClarity.entries.firstOrNull {
        it.name == prefs.getString("gfx_clarity", RenderClarity.CRISP.name)
    } ?: RenderClarity.CRISP
    private val initialShowFps = prefs.getBoolean("gfx_show_fps", true)
    private val initialCountryCode = prefs.getString("selected_country", CountryDirectory.defaultCountryCode())
        ?: CountryDirectory.defaultCountryCode()
    private val initialCountry = CountryDirectory.findByCode(initialCountryCode)
    private val initialGfxConfig = GraphicsConfig(
        quality = initialGfxQuality,
        fpsTarget = initialFpsTarget,
        clarity = initialClarity,
        showFps = initialShowFps
    )
    private val initialCreatorPlatform = CreatorPlatform.fromStored(prefs.getString("creator_platform", CreatorPlatform.YOUTUBE.name))
    private val initialCreatorHandle = prefs.getString("creator_handle", "") ?: ""
    private val initialCreatorCount = prefs.getInt("creator_audience_count", 0).coerceAtLeast(0)
    private val initialCreatorVerified = prefs.getBoolean("creator_verified", false) &&
        initialCreatorHandle.isNotBlank() &&
        initialCreatorCount >= MIN_CREATOR_AUDIENCE
    private val initialCreatorProfile = CreatorProfile(
        platform = initialCreatorPlatform,
        handle = initialCreatorHandle,
        audienceCount = initialCreatorCount,
        isVerified = initialCreatorVerified,
        verifiedAtEpochMs = prefs.getLong("creator_verified_at", 0L)
    )

    val sound = SoundEngine(initialMuted = initialMuted)

    private val initialStreamPlatform = StreamPlatform.fromStored(prefs.getString("stream_platform", null))
    private val initialStreamConfig = CreatorStreamConfig(
        platform = initialStreamPlatform,
        customRtmpUrl = prefs.getString("stream_rtmp_url", null).orEmpty()
            .ifBlank { initialStreamPlatform.defaultRtmpUrl },
        streamKey = prefs.getString("stream_key", null).orEmpty(),
        aspectRatio = StreamAspectRatio.fromStored(prefs.getString("stream_aspect", null)),
        resolution = StreamResolution.fromStored(prefs.getString("stream_res", null)),
        frameRate = StreamFrameRate.fromStored(prefs.getString("stream_fps", null)),
        bitrateMbps = prefs.getInt("stream_bitrate_mbps", initialStreamPlatform.defaultBitrateMbps),
        micVolume = prefs.getFloat("stream_mic_vol", 0.85f),
        gameVolume = prefs.getFloat("stream_game_vol", 0.80f),
        micMuted = prefs.getBoolean("stream_mic_muted", false),
        noiseSuppression = prefs.getBoolean("stream_noise_suppression", true),
        selectedMicDeviceId = prefs.getInt("stream_mic_device_id", -1),
        showAspectGuide = prefs.getBoolean("stream_aspect_guide", true)
    ).clamped()

    private val _streamConfig = MutableStateFlow(initialStreamConfig)
    val streamConfig: StateFlow<CreatorStreamConfig> = _streamConfig.asStateFlow()

    private val _streamState = MutableStateFlow(
        CreatorStreamSessionState(
            hasMicPermission = CreatorAudioDeviceScanner.hasRecordAudioPermission(application)
        )
    )
    val streamState: StateFlow<CreatorStreamSessionState> = _streamState.asStateFlow()

    private val _showStreamStudio = MutableStateFlow(false)
    val showStreamStudio: StateFlow<Boolean> = _showStreamStudio.asStateFlow()

    private val micMonitor = CreatorMicMonitor(application) { rms, active, hwNs ->
        val cur = _streamState.value
        if (kotlin.math.abs(cur.micRmsNormalized - rms) > 0.015f ||
            cur.micActive != active ||
            cur.noiseSuppressorActive != hwNs
        ) {
            _streamState.value = cur.copy(
                micRmsNormalized = rms,
                micActive = active,
                noiseSuppressorActive = hwNs
            )
        }
    }

    private val _creatorProfile = MutableStateFlow(initialCreatorProfile)
    val creatorProfile: StateFlow<CreatorProfile> = _creatorProfile.asStateFlow()

    private val _showCreatorVerifyPrompt = MutableStateFlow(false)
    val showCreatorVerifyPrompt: StateFlow<Boolean> = _showCreatorVerifyPrompt.asStateFlow()

    private val _creatorRewards = MutableStateFlow(
        CreatorRewardsStorage.decode(prefs.getString(CreatorRewardsStorage.PREFS_KEY, null))
    )
    val creatorRewards: StateFlow<CreatorRewardsState> = _creatorRewards.asStateFlow()

    private val _showCreatorRewards = MutableStateFlow(false)
    val showCreatorRewards: StateFlow<Boolean> = _showCreatorRewards.asStateFlow()

    private val _upgradeTreeToggleSignal = MutableStateFlow(0)
    val upgradeTreeToggleSignal: StateFlow<Int> = _upgradeTreeToggleSignal.asStateFlow()

    private val _phase = MutableStateFlow(DiepPhase.TITLE)
    val phase: StateFlow<DiepPhase> = _phase.asStateFlow()

    private val _gameMode = MutableStateFlow(initialMode)
    val gameMode: StateFlow<GameMode> = _gameMode.asStateFlow()

    private val _preferredTeam = MutableStateFlow(initialTeam)
    val preferredTeam: StateFlow<TeamColor> = _preferredTeam.asStateFlow()

    private val _startLevel = MutableStateFlow(initialStartLevel)
    val startLevel: StateFlow<Int> = _startLevel.asStateFlow()

    private val _activeSkill = MutableStateFlow(initialSkill)
    val activeSkill: StateFlow<ActiveSkill> = _activeSkill.asStateFlow()

    private val _arenaTheme = MutableStateFlow(initialTheme)
    val arenaTheme: StateFlow<ArenaTheme> = _arenaTheme.asStateFlow()

    private val _squadRole = MutableStateFlow(initialRole)
    val squadRole: StateFlow<SquadRole> = _squadRole.asStateFlow()

    private val _scrap = MutableStateFlow(initialScrap)
    val scrap: StateFlow<Int> = _scrap.asStateFlow()

    private val _trophies = MutableStateFlow(initialTrophies)
    val trophies: StateFlow<Int> = _trophies.asStateFlow()

    private val _equippedChassis = MutableStateFlow(initialChassis)
    val equippedChassis: StateFlow<GarageChassis> = _equippedChassis.asStateFlow()

    private val _equippedTurret = MutableStateFlow(initialTurret)
    val equippedTurret: StateFlow<GarageTurret> = _equippedTurret.asStateFlow()

    private val _equippedGadget = MutableStateFlow(initialGadget)
    val equippedGadget: StateFlow<GarageGadget> = _equippedGadget.asStateFlow()

    private val _unlockedParts = MutableStateFlow(initialUnlockedParts)
    val unlockedParts: StateFlow<Set<String>> = _unlockedParts.asStateFlow()

    private val _selectedClan = MutableStateFlow(initialClan)
    val selectedClan: StateFlow<ClanId> = _selectedClan.asStateFlow()

    private val _clanPoints = MutableStateFlow(
        ClanId.entries.associateWith { clan ->
            prefs.getInt("clan_pts_${clan.name}", when (clan) {
                ClanId.NOVA -> 1240
                ClanId.IRON -> 1180
                ClanId.APEX -> 1090
                ClanId.VOID -> 980
            })
        }
    )
    val clanPoints: StateFlow<Map<ClanId, Int>> = _clanPoints.asStateFlow()

    private val _dailyKills = MutableStateFlow(initialDailyKills)
    val dailyKills: StateFlow<Int> = _dailyKills.asStateFlow()

    private val _unlockedAchievements = MutableStateFlow(initialUnlocked)
    val unlockedAchievements: StateFlow<Set<String>> = _unlockedAchievements.asStateFlow()

    private val _hud = MutableStateFlow(
        DiepHudSnapshot(
            playerName = initialName,
            gameMode = initialMode,
            bestScore = initialBest,
            activeSkill = initialSkill,
            activeGadget = initialGadget,
            squadRole = initialRole
        )
    )
    val hud: StateFlow<DiepHudSnapshot> = _hud.asStateFlow()

    private val _playerName = MutableStateFlow(initialName)
    val playerName: StateFlow<String> = _playerName.asStateFlow()

    private val _soundMuted = MutableStateFlow(initialMuted)
    val soundMuted: StateFlow<Boolean> = _soundMuted.asStateFlow()

    private val _lowDataMode = MutableStateFlow(initialLowDataMode)
    val lowDataMode: StateFlow<Boolean> = _lowDataMode.asStateFlow()

    private val _deathReport = MutableStateFlow<DeathReport?>(null)
    val deathReport: StateFlow<DeathReport?> = _deathReport.asStateFlow()

    private val _hardwareInfo = MutableStateFlow(detectedHardware)
    val hardwareInfo: StateFlow<DeviceHardwareInfo> = _hardwareInfo.asStateFlow()

    private val _graphicsConfig = MutableStateFlow(initialGfxConfig)
    val graphicsConfig: StateFlow<GraphicsConfig> = _graphicsConfig.asStateFlow()

    private val _selectedCountry = MutableStateFlow(initialCountry)
    val selectedCountry: StateFlow<CountryInfo> = _selectedCountry.asStateFlow()

    private val initialPassPlan = LevelPassPlan.findByPersistedName(
        prefs.getString("active_pass_plan", null)
    )
    private val initialPassExpires = prefs.getLong("active_pass_expires_at", 0L)
    private val initialPassValid = AppSecurityGuard.isPassExpiryWithinBounds(initialPassExpires)
    private val initialPassState = ActiveLevelPassState(
        activePlan = if (initialPassValid) initialPassPlan else null,
        expiresAtMillis = if (initialPassValid) initialPassExpires else 0L
    )

    private val _activeLevelPass = MutableStateFlow(initialPassState)
    val activeLevelPass: StateFlow<ActiveLevelPassState> = _activeLevelPass.asStateFlow()

    private val _purchaseBackupVersion = MutableStateFlow(0)
    val purchaseBackupVersion: StateFlow<Int> = _purchaseBackupVersion.asStateFlow()

    private fun markPurchaseBackupDirty() {
        saveEncryptedLocalBackup()
        _purchaseBackupVersion.value = _purchaseBackupVersion.value + 1
    }

    private val _respawnAdState = MutableStateFlow(RespawnAdState())
    val respawnAdState: StateFlow<RespawnAdState> = _respawnAdState.asStateFlow()

    private val initialActivePetState = loadPersistedPetState()
    private val _activePet = MutableStateFlow(initialActivePetState)
    val activePet: StateFlow<ActivePetState> = _activePet.asStateFlow()

    private val initialWorldCoins = prefs.getInt("world_match_coins", 0).coerceAtLeast(0)
    private val _worldCoins = MutableStateFlow(initialWorldCoins)
    val worldCoins: StateFlow<Int> = _worldCoins.asStateFlow()

    private val initialSeasonalState = loadInitialSeasonalState()
    private val _seasonalState = MutableStateFlow(initialSeasonalState)
    val seasonalState: StateFlow<SeasonalState> = _seasonalState.asStateFlow()

    private val initialFriendPartyState = loadInitialFriendPartyState()
    private val _friendParty = MutableStateFlow(initialFriendPartyState)
    val friendParty: StateFlow<FriendPartyState> = _friendParty.asStateFlow()

    private val _petAdState = MutableStateFlow(
        PetAdWatchState(
            countsByPet = PetTankType.entries.associate { pet ->
                pet.id to prefs.getInt("pet_ad_${pet.id}", 0).coerceIn(0, PET_ADS_REQUIRED - 1)
            }
        )
    )
    val petAdState: StateFlow<PetAdWatchState> = _petAdState.asStateFlow()

    private val initialSandboxConfig = OfflineSandboxConfig(
        botCount = prefs.getInt("sb_bot_count", 8),
        botDifficulty = BotArchetype.entries.firstOrNull {
            it.name == prefs.getString("sb_bot_diff", BotArchetype.NORMAL.name)
        } ?: BotArchetype.NORMAL,
        botBehavior = BotBehavior.entries.firstOrNull {
            it.name == prefs.getString("sb_bot_behavior", BotBehavior.AGGRESSIVE.name)
        } ?: BotBehavior.AGGRESSIVE,
        unlimitedHealth = prefs.getBoolean("sb_unlimited_hp", true),
        speedMultiplier = prefs.getInt("sb_speed_pct", 100) / 100f,
        bulletPowerMultiplier = prefs.getInt("sb_bullet_pct", 100) / 100f
    ).clamped()
    private val _sandboxConfig = MutableStateFlow(initialSandboxConfig)
    val sandboxConfig: StateFlow<OfflineSandboxConfig> = _sandboxConfig.asStateFlow()

    private val _controlConfig = MutableStateFlow(initialControlConfig)
    val controlConfig: StateFlow<ControlConfig> = _controlConfig.asStateFlow()

    private val _inputStatus = MutableStateFlow(initialInputStatus)
    val inputStatus: StateFlow<ConnectedInputStatus> = _inputStatus.asStateFlow()

    private val _migrationMessage = MutableStateFlow(prefs.lastMigrationMessage)
    val migrationMessage: StateFlow<String?> = _migrationMessage.asStateFlow()

    val isUsingMemoryFallback: Boolean get() = prefs.usingMemoryFallback

    @Volatile
    var isRebindingControl: Boolean = false

    private var adTimerJob: Job? = null
    private var petAdTimerJob: Job? = null

    private val _pendingSeed = MutableStateFlow<Int?>(null)

    private val mainHandler = Handler(Looper.getMainLooper())
    private val pendingHud = AtomicReference<DiepHudSnapshot?>(null)
    private val flushHudRunnable = Runnable {
        pendingHud.getAndSet(null)?.let { _hud.value = it }
    }

    val engine: DiepEngine = DiepEngine(
        sound = sound,
        initialCountryCode = initialCountry.code,
        initialGameMode = initialMode,
        deferInitialWorld = true,
        onHudUpdate = { snapshot ->
            val wasNull = pendingHud.getAndSet(snapshot) == null
            if (wasNull) mainHandler.post(flushHudRunnable)
        },
        onPlayerDied = { score, level, kills, killer, secs ->
            val isSandbox = _gameMode.value == GameMode.SANDBOX
            val isSeasonal = engineRef?.isSeasonalMatch == true
            engineRef?.flushPendingScoreCallbacks()
            val victory = _engineVictoryFlag()
            val scrapGain = if (isSandbox) 0 else (score / 65 + kills * 12 + if (victory) 80 else 15).coerceIn(10, 400)
            val trophyGain = if (isSandbox) 0 else (kills * 4 + (score / 250) + if (victory) 32 else 4).coerceIn(2, 60)
            if (!isSandbox) {
                if (score > prefs.getInt("best_score", 0)) {
                    prefs.edit().putInt("best_score", score).apply()
                }
                if (isSeasonal) {
                    recordSeasonalBestScore(score, _gameMode.value)
                }
                if (kills > 0) {
                    val updatedDaily = _dailyKills.value + kills
                    _dailyKills.value = updatedDaily
                    prefs.edit().putInt("daily_key", todayKey).putInt("daily_kills", updatedDaily).apply()
                }
                val newScrap = _scrap.value + scrapGain
                val newTrophies = _trophies.value + trophyGain
                _scrap.value = newScrap
                _trophies.value = newTrophies
                val clan = _selectedClan.value
                val newClanPts = (_clanPoints.value[clan] ?: 0) + trophyGain * 3
                _clanPoints.value = _clanPoints.value + (clan to newClanPts)
                prefs.edit()
                    .putInt("scrap_coins", newScrap)
                    .putInt("trophies", newTrophies)
                    .putInt("clan_pts_${clan.name}", newClanPts)
                    .apply()
            }
            val token = System.currentTimeMillis()
            adTimerJob?.cancel()
            _respawnAdState.value = RespawnAdState(deathToken = token, adsWatched = 0)
            _deathReport.value = DeathReport(
                score = score,
                level = level,
                kills = kills,
                killer = killer,
                survivalSeconds = secs,
                scrapEarned = scrapGain,
                trophiesEarned = trophyGain,
                victory = victory,
                matchSeed = engineRef?.matchSeed ?: 1024,
                replayFrames = engineRef?.getReplayFrames() ?: emptyList()
            )
            _phase.value = DiepPhase.DEAD
        },
        onAchievement = { ach ->
            val current = _unlockedAchievements.value
            if (ach.name !in current) {
                val updated = current + ach.name
                _unlockedAchievements.value = updated
                prefs.edit().putStringSet("achievements", updated).apply()
            }
        }
    ).also {
        engineRef = it
        it.bestScore = initialBest
        it.playerName = initialName
        it.preferredTeam = initialTeam
        it.setSkill(initialSkill)
        it.setTheme(initialTheme)
        it.setSquadRole(initialRole)
        it.setDeviceSuggestedQuality(detectedHardware.suggestedQuality)
        it.setGraphicsConfig(initialGfxConfig)
        it.autoFire = initialControlConfig.autoFireEnabled
        it.lowDataEnabled = initialLowDataMode
        it.lowNetworkMode = initialLowDataMode
        it.setActivePets(initialActivePetState.equippedPets())
        it.setCreatorVerification(
            verified = initialCreatorProfile.isEligible,
            followerCount = initialCreatorProfile.audienceCount,
            platformLabel = initialCreatorProfile.platform.label
        )
        it.worldCoins = initialWorldCoins
        it.onWorldCoinsChanged = { updatedCoins ->
            val safeCoins = updatedCoins.coerceAtLeast(0)
            prefs.edit().putInt("world_match_coins", safeCoins).apply()
            mainHandler.post { _worldCoins.value = safeCoins }
        }
        it.onRegularScoreEarned = { delta ->
            if (delta > 0) {
                mainHandler.post { addRegularMatchScore(delta) }
            }
        }
        it.onSeasonalScoreUpdated = { score, mode ->
            mainHandler.post { recordSeasonalBestScore(score, mode) }
        }
        it.applySandboxConfig(initialSandboxConfig, resyncBots = false)
        it.restoreBossSchedule(
            BossScheduleState(
                nextSpawnEpochMs = prefs.getLong("boss_next_spawn_epoch_ms", 0L),
                activeUntilEpochMs = prefs.getLong("boss_active_until_epoch_ms", 0L),
                variantIndex = prefs.getInt("boss_variant_index", 0)
            )
        )
        it.onBossStateChanged = { state ->
            prefs.edit()
                .putLong("boss_next_spawn_epoch_ms", state.nextSpawnEpochMs)
                .putLong("boss_active_until_epoch_ms", state.activeUntilEpochMs)
                .putInt("boss_variant_index", state.variantIndex)
                .apply()
        }
    }

    init {
        sound.masterVolume = initialStreamConfig.gameVolume
        micMonitor.updateSettings(
            volume = initialStreamConfig.micVolume,
            muted = initialStreamConfig.micMuted,
            noiseSuppressionEnabled = initialStreamConfig.noiseSuppression,
            deviceId = initialStreamConfig.selectedMicDeviceId
        )
        // Build lightweight ambient title world once off the main thread for instant launch.
        viewModelScope.launch(Dispatchers.Default) {
            engine.buildInitialTitleWorld()
        }
        // Defer non-critical file/audio device enumeration off the cold-start frame.
        viewModelScope.launch(Dispatchers.IO) {
            val clipCount = CreatorClipSaver.countSavedClips(application)
            val mics = CreatorAudioDeviceScanner.scanInputDevices(application)
            mainHandler.post {
                val cur = _streamState.value
                _streamState.value = cur.copy(savedClipsCount = clipCount, availableMics = mics)
            }
        }
        // Decoupled HUD publisher: keeps Compose HUD updates completely outside Canvas.onDraw()
        viewModelScope.launch {
            while (true) {
                val intervalMs = if (_phase.value == DiepPhase.PLAYING) 85L else 250L
                val snap = engine.pollHudSnapshot()
                if (snap != _hud.value) {
                    _hud.value = snap
                }
                delay(intervalMs)
            }
        }
        // Strict expiration watcher: locks pets immediately when their 6-hour timer expires.
        viewModelScope.launch {
            while (true) {
                if (_activePet.value.ownedPets.isNotEmpty()) {
                    syncActivePetExpiry()
                }
                val st = _streamState.value
                if (st.isLive && !st.isPaused) {
                    _streamState.value = st.copy(elapsedSec = st.elapsedSec + 1)
                }
                delay(1000L)
            }
        }
    }

    @Volatile
    private var serverPushCallback: (() -> Unit)? = null

    private val sessionContext: SessionContext = object : SessionContext {
        override fun captureSnapshot(): SessionSnapshot? = engine.captureSessionSnapshot()

        override fun enterOnlineSimulation(roomCode: String, snapshot: SessionSnapshot?) {
            engine.enterOnlineSimulationFromSnapshot(roomCode, snapshot)
        }

        override fun enterOfflineSandboxSimulation(
            snapshot: SessionSnapshot?,
            fallbackFromRoomCode: String
        ) {
            engine.enterOfflineSandboxFromSnapshot(snapshot, fallbackFromRoomCode)
        }

        override fun syncRemoteWorld(remotePlayers: List<RoomPlayer>, localUid: String) {
            engine.applyRemotePlayers(remotePlayers, localUid)
        }

        override fun pushLocalStateToServer() {
            serverPushCallback?.invoke()
        }

        override fun showSessionBanner(message: String) {
            engine.showTransientBanner(message)
        }
    }

    val sessionStateMachine = SessionStateMachine(sessionContext).also {
        it.setLowDataMode(initialLowDataMode)
    }
    val sessionStatus: StateFlow<SessionHudStatus> = sessionStateMachine.status

    fun setServerPushCallback(callback: (() -> Unit)?) {
        serverPushCallback = callback
    }

    fun toggleLowDataMode() {
        sound.playSelect()
        val next = !_lowDataMode.value
        _lowDataMode.value = next
        prefs.edit().putBoolean("low_data_mode", next).apply()
        sessionStateMachine.setLowDataMode(next)
        engine.lowDataEnabled = next
        engine.lowNetworkMode = sessionStateMachine.isLowNetworkEffective
        if (_phase.value == DiepPhase.PLAYING) {
            engine.showTransientBanner(
                if (next) "LOW-DATA MODE ON • SMOOTH SYNC"
                else "LOW-DATA MODE OFF • STANDARD SYNC"
            )
        }
    }

    fun onNetworkReachabilityChanged(reachability: NetworkReachability) {
        sessionStateMachine.handleNetworkChange(reachability)
        engine.lowDataEnabled = _lowDataMode.value
        engine.lowNetworkMode = sessionStateMachine.isLowNetworkEffective
        if (_phase.value == DiepPhase.PLAYING && _gameMode.value != GameMode.SANDBOX) {
            if (!reachability.isOnline && !engine.isOfflineFallbackSession) {
                engine.enterOfflineSandboxFromSnapshot(
                    snapshot = engine.captureSessionSnapshot(),
                    fallbackFromRoomCode = "OFFLINE"
                )
                engine.showTransientBanner("DISCONNECTED • OFFLINE SANDBOX ACTIVE")
            } else if (reachability.isOnline && engine.isOfflineFallbackSession && engine.fallbackRoomCode == "OFFLINE") {
                engine.clearMultiplayerFlag()
                engine.showTransientBanner(
                    if (reachability.isLowNetwork) "LOW NETWORK • CONNECTED"
                    else "BACK ONLINE"
                )
            } else if (reachability.isLowNetwork && !engine.isOfflineFallbackSession) {
                engine.showTransientBanner("LOW NETWORK • SMOOTH LOCAL MODE ACTIVE")
            }
        }
    }

    val countryBotPool: CountryBotPool
        get() = engine.countryBotPool

    private fun _engineVictoryFlag(): Boolean = engineRef?.lastMatchVictory == true

    companion object {
        private var engineRef: DiepEngine? = null
    }

    fun selectMode(mode: GameMode) {
        sound.playSelect()
        _gameMode.value = mode
        prefs.edit().putString("game_mode", mode.name).apply()
        val active = mode.activeTeams()
        if (active.isNotEmpty() && _preferredTeam.value !in active) {
            _preferredTeam.value = active.first()
            prefs.edit().putString("team_color", active.first().name).apply()
        }
        engine.setModePreview(mode)
    }

    fun selectTeam(team: TeamColor) {
        // Manual team selection is strictly disabled outside Sandbox for fair auto-balancing.
        if (_gameMode.value != GameMode.SANDBOX) return
        sound.playSelect()
        _preferredTeam.value = team
        prefs.edit().putString("team_color", team.name).apply()
    }

    fun selectStartLevel(level: Int) {
        sound.playSelect()
        val safe = if (_gameMode.value == GameMode.SANDBOX) 45 else activeEffectiveStartLevel()
        _startLevel.value = safe
        prefs.edit().putInt("start_level", safe).apply()
    }

    fun activeEffectiveStartLevel(): Int {
        val current = _activeLevelPass.value
        val now = System.currentTimeMillis()
        if (!current.isActive(now)) {
            if (current.activePlan != null) {
                _activeLevelPass.value = ActiveLevelPassState()
                prefs.edit().remove("active_pass_plan").remove("active_pass_expires_at").apply()
            }
            return 0
        }
        return current.effectiveStartLevel(now)
    }

    fun purchaseLevelPass(plan: LevelPassPlan) {
        sound.playEvolve()
        val now = System.currentTimeMillis()
        val maxAllowed = now + MAX_PASS_STACK_DURATION_MS

        // 1. Activate or extend Level Pass if plan grants a starting level (P1–P9, C1–C9)
        if (plan.targetLevel > 0) {
            val cur = _activeLevelPass.value
            val curActivePlan = cur.activePlan
            val keepHigherPlan = cur.isActive(now) && curActivePlan != null && curActivePlan.targetLevel > plan.targetLevel
            val resolvedPlan = if (keepHigherPlan) curActivePlan!! else plan
            val baseTime = if (cur.isActive(now) && curActivePlan != null && curActivePlan.targetLevel >= plan.targetLevel) {
                cur.expiresAtMillis
            } else {
                now
            }
            val newExpires = (baseTime + plan.durationMillis).coerceAtMost(maxAllowed)
            _activeLevelPass.value = ActiveLevelPassState(activePlan = resolvedPlan, expiresAtMillis = newExpires)
            _startLevel.value = resolvedPlan.targetLevel
            prefs.edit()
                .putString("active_pass_plan", resolvedPlan.name)
                .putLong("active_pass_expires_at", newExpires)
                .putInt("start_level", resolvedPlan.targetLevel)
                .apply()
        }

        // 2. Unlock All 10 Pets if plan includes pets (P10–P12, C1–C9)
        if (plan.includesAllPets) {
            val curPet = _activePet.value
            val validOwned = curPet.activeOwnedMap(now).toMutableMap()
            for (pet in PetTankType.entries) {
                val existing = validOwned[pet.id]
                val basePetTime = if (existing != null && existing.isActive(now)) existing.expiresAtMillis else now
                val newPetExpires = (basePetTime + plan.durationMillis).coerceAtMost(maxAllowed)
                validOwned[pet.id] = OwnedPetEntry(
                    pet = pet,
                    expiresAtMillis = newPetExpires,
                    activationSource = "${plan.code} ${plan.priceLabel}"
                )
            }
            val equipped = curPet.equippedPetIds
                .distinct()
                .filter { validOwned.containsKey(it) }
                .toMutableList()
            if (equipped.size < MAX_EQUIPPED_PETS) {
                for (pet in PetTankType.entries) {
                    if (equipped.size >= MAX_EQUIPPED_PETS) break
                    if (pet.id !in equipped) equipped.add(pet.id)
                }
            }
            val nextPet = ActivePetState(
                ownedPets = validOwned,
                equippedPetIds = equipped.take(MAX_EQUIPPED_PETS)
            )
            _activePet.value = nextPet
            engine.setActivePets(nextPet.equippedPets(now))
            persistPetState(nextPet)
        }
        markPurchaseBackupDirty()
    }

    /**
     * Disabled as a safety guarantee: purchased passes and combos are strictly protected
     * from client-side clearing or accidental deletion.
     */
    fun clearLevelPassForTest() {
        sound.playSelect()
    }

    private fun loadPersistedPetState(now: Long = System.currentTimeMillis()): ActivePetState {
        val maxAllowed = now + MAX_PASS_STACK_DURATION_MS + 10L * 60_000L
        val owned = LinkedHashMap<String, OwnedPetEntry>()

        // Load per-pet expiry entries (all purchased/unlocked pets stay ON until expiry)
        for (pet in PetTankType.entries) {
            val exp = prefs.getLong("pet_expires_${pet.id}", 0L)
            if (exp > now && exp <= maxAllowed) {
                val src = prefs.getString("pet_source_${pet.id}", "ACTIVE") ?: "ACTIVE"
                owned[pet.id] = OwnedPetEntry(pet = pet, expiresAtMillis = exp, activationSource = src)
            }
        }

        // Migrate legacy single-pet preference if present and valid
        val legacyPet = PetTankType.findById(prefs.getString("active_pet_id", null))
        val legacyExp = prefs.getLong("active_pet_expires_at", 0L)
        if (legacyPet != null && legacyExp > now && legacyExp <= maxAllowed) {
            val legacySrc = prefs.getString("active_pet_source", "ACTIVE") ?: "ACTIVE"
            val existing = owned[legacyPet.id]
            if (existing == null || legacyExp > existing.expiresAtMillis) {
                owned[legacyPet.id] = OwnedPetEntry(legacyPet, legacyExp, legacySrc)
            }
        }

        val rawEquipped = prefs.getString("equipped_pet_ids", null)
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() && owned.containsKey(it) }
            ?.distinct()
            ?.take(MAX_EQUIPPED_PETS)
            ?: emptyList()

        val finalEquipped = if (rawEquipped.isNotEmpty()) {
            rawEquipped
        } else {
            // If legacy single pet existed or player owns pets without explicit equipped list yet
            val fallbackIds = mutableListOf<String>()
            if (legacyPet != null && owned.containsKey(legacyPet.id)) {
                fallbackIds.add(legacyPet.id)
            }
            for (pet in PetTankType.entries) {
                if (fallbackIds.size >= MAX_EQUIPPED_PETS) break
                if (owned.containsKey(pet.id) && pet.id !in fallbackIds) {
                    fallbackIds.add(pet.id)
                }
            }
            fallbackIds
        }

        return ActivePetState(ownedPets = owned, equippedPetIds = finalEquipped)
    }

    private fun persistPetState(state: ActivePetState) {
        val editor = prefs.edit()
        for (pet in PetTankType.entries) {
            val entry = state.ownedPets[pet.id]
            if (entry != null && entry.expiresAtMillis > System.currentTimeMillis()) {
                editor.putLong("pet_expires_${pet.id}", entry.expiresAtMillis)
                editor.putString("pet_source_${pet.id}", entry.activationSource)
            } else {
                editor.remove("pet_expires_${pet.id}")
                editor.remove("pet_source_${pet.id}")
            }
        }
        val cleanEquipped = state.equippedPets().map { it.id }
        editor.putString("equipped_pet_ids", cleanEquipped.joinToString(","))

        // Keep legacy single-pet keys synced to first equipped pet for older readers
        val firstEntry = cleanEquipped.firstOrNull()?.let { state.ownedPets[it] }
        if (firstEntry != null) {
            editor.putString("active_pet_id", firstEntry.pet.id)
            editor.putLong("active_pet_expires_at", firstEntry.expiresAtMillis)
            editor.putString("active_pet_source", firstEntry.activationSource)
        } else {
            editor.remove("active_pet_id")
            editor.remove("active_pet_expires_at")
            editor.remove("active_pet_source")
        }
        editor.apply()
    }

    fun syncActivePetExpiry(): List<PetTankType> {
        val cur = _activePet.value
        val now = System.currentTimeMillis()
        val validOwned = cur.activeOwnedMap(now)
        val validEquipped = cur.equippedPetIds
            .distinct()
            .filter { validOwned.containsKey(it) }
            .take(MAX_EQUIPPED_PETS)
        val changed = validOwned.size != cur.ownedPets.size || validEquipped != cur.equippedPetIds
        val updated = if (changed) {
            ActivePetState(ownedPets = validOwned, equippedPetIds = validEquipped).also {
                _activePet.value = it
                persistPetState(it)
            }
        } else {
            cur
        }
        val equippedList = updated.equippedPets(now)
        engine.setActivePets(equippedList)
        return equippedList
    }

    fun buyPetTank(pet: PetTankType) {
        sound.playEvolve()
        val now = System.currentTimeMillis()
        val cur = _activePet.value
        val validOwned = cur.activeOwnedMap(now).toMutableMap()
        val existing = validOwned[pet.id]
        val baseTime = if (existing != null && existing.isActive(now)) existing.expiresAtMillis else now
        val maxAllowed = now + MAX_PASS_STACK_DURATION_MS
        val newExpires = (baseTime + PET_BUY_DURATION_MS).coerceAtMost(maxAllowed)
        validOwned[pet.id] = OwnedPetEntry(
            pet = pet,
            expiresAtMillis = newExpires,
            activationSource = "BUY $PET_BUY_PRICE"
        )
        val equipped = cur.equippedPetIds
            .distinct()
            .filter { validOwned.containsKey(it) }
            .toMutableList()
        if (pet.id !in equipped && equipped.size < MAX_EQUIPPED_PETS) {
            equipped.add(pet.id)
        }
        val next = ActivePetState(ownedPets = validOwned, equippedPetIds = equipped.take(MAX_EQUIPPED_PETS))
        _activePet.value = next
        engine.setActivePets(next.equippedPets(now))
        persistPetState(next)
        markPurchaseBackupDirty()
    }

    /**
     * Spends 2,000 earned World Match coins to unlock a pet with all features activated
     * for a strict 6-hour timer from acquisition, usable across all game modes.
     * Never shortens an already-owned pet with a longer paid duration.
     */
    fun unlockPetWithWorldCoins(pet: PetTankType): Boolean {
        val currentCoins = _worldCoins.value
        if (currentCoins < PET_WORLD_COIN_COST) return false
        val now = System.currentTimeMillis()
        val cur = _activePet.value
        val validOwned = cur.activeOwnedMap(now).toMutableMap()
        // Strict 6-hour expiration from the exact moment of acquisition.
        val strictExpiresAt = now + PET_WORLD_COIN_DURATION_MS
        val existing = validOwned[pet.id]
        if (existing != null && existing.isActive(now) && existing.expiresAtMillis > strictExpiresAt) {
            return false
        }
        val remainingCoins = currentCoins - PET_WORLD_COIN_COST
        _worldCoins.value = remainingCoins
        engine.worldCoins = remainingCoins
        prefs.edit().putInt("world_match_coins", remainingCoins).apply()

        validOwned[pet.id] = OwnedPetEntry(
            pet = pet,
            expiresAtMillis = strictExpiresAt,
            activationSource = "WORLD COINS ($PET_WORLD_COIN_COST)"
        )
        val equipped = cur.equippedPetIds
            .distinct()
            .filter { validOwned.containsKey(it) }
            .toMutableList()
        if (pet.id !in equipped && equipped.size < MAX_EQUIPPED_PETS) {
            equipped.add(pet.id)
        }
        val next = ActivePetState(ownedPets = validOwned, equippedPetIds = equipped.take(MAX_EQUIPPED_PETS))
        _activePet.value = next
        engine.setActivePets(next.equippedPets(now))
        persistPetState(next)
        markPurchaseBackupDirty()
        sound.playEvolve()
        return true
    }

    fun buyAllPetTanks() {
        sound.playEvolve()
        val now = System.currentTimeMillis()
        val cur = _activePet.value
        val validOwned = cur.activeOwnedMap(now).toMutableMap()
        val maxAllowed = now + MAX_PASS_STACK_DURATION_MS
        for (pet in PetTankType.entries) {
            val existing = validOwned[pet.id]
            val baseTime = if (existing != null && existing.isActive(now)) existing.expiresAtMillis else now
            val newExpires = (baseTime + PET_BUY_DURATION_MS).coerceAtMost(maxAllowed)
            validOwned[pet.id] = OwnedPetEntry(
                pet = pet,
                expiresAtMillis = newExpires,
                activationSource = "ALL PASS $PET_BUY_ALL_PRICE"
            )
        }
        // Keep player's existing selection (max 3), only filling empty slots up to 3 if fewer are selected
        val equipped = cur.equippedPetIds
            .distinct()
            .filter { validOwned.containsKey(it) }
            .take(MAX_EQUIPPED_PETS)
            .toMutableList()
        if (equipped.size < MAX_EQUIPPED_PETS) {
            for (pet in PetTankType.entries) {
                if (equipped.size >= MAX_EQUIPPED_PETS) break
                if (pet.id !in equipped) equipped.add(pet.id)
            }
        }
        val next = ActivePetState(ownedPets = validOwned, equippedPetIds = equipped.take(MAX_EQUIPPED_PETS))
        _activePet.value = next
        engine.setActivePets(next.equippedPets(now))
        persistPetState(next)
        markPurchaseBackupDirty()
    }

    /**
     * Toggles whether an active owned pet is selected for matches.
     * Never deletes ownership; returns true if the toggle succeeded, false if max 3 pets are already selected.
     */
    fun toggleEquipPet(pet: PetTankType): Boolean {
        val now = System.currentTimeMillis()
        val cur = _activePet.value
        val validOwned = cur.activeOwnedMap(now)
        if (!validOwned.containsKey(pet.id)) return false
        val equipped = cur.equippedPetIds
            .distinct()
            .filter { validOwned.containsKey(it) }
            .toMutableList()
        if (pet.id in equipped) {
            equipped.remove(pet.id)
            sound.playSelect()
        } else {
            if (equipped.size >= MAX_EQUIPPED_PETS) {
                return false
            }
            equipped.add(pet.id)
            sound.playEvolve()
        }
        val next = ActivePetState(ownedPets = validOwned, equippedPetIds = equipped.take(MAX_EQUIPPED_PETS))
        _activePet.value = next
        engine.setActivePets(next.equippedPets(now))
        persistPetState(next)
        markPurchaseBackupDirty()
        return true
    }

    fun watchPetAd(pet: PetTankType) {
        if (_petAdState.value.isPlayingAd) return
        petAdTimerJob?.cancel()
        petAdTimerJob = viewModelScope.launch {
            for (sec in 3 downTo 1) {
                _petAdState.value = _petAdState.value.copy(
                    watchingPet = pet,
                    adCountdownSec = sec
                )
                delay(1000L)
            }
            val currentCount = _petAdState.value.countFor(pet)
            val nextCount = currentCount + 1
            if (nextCount >= PET_ADS_REQUIRED) {
                val now = System.currentTimeMillis()
                val curPet = _activePet.value
                val validOwned = curPet.activeOwnedMap(now).toMutableMap()
                val existing = validOwned[pet.id]
                val baseTime = if (existing != null && existing.isActive(now)) existing.expiresAtMillis else now
                val newExpires = (baseTime + PET_AD_DURATION_MS).coerceAtMost(now + MAX_PASS_STACK_DURATION_MS)
                validOwned[pet.id] = OwnedPetEntry(
                    pet = pet,
                    expiresAtMillis = newExpires,
                    activationSource = "$PET_ADS_REQUIRED ADS"
                )
                val equipped = curPet.equippedPetIds
                    .distinct()
                    .filter { validOwned.containsKey(it) }
                    .toMutableList()
                if (pet.id !in equipped && equipped.size < MAX_EQUIPPED_PETS) {
                    equipped.add(pet.id)
                }
                sound.playEvolve()
                val next = ActivePetState(ownedPets = validOwned, equippedPetIds = equipped.take(MAX_EQUIPPED_PETS))
                _activePet.value = next
                engine.setActivePets(next.equippedPets(now))
                persistPetState(next)
                val updatedMap = _petAdState.value.countsByPet.toMutableMap()
                updatedMap[pet.id] = 0
                _petAdState.value = PetAdWatchState(countsByPet = updatedMap)
                prefs.edit().putInt("pet_ad_${pet.id}", 0).apply()
                markPurchaseBackupDirty()
            } else {
                sound.playSelect()
                val updatedMap = _petAdState.value.countsByPet.toMutableMap()
                updatedMap[pet.id] = nextCount
                _petAdState.value = PetAdWatchState(countsByPet = updatedMap)
                prefs.edit().putInt("pet_ad_${pet.id}", nextCount).apply()
            }
        }
    }

    /**
     * Disabled as a safety guarantee: owned pets and remaining durations can never be cleared
     * or wiped by a client-side action. Only stops an active preview ad countdown.
     */
    fun clearActivePetForTest() {
        sound.playSelect()
        petAdTimerJob?.cancel()
        _petAdState.value = _petAdState.value.copy(watchingPet = null, adCountdownSec = 0)
    }

    fun respawnWithPenalty() {
        val report = _deathReport.value ?: return
        adTimerJob?.cancel()
        val penaltyLv = computePenaltyRespawnLevel(report.level)
        sound.playSelect()
        _deathReport.value = null
        _respawnAdState.value = RespawnAdState()
        engine.respawnAfterDeath(
            targetLevel = penaltyLv,
            labelSuffix = when {
                report.level >= RESPAWN_HIGH_LEVEL_FLOOR -> "RESET TO LV $RESPAWN_HIGH_LEVEL_FLOOR"
                report.level > 0 -> "−$RESPAWN_LEVEL_PENALTY LVL PENALTY"
                else -> ""
            }
        )
        _phase.value = DiepPhase.PLAYING
    }

    fun respawnKeepLevelPaid() {
        val report = _deathReport.value ?: return
        adTimerJob?.cancel()
        sound.playEvolve()
        _deathReport.value = null
        _respawnAdState.value = RespawnAdState()
        engine.respawnAfterDeath(
            targetLevel = report.level,
            labelSuffix = "SAME LEVEL SAVED"
        )
        _phase.value = DiepPhase.PLAYING
    }

    fun watchAdOrRespawnSameLevel() {
        val report = _deathReport.value ?: return
        val cur = _respawnAdState.value
        if (cur.isPlayingAd) return
        if (cur.unlockedKeepLevel) {
            adTimerJob?.cancel()
            sound.playEvolve()
            _deathReport.value = null
            _respawnAdState.value = RespawnAdState()
            engine.respawnAfterDeath(
                targetLevel = report.level,
                labelSuffix = "5 ADS REWARD"
            )
            _phase.value = DiepPhase.PLAYING
            return
        }
        val token = cur.deathToken
        adTimerJob?.cancel()
        adTimerJob = viewModelScope.launch {
            for (sec in 3 downTo 1) {
                if (_respawnAdState.value.deathToken != token) return@launch
                _respawnAdState.value = _respawnAdState.value.copy(isPlayingAd = true, adCountdownSec = sec)
                delay(1000L)
            }
            if (_respawnAdState.value.deathToken != token) return@launch
            val nextCount = (_respawnAdState.value.adsWatched + 1).coerceAtMost(RESPAWN_ADS_REQUIRED)
            sound.playEvolve()
            _respawnAdState.value = _respawnAdState.value.copy(
                adsWatched = nextCount,
                isPlayingAd = false,
                adCountdownSec = 0
            )
        }
    }

    fun selectSkill(skill: ActiveSkill) {
        sound.playSelect()
        _activeSkill.value = skill
        prefs.edit().putString("active_skill", skill.name).apply()
        engine.setSkill(skill)
    }

    fun selectTheme(theme: ArenaTheme) {
        sound.playSelect()
        _arenaTheme.value = theme
        prefs.edit().putString("arena_theme", theme.name).apply()
        engine.setTheme(theme)
    }

    fun selectSquadRole(role: SquadRole) {
        sound.playSelect()
        _squadRole.value = role
        prefs.edit().putString("squad_role", role.name).apply()
        engine.setSquadRole(role)
    }

    fun selectOrUnlockChassis(chassis: GarageChassis) {
        val key = "C_${chassis.name}"
        if (chassis.cost == 0 || key in _unlockedParts.value) {
            sound.playSelect()
            _equippedChassis.value = chassis
            prefs.edit().putString("garage_chassis", chassis.name).apply()
        } else if (_scrap.value >= chassis.cost) {
            sound.playEvolve()
            val newScrap = _scrap.value - chassis.cost
            val updated = _unlockedParts.value + key
            _scrap.value = newScrap
            _unlockedParts.value = updated
            _equippedChassis.value = chassis
            prefs.edit().putInt("scrap_coins", newScrap).putStringSet("garage_unlocked", updated).putString("garage_chassis", chassis.name).apply()
        }
    }

    fun selectOrUnlockTurret(turret: GarageTurret) {
        val key = "T_${turret.name}"
        if (turret.cost == 0 || key in _unlockedParts.value) {
            sound.playSelect()
            _equippedTurret.value = turret
            prefs.edit().putString("garage_turret", turret.name).apply()
        } else if (_scrap.value >= turret.cost) {
            sound.playEvolve()
            val newScrap = _scrap.value - turret.cost
            val updated = _unlockedParts.value + key
            _scrap.value = newScrap
            _unlockedParts.value = updated
            _equippedTurret.value = turret
            prefs.edit().putInt("scrap_coins", newScrap).putStringSet("garage_unlocked", updated).putString("garage_turret", turret.name).apply()
        }
    }

    fun selectOrUnlockGadget(gadget: GarageGadget) {
        val key = "G_${gadget.name}"
        if (gadget.cost == 0 || key in _unlockedParts.value) {
            sound.playSelect()
            _equippedGadget.value = gadget
            prefs.edit().putString("garage_gadget", gadget.name).apply()
        } else if (_scrap.value >= gadget.cost) {
            sound.playEvolve()
            val newScrap = _scrap.value - gadget.cost
            val updated = _unlockedParts.value + key
            _scrap.value = newScrap
            _unlockedParts.value = updated
            _equippedGadget.value = gadget
            prefs.edit().putInt("scrap_coins", newScrap).putStringSet("garage_unlocked", updated).putString("garage_gadget", gadget.name).apply()
        }
    }

    fun selectClan(clan: ClanId) {
        sound.playSelect()
        _selectedClan.value = clan
        prefs.edit().putString("selected_clan", clan.name).apply()
    }

    fun updatePlayerName(name: String) {
        val cleaned = AppSecurityGuard.sanitizeDisplayText(name, 14)
        _playerName.value = cleaned
        prefs.edit().putString("player_name", cleaned).apply()
        _seasonalState.value = _seasonalState.value.copy(playerName = cleaned.ifBlank { "Player" })
    }

    fun selectGraphicsQuality(quality: GraphicsQuality) {
        sound.playSelect()
        val updated = _graphicsConfig.value.copy(quality = quality)
        _graphicsConfig.value = updated
        prefs.edit().putString("gfx_quality", quality.name).apply()
        engine.setGraphicsConfig(updated)
    }

    fun selectCountry(country: CountryInfo) {
        sound.playSelect()
        _selectedCountry.value = country
        prefs.edit().putString("selected_country", country.code).apply()
        engine.setCountry(country.code)
    }

    fun selectFpsTarget(fpsTarget: FpsTarget) {
        sound.playSelect()
        val updated = _graphicsConfig.value.copy(fpsTarget = fpsTarget)
        _graphicsConfig.value = updated
        prefs.edit().putString("gfx_fps", fpsTarget.name).apply()
        engine.setGraphicsConfig(updated)
    }

    fun selectRenderClarity(clarity: RenderClarity) {
        sound.playSelect()
        val updated = _graphicsConfig.value.copy(clarity = clarity)
        _graphicsConfig.value = updated
        prefs.edit().putString("gfx_clarity", clarity.name).apply()
        engine.setGraphicsConfig(updated)
    }

    fun toggleShowFps() {
        sound.playSelect()
        val next = !_graphicsConfig.value.showFps
        val updated = _graphicsConfig.value.copy(showFps = next)
        _graphicsConfig.value = updated
        prefs.edit().putBoolean("gfx_show_fps", next).apply()
        engine.setGraphicsConfig(updated)
    }

    fun autoTuneGraphics() {
        sound.playEvolve()
        val hw = _hardwareInfo.value
        val tuned = GraphicsConfig(
            quality = GraphicsQuality.AUTO,
            fpsTarget = FpsTarget.MAX,
            clarity = if (hw.isLowRam) RenderClarity.STANDARD else RenderClarity.CRISP,
            showFps = _graphicsConfig.value.showFps
        )
        _graphicsConfig.value = tuned
        prefs.edit()
            .putString("gfx_quality", tuned.quality.name)
            .putString("gfx_fps", tuned.fpsTarget.name)
            .putString("gfx_clarity", tuned.clarity.name)
            .apply()
        engine.setDeviceSuggestedQuality(hw.suggestedQuality)
        engine.setGraphicsConfig(tuned)
    }

    fun startPlay(customSeed: Int? = null) {
        sound.playSelect()
        adTimerJob?.cancel()
        _deathReport.value = null
        _respawnAdState.value = RespawnAdState()
        engine.clearMultiplayerFlag()
        val party = _friendParty.value
        val activeFriend = party.activeFriendUid?.takeIf(::isValidFriendUid)
        val friendTeamLock = if (activeFriend != null && _gameMode.value != GameMode.SANDBOX) {
            computeSharedFriendTeam(party.myUid, activeFriend, _gameMode.value)
        } else null
        val seed = customSeed ?: _pendingSeed.value ?: if (activeFriend != null) {
            computeSharedFriendMatchSeed(party.myUid, activeFriend)
        } else {
            Random.nextInt(1000, 99999)
        }
        _pendingSeed.value = null
        val startLv = if (_gameMode.value == GameMode.SANDBOX) 45 else activeEffectiveStartLevel()
        syncActivePetExpiry()
        engine.startNewMatch(
            name = _playerName.value,
            mode = _gameMode.value,
            chosenTeam = _preferredTeam.value,
            startLevel = startLv,
            chosenSkill = _activeSkill.value,
            chosenTheme = _arenaTheme.value,
            role = _squadRole.value,
            chassis = _equippedChassis.value,
            turret = _equippedTurret.value,
            gadget = _equippedGadget.value,
            seed = seed,
            isSeasonal = false,
            friendLockedTeam = friendTeamLock,
            friendUidTag = activeFriend
        )
        if (friendTeamLock != null) {
            _friendParty.value = party.copy(lockedTeam = friendTeamLock)
        }
        _seasonalState.value = _seasonalState.value.copy(isCurrentMatchSeasonal = false)
        // Automatically switch into full-scale Offline Sandbox only when internet is disconnected.
        if (_gameMode.value != GameMode.SANDBOX && !sessionStateMachine.isOnline) {
            engine.enterOfflineSandboxFromSnapshot(
                snapshot = engine.captureSessionSnapshot(),
                fallbackFromRoomCode = "OFFLINE"
            )
            engine.showTransientBanner("OFFLINE • FULL-SCALE SANDBOX ACTIVE")
        }
        _phase.value = DiepPhase.PLAYING
    }

    private fun loadInitialSeasonalState(): SeasonalState {
        val now = System.currentTimeMillis()
        var seasonNumber = prefs.getInt("seasonal_number", 1).coerceAtLeast(1)
        var seasonEndsAt = prefs.getLong("seasonal_ends_at_ms", 0L)
        val savedRegular = prefs.getInt("seasonal_regular_score_total", 0).coerceAtLeast(0)
        val regularScore = maxOf(savedRegular, initialBest)
        var bestScore = prefs.getInt("seasonal_best_score", 0).coerceAtLeast(0)
        var bestMode = GameMode.entries.firstOrNull {
            it.name == prefs.getString("seasonal_best_mode", GameMode.FFA.name)
        }?.takeIf(::isValidSeasonalMode) ?: GameMode.FFA
        val selectedMode = GameMode.entries.firstOrNull {
            it.name == prefs.getString("seasonal_selected_mode", GameMode.FFA.name)
        }?.takeIf(::isValidSeasonalMode) ?: GameMode.FFA
        var matchesPlayed = prefs.getInt("seasonal_matches_played", 0).coerceAtLeast(0)
        var pendingCoins = prefs.getInt("seasonal_pending_reward_coins", 0).coerceAtLeast(0)
        var pendingRank = prefs.getInt("seasonal_pending_reward_rank", 0).coerceAtLeast(0)
        var pendingSeason = prefs.getInt("seasonal_pending_reward_season", 0).coerceAtLeast(0)

        if (seasonEndsAt <= 0L) {
            seasonEndsAt = now + SEASONAL_DURATION_MS
            prefs.edit()
                .putInt("seasonal_number", seasonNumber)
                .putLong("seasonal_ends_at_ms", seasonEndsAt)
                .apply()
        } else if (now >= seasonEndsAt) {
            // Roll over to a new season and preserve earned reward for claiming.
            val prevStanding = buildSeasonalLeaderboard(
                playerName = initialName,
                playerBestScore = bestScore,
                playerBestModeLabel = bestMode.label,
                seasonNumber = seasonNumber
            ).firstOrNull { it.isPlayer }
            if (bestScore > 0 && prevStanding != null && prevStanding.rewardCoins > 0) {
                pendingCoins += prevStanding.rewardCoins
                pendingRank = prevStanding.rank
                pendingSeason = seasonNumber
            }
            seasonNumber += 1
            seasonEndsAt = now + SEASONAL_DURATION_MS
            bestScore = 0
            bestMode = GameMode.FFA
            matchesPlayed = 0
            prefs.edit()
                .putInt("seasonal_number", seasonNumber)
                .putLong("seasonal_ends_at_ms", seasonEndsAt)
                .putInt("seasonal_best_score", 0)
                .putString("seasonal_best_mode", bestMode.name)
                .putInt("seasonal_matches_played", 0)
                .putInt("seasonal_pending_reward_coins", pendingCoins)
                .putInt("seasonal_pending_reward_rank", pendingRank)
                .putInt("seasonal_pending_reward_season", pendingSeason)
                .apply()
        }

        if (regularScore > savedRegular) {
            prefs.edit().putInt("seasonal_regular_score_total", regularScore).apply()
        }

        return SeasonalState(
            seasonNumber = seasonNumber,
            seasonEndsAtMillis = seasonEndsAt,
            regularScoreEarned = regularScore,
            seasonalBestScore = bestScore,
            seasonalBestMode = bestMode,
            selectedSeasonalMode = selectedMode,
            seasonalMatchesPlayed = matchesPlayed,
            isCurrentMatchSeasonal = false,
            pendingRewardCoins = pendingCoins,
            pendingRewardRank = pendingRank,
            pendingRewardSeason = pendingSeason,
            playerName = initialName.ifBlank { "Player" }
        )
    }

    private fun addRegularMatchScore(delta: Int) {
        if (delta <= 0) return
        val cur = _seasonalState.value
        val updatedTotal = (cur.regularScoreEarned.toLong() + delta.toLong()).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        if (updatedTotal != cur.regularScoreEarned) {
            _seasonalState.value = cur.copy(regularScoreEarned = updatedTotal)
            prefs.edit().putInt("seasonal_regular_score_total", updatedTotal).apply()
        }
    }

    private fun recordSeasonalBestScore(score: Int, mode: GameMode) {
        if (score <= 0) return
        val safeMode = if (isValidSeasonalMode(mode)) mode else GameMode.FFA
        val cur = _seasonalState.value
        if (score > cur.seasonalBestScore) {
            _seasonalState.value = cur.copy(
                seasonalBestScore = score,
                seasonalBestMode = safeMode
            )
            prefs.edit()
                .putInt("seasonal_best_score", score)
                .putString("seasonal_best_mode", safeMode.name)
                .apply()
        }
    }

    fun selectSeasonalMode(mode: GameMode) {
        if (!isValidSeasonalMode(mode)) return
        sound.playSelect()
        _seasonalState.value = _seasonalState.value.copy(selectedSeasonalMode = mode)
        prefs.edit().putString("seasonal_selected_mode", mode.name).apply()
    }

    /**
     * Enters Seasonal Mode strictly only if the player has earned at least 40,000 score
     * in regular matches. Launches the selected standard game mode as a ranked Seasonal match.
     */
    fun startSeasonalMatch(modeOverride: GameMode? = null): Boolean {
        val cur = _seasonalState.value
        if (!cur.isUnlocked) return false
        val targetMode = (modeOverride ?: cur.selectedSeasonalMode).takeIf(::isValidSeasonalMode) ?: GameMode.FFA
        sound.playSelect()
        adTimerJob?.cancel()
        _deathReport.value = null
        _respawnAdState.value = RespawnAdState()
        engine.clearMultiplayerFlag()
        _gameMode.value = targetMode
        val activeTeams = targetMode.activeTeams()
        val chosenTeam = if (activeTeams.isNotEmpty() && _preferredTeam.value !in activeTeams) {
            activeTeams.first().also {
                _preferredTeam.value = it
                prefs.edit().putString("team_color", it.name).apply()
            }
        } else {
            _preferredTeam.value
        }
        val nextMatches = cur.seasonalMatchesPlayed + 1
        _seasonalState.value = cur.copy(
            selectedSeasonalMode = targetMode,
            seasonalMatchesPlayed = nextMatches,
            isCurrentMatchSeasonal = true
        )
        prefs.edit()
            .putString("seasonal_selected_mode", targetMode.name)
            .putInt("seasonal_matches_played", nextMatches)
            .apply()
        val party = _friendParty.value
        val activeFriend = party.activeFriendUid?.takeIf(::isValidFriendUid)
        val friendTeamLock = if (activeFriend != null) {
            computeSharedFriendTeam(party.myUid, activeFriend, targetMode)
        } else null
        val matchSeed = if (activeFriend != null) {
            computeSharedFriendMatchSeed(party.myUid, activeFriend)
        } else {
            Random.nextInt(1000, 99999)
        }
        val startLv = activeEffectiveStartLevel()
        syncActivePetExpiry()
        engine.startNewMatch(
            name = _playerName.value,
            mode = targetMode,
            chosenTeam = friendTeamLock ?: chosenTeam,
            startLevel = startLv,
            chosenSkill = _activeSkill.value,
            chosenTheme = _arenaTheme.value,
            role = _squadRole.value,
            chassis = _equippedChassis.value,
            turret = _equippedTurret.value,
            gadget = _equippedGadget.value,
            seed = matchSeed,
            isSeasonal = true,
            friendLockedTeam = friendTeamLock,
            friendUidTag = activeFriend
        )
        _phase.value = DiepPhase.PLAYING
        return true
    }

    fun claimPendingSeasonalReward(): Int {
        val cur = _seasonalState.value
        if (cur.pendingRewardCoins <= 0) return 0
        val reward = cur.pendingRewardCoins
        val newCoins = (_worldCoins.value.toLong() + reward.toLong()).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        _worldCoins.value = newCoins
        engine.worldCoins = newCoins
        _seasonalState.value = cur.copy(
            pendingRewardCoins = 0,
            pendingRewardRank = 0,
            pendingRewardSeason = 0
        )
        prefs.edit()
            .putInt("world_match_coins", newCoins)
            .putInt("seasonal_pending_reward_coins", 0)
            .putInt("seasonal_pending_reward_rank", 0)
            .putInt("seasonal_pending_reward_season", 0)
            .apply()
        sound.playEvolve()
        return reward
    }

    fun startMultiplayerMatch(
        room: MultiplayerRoom,
        roomPlayers: List<RoomPlayer> = emptyList(),
        localUid: String = ""
    ): TeamColor {
        sound.playSelect()
        adTimerJob?.cancel()
        _deathReport.value = null
        _respawnAdState.value = RespawnAdState()
        val mode = GameMode.entries.firstOrNull { it.name == room.gameMode } ?: _gameMode.value
        _gameMode.value = mode
        val activeTeams = mode.activeTeams()
        val party = _friendParty.value
        val activeFriend = party.activeFriendUid?.takeIf(::isValidFriendUid)
        val assignedTeam = when {
            activeTeams.isEmpty() -> _preferredTeam.value
            mode == GameMode.BOSS_RAID -> TeamColor.BLUE
            mode == GameMode.SANDBOX -> if (_preferredTeam.value in activeTeams) _preferredTeam.value else activeTeams.first()
            activeFriend != null -> computeSharedFriendTeam(party.myUid, activeFriend, mode) ?: activeTeams.random()
            else -> {
                val others = roomPlayers.filter { it.uid != localUid }
                val counts = activeTeams.associateWith { tm ->
                    others.count { it.team == tm.name }
                }
                val minCount = counts.values.minOrNull() ?: 0
                activeTeams.filter { (counts[it] ?: 0) == minCount }.random()
            }
        }
        if (mode != GameMode.SANDBOX && activeTeams.isNotEmpty()) {
            _preferredTeam.value = assignedTeam
            prefs.edit().putString("team_color", assignedTeam.name).apply()
        }
        val startLv = if (mode == GameMode.SANDBOX) 45 else activeEffectiveStartLevel()
        syncActivePetExpiry()
        engine.startMultiplayerMatch(
            name = _playerName.value,
            room = room,
            chosenTeam = assignedTeam,
            chosenTheme = _arenaTheme.value,
            chosenSkill = _activeSkill.value,
            role = _squadRole.value,
            chassis = _equippedChassis.value,
            turret = _equippedTurret.value,
            gadget = _equippedGadget.value,
            startLevel = startLv
        )
        sessionStateMachine.startOnlineMultiplayer(room.roomCode, preserveSnapshot = false)
        _phase.value = DiepPhase.PLAYING
        return assignedTeam
    }

    // ==================== PERMANENT PLAYER UID & FRIENDS PARTY ====================

    private fun loadInitialFriendPartyState(): FriendPartyState {
        var uid = sanitizePlayerUid(prefs.getString("permanent_player_uid", "") ?: "")
        if (!isValidFriendUid(uid)) {
            uid = generatePermanentPlayerUid()
            prefs.edit().putString("permanent_player_uid", uid).apply()
        }
        val savedFriends = loadSavedFriends()
        val activeFriend = sanitizePlayerUid(prefs.getString("active_friend_uid", "") ?: "")
            .takeIf(::isValidFriendUid)
        val sharedSeed = if (activeFriend != null) computeSharedFriendMatchSeed(uid, activeFriend) else 0
        val sharedCode = if (activeFriend != null) computeSharedFriendRoomCode(uid, activeFriend) else ""
        val lockedTeam = if (activeFriend != null) computeSharedFriendTeam(uid, activeFriend, initialMode) else null
        return FriendPartyState(
            myUid = uid,
            isGuestUid = true,
            activeFriendUid = activeFriend,
            lockedTeam = lockedTeam,
            sharedServerSeed = sharedSeed,
            sharedLobbyCode = sharedCode,
            savedFriends = savedFriends
        )
    }

    private fun loadSavedFriends(): List<FriendEntry> {
        val raw = prefs.getString("saved_friends_json", null) ?: return emptyList()
        return try {
            val arr = org.json.JSONArray(raw)
            val list = ArrayList<FriendEntry>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val fUid = sanitizePlayerUid(obj.optString("uid"))
                if (!isValidFriendUid(fUid)) continue
                list.add(
                    FriendEntry(
                        uid = fUid,
                        label = AppSecurityGuard.sanitizeDisplayText(obj.optString("label", "Friend"), 16),
                        addedAtMillis = obj.optLong("addedAt", System.currentTimeMillis())
                    )
                )
            }
            list
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun persistSavedFriends(friends: List<FriendEntry>) {
        val arr = org.json.JSONArray()
        for (f in friends) {
            arr.put(
                org.json.JSONObject().apply {
                    put("uid", f.uid)
                    put("label", f.label)
                    put("addedAt", f.addedAtMillis)
                }
            )
        }
        prefs.edit().putString("saved_friends_json", arr.toString()).apply()
    }

    fun syncFriendAuthStatus(isSignedIn: Boolean) {
        if (_friendParty.value.isGuestUid == isSignedIn) {
            _friendParty.value = _friendParty.value.copy(isGuestUid = !isSignedIn)
        }
    }

    fun clearFriendFeedback() {
        val cur = _friendParty.value
        if (cur.statusMessage != null || cur.errorMessage != null) {
            _friendParty.value = cur.copy(statusMessage = null, errorMessage = null)
        }
    }

    fun joinFriendByUid(rawUid: String): Boolean {
        val cur = _friendParty.value
        val target = sanitizePlayerUid(rawUid)
        if (!isValidFriendUid(target)) {
            _friendParty.value = cur.copy(
                errorMessage = "Enter a valid 8-digit player UID.",
                statusMessage = null
            )
            return false
        }
        if (target == cur.myUid) {
            _friendParty.value = cur.copy(
                errorMessage = "That is your own UID! Enter a friend's UID.",
                statusMessage = null
            )
            return false
        }
        val mode = _gameMode.value
        val sharedSeed = computeSharedFriendMatchSeed(cur.myUid, target)
        val sharedCode = computeSharedFriendRoomCode(cur.myUid, target)
        val lockedTeam = computeSharedFriendTeam(cur.myUid, target, mode)
        val updatedFriends = (listOf(FriendEntry(uid = target, label = "Friend #${target.takeLast(4)}")) +
            cur.savedFriends.filterNot { it.uid == target }).take(20)
        persistSavedFriends(updatedFriends)
        prefs.edit().putString("active_friend_uid", target).apply()
        val teamText = lockedTeam?.let { " on ${it.label} Team" } ?: ""
        _friendParty.value = cur.copy(
            activeFriendUid = target,
            lockedTeam = lockedTeam,
            sharedServerSeed = sharedSeed,
            sharedLobbyCode = sharedCode,
            savedFriends = updatedFriends,
            errorMessage = null,
            statusMessage = "Linked with UID ${formatUidForDisplay(target)}$teamText • Lobby $sharedCode"
        )
        sound.playEvolve()
        return true
    }

    fun leaveFriendParty() {
        sound.playSelect()
        prefs.edit().remove("active_friend_uid").apply()
        _friendParty.value = _friendParty.value.copy(
            activeFriendUid = null,
            lockedTeam = null,
            sharedServerSeed = 0,
            sharedLobbyCode = "",
            errorMessage = null,
            statusMessage = "Left friend party. Auto-balancing active."
        )
    }

    fun removeSavedFriend(uid: String) {
        val clean = sanitizePlayerUid(uid)
        val cur = _friendParty.value
        val updated = cur.savedFriends.filterNot { it.uid == clean }
        persistSavedFriends(updated)
        val clearActive = cur.activeFriendUid == clean
        if (clearActive) prefs.edit().remove("active_friend_uid").apply()
        _friendParty.value = cur.copy(
            savedFriends = updated,
            activeFriendUid = if (clearActive) null else cur.activeFriendUid,
            lockedTeam = if (clearActive) null else cur.lockedTeam,
            sharedServerSeed = if (clearActive) 0 else cur.sharedServerSeed,
            sharedLobbyCode = if (clearActive) "" else cur.sharedLobbyCode,
            errorMessage = null,
            statusMessage = "Removed friend ${formatUidForDisplay(clean)}."
        )
    }

    fun shareUidInvite(context: Context, targetFriendUid: String? = null, activeRoomCode: String = "") {
        val party = _friendParty.value
        val roomHint = if (activeRoomCode.isNotBlank()) "\nSquad Room: $activeRoomCode" else ""
        val friendHint = if (!targetFriendUid.isNullOrBlank()) "\nJoining Friend UID: ${formatUidForDisplay(targetFriendUid)}" else ""
        val text = "Play Poly Clash with me on the same team!\nMy UID: ${party.myUid}$friendHint$roomHint"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Poly Clash Friend Invite • UID ${party.myUid}")
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Invite Friend").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun shareChallengeLink(context: Context, score: Int, seed: Int) {
        val mode = _gameMode.value.label
        val text = "Can you beat my Poly Clash score of %,d in %s? Seed #%d -> https://polyclash.app/challenge?seed=%d&mode=%s&target=%d"
            .format(score, mode, seed, seed, _gameMode.value.name, score)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Poly Clash Challenge!")
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Share Challenge Link").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun togglePause() {
        when (_phase.value) {
            DiepPhase.PLAYING -> { engine.phase = DiepPhase.PAUSED; _phase.value = DiepPhase.PAUSED }
            DiepPhase.PAUSED -> { engine.phase = DiepPhase.PLAYING; _phase.value = DiepPhase.PLAYING }
            else -> Unit
        }
    }

    fun returnToTitle() {
        sound.playSelect()
        adTimerJob?.cancel()
        _deathReport.value = null
        _respawnAdState.value = RespawnAdState()
        serverPushCallback = null
        sessionStateMachine.startOfflineSandbox(preserveSnapshot = false)
        engine.clearMultiplayerFlag()
        engine.returnToTitle()
        _seasonalState.value = _seasonalState.value.copy(isCurrentMatchSeasonal = false)
        _phase.value = DiepPhase.TITLE
    }

    fun toggleMute() {
        val next = !_soundMuted.value
        _soundMuted.value = next
        sound.muted = next
        prefs.edit().putBoolean("muted", next).apply()
    }

    fun setMoveInput(x: Float, y: Float) {
        if (engine.creatorMode) return
        engine.moveX = x
        engine.moveY = y
    }

    fun setAimAndFire(active: Boolean, x: Float, y: Float) {
        if (engine.creatorMode) return
        engine.isFiringInput = active
        if (x * x + y * y > 0.04f) {
            engine.aimX = x
            engine.aimY = y
        }
    }

    fun upgradeStat(stat: StatKind) = engine.upgradeStat(stat)
    fun toggleQueueMaxStat(stat: StatKind) = engine.toggleQueueMaxStat(stat)
    fun upgradeClass(cls: TankClass) = engine.upgradeClass(cls)
    fun pickAmmoModifier(mod: AmmoModifier) = engine.pickAmmoModifier(mod)
    fun openSandboxModifierRoll() = engine.openSandboxModifierRoll()
    fun toggleAutoFire() = engine.toggleAutoFire()
    fun toggleAutoSpin() = engine.toggleAutoSpin()
    fun toggleDroneRepel() = engine.toggleDroneRepel()

    fun openCreatorVerification() {
        _showCreatorVerifyPrompt.value = true
    }

    fun dismissCreatorVerification() {
        _showCreatorVerifyPrompt.value = false
    }

    fun verifyCreator(platform: CreatorPlatform, rawHandle: String, audienceCount: Int): String? {
        val err = CreatorVerificationValidator.validate(platform, rawHandle, audienceCount.toString())
        if (err != null) return err
        val handle = rawHandle.trim()
        val now = System.currentTimeMillis()
        val updated = CreatorProfile(
            platform = platform,
            handle = handle,
            audienceCount = audienceCount,
            isVerified = true,
            verifiedAtEpochMs = now
        )
        _creatorProfile.value = updated
        prefs.edit()
            .putString("creator_platform", platform.name)
            .putString("creator_handle", handle)
            .putInt("creator_audience_count", audienceCount)
            .putBoolean("creator_verified", true)
            .putLong("creator_verified_at", now)
            .apply()
        engine.setCreatorVerification(true, audienceCount, platform.label)
        sound.playEvolve()
        return null
    }

    fun clearCreatorVerification() {
        val reset = CreatorProfile()
        _creatorProfile.value = reset
        prefs.edit()
            .remove("creator_handle")
            .remove("creator_audience_count")
            .putBoolean("creator_verified", false)
            .remove("creator_verified_at")
            .apply()
        engine.setCreatorVerification(false, 0, "")
        sound.playSelect()
    }

    fun toggleCreatorMode() {
        if (!engine.creatorMode && !_creatorProfile.value.isEligible) {
            _showCreatorVerifyPrompt.value = true
            sound.playSelect()
            return
        }
        if (!engine.toggleCreatorMode()) {
            _showCreatorVerifyPrompt.value = true
        }
    }

    fun startCreatorPlay() {
        if (!_creatorProfile.value.isEligible) {
            _showCreatorVerifyPrompt.value = true
            sound.playSelect()
            return
        }
        _showCreatorVerifyPrompt.value = false
        startPlay()
        engine.setCreatorMode(true)
        _streamState.value = _streamState.value.copy(barVisible = true)
    }

    // ==================== CREATOR REWARDS ====================

    fun openCreatorRewards() {
        _showCreatorRewards.value = true
        sound.playSelect()
    }

    fun dismissCreatorRewards() {
        _showCreatorRewards.value = false
        sound.playSelect()
    }

    fun clearCreatorRewardsMessage() {
        val cur = _creatorRewards.value
        if (cur.statusMessage != null) {
            _creatorRewards.value = cur.copy(statusMessage = null, isError = false)
        }
    }

    fun submitCreatorVideo(rawUrl: String): Boolean {
        val cur = _creatorRewards.value
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            _creatorRewards.value = cur.copy(
                statusMessage = "Paste a YouTube, Shorts, or Reels video link first.",
                isError = true
            )
            sound.playSelect()
            return false
        }
        val platform = CreatorVideoValidator.detectPlatform(trimmed)
        if (platform == null) {
            _creatorRewards.value = cur.copy(
                statusMessage = "Use a valid YouTube, YouTube Shorts, or Instagram Reels link.",
                isError = true
            )
            sound.playSelect()
            return false
        }
        val normalized = CreatorVideoValidator.normalizeUrl(trimmed)
        if (cur.videos.any { it.url.equals(normalized, ignoreCase = true) }) {
            _creatorRewards.value = cur.copy(
                statusMessage = "This video link has already been submitted.",
                isError = true
            )
            sound.playSelect()
            return false
        }
        val simulatedViews = CreatorVideoValidator.initialSimulatedViews(normalized, cur.videos.size)
        val entry = SubmittedCreatorVideo(
            url = normalized,
            platform = platform,
            views = simulatedViews,
            submittedAtMs = System.currentTimeMillis()
        )
        val updated = cur.copy(
            videos = listOf(entry) + cur.videos,
            statusMessage = "Video added! Tracked %,d simulated views.".format(simulatedViews),
            isError = false
        )
        _creatorRewards.value = updated
        prefs.edit().putString(CreatorRewardsStorage.PREFS_KEY, CreatorRewardsStorage.encode(updated)).apply()
        sound.playEvolve()
        return true
    }

    fun refreshCreatorViews() {
        val cur = _creatorRewards.value
        if (cur.videos.isEmpty()) return
        val refreshed = cur.videos.map { video ->
            video.copy(views = CreatorVideoValidator.simulatedRefreshBoost(video.url, video.views))
        }
        val updated = cur.copy(
            videos = refreshed,
            statusMessage = "Views updated! Total: %,d simulated views.".format(refreshed.sumOf { it.views }),
            isError = false
        )
        _creatorRewards.value = updated
        prefs.edit().putString(CreatorRewardsStorage.PREFS_KEY, CreatorRewardsStorage.encode(updated)).apply()
        sound.playSelect()
    }

    fun claimCreatorMilestone(milestone: CreatorRewardMilestone): Boolean {
        val cur = _creatorRewards.value
        if (cur.statusFor(milestone) != MilestoneStatus.CLAIM) return false
        val newCoins = (_worldCoins.value.toLong() + milestone.coinReward.toLong())
            .coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val newTotalEarned = (cur.totalCoinsEarned.toLong() + milestone.coinReward.toLong())
            .coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val updated = cur.copy(
            claimedMilestoneIds = cur.claimedMilestoneIds + milestone.id,
            totalCoinsEarned = newTotalEarned,
            statusMessage = "+%,d Coins claimed! Balance synced.".format(milestone.coinReward),
            isError = false
        )
        _creatorRewards.value = updated
        _worldCoins.value = newCoins
        engine.worldCoins = newCoins
        prefs.edit()
            .putInt("world_match_coins", newCoins)
            .putString(CreatorRewardsStorage.PREFS_KEY, CreatorRewardsStorage.encode(updated))
            .apply()
        sound.playEvolve()
        return true
    }

    // ==================== CREATOR MODE LIVE-STREAMING STUDIO ====================

    fun openStreamStudio() {
        refreshStreamAudioDevices()
        _showStreamStudio.value = true
        syncMicMonitorLifecycle()
        sound.playSelect()
    }

    fun dismissStreamStudio() {
        _showStreamStudio.value = false
        syncMicMonitorLifecycle()
    }

    fun refreshStreamAudioDevices() {
        val ctx = getApplication<Application>()
        val hasPerm = CreatorAudioDeviceScanner.hasRecordAudioPermission(ctx)
        val devices = CreatorAudioDeviceScanner.scanInputDevices(ctx)
        _streamState.value = _streamState.value.copy(
            hasMicPermission = hasPerm,
            availableMics = devices
        )
    }

    fun onStreamMicPermissionResult(granted: Boolean) {
        refreshStreamAudioDevices()
        _streamState.value = _streamState.value.copy(
            hasMicPermission = granted,
            statusNotice = if (granted) {
                "Microphone enabled — live VU meter and noise suppression are ready."
            } else {
                "Microphone permission denied. Stream studio will run with game audio only."
            }
        )
        syncMicMonitorLifecycle()
    }

    fun updateStreamConfig(updated: CreatorStreamConfig) {
        val clean = updated.clamped()
        _streamConfig.value = clean
        sound.masterVolume = clean.gameVolume
        micMonitor.updateSettings(
            volume = clean.micVolume,
            muted = clean.micMuted,
            noiseSuppressionEnabled = clean.noiseSuppression,
            deviceId = clean.selectedMicDeviceId
        )
        prefs.edit()
            .putString("stream_platform", clean.platform.name)
            .putString("stream_rtmp_url", clean.customRtmpUrl)
            .putString("stream_key", clean.streamKey)
            .putString("stream_aspect", clean.aspectRatio.name)
            .putString("stream_res", clean.resolution.name)
            .putString("stream_fps", clean.frameRate.name)
            .putInt("stream_bitrate_mbps", clean.bitrateMbps)
            .putFloat("stream_mic_vol", clean.micVolume)
            .putFloat("stream_game_vol", clean.gameVolume)
            .putBoolean("stream_mic_muted", clean.micMuted)
            .putBoolean("stream_noise_suppression", clean.noiseSuppression)
            .putInt("stream_mic_device_id", clean.selectedMicDeviceId)
            .putBoolean("stream_aspect_guide", clean.showAspectGuide)
            .apply()
    }

    fun cycleStreamAspectRatio() {
        val cur = _streamConfig.value
        val next = cur.aspectRatio.next()
        updateStreamConfig(cur.copy(aspectRatio = next))
        sound.playSelect()
    }

    fun toggleStreamMicMute() {
        val cur = _streamConfig.value
        updateStreamConfig(cur.copy(micMuted = !cur.micMuted))
    }

    fun startOrStopStream() {
        val st = _streamState.value
        val cfg = _streamConfig.value
        if (st.isLive) {
            _streamState.value = st.copy(
                isLive = false,
                isPaused = false,
                statusNotice = "Stream session stopped (${st.formattedElapsed}). ${st.savedClipsCount} clip(s) saved."
            )
            syncMicMonitorLifecycle()
            sound.playSelect()
            return
        }
        val keyStatus = if (cfg.hasValidStreamKey) {
            "${cfg.platform.shortLabel} RTMP profile configured (${cfg.outputDimensionsLabel}, ${cfg.bitrateMbps} Mbps). Active local studio session started (native RTMP broadcast upload not bundled in this build)."
        } else {
            "Local Creator Studio session started (${cfg.outputDimensionsLabel}, ${cfg.bitrateMbps} Mbps). Add a ${cfg.platform.shortLabel} stream key when connecting an RTMP publisher."
        }
        _streamState.value = st.copy(
            isLive = true,
            isPaused = false,
            elapsedSec = 0,
            barVisible = true,
            statusNotice = keyStatus,
            lastClipMessage = null
        )
        _showStreamStudio.value = false
        if (_phase.value == DiepPhase.TITLE) {
            startPlay()
        }
        syncMicMonitorLifecycle()
        sound.playEvolve()
    }

    fun toggleStreamPause() {
        val st = _streamState.value
        if (st.isLive) {
            val nextPaused = !st.isPaused
            _streamState.value = st.copy(isPaused = nextPaused)
        }
        togglePause()
    }

    fun saveCreatorClip() {
        val ctx = getApplication<Application>()
        val cfg = _streamConfig.value
        val st = _streamState.value
        runCatching {
            CreatorClipSaver.saveHighlightClip(ctx, cfg, _hud.value, st.elapsedSec)
        }.onSuccess { result ->
            _streamState.value = st.copy(
                savedClipsCount = result.totalClips,
                lastClipMessage = "Saved highlight clip #${result.totalClips} (${cfg.aspectRatio.label} • ${cfg.resolution.label})"
            )
            sound.playOrbCollect(2)
        }.onFailure { err ->
            _streamState.value = st.copy(
                lastClipMessage = "Clip save failed: ${err.message ?: "storage error"}"
            )
        }
    }

    private fun syncMicMonitorLifecycle() {
        val st = _streamState.value
        val shouldRun = st.hasMicPermission && (st.isLive || _showStreamStudio.value)
        if (shouldRun) {
            val cfg = _streamConfig.value
            micMonitor.updateSettings(
                volume = cfg.micVolume,
                muted = cfg.micMuted,
                noiseSuppressionEnabled = cfg.noiseSuppression,
                deviceId = cfg.selectedMicDeviceId
            )
            micMonitor.start()
        } else {
            micMonitor.stop()
        }
    }
    fun selectBodyUpgrade(body: BodyUpgrade) = engine.selectBodyUpgrade(body)

    fun selectLevel60Pet(pet: PetTankType?) = engine.selectLevel60Pet(pet)
    fun triggerActiveSkill() = engine.triggerActiveSkill()
    fun activateCelestialSandbox() = engine.activateCelestialSandbox()
    fun selectTankSandbox(cls: TankClass) = engine.selectTankSandbox(cls)
    fun cycleTankSandbox(delta: Int) = engine.cycleTankSandbox(delta)
    fun toggleGodMode() {
        engine.toggleGodMode()
        updateSandboxConfig { it.copy(unlimitedHealth = engine.sandboxGodMode) }
    }
    fun maxAllStats() = engine.maxAllStats()
    fun resetAllStats() = engine.resetAllStats()
    fun setSandboxTankColor(team: TeamColor) {
        _preferredTeam.value = team
        prefs.edit().putString("team_color", team.name).apply()
        engine.setSandboxTankColor(team)
    }
    fun spawnDummyBot() = engine.spawnDummyBot()
    fun spawnSandboxBoss() = engine.spawnSandboxBoss()
    fun selfDestructSandbox() = engine.selfDestructSandbox()
    fun spawnAlphaNearPlayer() = engine.spawnAlphaNearPlayer()
    fun clearDummyBots() = engine.clearDummyBots()
    fun triggerPetSkill() = engine.triggerPetSkill()

    private fun updateSandboxConfig(transform: (OfflineSandboxConfig) -> OfflineSandboxConfig) {
        val next = transform(_sandboxConfig.value).clamped()
        _sandboxConfig.value = next
        prefs.edit()
            .putInt("sb_bot_count", next.botCount)
            .putString("sb_bot_diff", next.botDifficulty.name)
            .putString("sb_bot_behavior", next.botBehavior.name)
            .putBoolean("sb_unlimited_hp", next.unlimitedHealth)
            .putInt("sb_speed_pct", (next.speedMultiplier * 100f).toInt())
            .putInt("sb_bullet_pct", (next.bulletPowerMultiplier * 100f).toInt())
            .apply()
        engine.applySandboxConfig(next, resyncBots = true)
    }

    fun setSandboxBotCount(count: Int) {
        updateSandboxConfig { it.copy(botCount = count.coerceIn(1, 50)) }
    }

    fun setSandboxBotDifficulty(diff: BotArchetype) {
        sound.playSelect()
        updateSandboxConfig { it.copy(botDifficulty = diff) }
    }

    fun setSandboxBotBehavior(behavior: BotBehavior) {
        sound.playSelect()
        updateSandboxConfig { it.copy(botBehavior = behavior) }
    }

    fun setSandboxUnlimitedHealth(enabled: Boolean) {
        sound.playSelect()
        updateSandboxConfig { it.copy(unlimitedHealth = enabled) }
    }

    fun setSandboxSpeedMultiplier(mult: Float) {
        val snapped = (kotlin.math.round(mult * 10f) / 10f).coerceIn(0.5f, 3.0f)
        updateSandboxConfig { it.copy(speedMultiplier = snapped) }
    }

    fun setSandboxBulletPower(mult: Float) {
        val snapped = (kotlin.math.round(mult * 10f) / 10f).coerceIn(0.5f, 5.0f)
        updateSandboxConfig { it.copy(bulletPowerMultiplier = snapped) }
    }

    fun resetSandboxConfig() {
        sound.playSelect()
        updateSandboxConfig { OfflineSandboxConfig() }
    }

    fun refreshInputStatus(context: Context) {
        val status = detectInputDevices(context)
        val prev = _inputStatus.value
        _inputStatus.value = status
        if (_controlConfig.value.inputMode == InputMode.AUTO && status.isTvDevice && prev.suggestedTvMethod != status.suggestedTvMethod) {
            _controlConfig.value = _controlConfig.value.copy(tvControlMethod = status.suggestedTvMethod)
        }
    }

    private fun updateControls(transform: (ControlConfig) -> ControlConfig) {
        val updated = transform(_controlConfig.value)
        _controlConfig.value = updated
        engine.autoFire = updated.autoFireEnabled
        prefs.saveControlConfig(updated)
    }

    fun selectInputMode(mode: InputMode) {
        sound.playSelect()
        updateControls { it.copy(inputMode = mode, repositionTouchMode = if (mode == InputMode.TOUCH) it.repositionTouchMode else false) }
    }

    fun selectTvControlMethod(method: TvControlMethod) {
        sound.playSelect()
        updateControls { it.copy(inputMode = InputMode.TV_REMOTE, tvControlMethod = method) }
    }

    fun setControlSensitivity(v: Float) = updateControls { it.copy(sensitivity = v.coerceIn(0.5f, 2.0f)) }
    fun setControlDeadzone(v: Float) = updateControls { it.copy(deadzone = v.coerceIn(0.05f, 0.35f)) }
    fun setJoystickScale(v: Float) = updateControls { it.copy(joystickScale = v.coerceIn(0.75f, 1.45f)) }
    fun setJoystickOpacity(v: Float) = updateControls { it.copy(joystickOpacity = v.coerceIn(0.35f, 1.0f)) }
    fun toggleControlAutoFire() = updateControls { it.copy(autoFireEnabled = !it.autoFireEnabled) }
    fun toggleRepositionTouchMode() = updateControls { it.copy(repositionTouchMode = !it.repositionTouchMode) }
    fun toggleTvLargeUi() = updateControls { it.copy(tvLargeUi = !it.tvLargeUi) }
    fun toggleCompatibilityMode() = updateControls { it.copy(compatibilityMode = !it.compatibilityMode) }

    fun toggleUpgradeTreeFromKey() {
        sound.playSelect()
        _upgradeTreeToggleSignal.value += 1
    }

    fun updateMoveJoystickOffset(ox: Float, oy: Float) =
        updateControls { it.copy(moveJoyOffsetX = ox.coerceIn(-120f, 180f), moveJoyOffsetY = oy.coerceIn(-180f, 60f)) }

    fun updateAimJoystickOffset(ox: Float, oy: Float) =
        updateControls { it.copy(aimJoyOffsetX = ox.coerceIn(-180f, 120f), aimJoyOffsetY = oy.coerceIn(-180f, 60f)) }

    fun resetJoystickPositions() =
        updateControls { it.copy(moveJoyOffsetX = 0f, moveJoyOffsetY = 0f, aimJoyOffsetX = 0f, aimJoyOffsetY = 0f, repositionTouchMode = false) }

    fun rebindKey(action: ControlAction, keyCode: Int) =
        updateControls { it.copy(bindings = it.bindings.withKey(action, keyCode)) }

    fun rebindGamepad(action: ControlAction, keyCode: Int) =
        updateControls { it.copy(bindings = it.bindings.withGamepad(action, keyCode)) }

    fun resetControlsToDefault() {
        sound.playSelect()
        updateControls { ControlConfig() }
    }

    fun reloadLatestState(context: Context) {
        sound.playEvolve()
        prefs.migrateIfNeeded()
        _controlConfig.value = prefs.loadControlConfig()
        _inputStatus.value = detectInputDevices(context)
        engine.autoFire = _controlConfig.value.autoFireEnabled
        syncActivePetExpiry()
        _migrationMessage.value = "Refreshed • Schema v$SAVE_SCHEMA_VERSION"
    }

    fun hasActivePurchases(now: Long = System.currentTimeMillis()): Boolean =
        _activeLevelPass.value.isActive(now) || _activePet.value.activeOwnedPets(now).isNotEmpty()

    fun shouldPushCloudBackup(cloud: CloudSaveData?): Boolean {
        val now = System.currentTimeMillis()
        if (!hasActivePurchases(now)) return false
        if (cloud == null) return true
        val localPass = _activeLevelPass.value
        if (localPass.isActive(now) && localPass.activePlan != null) {
            val cloudPassPlan = LevelPassPlan.findByPersistedName(cloud.activePassPlan)
            val cloudPassActive = cloudPassPlan != null && cloud.activePassExpiresAt > now
            if (!cloudPassActive ||
                cloudPassPlan!!.targetLevel < localPass.activePlan.targetLevel ||
                (cloudPassPlan.targetLevel == localPass.activePlan.targetLevel &&
                    cloud.activePassExpiresAt < localPass.expiresAtMillis)
            ) {
                return true
            }
        }
        val localOwned = _activePet.value.activeOwnedMap(now)
        if (localOwned.isNotEmpty()) {
            val cloudOwned = mutableMapOf<String, Long>()
            for (raw in cloud.ownedPetExpiryEntries) {
                val parts = raw.split(":", limit = 3)
                if (parts.size < 2) continue
                val exp = parts[1].toLongOrNull() ?: continue
                cloudOwned[parts[0]] = maxOf(cloudOwned[parts[0]] ?: 0L, exp)
            }
            for ((petId, entry) in localOwned) {
                val cloudExp = cloudOwned[petId] ?: 0L
                if (entry.expiresAtMillis > cloudExp) return true
            }
        }
        return false
    }

    fun exportCloudSaveData(uid: String): CloudSaveData {
        val now = System.currentTimeMillis()
        val petState = _activePet.value
        val activeEntries = petState.activeOwnedPets(now).map { entry ->
            val safeSource = entry.activationSource.replace(":", " ").trim().ifEmpty { "ACTIVE" }.take(24)
            "${entry.pet.id}:${entry.expiresAtMillis}:$safeSource"
        }
        val passState = _activeLevelPass.value
        val hasActivePass = passState.isActive(now) && passState.activePlan != null
        return CloudSaveData(
            uid = uid,
            playerName = _playerName.value.trim().ifEmpty { "Player" }.take(20),
            bestScore = prefs.getInt("best_score", 0).coerceAtLeast(engine.bestScore),
            scrap = _scrap.value,
            trophies = _trophies.value,
            dailyKills = _dailyKills.value,
            dailyKey = todayKey,
            selectedClan = _selectedClan.value.name,
            equippedChassis = _equippedChassis.value.name,
            equippedTurret = _equippedTurret.value.name,
            equippedGadget = _equippedGadget.value.name,
            unlockedParts = _unlockedParts.value.toList().take(64),
            achievements = _unlockedAchievements.value.toList().take(64),
            equippedPetIds = petState.equippedPets(now).map { it.id }.take(MAX_EQUIPPED_PETS),
            ownedPetExpiryEntries = activeEntries.take(PetTankType.entries.size),
            activePassPlan = if (hasActivePass) passState.activePlan!!.name else "",
            activePassExpiresAt = if (hasActivePass) passState.expiresAtMillis else 0L
        )
    }

    fun applyCloudSaveData(data: CloudSaveData) {
        val now = System.currentTimeMillis()
        val maxPetAllowed = now + MAX_PASS_STACK_DURATION_MS + 10L * 60_000L

        val mergedName = data.playerName.trim().ifEmpty { _playerName.value }.take(20)
        val mergedBest = maxOf(prefs.getInt("best_score", 0), engine.bestScore, data.bestScore)
        val mergedScrap = maxOf(_scrap.value, data.scrap)
        val mergedTrophies = maxOf(_trophies.value, data.trophies)
        val mergedDailyKills = if (data.dailyKey == todayKey) maxOf(_dailyKills.value, data.dailyKills) else _dailyKills.value
        val mergedUnlockedParts = (_unlockedParts.value + data.unlockedParts).take(64).toSet()
        val mergedAchievements = (_unlockedAchievements.value + data.achievements).take(64).toSet()

        val mergedClan = ClanId.entries.firstOrNull { it.name == data.selectedClan } ?: _selectedClan.value
        val mergedChassis = GarageChassis.entries.firstOrNull { it.name == data.equippedChassis } ?: _equippedChassis.value
        val mergedTurret = GarageTurret.entries.firstOrNull { it.name == data.equippedTurret } ?: _equippedTurret.value
        val mergedGadget = GarageGadget.entries.firstOrNull { it.name == data.equippedGadget } ?: _equippedGadget.value

        val ownedMap = _activePet.value.activeOwnedMap(now).toMutableMap()
        for (raw in data.ownedPetExpiryEntries) {
            val parts = raw.split(":", limit = 3)
            if (parts.size < 2) continue
            val pet = PetTankType.findById(parts[0]) ?: continue
            val exp = parts[1].toLongOrNull() ?: continue
            if (exp <= now || exp > maxPetAllowed) continue
            val src = parts.getOrNull(2)?.ifBlank { "CLOUD" } ?: "CLOUD"
            val existing = ownedMap[pet.id]
            if (existing == null || exp > existing.expiresAtMillis) {
                ownedMap[pet.id] = OwnedPetEntry(pet = pet, expiresAtMillis = exp, activationSource = src)
            }
        }
        val mergedEquipped = (data.equippedPetIds + _activePet.value.equippedPetIds)
            .distinct()
            .filter { ownedMap.containsKey(it) }
            .take(MAX_EQUIPPED_PETS)
            .toMutableList()
        if (mergedEquipped.isEmpty() && ownedMap.isNotEmpty()) {
            for (pet in PetTankType.entries) {
                if (mergedEquipped.size >= MAX_EQUIPPED_PETS) break
                if (ownedMap.containsKey(pet.id)) mergedEquipped.add(pet.id)
            }
        }
        val nextPets = ActivePetState(ownedPets = ownedMap, equippedPetIds = mergedEquipped)

        // Merge Level Pass / Combo monotonically (never downgrade or wipe an active plan)
        val localPass = _activeLevelPass.value
        val localPassValid = localPass.isActive(now) && localPass.activePlan != null
        val cloudPlan = LevelPassPlan.findByPersistedName(data.activePassPlan)
        val cloudPassValid = cloudPlan != null &&
            data.activePassExpiresAt > now &&
            AppSecurityGuard.isPassExpiryWithinBounds(data.activePassExpiresAt, now)
        val mergedPass = when {
            !localPassValid && cloudPassValid -> ActiveLevelPassState(cloudPlan, data.activePassExpiresAt)
            localPassValid && cloudPassValid -> {
                val lp = localPass.activePlan!!
                val cp = cloudPlan!!
                when {
                    cp.targetLevel > lp.targetLevel -> ActiveLevelPassState(cp, data.activePassExpiresAt)
                    cp.targetLevel == lp.targetLevel && data.activePassExpiresAt > localPass.expiresAtMillis ->
                        ActiveLevelPassState(cp, data.activePassExpiresAt)
                    else -> localPass
                }
            }
            else -> localPass
        }

        _playerName.value = mergedName
        engine.playerName = mergedName
        engine.bestScore = mergedBest
        _scrap.value = mergedScrap
        _trophies.value = mergedTrophies
        _dailyKills.value = mergedDailyKills
        _unlockedParts.value = mergedUnlockedParts
        _unlockedAchievements.value = mergedAchievements
        _selectedClan.value = mergedClan
        _equippedChassis.value = mergedChassis
        _equippedTurret.value = mergedTurret
        _equippedGadget.value = mergedGadget
        _activePet.value = nextPets
        engine.setActivePets(nextPets.equippedPets(now))
        persistPetState(nextPets)

        val editor = prefs.edit()
            .putString("player_name", mergedName)
            .putInt("best_score", mergedBest)
            .putInt("scrap_coins", mergedScrap)
            .putInt("trophies", mergedTrophies)
            .putInt("daily_key", todayKey)
            .putInt("daily_kills", mergedDailyKills)
            .putStringSet("garage_unlocked", mergedUnlockedParts)
            .putStringSet("achievements", mergedAchievements)
            .putString("selected_clan", mergedClan.name)
            .putString("garage_chassis", mergedChassis.name)
            .putString("garage_turret", mergedTurret.name)
            .putString("garage_gadget", mergedGadget.name)

        if (mergedPass.isActive(now) && mergedPass.activePlan != null) {
            _activeLevelPass.value = mergedPass
            _startLevel.value = mergedPass.activePlan.targetLevel
            editor.putString("active_pass_plan", mergedPass.activePlan.name)
                .putLong("active_pass_expires_at", mergedPass.expiresAtMillis)
                .putInt("start_level", mergedPass.activePlan.targetLevel)
        }
        editor.apply()
    }

    fun exportPlayerUserData(uid: String): PlayerUserData {
        return PlayerUserData(
            uid = uid,
            displayName = _playerName.value.trim().ifEmpty { "Player" }.take(20),
            bestScore = prefs.getInt("best_score", 0).coerceAtLeast(engine.bestScore).coerceIn(0, 10_000_000),
            level = maxOf(_startLevel.value, _hud.value.level).coerceIn(0, 60),
            selectedTankClass = _hud.value.tankClass.name,
            scrap = _scrap.value.coerceIn(0, 10_000_000),
            trophies = _trophies.value.coerceIn(0, 10_000_000),
            dailyKills = _dailyKills.value.coerceIn(0, 100_000),
            selectedClan = _selectedClan.value.name
        )
    }

    fun applyPlayerUserData(data: PlayerUserData) {
        val mergedName = data.displayName.trim().ifEmpty { _playerName.value }.take(20)
        val mergedBest = maxOf(prefs.getInt("best_score", 0), engine.bestScore, data.bestScore)
        val mergedScrap = maxOf(_scrap.value, data.scrap)
        val mergedTrophies = maxOf(_trophies.value, data.trophies)
        val mergedDailyKills = maxOf(_dailyKills.value, data.dailyKills)
        val mergedClan = ClanId.entries.firstOrNull { it.name == data.selectedClan } ?: _selectedClan.value

        _playerName.value = mergedName
        engine.playerName = mergedName
        engine.bestScore = mergedBest
        _scrap.value = mergedScrap
        _trophies.value = mergedTrophies
        _dailyKills.value = mergedDailyKills
        _selectedClan.value = mergedClan

        prefs.edit()
            .putString("player_name", mergedName)
            .putInt("best_score", mergedBest)
            .putInt("scrap_coins", mergedScrap)
            .putInt("trophies", mergedTrophies)
            .putInt("daily_kills", mergedDailyKills)
            .putString("selected_clan", mergedClan.name)
            .apply()
        saveEncryptedLocalBackup()
    }

    /**
     * Saves an AES/GCM Keystore-encrypted backup of profile, scores, pets, and unlocks
     * locally so offline progress survives app restarts even without cloud connectivity.
     */
    fun saveEncryptedLocalBackup(uid: String = "local") {
        runCatching {
            val snap = exportCloudSaveData(uid)
            val obj = org.json.JSONObject().apply {
                put("playerName", snap.playerName)
                put("bestScore", snap.bestScore)
                put("scrap", snap.scrap)
                put("trophies", snap.trophies)
                put("dailyKills", snap.dailyKills)
                put("dailyKey", snap.dailyKey)
                put("selectedClan", snap.selectedClan)
                put("equippedChassis", snap.equippedChassis)
                put("equippedTurret", snap.equippedTurret)
                put("equippedGadget", snap.equippedGadget)
                put("unlockedParts", org.json.JSONArray(snap.unlockedParts))
                put("achievements", org.json.JSONArray(snap.achievements))
                put("equippedPetIds", org.json.JSONArray(snap.equippedPetIds))
                put("ownedPetExpiryEntries", org.json.JSONArray(snap.ownedPetExpiryEntries))
                put("activePassPlan", snap.activePassPlan)
                put("activePassExpiresAt", snap.activePassExpiresAt)
                put("muted", _soundMuted.value)
                put("gameMode", _gameMode.value.name)
                put("arenaTheme", _arenaTheme.value.name)
                _aiOrbFraction.value?.let { (xf, yf) ->
                    put("aiOrbXFrac", xf.toDouble())
                    put("aiOrbYFrac", yf.toDouble())
                }
            }
            prefs.putEncryptedString("enc_progress_backup_v1", obj.toString())
        }
    }

    fun restoreEncryptedLocalBackupIfPresent() {
        runCatching {
            val raw = prefs.getEncryptedString("enc_progress_backup_v1", null) ?: return
            val obj = org.json.JSONObject(raw)
            fun org.json.JSONObject.optStringList(key: String): List<String> {
                val arr = optJSONArray(key) ?: return emptyList()
                return buildList {
                    for (i in 0 until arr.length()) {
                        val s = arr.optString(i, "")
                        if (s.isNotBlank()) add(s)
                    }
                }
            }
            val data = CloudSaveData(
                uid = "local",
                playerName = obj.optString("playerName", _playerName.value),
                bestScore = obj.optInt("bestScore", 0),
                scrap = obj.optInt("scrap", 0),
                trophies = obj.optInt("trophies", 0),
                dailyKills = obj.optInt("dailyKills", 0),
                dailyKey = obj.optInt("dailyKey", todayKey),
                selectedClan = obj.optString("selectedClan", _selectedClan.value.name),
                equippedChassis = obj.optString("equippedChassis", _equippedChassis.value.name),
                equippedTurret = obj.optString("equippedTurret", _equippedTurret.value.name),
                equippedGadget = obj.optString("equippedGadget", _equippedGadget.value.name),
                unlockedParts = obj.optStringList("unlockedParts"),
                achievements = obj.optStringList("achievements"),
                equippedPetIds = obj.optStringList("equippedPetIds"),
                ownedPetExpiryEntries = obj.optStringList("ownedPetExpiryEntries"),
                activePassPlan = obj.optString("activePassPlan", ""),
                activePassExpiresAt = obj.optLong("activePassExpiresAt", 0L)
            )
            applyCloudSaveData(data)
            if (_aiOrbFraction.value == null && obj.has("aiOrbXFrac") && obj.has("aiOrbYFrac")) {
                val xf = obj.optDouble("aiOrbXFrac", 1.0).toFloat().coerceIn(0f, 1f)
                val yf = obj.optDouble("aiOrbYFrac", 0.84).toFloat().coerceIn(0f, 1f)
                saveAiOrbFraction(xf, yf)
            }
        }
    }

    private val _aiOrbFraction = MutableStateFlow(prefs.loadAiOrbFraction())
    val aiOrbFraction: StateFlow<Pair<Float, Float>?> = _aiOrbFraction.asStateFlow()

    fun loadAiOrbFraction(): Pair<Float, Float>? = _aiOrbFraction.value ?: prefs.loadAiOrbFraction()

    fun saveAiOrbFraction(xFrac: Float, yFrac: Float) {
        val clamped = xFrac.coerceIn(0f, 1f) to yFrac.coerceIn(0f, 1f)
        _aiOrbFraction.value = clamped
        prefs.saveAiOrbFraction(clamped.first, clamped.second)
    }

    override fun onCleared() {
        super.onCleared()
        micMonitor.stop()
        sound.release()
    }
}
