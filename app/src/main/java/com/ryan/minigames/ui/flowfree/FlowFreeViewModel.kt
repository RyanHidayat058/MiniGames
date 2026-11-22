package com.ryan.minigames.ui.flowfree

import com.ryan.minigames.data.preferences.RoundMetric
import com.ryan.minigames.data.preferences.RoundOutcome
import com.ryan.minigames.data.preferences.TrackedGame
import androidx.lifecycle.*
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.data.preferences.GamePreferences
import com.ryan.minigames.game.flowfree.FlowFreeEngine
import com.ryan.minigames.game.flowfree.FlowFreeLevels
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class FlowFreeViewModel(
    private val preferences: GamePreferences
) : ViewModel() {

    val engine = FlowFreeEngine(1)

    private val _engineState = MutableLiveData<FlowFreeEngine>()
    val engineState: LiveData<FlowFreeEngine> = _engineState

    private val _gameWonEvent = MutableLiveData<Boolean?>()
    val gameWonEvent: LiveData<Boolean?> = _gameWonEvent

    private var isRestored = false
    private var recordedVictory = false

    init {
        viewModelScope.launch {
            val savedLevel = preferences.flowFreeLevel.firstOrNull() ?: 1
            val savedState = preferences.flowFreeSavedState.firstOrNull()

            if (!savedState.isNullOrEmpty() && engine.restoreFromJson(savedState)) {
                // Restored successfully
            } else {
                engine.loadLevel(savedLevel)
                preferences.saveFlowFreeSavedState(engine.toJson())
            }
            isRestored = true
            _engineState.value = engine
        }
        _engineState.value = engine
    }

    fun onPipeUpdated() {
        _engineState.value = engine
        saveCurrentState()

        if (engine.isWon && !recordedVictory) {
            recordedVictory = true
            val statMode = "${engine.level.size}x${engine.level.size}"
            val statMetrics = mapOf(RoundMetric.COVERAGE to (engine.getGridCoverage() * 100).toLong())
            val nextLevel = engine.currentLevel + 1
            MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                preferences.gameResults.record(TrackedGame.FLOW, RoundOutcome.WON, statMode, statMetrics)
                preferences.saveFlowFreeSavedState(null)
                preferences.saveFlowFreeLevel(nextLevel)
                preferences.recordDailyCompletion()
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

    fun nextLevel() {
        recordedVictory = false
        val next = (engine.currentLevel % FlowFreeLevels.ALL_LEVELS.size) + 1
        engine.loadLevel(next)
        _engineState.value = engine
        saveCurrentState()
        viewModelScope.launch {
            preferences.saveFlowFreeLevel(next)
        }
    }

    fun selectLevel(level: Int) {
        recordedVictory = false
        engine.loadLevel(level)
        _engineState.value = engine
        saveCurrentState()
        viewModelScope.launch {
            preferences.saveFlowFreeLevel(level)
        }
    }

    fun saveCurrentState() {
        if (!isRestored) return
        if (!engine.isWon) {
            val json = engine.toJson()
            MiniGamesApplication.instance.applicationScope.launch {
                preferences.saveFlowFreeSavedState(json)
            }
        }
    }
}

