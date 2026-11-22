package com.ryan.minigames.ui.sandsort

import com.ryan.minigames.data.preferences.RoundMetric
import com.ryan.minigames.data.preferences.RoundOutcome
import com.ryan.minigames.data.preferences.TrackedGame
import androidx.lifecycle.*
import com.ryan.minigames.data.preferences.GamePreferences
import com.ryan.minigames.game.sandsort.SandSortEngine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class SandSortViewModel(
    private val preferences: GamePreferences
) : ViewModel() {

    val engine = SandSortEngine(totalBottles = 7)

    private val _engineState = MutableLiveData<SandSortEngine>()
    val engineState: LiveData<SandSortEngine> = _engineState

    private val _selectedBottleIndex = MutableLiveData<Int>(-1)
    val selectedBottleIndex: LiveData<Int> = _selectedBottleIndex

    private val _currentLevel = MutableLiveData<Int>(1)
    val currentLevel: LiveData<Int> = _currentLevel

    private val _isWonEvent = MutableLiveData<Int?>()
    val isWonEvent: LiveData<Int?> = _isWonEvent

    private var isRestored = false

    private var initializationStarted = false

    fun initialize(newBottleCount: Int?) {
        if (initializationStarted) return
        initializationStarted = true
        viewModelScope.launch {
            val savedLevel = preferences.sandSortLevel.firstOrNull() ?: 1
            _currentLevel.value = savedLevel

            val saved = preferences.sandSortSavedState.firstOrNull()
            if (newBottleCount == null && !saved.isNullOrEmpty() && engine.restoreFromJson(saved)) {
                isRestored = true
                _engineState.value = engine
            } else {
                if (newBottleCount != null) engine.startNewGame(newBottleCount)
                isRestored = true
                _engineState.value = engine
                preferences.saveSandSortSavedState(engine.toJson())
            }
        }
    }

    fun saveCurrentState() {
        if (!isRestored) return
        if (!engine.isWon) {
            val json = engine.toJson()
            com.ryan.minigames.MiniGamesApplication.instance.applicationScope.launch {
                preferences.saveSandSortSavedState(json)
            }
        }
    }

    fun canTransfer(fromIdx: Int, toIdx: Int): Boolean {
        return engine.canTransfer(fromIdx, toIdx)
    }

    fun executeTransfer(fromIdx: Int, toIdx: Int) {
        val success = engine.transfer(fromIdx, toIdx)
        if (success) {
            _selectedBottleIndex.value = -1
            _engineState.value = engine

            if (engine.isWon) {
                val mode = "${engine.totalBottles} botol"
                val moves = engine.movesCount.toLong()
                com.ryan.minigames.MiniGamesApplication.instance.applicationScope.launch {
                    preferences.saveSandSortSavedState(null)
                    preferences.gameResults.record(TrackedGame.SAND, RoundOutcome.WON, mode, mapOf(RoundMetric.MOVES to moves))
                    preferences.recordDailyCompletion()
                    com.ryan.minigames.MiniGamesApplication.instance.authAndSocialRepository.syncCurrentStreakToCloud()
                }
                val nextLvl = (_currentLevel.value ?: 1) + 1
                _currentLevel.value = nextLvl
                viewModelScope.launch {
                    preferences.saveSandSortLevel(nextLvl)
                }
                _isWonEvent.value = engine.movesCount
            } else {
                val json = engine.toJson()
                com.ryan.minigames.MiniGamesApplication.instance.applicationScope.launch {
                    preferences.saveSandSortSavedState(json)
                }
            }
        }
    }

    fun onBottleClicked(index: Int) {
        val selected = _selectedBottleIndex.value ?: -1
        if (selected == -1) {
            // Select source bottle
            if (index in engine.bottles.indices && engine.bottles[index].layers.isNotEmpty()) {
                _selectedBottleIndex.value = index
            }
        } else if (selected == index) {
            // Deselect
            _selectedBottleIndex.value = -1
        } else {
            // Attempt pour
            executeTransfer(selected, index)
        }
    }

    fun undo() {
        if (engine.undo()) {
            _selectedBottleIndex.value = -1
            _engineState.value = engine
            val json = engine.toJson()
            com.ryan.minigames.MiniGamesApplication.instance.applicationScope.launch {
                preferences.saveSandSortSavedState(json)
            }
        }
    }

    fun restart() {
        engine.restartCurrentLevel()
        _selectedBottleIndex.value = -1
        _engineState.value = engine
        val json = engine.toJson()
        com.ryan.minigames.MiniGamesApplication.instance.applicationScope.launch {
            preferences.saveSandSortSavedState(json)
        }
    }

    fun nextLevel(bottleCount: Int = engine.totalBottles) {
        if (!isRestored) return
        engine.startNewGame(bottleCount)
        _selectedBottleIndex.value = -1
        _engineState.value = engine
        saveCurrentState()
    }

    fun consumeWonEvent() {
        _isWonEvent.value = null
    }
}

