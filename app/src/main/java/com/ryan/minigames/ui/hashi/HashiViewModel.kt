package com.ryan.minigames.ui.hashi

import androidx.lifecycle.*
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.data.preferences.GamePreferences
import com.ryan.minigames.game.hashi.HashiDifficulty
import com.ryan.minigames.game.hashi.HashiEngine
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class HashiViewModel(
    private val preferences: GamePreferences
) : ViewModel() {

    val engine = HashiEngine(HashiDifficulty.MEDIUM)

    private val _engineState = MutableLiveData<HashiEngine>()
    val engineState: LiveData<HashiEngine> = _engineState

    private val _gameWonEvent = MutableLiveData<Boolean?>()
    val gameWonEvent: LiveData<Boolean?> = _gameWonEvent

    private var isRestored = false
    private var recordedVictory = false
    private var isInitialized = false

    fun initializeGame(diff: HashiDifficulty, continueExisting: Boolean) {
        if (isInitialized && continueExisting) return
        isInitialized = true

        viewModelScope.launch {
            var restored = false
            if (continueExisting) {
                val savedState = preferences.hashiSavedState.firstOrNull()
                if (!savedState.isNullOrEmpty()) {
                    restored = engine.restoreFromJson(savedState)
                }
            }

            if (!restored) {
                engine.loadNewGame(diff)
                preferences.saveHashiDifficulty(diff.name)
                preferences.saveHashiSavedState(engine.toJson())
            }

            isRestored = true
            _engineState.value = engine
        }
    }

    fun onBridgeToggled() {
        _engineState.value = engine
        saveCurrentState()

        if (engine.isWon && !recordedVictory) {
            recordedVictory = true
            val statMode = engine.difficulty.name
            val bridgeCount = engine.bridges.values.sum().toLong()
            MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                preferences.saveHashiSavedState(null)
                preferences.recordDailyCompletion()
                preferences.recordHashiWin(statMode, bridgeCount)
                MiniGamesApplication.instance.authAndSocialRepository.syncCurrentStreakToCloud()
            }
            _gameWonEvent.value = true
        }
    }

    fun undo() {
        if (engine.undo()) {
            _engineState.value = engine
            saveCurrentState()
        }
    }

    fun restart() {
        recordedVictory = false
        engine.restart()
        _engineState.value = engine
        saveCurrentState()
    }

    fun selectDifficulty(diff: HashiDifficulty) {
        recordedVictory = false
        _gameWonEvent.value = null
        engine.loadNewGame(diff)
        _engineState.value = engine
        saveCurrentState()
        viewModelScope.launch {
            preferences.saveHashiDifficulty(diff.name)
        }
    }

    fun nextBoard() {
        recordedVictory = false
        _gameWonEvent.value = null
        engine.loadNewGame(engine.difficulty)
        _engineState.value = engine
        saveCurrentState()
    }

    fun clearGameWonEvent() {
        _gameWonEvent.value = null
    }

    fun saveCurrentState() {
        if (!isRestored) return
        if (!engine.isWon) {
            val json = engine.toJson()
            MiniGamesApplication.instance.applicationScope.launch {
                preferences.saveHashiSavedState(json)
            }
        }
    }
}
