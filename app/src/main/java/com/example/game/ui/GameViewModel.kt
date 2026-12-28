package com.example.game.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.example.game.audio.SoundEngine
import com.example.game.data.ChampionType
import com.example.game.data.GamePhase
import com.example.game.data.GameStorage
import com.example.game.data.MatchResult
import com.example.game.data.PlayerRecords
import com.example.game.engine.GameSimulation
import com.example.game.model.HudSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val storage = GameStorage(application.applicationContext)
    private val initialRecords = storage.load()
    val soundEngine = SoundEngine(initialMuted = initialRecords.soundMuted)

    private val _records = MutableStateFlow(initialRecords)
    val records: StateFlow<PlayerRecords> = _records.asStateFlow()

    private val _phase = MutableStateFlow(GamePhase.LOBBY)
    val phase: StateFlow<GamePhase> = _phase.asStateFlow()

    private val _hud = MutableStateFlow(HudSnapshot())
    val hud: StateFlow<HudSnapshot> = _hud.asStateFlow()

    private val _lastResult = MutableStateFlow<MatchResult?>(null)
    val lastResult: StateFlow<MatchResult?> = _lastResult.asStateFlow()

    val simulation: GameSimulation = GameSimulation(
        sound = soundEngine,
        onMatchFinished = { result ->
            val updated = storage.recordMatch(result)
            _records.value = updated
            _lastResult.value = result
            _phase.value = GamePhase.GAME_OVER
        }
    ).also {
        it.selectedChampion = initialRecords.selectedChampion
    }

    fun selectChampion(type: ChampionType) {
        soundEngine.playSelect()
        simulation.selectedChampion = type
        simulation.triggerLobbyFlourish()
        storage.saveSelectedChampion(type)
        _records.value = _records.value.copy(selectedChampion = type)
    }

    fun triggerLobbyFlourish() {
        simulation.triggerLobbyFlourish()
    }

    fun startMatch() {
        soundEngine.playSelect()
        _lastResult.value = null
        simulation.startNewMatch(_records.value.selectedChampion)
        _hud.value = HudSnapshot()
        _phase.value = GamePhase.PLAYING
    }

    fun pauseMatch() {
        if (_phase.value == GamePhase.PLAYING) {
            simulation.phase = GamePhase.PAUSED
            _phase.value = GamePhase.PAUSED
            simulation.moveInputX = 0f
            simulation.moveInputZ = 0f
            simulation.isAiming = false
        }
    }

    fun resumeMatch() {
        if (_phase.value == GamePhase.PAUSED) {
            simulation.phase = GamePhase.PLAYING
            _phase.value = GamePhase.PLAYING
        }
    }

    fun returnToLobby() {
        soundEngine.playSelect()
        simulation.phase = GamePhase.LOBBY
        simulation.moveInputX = 0f
        simulation.moveInputZ = 0f
        simulation.isAiming = false
        _lastResult.value = null
        _phase.value = GamePhase.LOBBY
    }

    fun toggleMute() {
        val next = !_records.value.soundMuted
        soundEngine.muted = next
        storage.saveMuted(next)
        _records.value = _records.value.copy(soundMuted = next)
    }

    fun onHudSnapshot(snapshot: HudSnapshot) {
        _hud.value = snapshot
    }

    fun setMoveInput(x: Float, z: Float) {
        simulation.moveInputX = x
        simulation.moveInputZ = z
    }

    fun setAimState(active: Boolean, x: Float, z: Float) {
        simulation.isAiming = active
        simulation.aimInputX = x
        simulation.aimInputZ = z
    }

    fun fireAttack(manualDirX: Float?, manualDirZ: Float?) {
        if (manualDirX != null && manualDirZ != null) {
            simulation.requestManualFire(manualDirX, manualDirZ)
        } else {
            simulation.requestAutoFire()
        }
    }

    fun triggerDash() {
        simulation.requestDash()
    }

    fun triggerUltimate() {
        simulation.requestUltimate()
    }

    override fun onCleared() {
        super.onCleared()
        soundEngine.release()
    }
}
