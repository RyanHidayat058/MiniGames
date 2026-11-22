package com.ryan.minigames.ui.mahjong

import androidx.lifecycle.*
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.data.preferences.GamePreferences
import com.ryan.minigames.game.mahjong.MahjongEngine
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class MahjongViewModel(
    private val preferences: GamePreferences
) : ViewModel() {

    val engine = MahjongEngine(1)

    private val _engineState = MutableLiveData<MahjongEngine>()
    val engineState: LiveData<MahjongEngine> = _engineState

    private val _gameWonEvent = MutableLiveData<Boolean?>()
    val gameWonEvent: LiveData<Boolean?> = _gameWonEvent

    private var isRestored = false
    private var victoryRecorded = false

    init {
        viewModelScope.launch {
            val savedRound = preferences.mahjongLevel.firstOrNull() ?: 1
            val savedState = preferences.mahjongSavedState.firstOrNull()

            if (!savedState.isNullOrEmpty() && engine.restoreFromJson(savedState)) {
                // Restored successfully
            } else {
                engine.loadRound(savedRound)
                preferences.saveMahjongSavedState(engine.toJson())
            }
            isRestored = true
            _engineState.value = engine
            if (engine.isWon) recordVictory()
        }
    }

    fun onTileMatched() {
        _engineState.value = engine
        if (engine.isWon) recordVictory() else saveCurrentState()
    }

    private fun recordVictory() {
        if (victoryRecorded) return
        victoryRecorded = true
        val next = engine.currentRound + 1
        val pairs = engine.tiles.size / 2
        val app = MiniGamesApplication.instance
        app.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            preferences.finishMahjongRound(next, pairs)
            app.authAndSocialRepository.syncCurrentStreakToCloud()
        }
        _gameWonEvent.value = true
    }

    fun showHint() {
        if (engine.showHint()) {
            _engineState.value = engine
        }
    }

    fun shuffle() {
        if (engine.shuffleRemaining()) {
            _engineState.value = engine
            saveCurrentState()
        }
    }

    fun nextRound() {
        val next = engine.currentRound + 1
        engine.loadRound(next)
        resetVictory()
        _engineState.value = engine
        saveCurrentState()
        viewModelScope.launch {
            preferences.saveMahjongLevel(next)
        }
    }

    fun saveCurrentState() {
        if (!isRestored) return
        if (!engine.isWon) {
            val json = engine.toJson()
            MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                preferences.saveMahjongSavedState(json)
            }
        }
    }

    private fun resetVictory() {
        victoryRecorded = false
        _gameWonEvent.value = false
    }
}

