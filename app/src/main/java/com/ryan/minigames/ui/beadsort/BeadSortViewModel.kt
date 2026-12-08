package com.ryan.minigames.ui.beadsort

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.data.preferences.GamePreferences
import com.ryan.minigames.data.preferences.RoundMetric
import com.ryan.minigames.data.preferences.RoundOutcome
import com.ryan.minigames.data.preferences.TrackedGame
import com.ryan.minigames.game.beadsort.BeadSortEngine
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class BeadSortViewModel(
    private val preferences: GamePreferences
) : ViewModel() {

    val engine = BeadSortEngine(1)

    private val _engineState = MutableLiveData<BeadSortEngine>()
    val engineState: LiveData<BeadSortEngine> = _engineState

    private val _gameWonEvent = MutableLiveData<Int?>()
    val gameWonEvent: LiveData<Int?> = _gameWonEvent

    private var recordedVictory = false
    private var isRestored = false

    fun initGame(
        requestedStage: Int = 1,
        continueExisting: Boolean = true,
        showcaseCompleted: Boolean = false
    ) {
        viewModelScope.launch {
            if (showcaseCompleted) {
                recordedVictory = false
                _gameWonEvent.value = null
                engine.loadCompletedShowcase(requestedStage)
                isRestored = true
                _engineState.value = engine
                return@launch
            }

            if (continueExisting) {
                val savedState = preferences.beadSortSavedState.firstOrNull()
                if (!savedState.isNullOrEmpty() && engine.restoreFromJson(savedState)) {
                    isRestored = true
                    _engineState.value = engine
                    return@launch
                }
            }

            // Start fresh
            preferences.saveBeadSortSavedState(null)
            engine.loadStage(requestedStage)
            isRestored = true
            _engineState.value = engine
        }
    }

    fun onMoveMade() {
        _engineState.value = engine
        saveCurrentState()

        if (engine.isWon && !recordedVictory) {
            recordedVictory = true
            val moves = engine.movesCount
            val stageNum = engine.stageNumber
            MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                preferences.saveBeadSortCompletedStage(stageNum)
                preferences.saveBeadSortSavedState(null) // Unfinished progress cleared
                preferences.gameResults.record(
                    TrackedGame.BEAD_SORT,
                    RoundOutcome.WON,
                    "",
                    mapOf(
                        RoundMetric.MOVES to moves.toLong(),
                        RoundMetric.SECONDS to engine.elapsedSeconds
                    )
                )
                preferences.recordDailyCompletion()
                MiniGamesApplication.instance.authAndSocialRepository.syncCurrentStreakToCloud()
            }
            _gameWonEvent.value = moves
        }
    }

    fun selectStage(stage: Int, startFresh: Boolean = true) {
        recordedVictory = false
        _gameWonEvent.value = null
        if (startFresh) {
            viewModelScope.launch {
                preferences.saveBeadSortSavedState(null)
            }
            engine.loadStage(stage)
        } else {
            engine.loadStage(stage)
        }
        _engineState.value = engine
        saveCurrentState()
    }

    fun retryCurrentStageRandom() {
        recordedVictory = false
        _gameWonEvent.value = null
        viewModelScope.launch {
            preferences.saveBeadSortSavedState(null)
        }
        engine.startRandomRetry()
        _engineState.value = engine
    }

    fun nextStage() {
        selectStage(engine.nextStageNumber, startFresh = true)
    }

    fun saveCurrentState() {
        if (!isRestored || engine.isShowcaseMode) return
        val won = engine.isWon
        val moves = engine.movesCount
        val snapshotJson = if (!won && moves > 0) engine.toJson() else null
        MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (won) {
                preferences.saveBeadSortSavedState(null)
            } else if (snapshotJson != null) {
                preferences.saveBeadSortSavedState(snapshotJson)
            }
        }
    }
}
