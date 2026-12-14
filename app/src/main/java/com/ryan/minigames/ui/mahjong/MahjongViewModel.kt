package com.ryan.minigames.ui.mahjong

import androidx.lifecycle.*
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.data.preferences.GamePreferences
import com.ryan.minigames.game.mahjong.MahjongEngine
import com.ryan.minigames.game.mahjong.MahjongStages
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
    private var isInitialized = false

    fun initializeStage(stageNumber: Int, continueExisting: Boolean) {
        if (isInitialized && continueExisting) return
        isInitialized = true
        victoryRecorded = false
        _gameWonEvent.value = null

        viewModelScope.launch {
            var restored = false
            if (continueExisting) {
                val savedState = preferences.mahjongSavedState.firstOrNull()
                if (!savedState.isNullOrEmpty()) {
                    val ok = engine.restoreFromJson(savedState)
                    if (ok && engine.currentRound == stageNumber) {
                        restored = true
                    }
                }
            }
            if (!restored) {
                engine.loadStage(stageNumber)
                preferences.saveMahjongSavedState(null)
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
        val stageNum = engine.currentRound
        val next = (stageNum + 1).coerceAtMost(MahjongStages.TOTAL_STAGES)
        val pairs = engine.tiles.size / 2
        val app = MiniGamesApplication.instance
        app.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            preferences.saveMahjongCompletedStage(stageNum)
            preferences.saveMahjongSavedState(null)
            preferences.finishMahjongRound(next, pairs)
            app.authAndSocialRepository.syncCurrentStreakToCloud()
        }
        _gameWonEvent.value = true
    }

    fun undo() {
        if (engine.undo()) {
            _engineState.value = engine
            saveCurrentState()
        }
    }

    fun restartStage() {
        engine.restart()
        victoryRecorded = false
        _gameWonEvent.value = null
        _engineState.value = engine
        MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            preferences.saveMahjongSavedState(null)
        }
    }

    fun nextStage() {
        val next = if (engine.currentRound < MahjongStages.TOTAL_STAGES) engine.currentRound + 1 else 1
        engine.loadStage(next)
        victoryRecorded = false
        _gameWonEvent.value = null
        _engineState.value = engine
        MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            preferences.saveMahjongSavedState(null)
        }
    }

    fun clearGameWonEvent() {
        _gameWonEvent.value = null
    }

    fun saveCurrentState() {
        if (!isRestored) return
        if (!engine.isWon && engine.tiles.any { it.isRemoved }) {
            val json = engine.toJson()
            MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                preferences.saveMahjongSavedState(json)
            }
        }
    }
}
