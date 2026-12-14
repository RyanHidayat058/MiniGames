package com.ryan.minigames.ui.sandsort

import androidx.lifecycle.*
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.data.preferences.GamePreferences
import com.ryan.minigames.data.preferences.RoundMetric
import com.ryan.minigames.data.preferences.RoundOutcome
import com.ryan.minigames.data.preferences.TrackedGame
import com.ryan.minigames.game.sandsort.SandSortEngine
import com.ryan.minigames.game.sandsort.SandSortStages
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class SandSortViewModel(
    private val preferences: GamePreferences
) : ViewModel() {

    val engine = SandSortEngine(totalBottles = 5)

    private val _engineState = MutableLiveData<SandSortEngine>()
    val engineState: LiveData<SandSortEngine> = _engineState

    private val _selectedBottleIndex = MutableLiveData<Int>(-1)
    val selectedBottleIndex: LiveData<Int> = _selectedBottleIndex

    private val _currentStage = MutableLiveData<Int>(1)
    val currentStage: LiveData<Int> = _currentStage

    private val _isWonEvent = MutableLiveData<Int?>()
    val isWonEvent: LiveData<Int?> = _isWonEvent

    private var isRestored = false
    private var initializationStarted = false

    fun initializeStage(stage: Int, continueExisting: Boolean) {
        if (initializationStarted) return
        initializationStarted = true
        val clamped = stage.coerceIn(1, SandSortStages.TOTAL_STAGES)
        _currentStage.value = clamped

        viewModelScope.launch {
            val saved = if (continueExisting) preferences.sandSortSavedState.firstOrNull() else null
            val restoredOk = !saved.isNullOrEmpty() &&
                engine.restoreFromJson(saved) &&
                engine.currentStage == clamped

            if (!restoredOk) {
                engine.startStage(clamped)
                preferences.saveSandSortSavedState(engine.toJson())
            }
            isRestored = true
            _currentStage.value = engine.currentStage
            _engineState.value = engine
        }
    }

    fun saveCurrentState() {
        if (!isRestored) return
        if (!engine.isWon) {
            val json = engine.toJson()
            MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                preferences.saveSandSortSavedState(json)
            }
        }
    }

    fun canTransfer(fromIdx: Int, toIdx: Int): Boolean {
        return engine.canTransfer(fromIdx, toIdx)
    }

    /**
     * Executes a legal pour and returns Pair(success, bottleJustCompleted).
     */
    fun executeTransfer(fromIdx: Int, toIdx: Int): Pair<Boolean, Boolean> {
        val wasDestCompleted = engine.bottles.getOrNull(toIdx)?.isCompleted() == true
        val success = engine.transfer(fromIdx, toIdx)
        if (!success) return false to false

        val destNowCompleted = !wasDestCompleted && engine.bottles.getOrNull(toIdx)?.isCompleted() == true
        _selectedBottleIndex.value = -1
        _engineState.value = engine

        if (engine.isWon) {
            val stageNum = engine.currentStage
            val diff = SandSortStages.difficultyLabel(stageNum)
            val moves = engine.movesCount.toLong()
            MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                preferences.saveSandSortCompletedStage(stageNum)
                preferences.saveSandSortSavedState(null)
                preferences.gameResults.record(
                    TrackedGame.SAND,
                    RoundOutcome.WON,
                    diff,
                    mapOf(RoundMetric.MOVES to moves)
                )
                preferences.recordDailyCompletion()
                MiniGamesApplication.instance.authAndSocialRepository.syncCurrentStreakToCloud()
            }
            _isWonEvent.value = engine.movesCount
        } else {
            val json = engine.toJson()
            MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                preferences.saveSandSortSavedState(json)
            }
        }
        return true to destNowCompleted
    }

    /**
     * Handles selecting or deselecting a bottle. Returns:
     *  1 = selected, 0 = deselected, -1 = ignored (empty bottle)
     */
    fun onBottleSelectToggle(index: Int): Int {
        val selected = _selectedBottleIndex.value ?: -1
        return if (selected == -1) {
            if (index in engine.bottles.indices && engine.bottles[index].layers.isNotEmpty()) {
                _selectedBottleIndex.value = index
                1
            } else {
                -1
            }
        } else if (selected == index) {
            _selectedBottleIndex.value = -1
            0
        } else {
            -1
        }
    }

    fun undo(): Boolean {
        if (engine.undo()) {
            _selectedBottleIndex.value = -1
            _engineState.value = engine
            val json = engine.toJson()
            MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                preferences.saveSandSortSavedState(json)
            }
            return true
        }
        return false
    }

    fun restart() {
        engine.restartCurrentLevel()
        _selectedBottleIndex.value = -1
        _engineState.value = engine
        val json = engine.toJson()
        MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            preferences.saveSandSortSavedState(json)
        }
    }

    fun loadNextStage() {
        if (!isRestored) return
        val next = (engine.currentStage + 1).coerceAtMost(SandSortStages.TOTAL_STAGES)
        engine.startStage(next)
        _currentStage.value = next
        _selectedBottleIndex.value = -1
        _engineState.value = engine
        saveCurrentState()
    }

    fun consumeWonEvent() {
        _isWonEvent.value = null
    }
}
