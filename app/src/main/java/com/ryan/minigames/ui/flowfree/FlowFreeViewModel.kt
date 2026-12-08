package com.ryan.minigames.ui.flowfree

import androidx.lifecycle.*
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.data.preferences.GamePreferences
import com.ryan.minigames.data.preferences.RoundMetric
import com.ryan.minigames.data.preferences.RoundOutcome
import com.ryan.minigames.data.preferences.TrackedGame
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

    fun initGame(
        requestedLevel: Int = 1,
        continueExisting: Boolean = true,
        showcaseCompleted: Boolean = false
    ) {
        viewModelScope.launch {
            if (showcaseCompleted) {
                recordedVictory = false
                _gameWonEvent.value = null
                engine.loadCompletedShowcase(requestedLevel)
                isRestored = true
                _engineState.value = engine
                return@launch
            }

            if (continueExisting) {
                val savedState = preferences.flowFreeSavedState.firstOrNull()
                if (!savedState.isNullOrEmpty() && engine.restoreFromJson(savedState)) {
                    isRestored = true
                    _engineState.value = engine
                    return@launch
                }
            }

            preferences.saveFlowFreeSavedState(null)
            engine.loadLevel(requestedLevel)
            isRestored = true
            _engineState.value = engine
        }
    }

    fun onPipeUpdated() {
        _engineState.value = engine
        saveCurrentState()

        if (engine.isWon && !engine.isShowcaseMode && !recordedVictory) {
            recordedVictory = true
            val completedStage = engine.currentLevel
            val statMode = "${engine.level.size}x${engine.level.size}"
            val statMetrics = mapOf(RoundMetric.COVERAGE to (engine.getGridCoverage() * 100).toLong())
            MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                preferences.saveFlowFreeCompletedStage(completedStage)
                preferences.saveFlowFreeSavedState(null)
                preferences.gameResults.record(TrackedGame.FLOW, RoundOutcome.WON, statMode, statMetrics)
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
        _gameWonEvent.value = null
        engine.restart()
        _engineState.value = engine
        MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            preferences.saveFlowFreeSavedState(null)
        }
    }

    fun nextLevel() {
        recordedVictory = false
        _gameWonEvent.value = null
        val next = if (engine.currentLevel < FlowFreeLevels.TOTAL_STAGES) engine.currentLevel + 1 else 1
        engine.loadLevel(next)
        _engineState.value = engine
        MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            preferences.saveFlowFreeSavedState(null)
        }
    }

    fun selectLevel(level: Int) {
        recordedVictory = false
        _gameWonEvent.value = null
        engine.loadLevel(level)
        _engineState.value = engine
    }

    fun saveCurrentState() {
        if (!isRestored || engine.isShowcaseMode) return
        val won = engine.isWon
        val hasProgress = engine.paths.values.any { it.size >= 2 }
        val json = if (!won && hasProgress) engine.toJson() else null
        MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (won) {
                preferences.saveFlowFreeSavedState(null)
            } else if (json != null) {
                preferences.saveFlowFreeSavedState(json)
            }
        }
    }
}
