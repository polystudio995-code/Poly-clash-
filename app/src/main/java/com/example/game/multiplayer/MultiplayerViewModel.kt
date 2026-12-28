package com.example.game.multiplayer

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.diepio.GameMode
import com.example.game.diepio.GarageChassis
import com.example.game.diepio.GarageTurret
import com.example.game.diepio.SquadRole
import com.example.game.diepio.TeamColor
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MultiplayerViewModel(
    private val repository: MultiplayerRepository,
    val currentUserId: String,
    private val voiceUploader: VoiceStorageUploader = VoiceStorageUploader()
) : ViewModel() {

    private val _activeRoomCode = MutableStateFlow<String?>(null)
    val activeRoomCode: StateFlow<String?> = _activeRoomCode.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _activeDmPeer = MutableStateFlow<ChatPeer?>(null)
    val activeDmPeer: StateFlow<ChatPeer?> = _activeDmPeer.asStateFlow()

    private val _voiceUploading = MutableStateFlow(false)
    val voiceUploading: StateFlow<Boolean> = _voiceUploading.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    val myRoomsState: StateFlow<UiState<List<MultiplayerRoom>>> =
        repository.observeMyRooms(currentUserId)
            .map<List<MultiplayerRoom>, UiState<List<MultiplayerRoom>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing rooms", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load rooms"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val activeRoom: StateFlow<MultiplayerRoom?> = _activeRoomCode
        .flatMapLatest { code ->
            if (code == null) flowOf(null)
            else repository.observeRoom(code, currentUserId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Error observing room $code", firestoreError ?: error)
                    emit(null)
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = null
        )

    val roomPlayers: StateFlow<List<RoomPlayer>> = _activeRoomCode
        .flatMapLatest { code ->
            if (code == null) flowOf(emptyList())
            else repository.observeRoomPlayers(code, currentUserId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Error observing players in $code", firestoreError ?: error)
                    emit(emptyList())
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptyList()
        )

    val directMessages: StateFlow<List<DirectChatMessage>> = _activeDmPeer
        .flatMapLatest { peer ->
            if (peer == null || peer.uid.isBlank() || peer.uid == currentUserId) {
                flowOf(emptyList())
            } else {
                val chatId = buildDirectChatId(currentUserId, peer.uid)
                repository.observeDirectMessages(chatId, currentUserId)
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        Log.w(TAG, "Error observing DM thread $chatId", firestoreError ?: error)
                        _chatError.value = "Unable to sync direct messages right now."
                        emit(emptyList())
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptyList()
        )

    val roomMessages: StateFlow<List<RoomChatMessage>> = _activeRoomCode
        .flatMapLatest { code ->
            if (code == null) flowOf(emptyList())
            else repository.observeRoomMessages(code, currentUserId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Error observing chat messages in $code", firestoreError ?: error)
                    emit(emptyList())
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptyList()
        )

    init {
        // Host keeps denormalized visibleTo aligned whenever friends join or leave.
        viewModelScope.launch {
            combine(activeRoom, roomPlayers) { room, players -> room to players }
                .collect { (room, players) ->
                    if (room != null && room.hostUid == currentUserId && players.isNotEmpty()) {
                        repository.syncPlayerVisibleTo(room.roomCode, room.memberUids, players)
                    }
                }
        }
    }

    fun clearMessages() {
        _errorMessage.value = null
        _statusMessage.value = null
    }

    fun createRoom(
        displayName: String,
        gameMode: GameMode,
        team: TeamColor,
        squadRole: SquadRole,
        chassis: GarageChassis,
        turret: GarageTurret,
        maxPlayers: Int,
        privateRoom: Boolean
    ) {
        if (_isBusy.value) return
        _isBusy.value = true
        _errorMessage.value = null
        viewModelScope.launch {
            val res = repository.createRoom(
                displayName = displayName,
                gameMode = gameMode.name,
                team = team.name,
                squadRole = squadRole.name,
                chassis = chassis.name,
                turret = turret.name,
                maxPlayers = maxPlayers,
                privateRoom = privateRoom
            )
            _isBusy.value = false
            res.onSuccess { room ->
                _activeRoomCode.value = room.roomCode
                _statusMessage.value = "Room ${room.roomCode} created!"
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Failed to create room."
            }
        }
    }

    fun joinRoom(
        rawCode: String,
        displayName: String,
        team: TeamColor,
        squadRole: SquadRole,
        chassis: GarageChassis,
        turret: GarageTurret
    ) {
        if (_isBusy.value) return
        _isBusy.value = true
        _errorMessage.value = null
        viewModelScope.launch {
            val res = repository.joinRoom(
                rawCode = rawCode,
                displayName = displayName,
                team = team.name,
                squadRole = squadRole.name,
                chassis = chassis.name,
                turret = turret.name
            )
            _isBusy.value = false
            res.onSuccess { room ->
                _activeRoomCode.value = room.roomCode
                _statusMessage.value = "Joined room ${room.roomCode}!"
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Unable to join room."
            }
        }
    }

    fun openExistingRoom(code: String) {
        _errorMessage.value = null
        _activeRoomCode.value = code.trim().uppercase()
    }

    fun toggleReady(
        displayName: String,
        team: TeamColor,
        squadRole: SquadRole,
        chassis: GarageChassis,
        turret: GarageTurret
    ) {
        val code = _activeRoomCode.value ?: return
        val me = roomPlayers.value.firstOrNull { it.uid == currentUserId }
        val nextReady = !(me?.ready ?: false)
        viewModelScope.launch {
            val res = repository.updateMyLobbyLoadout(
                roomCode = code,
                displayName = displayName,
                team = team.name,
                squadRole = squadRole.name,
                ready = nextReady,
                chassis = chassis.name,
                turret = turret.name
            )
            res.onFailure { _errorMessage.value = it.message ?: "Failed to update ready state." }
        }
    }

    fun pickLowestCountTeam(mode: GameMode, players: List<RoomPlayer>, excludeUid: String): TeamColor? {
        val active = mode.activeTeams()
        if (active.isEmpty() || mode == GameMode.SANDBOX) return null
        if (mode == GameMode.BOSS_RAID) return TeamColor.BLUE
        val counts = active.associateWith { tm ->
            players.count { it.uid != excludeUid && it.team == tm.name }
        }
        val minCount = counts.values.minOrNull() ?: 0
        val tied = active.filter { (counts[it] ?: 0) == minCount }
        return if (tied.isNotEmpty()) tied.random() else active.firstOrNull()
    }

    fun isTeamAtMinimumCount(mode: GameMode, teamName: String, players: List<RoomPlayer>, excludeUid: String): Boolean {
        val active = mode.activeTeams()
        if (active.isEmpty() || mode == GameMode.SANDBOX) return true
        if (mode == GameMode.BOSS_RAID) return teamName == TeamColor.BLUE.name
        val currentTeam = active.firstOrNull { it.name == teamName } ?: return false
        val counts = active.associateWith { tm ->
            players.count { it.uid != excludeUid && it.team == tm.name }
        }
        val minCount = counts.values.minOrNull() ?: 0
        return (counts[currentTeam] ?: 0) == minCount
    }

    fun updateMyTeamOrRole(
        displayName: String,
        team: TeamColor,
        squadRole: SquadRole,
        chassis: GarageChassis,
        turret: GarageTurret
    ) {
        val code = _activeRoomCode.value ?: return
        val me = roomPlayers.value.firstOrNull { it.uid == currentUserId } ?: return
        viewModelScope.launch {
            repository.updateMyLobbyLoadout(
                roomCode = code,
                displayName = displayName,
                team = team.name,
                squadRole = squadRole.name,
                ready = me.ready,
                chassis = chassis.name,
                turret = turret.name
            )
        }
    }

    fun updateHostSettings(gameMode: GameMode, maxPlayers: Int, privateRoom: Boolean) {
        val room = activeRoom.value ?: return
        if (room.hostUid != currentUserId) return
        viewModelScope.launch {
            repository.updateRoomSettings(room.roomCode, gameMode.name, maxPlayers, privateRoom)
                .onFailure { _errorMessage.value = it.message ?: "Failed to update room." }
        }
    }

    fun startMatch() {
        val room = activeRoom.value ?: return
        if (room.hostUid != currentUserId) return
        _isBusy.value = true
        viewModelScope.launch {
            repository.startMatch(room.roomCode, room.matchSeed)
                .onFailure { _errorMessage.value = it.message ?: "Failed to start match." }
            _isBusy.value = false
        }
    }

    fun finishMatchIfHost() {
        val room = activeRoom.value ?: return
        if (room.hostUid != currentUserId || room.statusEnum() == RoomStatus.FINISHED) return
        viewModelScope.launch {
            repository.finishMatch(room.roomCode)
        }
    }

    private var lastPushedSnapshot: LocalSyncSnapshot? = null
    private var lastPushEpochMs: Long = 0L
    @Volatile private var pushInFlight: Boolean = false

    fun leaveActiveRoom() {
        val room = activeRoom.value
        val code = _activeRoomCode.value ?: return
        _activeRoomCode.value = null
        lastPushedSnapshot = null
        lastPushEpochMs = 0L
        pushInFlight = false
        if (room != null) {
            viewModelScope.launch {
                repository.leaveRoom(code, room)
            }
        }
    }

    fun pushLiveState(
        snapshot: LocalSyncSnapshot,
        force: Boolean = false,
        lowNetwork: Boolean = false
    ) {
        val code = _activeRoomCode.value ?: return
        if (!force && pushInFlight) return
        val now = System.currentTimeMillis()
        val prev = lastPushedSnapshot
        if (!force && prev != null) {
            val posThreshold = if (lowNetwork) 14f else 6f
            val angleThreshold = if (lowNetwork) 0.14f else 0.06f
            val heartbeatMs = if (lowNetwork) 1800L else 900L
            val moved = kotlin.math.abs(snapshot.x - prev.x) >= posThreshold ||
                kotlin.math.abs(snapshot.y - prev.y) >= posThreshold
            val turned = kotlin.math.abs(snapshot.angle - prev.angle) >= angleThreshold
            val stateChanged = snapshot.hp != prev.hp ||
                snapshot.maxHp != prev.maxHp ||
                snapshot.score != prev.score ||
                snapshot.level != prev.level ||
                snapshot.kills != prev.kills ||
                snapshot.firing != prev.firing ||
                snapshot.alive != prev.alive ||
                snapshot.tankClass != prev.tankClass
            val heartbeatDue = (now - lastPushEpochMs) >= heartbeatMs
            if (!moved && !turned && !stateChanged && !heartbeatDue) return
        }
        lastPushedSnapshot = snapshot
        lastPushEpochMs = now
        pushInFlight = true
        viewModelScope.launch {
            try {
                repository.pushLiveState(code, snapshot)
            } finally {
                pushInFlight = false
            }
        }
    }

    fun openDirectChat(peerUid: String, peerName: String, team: String = "BLUE") {
        val cleanUid = peerUid.trim()
        if (cleanUid.isEmpty() || cleanUid == currentUserId) return
        _chatError.value = null
        _activeDmPeer.value = ChatPeer(
            uid = cleanUid,
            name = peerName.trim().ifEmpty { "Player" }.take(20),
            team = team
        )
    }

    fun closeDirectChat() {
        _chatError.value = null
        _activeDmPeer.value = null
    }

    fun clearChatError() {
        _chatError.value = null
    }

    fun sendTeamMessage(senderName: String, team: TeamColor, text: String) {
        val room = activeRoom.value ?: return
        val clean = text.trim()
        if (clean.isEmpty()) return
        val mode = GameMode.entries.firstOrNull { it.name == room.gameMode } ?: GameMode.TEAMS_4
        val isTeamMode = mode.activeTeams().isNotEmpty()
        val channel = if (isTeamMode) "TEAM" else "ALL"
        val visibleTo = if (isTeamMode) {
            roomPlayers.value.filter { it.team == team.name }.map { it.uid }.plus(currentUserId).distinct().take(8)
        } else {
            room.memberUids.plus(currentUserId).distinct().take(8)
        }
        viewModelScope.launch {
            repository.sendRoomMessage(
                roomCode = room.roomCode,
                senderName = senderName,
                team = team.name,
                text = clean,
                channel = channel,
                visibleTo = visibleTo
            ).onFailure { err ->
                _chatError.value = err.message ?: "Failed to send message."
                _errorMessage.value = err.message ?: "Failed to send message."
            }
        }
    }

    fun sendTeamVoiceMessage(senderName: String, team: TeamColor, clip: RecordedVoiceClip) {
        val room = activeRoom.value
        if (room == null) {
            runCatching { clip.file.delete() }
            _chatError.value = "Join a multiplayer room to send voice."
            return
        }
        if (_voiceUploading.value) {
            runCatching { clip.file.delete() }
            return
        }
        val mode = GameMode.entries.firstOrNull { it.name == room.gameMode } ?: GameMode.TEAMS_4
        val isTeamMode = mode.activeTeams().isNotEmpty()
        val channel = if (isTeamMode) "TEAM" else "ALL"
        val visibleTo = if (isTeamMode) {
            roomPlayers.value.filter { it.team == team.name }.map { it.uid }.plus(currentUserId).distinct().take(8)
        } else {
            room.memberUids.plus(currentUserId).distinct().take(8)
        }
        val chatId = "room_${room.roomCode}_${if (isTeamMode) team.name else "ALL"}"
        val messageId = repository.newRoomMessageId(room.roomCode)
        _voiceUploading.value = true
        _chatError.value = null
        viewModelScope.launch {
            try {
                val urlRes = voiceUploader.uploadVoiceClip(chatId, messageId, clip)
                val audioUrl = urlRes.getOrElse { err ->
                    _chatError.value = err.message ?: "Voice upload failed."
                    return@launch
                }
                repository.sendRoomMessage(
                    roomCode = room.roomCode,
                    senderName = senderName,
                    team = team.name,
                    text = "Voice message (${formatVoiceDuration(clip.durationMs)})",
                    channel = channel,
                    visibleTo = visibleTo,
                    type = "voice",
                    audioUrl = audioUrl,
                    durationMs = clip.durationMs,
                    presetMessageId = messageId
                ).onFailure { err ->
                    _chatError.value = err.message ?: "Failed to save voice message."
                }
            } finally {
                _voiceUploading.value = false
            }
        }
    }

    fun sendDirectTextMessage(senderName: String, text: String) {
        val peer = _activeDmPeer.value ?: return
        val clean = text.trim()
        if (clean.isEmpty()) return
        _chatError.value = null
        viewModelScope.launch {
            repository.sendDirectMessage(
                peerUid = peer.uid,
                senderName = senderName,
                type = "text",
                text = clean
            ).onFailure { err ->
                _chatError.value = err.message ?: "Failed to send direct message."
            }
        }
    }

    fun sendDirectVoiceMessage(senderName: String, clip: RecordedVoiceClip) {
        val peer = _activeDmPeer.value
        if (peer == null) {
            runCatching { clip.file.delete() }
            return
        }
        if (_voiceUploading.value) {
            runCatching { clip.file.delete() }
            return
        }
        val chatId = "dm_${buildDirectChatId(currentUserId, peer.uid)}"
        val messageId = repository.newDirectMessageId(buildDirectChatId(currentUserId, peer.uid))
        _voiceUploading.value = true
        _chatError.value = null
        viewModelScope.launch {
            try {
                val urlRes = voiceUploader.uploadVoiceClip(chatId, messageId, clip)
                val audioUrl = urlRes.getOrElse { err ->
                    _chatError.value = err.message ?: "Voice upload failed."
                    return@launch
                }
                repository.sendDirectMessage(
                    peerUid = peer.uid,
                    senderName = senderName,
                    type = "voice",
                    text = "Voice message (${formatVoiceDuration(clip.durationMs)})",
                    audioUrl = audioUrl,
                    durationMs = clip.durationMs,
                    presetMessageId = messageId
                ).onFailure { err ->
                    _chatError.value = err.message ?: "Failed to send voice message."
                }
            } finally {
                _voiceUploading.value = false
            }
        }
    }

    fun shareRoomInvite(context: Context, room: MultiplayerRoom) {
        val modeLabel = GameMode.entries.firstOrNull { it.name == room.gameMode }?.label ?: room.gameMode
        val deepLink = "polyclash://join?room=${room.roomCode}"
        val webLink = "https://polyclash.app/room/${room.roomCode}"
        val text = "Join my Poly Clash squad!\nRoom Code: ${room.roomCode} ($modeLabel)\nApp link: $deepLink\nWeb link: $webLink"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Poly Clash Room ${room.roomCode}")
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Invite Friends").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private companion object {
        const val TAG = "MultiplayerVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
