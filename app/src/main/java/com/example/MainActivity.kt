package com.example

import android.content.Intent
import android.hardware.input.InputManager
import android.os.Bundle
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.game.diepio.AccountActionAuthDialog
import com.example.game.diepio.CloudSaveDialog
import com.example.game.diepio.CloudSaveRepository
import com.example.game.diepio.UserProfileRepository
import com.example.game.diepio.CreatorAspectGuideOverlay
import com.example.game.diepio.CreatorFloatingControlBar
import com.example.game.diepio.CreatorRewardsDialog
import com.example.game.diepio.CreatorStreamStudioDialog
import com.example.game.diepio.DiepPhase
import com.example.game.diepio.DiepScreen
import com.example.game.diepio.ControlAction
import com.example.game.diepio.DiepViewModel
import com.example.game.diepio.DisplayRefreshHelper
import com.example.game.diepio.GameMode
import com.example.game.diepio.PendingAccountAction
import com.example.game.diepio.StatKind
import com.example.game.diepio.TeamChatMessage
import com.example.game.diepio.TeamColor
import kotlin.math.abs
import com.example.game.multiplayer.ChatPeer
import com.example.game.multiplayer.MultiplayerLobbyDialog
import com.example.game.diepio.InputMode
import com.example.game.multiplayer.MultiplayerRepository
import com.example.game.multiplayer.MultiplayerViewModel
import com.example.game.multiplayer.RecordedVoiceClip
import com.example.game.multiplayer.RoomStatus
import com.example.game.multiplayer.authStateFlow
import com.example.game.multiplayer.signOut
import com.example.game.security.AccountBannedOverlay
import com.example.game.security.AppSecurityGuard
import com.example.game.security.BannedPlayer
import com.example.game.security.OwnerSecurityCenterDialog
import com.example.game.security.SecurityAiViewModel
import com.example.game.security.SecurityReport
import com.example.game.security.SecurityRepository
import com.example.game.security.configureAppCheck
import com.example.game.security.isOwnerAccount
import com.example.game.ai.CapturedFeedback
import com.example.game.ai.GameGuideAiViewModel
import com.example.game.ai.GameGuideFloatingPill
import com.example.game.ai.GameGuideOverlayDialog
import com.example.game.ai.GameGuideVoiceController
import com.example.game.ai.OwnerFeedbackInboxDialog
import com.example.game.ai.PlayerFeedbackItem
import com.example.game.ai.PlayerFeedbackRepository
import com.example.game.session.ConnectivityMonitor
import com.example.ui.theme.WildClashTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity(), InputManager.InputDeviceListener {
    private var incomingInviteCode by mutableStateOf<String?>(null)
    private var activeDiepVm: DiepViewModel? = null
    private val pressedKeys = HashSet<Int>()
    private var inputManager: InputManager? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure Firebase App Check with launch intent before any UI, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)
        incomingInviteCode = extractInviteRoomCode(intent)
        inputManager = getSystemService(INPUT_SERVICE) as? InputManager
        inputManager?.registerInputDeviceListener(this, null)
        enableEdgeToEdge()
        setContent {
            WildClashTheme {
                val context = LocalContext.current
                val scope = rememberCoroutineScope()
                val credentialManager = remember(context) { CredentialManager.create(context) }

                val currentUser by Firebase.auth.authStateFlow()
                    .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

                var showLobbyOverlay by remember { mutableStateOf(false) }
                var showSecurityCenter by remember { mutableStateOf(false) }
                var securityStatusMsg by remember { mutableStateOf<String?>(null) }
                var pendingAccountAction by remember { mutableStateOf<PendingAccountAction?>(null) }
                var showCloudSaveDialog by remember { mutableStateOf(false) }
                var cloudSaveBusy by remember { mutableStateOf(false) }
                var cloudSaveStatus by remember { mutableStateOf<String?>(null) }
                var guestNotice by remember { mutableStateOf<String?>(null) }
                var launchedRoomCode by remember { mutableStateOf<String?>(null) }
                var pendingInvite by remember { mutableStateOf<String?>(null) }
                val localTeamChat = remember { mutableStateListOf<TeamChatMessage>() }
                val mpBridge = remember { MpChatBridge() }
                var localMsgSeq by remember { mutableStateOf(0) }

                LaunchedEffect(currentUser?.uid) {
                    if (currentUser == null) {
                        mpBridge.clear()
                    }
                }

                val sharedFirestore = remember(context) {
                    val dbId = context.getString(R.string.firestore_database_id)
                    FirebaseFirestore.getInstance(dbId)
                }
                val securityRepo = remember(sharedFirestore) {
                    SecurityRepository(sharedFirestore)
                }
                val cloudSaveRepo = remember(sharedFirestore) {
                    CloudSaveRepository(sharedFirestore)
                }
                val userProfileRepo = remember(context) {
                    UserProfileRepository.create(context)
                }
                val feedbackRepo = remember(sharedFirestore) {
                    PlayerFeedbackRepository(sharedFirestore)
                }
                val isOwner = remember(currentUser) { isOwnerAccount(currentUser) }
                var myBan by remember { mutableStateOf<BannedPlayer?>(null) }
                var ownerReports by remember { mutableStateOf<List<SecurityReport>>(emptyList()) }
                var ownerBannedPlayers by remember { mutableStateOf<List<BannedPlayer>>(emptyList()) }
                var ownerFeedbackItems by remember { mutableStateOf<List<PlayerFeedbackItem>>(emptyList()) }
                var showOwnerInbox by remember { mutableStateOf(false) }

                LaunchedEffect(currentUser?.uid) {
                    val uid = currentUser?.uid
                    if (uid == null) {
                        myBan = null
                    } else {
                        securityRepo.observeMyBanStatus(uid).collect { myBan = it }
                    }
                }

                LaunchedEffect(isOwner) {
                    if (!isOwner) {
                        ownerReports = emptyList()
                        ownerBannedPlayers = emptyList()
                        ownerFeedbackItems = emptyList()
                        showSecurityCenter = false
                        showOwnerInbox = false
                    } else {
                        launch {
                            securityRepo.observeReportsForOwner().collect { ownerReports = it }
                        }
                        launch {
                            securityRepo.observeBannedPlayersForOwner().collect { ownerBannedPlayers = it }
                        }
                        launch {
                            feedbackRepo.observeAllForOwner().collect { ownerFeedbackItems = it }
                        }
                    }
                }

                LaunchedEffect(incomingInviteCode, currentUser?.uid) {
                    val code = incomingInviteCode
                    if (!code.isNullOrBlank()) {
                        pendingInvite = code
                        incomingInviteCode = null
                        if (currentUser != null) {
                            showLobbyOverlay = true
                        } else {
                            guestNotice = "Room invite $code received — tap Cloud Save to sign in for Squad."
                        }
                    }
                }

                LaunchedEffect(guestNotice) {
                    if (guestNotice != null) {
                        delay(3500L)
                        guestNotice = null
                    }
                }

                // Guest Mode launches immediately with zero automatic sign-in prompts.
                // Sign-in is strictly triggered only by Shop purchases or Cloud Save.

                val vm: DiepViewModel = viewModel()
                val connectivityMonitor = remember(context) { ConnectivityMonitor(context) }
                val networkReachability by connectivityMonitor.reachability.collectAsStateWithLifecycle()

                DisposableEffect(connectivityMonitor) {
                    connectivityMonitor.start()
                    onDispose { connectivityMonitor.stop() }
                }

                LaunchedEffect(networkReachability) {
                    vm.onNetworkReachabilityChanged(networkReachability)
                }

                val phase by vm.phase.collectAsStateWithLifecycle()
                val hud by vm.hud.collectAsStateWithLifecycle()
                val gameMode by vm.gameMode.collectAsStateWithLifecycle()
                val preferredTeam by vm.preferredTeam.collectAsStateWithLifecycle()
                val startLevel by vm.startLevel.collectAsStateWithLifecycle()
                val activeSkill by vm.activeSkill.collectAsStateWithLifecycle()
                val arenaTheme by vm.arenaTheme.collectAsStateWithLifecycle()
                val squadRole by vm.squadRole.collectAsStateWithLifecycle()
                val scrap by vm.scrap.collectAsStateWithLifecycle()
                val trophies by vm.trophies.collectAsStateWithLifecycle()
                val equippedChassis by vm.equippedChassis.collectAsStateWithLifecycle()
                val equippedTurret by vm.equippedTurret.collectAsStateWithLifecycle()
                val equippedGadget by vm.equippedGadget.collectAsStateWithLifecycle()
                val unlockedParts by vm.unlockedParts.collectAsStateWithLifecycle()
                val selectedClan by vm.selectedClan.collectAsStateWithLifecycle()
                val clanPoints by vm.clanPoints.collectAsStateWithLifecycle()
                val dailyKills by vm.dailyKills.collectAsStateWithLifecycle()
                val playerName by vm.playerName.collectAsStateWithLifecycle()
                val soundMuted by vm.soundMuted.collectAsStateWithLifecycle()
                val deathReport by vm.deathReport.collectAsStateWithLifecycle()
                val unlockedAchievements by vm.unlockedAchievements.collectAsStateWithLifecycle()
                val graphicsConfig by vm.graphicsConfig.collectAsStateWithLifecycle()
                val hardwareInfo by vm.hardwareInfo.collectAsStateWithLifecycle()
                val selectedCountry by vm.selectedCountry.collectAsStateWithLifecycle()
                val activeLevelPass by vm.activeLevelPass.collectAsStateWithLifecycle()
                val respawnAdState by vm.respawnAdState.collectAsStateWithLifecycle()
                val activePet by vm.activePet.collectAsStateWithLifecycle()
                val creatorProfile by vm.creatorProfile.collectAsStateWithLifecycle()
                val showCreatorVerifyPrompt by vm.showCreatorVerifyPrompt.collectAsStateWithLifecycle()
                val isStreamLive by vm.streamState.collectAsStateWithLifecycle()
                val petAdState by vm.petAdState.collectAsStateWithLifecycle()
                val worldCoins by vm.worldCoins.collectAsStateWithLifecycle()
                val seasonalState by vm.seasonalState.collectAsStateWithLifecycle()
                val friendParty by vm.friendParty.collectAsStateWithLifecycle()
                val lowDataMode by vm.lowDataMode.collectAsStateWithLifecycle()
                LaunchedEffect(vm) {
                    vm.restoreEncryptedLocalBackupIfPresent()
                }
                LaunchedEffect(currentUser) {
                    vm.syncFriendAuthStatus(currentUser != null)
                }
                val purchaseBackupVersion by vm.purchaseBackupVersion.collectAsStateWithLifecycle()
                LaunchedEffect(currentUser?.uid) {
                    val uid = currentUser?.uid
                    if (uid != null) {
                        userProfileRepo.readPlayerData().onSuccess { profile ->
                            if (profile != null) {
                                vm.applyPlayerUserData(profile)
                            }
                        }
                        cloudSaveRepo.loadProgress().onSuccess { saved ->
                            val shouldPushLocalPurchases = vm.shouldPushCloudBackup(saved)
                            if (saved != null) {
                                vm.applyCloudSaveData(saved)
                                vm.saveEncryptedLocalBackup(uid)
                            }
                            if (shouldPushLocalPurchases) {
                                cloudSaveRepo.saveProgress(vm.exportCloudSaveData(uid))
                            }
                        }
                    }
                }
                LaunchedEffect(purchaseBackupVersion, currentUser?.uid) {
                    val uid = currentUser?.uid
                    if (purchaseBackupVersion > 0 && uid != null) {
                        vm.saveEncryptedLocalBackup(uid)
                        cloudSaveRepo.saveProgress(vm.exportCloudSaveData(uid))
                    }
                }
                var lastTrackedPhase by remember { mutableStateOf(phase) }
                LaunchedEffect(phase, currentUser?.uid) {
                    val leftMatch = lastTrackedPhase == DiepPhase.PLAYING &&
                        (phase == DiepPhase.DEAD || phase == DiepPhase.TITLE)
                    lastTrackedPhase = phase
                    if (leftMatch) {
                        val uid = currentUser?.uid
                        vm.saveEncryptedLocalBackup(uid ?: "local")
                        if (uid != null) {
                            scope.launch {
                                cloudSaveRepo.saveProgress(vm.exportCloudSaveData(uid))
                                userProfileRepo.savePlayerData(vm.exportPlayerUserData(uid))
                            }
                        }
                    }
                }
                val controlConfig by vm.controlConfig.collectAsStateWithLifecycle()
                val sandboxConfig by vm.sandboxConfig.collectAsStateWithLifecycle()
                val inputStatus by vm.inputStatus.collectAsStateWithLifecycle()
                val migrationMessage by vm.migrationMessage.collectAsStateWithLifecycle()
                val upgradeTreeSignal by vm.upgradeTreeToggleSignal.collectAsStateWithLifecycle()
                activeDiepVm = vm

                LaunchedEffect(securityRepo) {
                    vm.engine.onCheatDetected = { threat ->
                        scope.launch {
                            securityRepo.submitAntiCheatReport(threat)
                        }
                    }
                }

                // Unlock 90Hz / 120Hz / 144Hz display mode on modern phones while keeping native resolution crisp
                LaunchedEffect(graphicsConfig.fpsTarget) {
                    DisplayRefreshHelper.applyPreferredRefreshRate(window, graphicsConfig.fpsTarget)
                }

                BackHandler(enabled = phase != DiepPhase.TITLE && !showLobbyOverlay) {
                    when (phase) {
                        DiepPhase.PLAYING, DiepPhase.PAUSED -> vm.togglePause()
                        DiepPhase.DEAD -> vm.returnToTitle()
                        DiepPhase.TITLE -> Unit
                    }
                }

                DiepScreen(
                    engine = vm.engine,
                    phase = phase,
                    hud = hud,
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
                    playerName = playerName,
                    soundMuted = soundMuted,
                    deathReport = deathReport,
                    unlockedAchievements = unlockedAchievements,
                    onSelectMode = vm::selectMode,
                    onSelectTeam = vm::selectTeam,
                    onSelectStartLevel = vm::selectStartLevel,
                    onSelectSkill = vm::selectSkill,
                    onSelectTheme = vm::selectTheme,
                    onSelectSquadRole = vm::selectSquadRole,
                    onSelectChassis = vm::selectOrUnlockChassis,
                    onSelectTurret = vm::selectOrUnlockTurret,
                    onSelectGadget = vm::selectOrUnlockGadget,
                    onSelectClan = vm::selectClan,
                    onNameChange = vm::updatePlayerName,
                    onPlay = {
                        launchedRoomCode = null
                        vm.startPlay()
                    },
                    onTogglePause = vm::togglePause,
                    onReturnTitle = {
                        launchedRoomCode = null
                        vm.returnToTitle()
                    },
                    onToggleMute = vm::toggleMute,
                    onMoveInput = vm::setMoveInput,
                    onAimFire = vm::setAimAndFire,
                    onUpgradeStat = vm::upgradeStat,
                    onQueueMaxStat = vm::toggleQueueMaxStat,
                    onUpgradeClass = vm::upgradeClass,
                    onSelectBodyUpgrade = vm::selectBodyUpgrade,
                    onSelectLv60Pet = vm::selectLevel60Pet,
                    onPickModifier = vm::pickAmmoModifier,
                    onTriggerSkill = vm::triggerActiveSkill,
                    onToggleAutoFire = vm::toggleAutoFire,
                    onToggleAutoSpin = vm::toggleAutoSpin,
                    onToggleDroneRepel = vm::toggleDroneRepel,
                    onToggleCreatorMode = vm::toggleCreatorMode,
                    onStartCreatorMode = {
                        launchedRoomCode = null
                        vm.startCreatorPlay()
                    },
                    onOpenCreatorRewards = vm::openCreatorRewards,
                    creatorProfile = creatorProfile,
                    showCreatorVerifyPrompt = showCreatorVerifyPrompt,
                    onVerifyCreator = vm::verifyCreator,
                    onUnlinkCreator = vm::clearCreatorVerification,
                    onDismissCreatorPrompt = vm::dismissCreatorVerification,
                    onOpenStreamStudio = vm::openStreamStudio,
                    isStreamLive = isStreamLive.isLive,
                    onSandboxSelectTank = vm::selectTankSandbox,
                    onSandboxCycleTank = vm::cycleTankSandbox,
                    onSandboxToggleGodMode = vm::toggleGodMode,
                    onSandboxToggleCelestial = vm::activateCelestialSandbox,
                    onSandboxRollMods = vm::openSandboxModifierRoll,
                    onSandboxMaxStats = vm::maxAllStats,
                    onSandboxResetStats = vm::resetAllStats,
                    onSandboxSelectColor = vm::setSandboxTankColor,
                    onSandboxSpawnBot = vm::spawnDummyBot,
                    onSandboxSpawnBoss = vm::spawnSandboxBoss,
                    onSandboxSelfDestruct = vm::selfDestructSandbox,
                    onSandboxSpawnAlpha = vm::spawnAlphaNearPlayer,
                    onSandboxClearBots = vm::clearDummyBots,
                    sandboxConfig = sandboxConfig,
                    onSandboxBotCountChange = vm::setSandboxBotCount,
                    onSandboxDifficultyChange = vm::setSandboxBotDifficulty,
                    onSandboxBehaviorChange = vm::setSandboxBotBehavior,
                    onSandboxUnlimitedHealthChange = vm::setSandboxUnlimitedHealth,
                    onSandboxSpeedMultiplierChange = vm::setSandboxSpeedMultiplier,
                    onSandboxBulletPowerChange = vm::setSandboxBulletPower,
                    onSandboxResetDefaults = vm::resetSandboxConfig,
                    onShareChallenge = { score, seed -> vm.shareChallengeLink(context, score, seed) },
                    isSignedIn = currentUser != null,
                    activeRoomCode = hud.multiplayerRoomCode,
                    onOpenMultiplayer = {
                        if (currentUser != null) {
                            showLobbyOverlay = true
                        } else {
                            guestNotice = "Guest Mode active — use Cloud Save to sign in for online Squad."
                        }
                    },
                    onOpenCloudSave = {
                        if (currentUser != null) {
                            cloudSaveStatus = null
                            showCloudSaveDialog = true
                        } else {
                            pendingAccountAction = PendingAccountAction.OpenCloudSave
                        }
                    },
                    guestNotice = guestNotice,
                    graphicsConfig = graphicsConfig,
                    hardwareInfo = hardwareInfo,
                    onSelectGraphicsQuality = vm::selectGraphicsQuality,
                    onSelectFpsTarget = vm::selectFpsTarget,
                    onSelectRenderClarity = vm::selectRenderClarity,
                    onToggleShowFps = vm::toggleShowFps,
                    onAutoTuneGraphics = vm::autoTuneGraphics,
                    selectedCountry = selectedCountry,
                    botPool = vm.countryBotPool,
                    onSelectCountry = vm::selectCountry,
                    chatMessages = if (hud.isMultiplayer && hud.multiplayerRoomCode.isNotEmpty()) mpBridge.chatMessages else localTeamChat,
                    onSendChatMessage = { text ->
                        val clean = text.trim()
                        if (clean.isNotEmpty()) {
                            val sender = mpBridge.chatSender
                            if (hud.isMultiplayer && hud.multiplayerRoomCode.isNotEmpty() && sender != null) {
                                sender(clean)
                            } else {
                                val team = hud.playerTeam ?: preferredTeam
                                localMsgSeq++
                                localTeamChat.add(
                                    TeamChatMessage(
                                        id = "local_$localMsgSeq",
                                        senderName = playerName.ifBlank { "You" }.take(20),
                                        teamName = team.name,
                                        text = clean.take(140),
                                        isMine = true,
                                        isBot = false
                                    )
                                )
                                val reply = when (clean.uppercase()) {
                                    "HELP!" -> "On my way!"
                                    "ATTACK!" -> "Moving in to attack!"
                                    "DEFEND BASE" -> "Heading back to base!"
                                    "GROUP UP" -> "Grouping up with you!"
                                    "NICE!" -> "Thanks!"
                                    "GG!" -> "Good game!"
                                    else -> null
                                }
                                if (reply != null && hud.gameMode.activeTeams().isNotEmpty()) {
                                    localMsgSeq++
                                    localTeamChat.add(
                                        TeamChatMessage(
                                            id = "local_bot_$localMsgSeq",
                                            senderName = "${team.label} Ally",
                                            teamName = team.name,
                                            text = reply,
                                            isMine = false,
                                            isBot = true
                                        )
                                    )
                                }
                                while (localTeamChat.size > 40) localTeamChat.removeAt(0)
                            }
                        }
                    },
                    chatRosterPeers = mpBridge.chatRosterPeers,
                    activeDmPeer = if (hud.isMultiplayer && hud.multiplayerRoomCode.isNotEmpty()) mpBridge.activeDmPeer else mpBridge.localActiveDmPeer,
                    directChatMessages = if (hud.isMultiplayer && hud.multiplayerRoomCode.isNotEmpty()) mpBridge.directMessages else mpBridge.currentLocalDirectMessages(),
                    isVoiceUploading = mpBridge.voiceUploading,
                    chatError = mpBridge.chatError,
                    onClearChatError = { mpBridge.clearChatError?.invoke() },
                    onOpenDirectChat = { peer ->
                        if (hud.isMultiplayer && hud.multiplayerRoomCode.isNotEmpty() && mpBridge.openDirectChat != null) {
                            mpBridge.openDirectChat?.invoke(peer)
                        } else {
                            mpBridge.localActiveDmPeer = peer
                        }
                    },
                    onCloseDirectChat = {
                        if (hud.isMultiplayer && hud.multiplayerRoomCode.isNotEmpty() && mpBridge.closeDirectChat != null) {
                            mpBridge.closeDirectChat?.invoke()
                        } else {
                            mpBridge.localActiveDmPeer = null
                        }
                    },
                    onSendDirectMessage = { text ->
                        if (hud.isMultiplayer && hud.multiplayerRoomCode.isNotEmpty() && mpBridge.sendDirectMessage != null) {
                            mpBridge.sendDirectMessage?.invoke(text)
                        } else {
                            mpBridge.appendLocalDirectText(playerName.ifBlank { "You" }, (hud.playerTeam ?: preferredTeam).name, text)
                        }
                    },
                    onSendVoiceClip = { clip ->
                        val sender = mpBridge.sendVoiceClip
                        if (hud.isMultiplayer && hud.multiplayerRoomCode.isNotEmpty() && sender != null) {
                            sender(clip)
                        } else {
                            localMsgSeq++
                            localTeamChat.add(
                                TeamChatMessage(
                                    id = "local_voice_$localMsgSeq",
                                    senderName = playerName.ifBlank { "You" }.take(20),
                                    teamName = (hud.playerTeam ?: preferredTeam).name,
                                    text = "Voice note",
                                    isMine = true,
                                    isBot = false,
                                    type = "voice",
                                    audioUrl = clip.file.absolutePath,
                                    durationMs = clip.durationMs
                                )
                            )
                            while (localTeamChat.size > 40) localTeamChat.removeAt(0)
                        }
                    },
                    onSendDirectVoiceClip = { clip ->
                        val sender = mpBridge.sendDirectVoiceClip
                        if (hud.isMultiplayer && hud.multiplayerRoomCode.isNotEmpty() && sender != null) {
                            sender(clip)
                        } else {
                            mpBridge.appendLocalDirectVoice(playerName.ifBlank { "You" }, (hud.playerTeam ?: preferredTeam).name, clip)
                        }
                    },
                    activeLevelPass = activeLevelPass,
                    respawnAdState = respawnAdState,
                    onPurchaseLevelPass = { plan ->
                        if (currentUser != null) {
                            vm.purchaseLevelPass(plan)
                        } else {
                            pendingAccountAction = PendingAccountAction.BuyLevelPass(plan)
                        }
                    },
                    onClearLevelPass = {},
                    onRespawnWithPenalty = vm::respawnWithPenalty,
                    onRespawnKeepLevelPaid = {
                        if (currentUser != null) {
                            vm.respawnKeepLevelPaid()
                        } else {
                            pendingAccountAction = PendingAccountAction.PaidKeepLevelRespawn
                        }
                    },
                    onWatchAdOrRespawnSameLevel = vm::watchAdOrRespawnSameLevel,
                    isOwner = isOwner,
                    openSecurityAlertCount = ownerReports.count { it.status == "OPEN" },
                    onOpenSecurityCenter = {
                        if (isOwner) {
                            securityStatusMsg = null
                            showSecurityCenter = true
                        }
                    },
                    activePet = activePet,
                    petAdState = petAdState,
                    onBuyPet = { pet ->
                        if (currentUser != null) {
                            vm.buyPetTank(pet)
                        } else {
                            pendingAccountAction = PendingAccountAction.BuyPet(pet)
                        }
                    },
                    onBuyAllPets = {
                        if (currentUser != null) {
                            vm.buyAllPetTanks()
                        } else {
                            pendingAccountAction = PendingAccountAction.BuyAllPets
                        }
                    },
                    onToggleEquipPet = vm::toggleEquipPet,
                    onWatchPetAd = vm::watchPetAd,
                    onClearPet = {},
                    worldCoins = worldCoins,
                    isOnline = networkReachability.isOnline,
                    onUnlockPetWithCoins = vm::unlockPetWithWorldCoins,
                    onTriggerPetSkill = vm::triggerPetSkill,
                    seasonalState = seasonalState,
                    onSelectSeasonalMode = vm::selectSeasonalMode,
                    onStartSeasonalMatch = { mode -> vm.startSeasonalMatch(mode) },
                    onClaimSeasonalReward = { vm.claimPendingSeasonalReward() },
                    friendParty = friendParty,
                    onJoinFriendByUid = vm::joinFriendByUid,
                    onLeaveFriendParty = vm::leaveFriendParty,
                    onRemoveSavedFriend = vm::removeSavedFriend,
                    onShareUidInvite = { targetUid ->
                        vm.shareUidInvite(context, targetUid, hud.multiplayerRoomCode)
                    },
                    onClearFriendFeedback = vm::clearFriendFeedback,
                    lowDataMode = lowDataMode,
                    onToggleLowDataMode = vm::toggleLowDataMode,
                    controlConfig = controlConfig,
                    inputStatus = inputStatus,
                    usingMemoryFallback = vm.isUsingMemoryFallback,
                    migrationMessage = migrationMessage,
                    onSelectInputMode = vm::selectInputMode,
                    onSelectTvControlMethod = vm::selectTvControlMethod,
                    onSensitivityChange = vm::setControlSensitivity,
                    onDeadzoneChange = vm::setControlDeadzone,
                    onJoystickScaleChange = vm::setJoystickScale,
                    onJoystickOpacityChange = vm::setJoystickOpacity,
                    onToggleControlAutoFire = vm::toggleControlAutoFire,
                    onToggleRepositionTouch = vm::toggleRepositionTouchMode,
                    onResetJoystickPositions = vm::resetJoystickPositions,
                    onMoveJoystickOffset = vm::updateMoveJoystickOffset,
                    onAimJoystickOffset = vm::updateAimJoystickOffset,
                    onToggleTvLargeUi = vm::toggleTvLargeUi,
                    onRebindKey = vm::rebindKey,
                    onRebindGamepad = vm::rebindGamepad,
                    onResetControlDefaults = vm::resetControlsToDefault,
                    onToggleCompatibilityMode = vm::toggleCompatibilityMode,
                    onReloadLatestState = { vm.reloadLatestState(context) },
                    onRebindingStateChanged = { vm.isRebindingControl = it },
                    upgradeTreeToggleSignal = upgradeTreeSignal,
                    onOpenOwnerInbox = { showOwnerInbox = true }
                )

                CreatorStreamOverlayHost(vm = vm)
                CreatorRewardsOverlayHost(vm = vm)

                val aiOrbPosFrac by vm.aiOrbFraction.collectAsStateWithLifecycle()
                GameGuideOverlayHost(
                    currentUser = currentUser,
                    playerName = hud.playerName,
                    phase = phase,
                    blockedByOtherOverlay = showLobbyOverlay || showSecurityCenter || showOwnerInbox || showCloudSaveDialog || pendingAccountAction != null,
                    initialOrbPosFrac = aiOrbPosFrac,
                    onSaveOrbPosFrac = vm::saveAiOrbFraction,
                    onCaptureFeedback = { captured ->
                        scope.launch {
                            feedbackRepo.submitFeedback(hud.playerName, captured)
                        }
                    },
                    onOpenAdminInbox = { showOwnerInbox = true },
                    onSignOut = {
                        showOwnerInbox = false
                        showSecurityCenter = false
                        signOut(credentialManager, scope) {
                            guestNotice = "Signed out safely."
                        }
                    }
                )

                if (showOwnerInbox) {
                    OwnerFeedbackInboxDialog(
                        isVerifiedOwner = isOwner,
                        items = ownerFeedbackItems,
                        onToggleReviewed = { id, reviewed ->
                            scope.launch { feedbackRepo.setReviewed(id, reviewed) }
                        },
                        onDeleteItem = { id ->
                            scope.launch { feedbackRepo.deleteFeedback(id) }
                        },
                        onDismiss = { showOwnerInbox = false }
                    )
                }

                val activeBan = myBan
                if (activeBan != null && !isOwner) {
                    AccountBannedOverlay(ban = activeBan)
                }

                if (showSecurityCenter && isOwner) {
                    OwnerSecurityOverlayHost(
                        vm = vm,
                        currentUser = currentUser,
                        ownerReports = ownerReports,
                        ownerBannedPlayers = ownerBannedPlayers,
                        securityRepo = securityRepo,
                        scope = scope,
                        statusMessage = securityStatusMsg,
                        onStatusMessage = { securityStatusMsg = it },
                        onDismiss = { showSecurityCenter = false }
                    )
                }

                // Sign-in prompt is strictly restricted to Shop purchases or Cloud Save only
                val activePendingAction = pendingAccountAction
                if (activePendingAction != null && currentUser == null) {
                    PendingAccountAuthOverlayHost(
                        activePendingAction = activePendingAction,
                        vm = vm,
                        onClearAction = { pendingAccountAction = null },
                        onOpenCloudSave = { msg ->
                            cloudSaveStatus = msg
                            showCloudSaveDialog = true
                        }
                    )
                }

                // Cloud Save & Sync Dialog (only when signed in)
                val signedInUser = currentUser
                if (showCloudSaveDialog && signedInUser != null) {
                    CloudSaveOverlayHost(
                        signedInUser = signedInUser,
                        vm = vm,
                        cloudSaveRepo = cloudSaveRepo,
                        userProfileRepo = userProfileRepo,
                        credentialManager = credentialManager,
                        scope = scope,
                        isBusy = cloudSaveBusy,
                        statusMessage = cloudSaveStatus,
                        onBusyChange = { cloudSaveBusy = it },
                        onStatusChange = { cloudSaveStatus = it },
                        onGuestNotice = { guestNotice = it },
                        onDismiss = { showCloudSaveDialog = false }
                    )
                }

                // Authenticated Multiplayer Lobby & Live Game State Sync (only when already signed in)
                val user = currentUser
                if (user != null) {
                    AuthenticatedMultiplayerHost(
                        user = user,
                        vm = vm,
                        mpBridge = mpBridge,
                        credentialManager = credentialManager,
                        scope = scope,
                        showLobbyOverlay = showLobbyOverlay,
                        onShowLobbyOverlay = { showLobbyOverlay = it },
                        launchedRoomCode = launchedRoomCode,
                        onLaunchedRoomCode = { launchedRoomCode = it },
                        pendingInvite = pendingInvite,
                        onPendingInvite = { pendingInvite = it }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractInviteRoomCode(intent)?.let { code ->
            incomingInviteCode = code
        }
    }

    override fun onDestroy() {
        inputManager?.unregisterInputDeviceListener(this)
        super.onDestroy()
    }

    override fun onInputDeviceAdded(deviceId: Int) {
        activeDiepVm?.refreshInputStatus(this)
    }

    override fun onInputDeviceRemoved(deviceId: Int) {
        activeDiepVm?.refreshInputStatus(this)
    }

    override fun onInputDeviceChanged(deviceId: Int) {
        activeDiepVm?.refreshInputStatus(this)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val vm = activeDiepVm
        if (vm == null || vm.isRebindingControl || vm.phase.value != DiepPhase.PLAYING) {
            return super.dispatchKeyEvent(event)
        }
        val cfg = vm.controlConfig.value
        val detected = vm.inputStatus.value.detectedMode
        val useKb = cfg.usesKeyboard(detected)
        val usePad = cfg.usesGamepad(detected)
        val useRemote = cfg.usesRemoteDpad(detected)
        val b = cfg.bindings
        val code = event.keyCode
        val isDown = event.action == KeyEvent.ACTION_DOWN
        val isUp = event.action == KeyEvent.ACTION_UP
        if (!isDown && !isUp) return super.dispatchKeyEvent(event)

        // Pause / Menu
        if (code == b.keyFor(ControlAction.PAUSE) || code == b.gamepadFor(ControlAction.PAUSE)) {
            if (isDown && event.repeatCount == 0) vm.togglePause()
            return true
        }
        // In Creator Mode, AI bot controls replace keyboard & gamepad inputs
        if (vm.engine.creatorMode) return super.dispatchKeyEvent(event)

        // Ability / Dash (Shift / Gamepad A / LT)
        if ((useKb && (code == b.keyFor(ControlAction.DASH_ABILITY) || code == KeyEvent.KEYCODE_SHIFT_RIGHT)) ||
            (usePad && (code == b.gamepadFor(ControlAction.DASH_ABILITY) || code == KeyEvent.KEYCODE_BUTTON_L2))
        ) {
            if (isDown && event.repeatCount == 0) vm.triggerActiveSkill()
            return true
        }

        // Toggle Auto-Fire (E by default)
        if (useKb && code == b.keyFor(ControlAction.TOGGLE_AUTO_FIRE)) {
            if (isDown && event.repeatCount == 0) vm.toggleControlAutoFire()
            return true
        }

        // Spin / Special (C by default)
        if (useKb && code == b.keyFor(ControlAction.SPIN_SPECIAL)) {
            if (isDown && event.repeatCount == 0) vm.toggleAutoSpin()
            return true
        }

        // Open / Close Tier / Upgrade Tree (T by default)
        if (useKb && code == b.keyFor(ControlAction.UPGRADE_TREE)) {
            if (isDown && event.repeatCount == 0) vm.toggleUpgradeTreeFromKey()
            return true
        }

        // Pet Ability (Q by default / Gamepad RB)
        if ((useKb && code == b.keyFor(ControlAction.PET_SKILL)) ||
            (usePad && code == b.gamepadFor(ControlAction.PET_SKILL))
        ) {
            if (isDown && event.repeatCount == 0) vm.triggerPetSkill()
            return true
        }

        // Quick Stat Upgrades 1-4 (Keyboard 1-4 / Gamepad D-pad)
        if (isDown && event.repeatCount == 0) {
            if (useKb) {
                when (code) {
                    b.keyFor(ControlAction.UPGRADE_1) -> { vm.upgradeStat(StatKind.entries[0]); return true }
                    b.keyFor(ControlAction.UPGRADE_2) -> { vm.upgradeStat(StatKind.entries[1]); return true }
                    b.keyFor(ControlAction.UPGRADE_3) -> { vm.upgradeStat(StatKind.entries[2]); return true }
                    b.keyFor(ControlAction.UPGRADE_4) -> { vm.upgradeStat(StatKind.entries[3]); return true }
                }
            }
            val isPad = (event.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
            if (usePad && isPad) {
                when (code) {
                    b.gamepadFor(ControlAction.UPGRADE_1) -> { vm.upgradeStat(StatKind.entries[0]); return true }
                    b.gamepadFor(ControlAction.UPGRADE_2) -> { vm.upgradeStat(StatKind.entries[1]); return true }
                    b.gamepadFor(ControlAction.UPGRADE_3) -> { vm.upgradeStat(StatKind.entries[2]); return true }
                    b.gamepadFor(ControlAction.UPGRADE_4) -> { vm.upgradeStat(StatKind.entries[3]); return true }
                }
            }
        }

        // Shoot (Space / Enter / TV Center / Gamepad R2)
        if ((useKb && (code == b.keyFor(ControlAction.SHOOT) || code == KeyEvent.KEYCODE_ENTER)) ||
            (usePad && code == b.gamepadFor(ControlAction.SHOOT)) ||
            (useRemote && (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER))
        ) {
            vm.engine.isFiringInput = isDown || cfg.autoFireEnabled
            return true
        }

        // Movement (WASD / Arrow keys when Keyboard enabled, D-pad Arrows when TV Remote enabled)
        val isMoveKey = (useKb && (
            code == b.keyFor(ControlAction.MOVE_UP) ||
            code == b.keyFor(ControlAction.MOVE_DOWN) ||
            code == b.keyFor(ControlAction.MOVE_LEFT) ||
            code == b.keyFor(ControlAction.MOVE_RIGHT) ||
            code == KeyEvent.KEYCODE_DPAD_UP ||
            code == KeyEvent.KEYCODE_DPAD_DOWN ||
            code == KeyEvent.KEYCODE_DPAD_LEFT ||
            code == KeyEvent.KEYCODE_DPAD_RIGHT
        )) || (useRemote && (
            code == KeyEvent.KEYCODE_DPAD_UP ||
            code == KeyEvent.KEYCODE_DPAD_DOWN ||
            code == KeyEvent.KEYCODE_DPAD_LEFT ||
            code == KeyEvent.KEYCODE_DPAD_RIGHT
        ))
        if (isMoveKey) {
            if (isDown) pressedKeys.add(code) else pressedKeys.remove(code)
            var mx = 0f
            var my = 0f
            if ((useKb && b.keyFor(ControlAction.MOVE_LEFT) in pressedKeys) || KeyEvent.KEYCODE_DPAD_LEFT in pressedKeys) mx -= 1f
            if ((useKb && b.keyFor(ControlAction.MOVE_RIGHT) in pressedKeys) || KeyEvent.KEYCODE_DPAD_RIGHT in pressedKeys) mx += 1f
            if ((useKb && b.keyFor(ControlAction.MOVE_UP) in pressedKeys) || KeyEvent.KEYCODE_DPAD_UP in pressedKeys) my -= 1f
            if ((useKb && b.keyFor(ControlAction.MOVE_DOWN) in pressedKeys) || KeyEvent.KEYCODE_DPAD_DOWN in pressedKeys) my += 1f
            vm.setMoveInput(mx * cfg.sensitivity, my * cfg.sensitivity)
            return true
        }

        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        val vm = activeDiepVm
        if (vm == null || vm.isRebindingControl || vm.phase.value != DiepPhase.PLAYING || vm.engine.creatorMode) {
            return super.dispatchGenericMotionEvent(event)
        }
        val cfg = vm.controlConfig.value
        val detected = vm.inputStatus.value.detectedMode
        val src = event.source

        // Gamepad / Joystick axes
        if ((cfg.usesGamepad(detected) || cfg.inputMode == InputMode.AUTO) &&
            (src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK &&
            event.action == MotionEvent.ACTION_MOVE
        ) {
            val dz = cfg.deadzone
            val sens = cfg.sensitivity
            val lx = applyDeadzone(event.getAxisValue(MotionEvent.AXIS_X), dz)
            val ly = applyDeadzone(event.getAxisValue(MotionEvent.AXIS_Y), dz)
            vm.setMoveInput(lx * sens, ly * sens)

            val rx = applyDeadzone(event.getAxisValue(MotionEvent.AXIS_Z), dz)
            val ry = applyDeadzone(event.getAxisValue(MotionEvent.AXIS_RZ), dz)
            val rTrig = event.getAxisValue(MotionEvent.AXIS_RTRIGGER)
            val lTrig = event.getAxisValue(MotionEvent.AXIS_LTRIGGER)
            val aimingRight = (rx * rx + ry * ry) > 0.04f
            if (aimingRight || rTrig > 0.35f) {
                vm.setAimAndFire(true, if (aimingRight) rx else vm.engine.aimX, if (aimingRight) ry else vm.engine.aimY)
            } else {
                vm.setAimAndFire(cfg.autoFireEnabled, vm.engine.aimX, vm.engine.aimY)
            }
            if (lTrig > 0.5f) {
                vm.triggerActiveSkill()
            }
            return true
        }

        // Desktop / TV Mouse hover / aim & buttons
        if (cfg.usesMouse(detected) && (src and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE) {
            val view = window.decorView
            val cx = view.width * 0.5f
            val cy = view.height * 0.5f
            val dx = (event.x - cx)
            val dy = (event.y - cy)
            if (dx * dx + dy * dy > 16f) {
                val len = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                vm.engine.aimX = dx / len
                vm.engine.aimY = dy / len
            }
            val leftPressed = (event.buttonState and MotionEvent.BUTTON_PRIMARY) != 0
            val rightPressed = (event.buttonState and MotionEvent.BUTTON_SECONDARY) != 0
            vm.engine.isFiringInput = leftPressed || cfg.autoFireEnabled
            if (rightPressed) vm.triggerActiveSkill()
            if (event.actionMasked == MotionEvent.ACTION_HOVER_MOVE) return true
        }

        return super.dispatchGenericMotionEvent(event)
    }

    private fun applyDeadzone(value: Float, deadzone: Float): Float =
        if (abs(value) < deadzone) 0f else ((value - if (value > 0) deadzone else -deadzone) / (1f - deadzone)).coerceIn(-1f, 1f)

    private fun extractInviteRoomCode(intent: Intent?): String? {
        val data = intent?.data ?: return null
        val raw = runCatching {
            when {
                (data.scheme == "polyclash" || data.scheme == "tankgrid" || data.scheme == "diepio2" || data.scheme == "deepio2" || data.scheme == "wildclash") &&
                    data.host == "join" -> data.getQueryParameter("room")
                data.scheme == "https" &&
                    (data.host == "polyclash.app" || data.host == "tankgrid.app" || data.host == "diepio2.app" || data.host == "deepio2.app" || data.host == "wildclash.app") ->
                    data.lastPathSegment
                else -> null
            }
        }.getOrNull() ?: return null
        return com.example.game.security.AppSecurityGuard.sanitizeRoomCode(raw)
    }
}

private class MpChatBridge {
    var chatMessages by mutableStateOf<List<TeamChatMessage>>(emptyList())
    var chatSender by mutableStateOf<((String) -> Unit)?>(null)
    var chatRosterPeers by mutableStateOf<List<ChatPeer>>(emptyList())
    var activeDmPeer by mutableStateOf<ChatPeer?>(null)
    var directMessages by mutableStateOf<List<TeamChatMessage>>(emptyList())
    var voiceUploading by mutableStateOf(false)
    var chatError by mutableStateOf<String?>(null)
    var clearChatError by mutableStateOf<(() -> Unit)?>(null)
    var openDirectChat by mutableStateOf<((ChatPeer) -> Unit)?>(null)
    var closeDirectChat by mutableStateOf<(() -> Unit)?>(null)
    var sendDirectMessage by mutableStateOf<((String) -> Unit)?>(null)
    var sendVoiceClip by mutableStateOf<((RecordedVoiceClip) -> Unit)?>(null)
    var sendDirectVoiceClip by mutableStateOf<((RecordedVoiceClip) -> Unit)?>(null)
    var localActiveDmPeer by mutableStateOf<ChatPeer?>(null)
    private var localDmVersion by mutableStateOf(0)
    private var localDmSeq = 0
    private val localDirectThreads = HashMap<String, MutableList<TeamChatMessage>>()

    fun currentLocalDirectMessages(): List<TeamChatMessage> {
        val _v = localDmVersion
        val peer = localActiveDmPeer ?: return emptyList()
        return localDirectThreads[peer.uid]?.toList().orEmpty()
    }

    fun appendLocalDirectText(senderName: String, teamName: String, text: String) {
        val peer = localActiveDmPeer ?: return
        val clean = text.trim()
        if (clean.isEmpty()) return
        val list = localDirectThreads.getOrPut(peer.uid) { mutableListOf() }
        localDmSeq++
        list.add(
            TeamChatMessage(
                id = "local_dm_$localDmSeq",
                senderName = senderName.take(20),
                teamName = teamName,
                text = clean.take(140),
                isMine = true,
                isDirectMessage = true
            )
        )
        while (list.size > 40) list.removeAt(0)
        localDmVersion++
    }

    fun appendLocalDirectVoice(senderName: String, teamName: String, clip: RecordedVoiceClip) {
        val peer = localActiveDmPeer ?: return
        val list = localDirectThreads.getOrPut(peer.uid) { mutableListOf() }
        localDmSeq++
        list.add(
            TeamChatMessage(
                id = "local_dm_voice_$localDmSeq",
                senderName = senderName.take(20),
                teamName = teamName,
                text = "Direct voice note",
                isMine = true,
                type = "voice",
                audioUrl = clip.file.absolutePath,
                durationMs = clip.durationMs,
                isDirectMessage = true
            )
        )
        while (list.size > 40) list.removeAt(0)
        localDmVersion++
    }

    fun clear() {
        chatMessages = emptyList()
        chatSender = null
        chatRosterPeers = emptyList()
        activeDmPeer = null
        directMessages = emptyList()
        voiceUploading = false
        chatError = null
        clearChatError = null
        openDirectChat = null
        closeDirectChat = null
        sendDirectMessage = null
        sendVoiceClip = null
        sendDirectVoiceClip = null
        localActiveDmPeer = null
    }
}

@Composable
private fun OwnerSecurityOverlayHost(
    vm: DiepViewModel,
    currentUser: FirebaseUser?,
    ownerReports: List<SecurityReport>,
    ownerBannedPlayers: List<BannedPlayer>,
    securityRepo: SecurityRepository,
    scope: CoroutineScope,
    statusMessage: String?,
    onStatusMessage: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val aiVm: SecurityAiViewModel = viewModel()
    val aiAuditState by aiVm.auditState.collectAsStateWithLifecycle()
    val activeLevelPass by vm.activeLevelPass.collectAsStateWithLifecycle()
    val gameMode by vm.gameMode.collectAsStateWithLifecycle()
    val selectedCountry by vm.selectedCountry.collectAsStateWithLifecycle()
    val phase by vm.phase.collectAsStateWithLifecycle()
    val hud by vm.hud.collectAsStateWithLifecycle()
    val graphicsConfig by vm.graphicsConfig.collectAsStateWithLifecycle()
    val checks = remember(currentUser, activeLevelPass, ownerReports) {
        AppSecurityGuard.runHealthCheck(
            context = context,
            currentUser = currentUser,
            passExpiryMillis = activeLevelPass.expiresAtMillis,
            activeThreatsCount = vm.engine.antiCheatMonitor.getRecentLocalThreats().size +
                ownerReports.count { it.status == "OPEN" }
        )
    }
    OwnerSecurityCenterDialog(
        healthChecks = checks,
        reports = ownerReports,
        bannedPlayers = ownerBannedPlayers,
        statusMessage = statusMessage,
        aiAuditState = aiAuditState,
        onRunAiAudit = {
            val passDesc = if (activeLevelPass.isActive()) {
                "LV ${activeLevelPass.activePlan?.targetLevel} (${activeLevelPass.remainingLabel()})"
            } else "None (LV 0 start)"
            val summary = "Mode=${gameMode.name}, Country=${selectedCountry.code}, " +
                "Phase=${phase.name}, Multiplayer=${hud.isMultiplayer}, " +
                "Room=${hud.multiplayerRoomCode.ifEmpty { "NONE" }}, " +
                "Quality=${graphicsConfig.quality.name}, FpsTarget=${graphicsConfig.fpsTarget.name}, " +
                "ActivePass=$passDesc, OpenAlerts=${ownerReports.count { it.status == "OPEN" }}, " +
                "LocalBlocked=${vm.engine.antiCheatMonitor.getRecentLocalThreats().size}"
            aiVm.runFullGameCheck(
                healthChecks = checks,
                reports = ownerReports,
                bannedPlayers = ownerBannedPlayers,
                gameSummary = summary
            )
        },
        onBanAndKick = { targetUid, targetName, reason, roomCode, reportId ->
            scope.launch {
                val res = securityRepo.banAndKickPlayer(
                    targetUid = targetUid,
                    targetName = targetName,
                    reason = reason,
                    roomCode = roomCode,
                    reportId = reportId
                )
                onStatusMessage(
                    res.fold(
                        onSuccess = { "Banned & removed $targetName." },
                        onFailure = { it.message ?: "Failed to ban player." }
                    )
                )
            }
        },
        onDismissReport = { reportId ->
            scope.launch {
                val res = securityRepo.dismissReport(reportId)
                onStatusMessage(
                    res.fold(
                        onSuccess = { "Alert dismissed." },
                        onFailure = { it.message ?: "Failed to dismiss alert." }
                    )
                )
            }
        },
        onUnbanPlayer = { targetUid ->
            scope.launch {
                val res = securityRepo.unbanPlayer(targetUid)
                onStatusMessage(
                    res.fold(
                        onSuccess = { "Player unbanned." },
                        onFailure = { it.message ?: "Failed to unban player." }
                    )
                )
            }
        },
        onDismiss = onDismiss
    )
}

@Composable
private fun PendingAccountAuthOverlayHost(
    activePendingAction: PendingAccountAction,
    vm: DiepViewModel,
    onClearAction: () -> Unit,
    onOpenCloudSave: (String) -> Unit
) {
    AccountActionAuthDialog(
        reason = activePendingAction.reason,
        actionLabel = activePendingAction.label,
        onSignedIn = {
            onClearAction()
            when (activePendingAction) {
                is PendingAccountAction.BuyPet -> vm.buyPetTank(activePendingAction.pet)
                PendingAccountAction.BuyAllPets -> vm.buyAllPetTanks()
                is PendingAccountAction.BuyLevelPass -> vm.purchaseLevelPass(activePendingAction.plan)
                PendingAccountAction.PaidKeepLevelRespawn -> vm.respawnKeepLevelPaid()
                PendingAccountAction.OpenCloudSave -> {
                    onOpenCloudSave("Signed in! Tap Save Now to back up Guest progress.")
                }
            }
        },
        onContinueAsGuest = onClearAction
    )
}

@Composable
private fun CloudSaveOverlayHost(
    signedInUser: FirebaseUser,
    vm: DiepViewModel,
    cloudSaveRepo: CloudSaveRepository,
    userProfileRepo: UserProfileRepository,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    isBusy: Boolean,
    statusMessage: String?,
    onBusyChange: (Boolean) -> Unit,
    onStatusChange: (String?) -> Unit,
    onGuestNotice: (String) -> Unit,
    onDismiss: () -> Unit
) {
    CloudSaveDialog(
        accountLabel = signedInUser.email ?: signedInUser.displayName ?: "Signed In",
        isBusy = isBusy,
        statusMessage = statusMessage,
        onSaveNow = {
            if (isBusy) return@CloudSaveDialog
            onBusyChange(true)
            onStatusChange(null)
            scope.launch {
                val payload = vm.exportCloudSaveData(signedInUser.uid)
                val userData = vm.exportPlayerUserData(signedInUser.uid)
                val res = cloudSaveRepo.saveProgress(payload)
                val profileRes = userProfileRepo.savePlayerData(userData)
                onBusyChange(false)
                onStatusChange(
                    when {
                        res.isFailure -> res.exceptionOrNull()?.message ?: "Cloud Save failed. Try again."
                        profileRes.isFailure -> profileRes.exceptionOrNull()?.message ?: "Profile sync failed. Try again."
                        else -> "Progress & profile saved to Cloud!"
                    }
                )
            }
        },
        onRestoreNow = {
            if (isBusy) return@CloudSaveDialog
            onBusyChange(true)
            onStatusChange(null)
            scope.launch {
                val res = cloudSaveRepo.loadProgress()
                val profileRes = userProfileRepo.readPlayerData()
                onBusyChange(false)
                onStatusChange(
                    res.fold(
                        onSuccess = { saved ->
                            val profile = profileRes.getOrNull()
                            if (saved == null && profile == null) {
                                "No cloud backup found yet. Tap Save Now first."
                            } else {
                                if (saved != null) vm.applyCloudSaveData(saved)
                                if (profile != null) vm.applyPlayerUserData(profile)
                                "Cloud progress restored and merged!"
                            }
                        },
                        onFailure = { it.message ?: "Cloud Restore failed. Try again." }
                    )
                )
            }
        },
        onSignOutToGuest = {
            onDismiss()
            onStatusChange(null)
            signOut(credentialManager, scope) {
                onGuestNotice("Returned to Guest Mode. Local progress is safe.")
            }
        },
        onDismiss = onDismiss
    )
}

@Composable
private fun AuthenticatedMultiplayerHost(
    user: FirebaseUser,
    vm: DiepViewModel,
    mpBridge: MpChatBridge,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    showLobbyOverlay: Boolean,
    onShowLobbyOverlay: (Boolean) -> Unit,
    launchedRoomCode: String?,
    onLaunchedRoomCode: (String?) -> Unit,
    pendingInvite: String?,
    onPendingInvite: (String?) -> Unit
) {
    val context = LocalContext.current
    val uid = user.uid
    val phase by vm.phase.collectAsStateWithLifecycle()
    val hud by vm.hud.collectAsStateWithLifecycle()
    val playerName by vm.playerName.collectAsStateWithLifecycle()
    val preferredTeam by vm.preferredTeam.collectAsStateWithLifecycle()
    val squadRole by vm.squadRole.collectAsStateWithLifecycle()
    val equippedChassis by vm.equippedChassis.collectAsStateWithLifecycle()
    val equippedTurret by vm.equippedTurret.collectAsStateWithLifecycle()

    key(uid) {
        val mpVm: MultiplayerViewModel = viewModel(
            key = uid,
            factory = viewModelFactory {
                initializer {
                    val app = checkNotNull(this[APPLICATION_KEY]) {
                        "APPLICATION_KEY missing from CreationExtras"
                    }
                    val dbId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(dbId)
                    MultiplayerViewModel(MultiplayerRepository(db), uid)
                }
            }
        )
        val myRoomsState by mpVm.myRoomsState.collectAsStateWithLifecycle()
        val activeRoom by mpVm.activeRoom.collectAsStateWithLifecycle()
        val roomPlayers by mpVm.roomPlayers.collectAsStateWithLifecycle()
        val roomMessages by mpVm.roomMessages.collectAsStateWithLifecycle()
        val directMessages by mpVm.directMessages.collectAsStateWithLifecycle()
        val activeDmPeer by mpVm.activeDmPeer.collectAsStateWithLifecycle()
        val voiceUploading by mpVm.voiceUploading.collectAsStateWithLifecycle()
        val chatError by mpVm.chatError.collectAsStateWithLifecycle()
        val isBusy by mpVm.isBusy.collectAsStateWithLifecycle()
        val errorMessage by mpVm.errorMessage.collectAsStateWithLifecycle()
        val statusMessage by mpVm.statusMessage.collectAsStateWithLifecycle()

        val mappedRoomChat = remember(roomMessages, uid) {
            roomMessages.map { m ->
                TeamChatMessage(
                    id = m.id.ifEmpty { "${m.senderUid}_${m.createdAt?.nanoseconds ?: 0}" },
                    senderName = m.senderName,
                    teamName = m.team,
                    text = m.text,
                    isMine = m.senderUid == uid,
                    isBot = false,
                    isTeamOnly = m.channel == "TEAM",
                    senderUid = m.senderUid,
                    type = m.type,
                    audioUrl = m.audioUrl,
                    durationMs = m.durationMs
                )
            }
        }
        val mappedDirectChat = remember(directMessages, uid, activeDmPeer?.team) {
            val peerTeam = activeDmPeer?.team ?: "BLUE"
            directMessages.map { m ->
                TeamChatMessage(
                    id = m.id.ifEmpty { "${m.senderId}_${m.timestamp?.nanoseconds ?: 0}" },
                    senderName = m.senderName,
                    teamName = peerTeam,
                    text = m.text,
                    isMine = m.senderId == uid,
                    isBot = false,
                    isTeamOnly = false,
                    senderUid = m.senderId,
                    type = m.type,
                    audioUrl = m.audioUrl,
                    durationMs = m.durationMs,
                    isDirectMessage = true
                )
            }
        }
        val rosterPeers = remember(roomPlayers, uid) {
            roomPlayers
                .filter { it.uid != uid && it.uid.isNotBlank() }
                .map { ChatPeer(uid = it.uid, name = it.displayName, team = it.team) }
        }
        val effectiveChatName = playerName.ifEmpty { user.displayName ?: "Player" }
        LaunchedEffect(
            mappedRoomChat,
            mappedDirectChat,
            rosterPeers,
            activeDmPeer,
            voiceUploading,
            chatError,
            activeRoom?.roomCode,
            effectiveChatName,
            preferredTeam,
            hud.playerTeam
        ) {
            val effectiveTeam = hud.playerTeam ?: preferredTeam
            mpBridge.chatMessages = mappedRoomChat
            mpBridge.chatRosterPeers = rosterPeers
            mpBridge.activeDmPeer = activeDmPeer
            mpBridge.directMessages = mappedDirectChat
            mpBridge.voiceUploading = voiceUploading
            mpBridge.chatError = chatError
            mpBridge.clearChatError = mpVm::clearChatError
            mpBridge.openDirectChat = { peer -> mpVm.openDirectChat(peer.uid, peer.name, peer.team) }
            mpBridge.closeDirectChat = mpVm::closeDirectChat
            mpBridge.sendDirectMessage = { text -> mpVm.sendDirectTextMessage(effectiveChatName, text) }
            mpBridge.sendDirectVoiceClip = { clip -> mpVm.sendDirectVoiceMessage(effectiveChatName, clip) }
            if (activeRoom != null) {
                mpBridge.chatSender = { text ->
                    mpVm.sendTeamMessage(
                        senderName = effectiveChatName,
                        team = effectiveTeam,
                        text = text
                    )
                }
                mpBridge.sendVoiceClip = { clip ->
                    mpVm.sendTeamVoiceMessage(
                        senderName = effectiveChatName,
                        team = effectiveTeam,
                        clip = clip
                    )
                }
            } else {
                mpBridge.chatSender = null
                mpBridge.sendVoiceClip = null
            }
        }

        // Auto-join invite link code right after sign-in
        LaunchedEffect(pendingInvite) {
            val code = pendingInvite
            if (!code.isNullOrBlank() && code.length == 6) {
                mpVm.joinRoom(
                    rawCode = code,
                    displayName = playerName.ifEmpty { user.displayName ?: "Player" },
                    team = preferredTeam,
                    squadRole = squadRole,
                    chassis = equippedChassis,
                    turret = equippedTurret
                )
                onPendingInvite(null)
            }
        }

        var autoAssignedTeamKey by remember(uid) { mutableStateOf<String?>(null) }

        // Auto-assign to the team with the lowest player count when joining a multiplayer team room
        LaunchedEffect(activeRoom?.roomCode, activeRoom?.gameMode, activeRoom?.status, roomPlayers) {
            val room = activeRoom ?: return@LaunchedEffect
            if (room.statusEnum() != RoomStatus.LOBBY || roomPlayers.isEmpty()) return@LaunchedEffect
            val me = roomPlayers.firstOrNull { it.uid == uid } ?: return@LaunchedEffect
            val mode = GameMode.entries.firstOrNull { it.name == room.gameMode } ?: return@LaunchedEffect
            val key = "${room.roomCode}:${room.gameMode}"
            if (autoAssignedTeamKey == key) return@LaunchedEffect
            autoAssignedTeamKey = key

            val lowestTeam = mpVm.pickLowestCountTeam(mode, roomPlayers, uid) ?: return@LaunchedEffect
            if (!mpVm.isTeamAtMinimumCount(mode, me.team, roomPlayers, uid)) {
                vm.selectTeam(lowestTeam)
                mpVm.updateMyTeamOrRole(
                    displayName = playerName.ifEmpty { user.displayName ?: "Player" },
                    team = lowestTeam,
                    squadRole = squadRole,
                    chassis = equippedChassis,
                    turret = equippedTurret
                )
            } else {
                val myTeamEnum = TeamColor.entries.firstOrNull { it.name == me.team }
                if (myTeamEnum != null && preferredTeam != myTeamEnum) {
                    vm.selectTeam(myTeamEnum)
                }
            }
        }

        // Automatically enter synced match when host transitions room -> PLAYING
        LaunchedEffect(activeRoom?.roomCode, activeRoom?.status) {
            val room = activeRoom ?: return@LaunchedEffect
            if (room.statusEnum() == RoomStatus.PLAYING && launchedRoomCode != room.roomCode) {
                onLaunchedRoomCode(room.roomCode)
                onShowLobbyOverlay(false)
                val me = roomPlayers.firstOrNull { it.uid == uid }
                val assignedTeam = vm.startMultiplayerMatch(room, roomPlayers, uid)
                if (me != null && me.team != assignedTeam.name) {
                    mpVm.updateMyTeamOrRole(
                        displayName = playerName.ifEmpty { user.displayName ?: "Player" },
                        team = assignedTeam,
                        squadRole = squadRole,
                        chassis = equippedChassis,
                        turret = equippedTurret
                    )
                }
            }
        }

        // Route incoming remote player states through SessionStateMachine (ignored while in Offline Sandbox)
        LaunchedEffect(roomPlayers, phase, activeRoom?.roomCode) {
            if (activeRoom != null && (phase == DiepPhase.PLAYING || phase == DiepPhase.PAUSED)) {
                vm.sessionStateMachine.syncWorldState(roomPlayers, uid)
            }
        }

        // Route local state/input push through SessionStateMachine with adaptive low-network rate
        LaunchedEffect(activeRoom?.roomCode, phase) {
            val code = activeRoom?.roomCode
            if (code != null && phase == DiepPhase.PLAYING) {
                vm.setServerPushCallback {
                    vm.engine.exportLocalPlayerState()?.let { snap ->
                        mpVm.pushLiveState(
                            snap,
                            force = false,
                            lowNetwork = vm.sessionStateMachine.isLowNetworkEffective
                        )
                    }
                }
                try {
                    while (true) {
                        val syncMs = vm.sessionStateMachine.effectiveSyncIntervalMs().coerceAtLeast(50L)
                        vm.sessionStateMachine.routeInputTick(syncMs / 1000f)
                        delay(syncMs)
                    }
                } finally {
                    vm.setServerPushCallback(null)
                }
            } else if (code != null && phase == DiepPhase.DEAD) {
                vm.setServerPushCallback(null)
                vm.engine.exportLocalPlayerState()?.let { snap ->
                    mpVm.pushLiveState(
                        snap.copy(alive = false, firing = false),
                        force = true,
                        lowNetwork = vm.sessionStateMachine.isLowNetworkEffective
                    )
                }
            } else {
                vm.setServerPushCallback(null)
            }
        }

        if (showLobbyOverlay) {
            MultiplayerLobbyDialog(
                currentUserId = uid,
                userDisplayName = user.displayName ?: "Player",
                playerName = playerName,
                preferredTeam = preferredTeam,
                squadRole = squadRole,
                equippedChassis = equippedChassis,
                equippedTurret = equippedTurret,
                myRoomsState = myRoomsState,
                activeRoom = activeRoom,
                roomPlayers = roomPlayers,
                isBusy = isBusy,
                errorMessage = errorMessage,
                statusMessage = statusMessage,
                initialJoinCode = pendingInvite,
                onCreateRoom = { mode, maxP, isPriv ->
                    mpVm.createRoom(
                        displayName = playerName.ifEmpty { user.displayName ?: "Player" },
                        gameMode = mode,
                        team = preferredTeam,
                        squadRole = squadRole,
                        chassis = equippedChassis,
                        turret = equippedTurret,
                        maxPlayers = maxP,
                        privateRoom = isPriv
                    )
                },
                onJoinRoom = { code ->
                    mpVm.joinRoom(
                        rawCode = code,
                        displayName = playerName.ifEmpty { user.displayName ?: "Player" },
                        team = preferredTeam,
                        squadRole = squadRole,
                        chassis = equippedChassis,
                        turret = equippedTurret
                    )
                },
                onOpenRoom = { code -> mpVm.openExistingRoom(code) },
                onToggleReady = {
                    mpVm.toggleReady(
                        displayName = playerName.ifEmpty { user.displayName ?: "Player" },
                        team = preferredTeam,
                        squadRole = squadRole,
                        chassis = equippedChassis,
                        turret = equippedTurret
                    )
                },
                onSelectTeam = { t ->
                    vm.selectTeam(t)
                    mpVm.updateMyTeamOrRole(
                        displayName = playerName.ifEmpty { user.displayName ?: "Player" },
                        team = t,
                        squadRole = squadRole,
                        chassis = equippedChassis,
                        turret = equippedTurret
                    )
                },
                onSelectRole = { r ->
                    vm.selectSquadRole(r)
                    mpVm.updateMyTeamOrRole(
                        displayName = playerName.ifEmpty { user.displayName ?: "Player" },
                        team = preferredTeam,
                        squadRole = r,
                        chassis = equippedChassis,
                        turret = equippedTurret
                    )
                },
                onUpdateHostSettings = { mode, maxP, isPriv ->
                    mpVm.updateHostSettings(mode, maxP, isPriv)
                },
                onStartMatch = { mpVm.startMatch() },
                onLeaveRoom = {
                    onLaunchedRoomCode(null)
                    vm.engine.clearMultiplayerFlag()
                    mpVm.leaveActiveRoom()
                },
                onShareInvite = { room -> mpVm.shareRoomInvite(context, room) },
                onSignOut = {
                    onLaunchedRoomCode(null)
                    vm.engine.clearMultiplayerFlag()
                    mpVm.leaveActiveRoom()
                    signOut(credentialManager, scope) {
                        onShowLobbyOverlay(false)
                    }
                },
                onClearMessages = mpVm::clearMessages,
                onDismiss = { onShowLobbyOverlay(false) },
                chatMessages = mappedRoomChat,
                onSendChatMessage = { text ->
                    mpVm.sendTeamMessage(
                        senderName = effectiveChatName,
                        team = preferredTeam,
                        text = text
                    )
                },
                activeDmPeer = activeDmPeer,
                directMessages = mappedDirectChat,
                isVoiceUploading = voiceUploading,
                chatError = chatError,
                onClearChatError = mpVm::clearChatError,
                onOpenDirectChat = { peer -> mpVm.openDirectChat(peer.uid, peer.name, peer.team) },
                onCloseDirectChat = mpVm::closeDirectChat,
                onSendDirectMessage = { text -> mpVm.sendDirectTextMessage(effectiveChatName, text) },
                onSendVoiceClip = { clip ->
                    mpVm.sendTeamVoiceMessage(
                        senderName = effectiveChatName,
                        team = hud.playerTeam ?: preferredTeam,
                        clip = clip
                    )
                },
                onSendDirectVoiceClip = { clip -> mpVm.sendDirectVoiceMessage(effectiveChatName, clip) }
            )
        }
    }
}

@Composable
private fun CreatorStreamOverlayHost(vm: DiepViewModel) {
    val phase by vm.phase.collectAsStateWithLifecycle()
    val hud by vm.hud.collectAsStateWithLifecycle()
    val creatorProfile by vm.creatorProfile.collectAsStateWithLifecycle()
    val config by vm.streamConfig.collectAsStateWithLifecycle()
    val sessionState by vm.streamState.collectAsStateWithLifecycle()
    val showStudio by vm.showStreamStudio.collectAsStateWithLifecycle()

    val inMatch = phase == DiepPhase.PLAYING || phase == DiepPhase.PAUSED
    val showCreatorControls = inMatch && (sessionState.isLive || hud.creatorMode || sessionState.barVisible)

    if (showCreatorControls && config.showAspectGuide) {
        CreatorAspectGuideOverlay(
            aspectRatio = config.aspectRatio,
            isLive = sessionState.isLive,
            visible = true
        )
    }

    if (showCreatorControls) {
        CreatorFloatingControlBar(
            config = config,
            sessionState = sessionState,
            isGamePaused = phase == DiepPhase.PAUSED,
            onToggleStream = vm::startOrStopStream,
            onTogglePause = vm::toggleStreamPause,
            onSaveClip = vm::saveCreatorClip,
            onCycleAspectRatio = vm::cycleStreamAspectRatio,
            onToggleMicMute = vm::toggleStreamMicMute,
            onOpenStudio = vm::openStreamStudio
        )
    }

    if (showStudio) {
        CreatorStreamStudioDialog(
            config = config,
            sessionState = sessionState,
            creatorVerified = creatorProfile.isEligible,
            onUpdateConfig = vm::updateStreamConfig,
            onStartOrStopStream = vm::startOrStopStream,
            onSaveClip = vm::saveCreatorClip,
            onMicPermissionResult = vm::onStreamMicPermissionResult,
            onRefreshMics = vm::refreshStreamAudioDevices,
            onRequestVerification = {
                vm.dismissStreamStudio()
                vm.openCreatorVerification()
            },
            onDismiss = vm::dismissStreamStudio
        )
    }
}

@Composable
private fun CreatorRewardsOverlayHost(vm: DiepViewModel) {
    val showRewards by vm.showCreatorRewards.collectAsStateWithLifecycle()
    val rewardsState by vm.creatorRewards.collectAsStateWithLifecycle()
    val worldCoins by vm.worldCoins.collectAsStateWithLifecycle()

    if (showRewards) {
        CreatorRewardsDialog(
            state = rewardsState,
            worldCoins = worldCoins,
            onSubmitVideo = vm::submitCreatorVideo,
            onRefreshViews = vm::refreshCreatorViews,
            onClaimMilestone = vm::claimCreatorMilestone,
            onClearStatusMessage = vm::clearCreatorRewardsMessage,
            onBackToLobby = vm::dismissCreatorRewards
        )
    }
}

@Composable
private fun GameGuideOverlayHost(
    currentUser: FirebaseUser?,
    playerName: String,
    phase: DiepPhase,
    blockedByOtherOverlay: Boolean,
    initialOrbPosFrac: Pair<Float, Float>? = null,
    onSaveOrbPosFrac: (Float, Float) -> Unit = { _, _ -> },
    onCaptureFeedback: (CapturedFeedback) -> Unit,
    onOpenAdminInbox: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val guideVm: GameGuideAiViewModel = viewModel()
    val messages by guideVm.messages.collectAsStateWithLifecycle()
    val uiState by guideVm.uiState.collectAsStateWithLifecycle()
    val remainingQuota by guideVm.remainingQuota.collectAsStateWithLifecycle()
    var showDialog by remember { mutableStateOf(false) }
    var focusInputSignal by remember { mutableStateOf(0) }

    val voiceController = remember(context) {
        GameGuideVoiceController(
            context = context,
            onInterimTranscript = { interim, lang ->
                guideVm.preloadContext(Firebase.auth.currentUser, interim, lang)
            },
            onFinalTranscript = { spoken, lang ->
                guideVm.sendMessage(
                    user = Firebase.auth.currentUser,
                    rawText = spoken,
                    language = lang,
                    onSpeechChunk = { chunk, isFirst, isFinal ->
                        pendingSpeechChunkRef.invoke(chunk, isFirst, isFinal)
                    },
                    onNoReply = { pendingNoReplyRef.invoke() },
                    onSwitchLanguage = { newLang -> pendingLangSwitchRef.invoke(newLang) },
                    onCaptureFeedback = { cap -> pendingFeedbackRef.invoke(cap) },
                    onOpenAdminInbox = { pendingAdminInboxRef.invoke() }
                )
            }
        )
    }
    val voiceState by voiceController.state.collectAsStateWithLifecycle()

    LaunchedEffect(voiceController, onCaptureFeedback, onOpenAdminInbox) {
        pendingSpeechChunkRef = { chunk, isFirst, isFinal ->
            voiceController.speakChunk(chunk, isFirst, isFinal)
        }
        pendingNoReplyRef = { voiceController.onAiReplySkipped() }
        pendingLangSwitchRef = { newLang -> voiceController.setLanguage(newLang) }
        pendingFeedbackRef = onCaptureFeedback
        pendingAdminInboxRef = onOpenAdminInbox
    }

    LaunchedEffect(currentUser?.uid) {
        guideVm.syncAuthenticatedUser(currentUser)
        if (currentUser == null) {
            voiceController.stopLiveMode()
        }
    }

    // Release microphone cleanly whenever the app goes to background or leaves an active match.
    DisposableEffect(lifecycleOwner, voiceController) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                voiceController.stopLiveMode()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            pendingSpeechChunkRef = { _, _, _ -> }
            pendingNoReplyRef = {}
            pendingLangSwitchRef = {}
            pendingFeedbackRef = {}
            pendingAdminInboxRef = {}
            voiceController.release()
        }
    }

    var prevVoicePhase by remember { mutableStateOf(phase) }
    LaunchedEffect(phase) {
        if (prevVoicePhase == DiepPhase.PLAYING && (phase == DiepPhase.DEAD || phase == DiepPhase.TITLE)) {
            voiceController.stopLiveMode()
        }
        prevVoicePhase = phase
    }

    if (!blockedByOtherOverlay && (phase == DiepPhase.TITLE || phase == DiepPhase.PLAYING || phase == DiepPhase.PAUSED)) {
        if (!showDialog) {
            GameGuideFloatingPill(
                isSignedIn = currentUser != null,
                voiceState = voiceState,
                initialPosFrac = initialOrbPosFrac,
                onSavePosition = onSaveOrbPosFrac,
                onToggleLiveMode = {
                    if (currentUser == null) {
                        showDialog = true
                    } else if (voiceState.liveMode) {
                        voiceController.stopLiveMode()
                    } else {
                        voiceController.startLiveMode()
                    }
                },
                onToggleMute = voiceController::toggleAutoSpeak,
                onExpand = { showDialog = true },
                onPermissionDenied = voiceController::onPermissionDenied
            )
        }
    }

    var pendingAutoCollapse by remember { mutableStateOf(false) }
    var lastFallbackSeq by remember { mutableStateOf(voiceState.switchToTextFallbackSeq) }

    LaunchedEffect(voiceState.switchToTextFallbackSeq) {
        if (voiceState.switchToTextFallbackSeq > lastFallbackSeq) {
            lastFallbackSeq = voiceState.switchToTextFallbackSeq
            pendingAutoCollapse = false
            showDialog = true
            focusInputSignal += 1
        }
    }

    LaunchedEffect(voiceState.micConfirmedReady, voiceState.liveMode, voiceState.error) {
        if (pendingAutoCollapse) {
            if (voiceState.liveMode && voiceState.micConfirmedReady && voiceState.error == null) {
                pendingAutoCollapse = false
                showDialog = false
            } else if (!voiceState.liveMode || voiceState.error != null) {
                pendingAutoCollapse = false
            }
        }
    }

    if (showDialog) {
        GameGuideOverlayDialog(
            currentUser = currentUser,
            messages = messages,
            uiState = uiState,
            remainingQuota = remainingQuota,
            voiceState = voiceState,
            focusInputSignal = focusInputSignal,
            onSendMessage = { text ->
                voiceController.beginThinking()
                guideVm.sendMessage(
                    user = currentUser,
                    rawText = text,
                    language = voiceState.language,
                    onSpeechChunk = { chunk, isFirst, isFinal ->
                        voiceController.speakChunk(chunk, isFirst, isFinal)
                    },
                    onNoReply = { voiceController.onAiReplySkipped() },
                    onSwitchLanguage = { newLang -> voiceController.setLanguage(newLang) },
                    onCaptureFeedback = onCaptureFeedback,
                    onOpenAdminInbox = onOpenAdminInbox
                )
            },
            onStartListening = {
                if (currentUser != null) {
                    pendingAutoCollapse = true
                    voiceController.startLiveMode()
                }
            },
            onStopListening = {
                pendingAutoCollapse = false
                voiceController.stopLiveMode()
            },
            onSelectLanguage = voiceController::setLanguage,
            onToggleAutoSpeak = voiceController::toggleAutoSpeak,
            onStopSpeaking = voiceController::stopSpeaking,
            onClearChat = {
                voiceController.stopSpeaking()
                guideVm.clearChat(currentUser)
            },
            onDismissError = guideVm::clearError,
            onDismissVoiceError = voiceController::clearError,
            onPermissionDenied = voiceController::onPermissionDenied,
            onRunVoiceTest = voiceController::runVoiceSelfTest,
            onRefreshDiagnostics = voiceController::refreshDiagnostics,
            onSignOut = {
                voiceController.stopLiveMode()
                guideVm.clearChat(null)
                showDialog = false
                onSignOut()
            },
            // Minimizing back to the floating pill keeps Live Voice Mode running hands-free!
            onDismiss = { showDialog = false }
        )
    }
}

private var pendingSpeechChunkRef: (String, Boolean, Boolean) -> Unit = { _, _, _ -> }
private var pendingNoReplyRef: () -> Unit = {}
private var pendingLangSwitchRef: (com.example.game.ai.GuideLanguage) -> Unit = {}
private var pendingFeedbackRef: (CapturedFeedback) -> Unit = {}
private var pendingAdminInboxRef: () -> Unit = {}

