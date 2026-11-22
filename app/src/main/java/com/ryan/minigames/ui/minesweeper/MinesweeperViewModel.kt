package com.ryan.minigames.ui.minesweeper

import com.ryan.minigames.data.preferences.RoundMetric
import com.ryan.minigames.data.preferences.RoundOutcome
import com.ryan.minigames.data.preferences.TrackedGame
import androidx.lifecycle.*
import com.ryan.minigames.data.preferences.GamePreferences
import com.ryan.minigames.game.minesweeper.MinesweeperDifficulty
import com.ryan.minigames.game.minesweeper.MinesweeperEngine
import com.ryan.minigames.game.minesweeper.MinesweeperGameStatus
import com.ryan.minigames.game.minesweeper.MinesweeperInteractionMode
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MinesweeperViewModel(
    private val preferences: GamePreferences
) : ViewModel() {

    val engine = MinesweeperEngine(MinesweeperDifficulty.MEDIUM)

    private val _engineState = MutableLiveData<MinesweeperEngine>()
    val engineState: LiveData<MinesweeperEngine> = _engineState

    private val _interactionMode = MutableLiveData(MinesweeperInteractionMode.DIG)
    val interactionMode: LiveData<MinesweeperInteractionMode> = _interactionMode

    private val _timerSeconds = MutableLiveData(0L)
    val timerSeconds: LiveData<Long> = _timerSeconds

    private val _gameWonEvent = MutableLiveData<Long?>()
    val gameWonEvent: LiveData<Long?> = _gameWonEvent

    private val _gameOverEvent = MutableLiveData<Boolean?>()
    val gameOverEvent: LiveData<Boolean?> = _gameOverEvent

    private var timerJob: Job? = null
    private var hasCustomDifficultySelected = false

    init {
        viewModelScope.launch {
            val savedDiffStr = preferences.minesweeperDifficulty.firstOrNull()
            val diff = MinesweeperDifficulty.fromName(savedDiffStr)

            val saved = preferences.minesweeperSavedState.firstOrNull()
            if (!hasCustomDifficultySelected && !saved.isNullOrEmpty() && engine.restoreFromJson(saved)) {
                _timerSeconds.value = engine.elapsedTimeSeconds
                _engineState.value = engine
                if (engine.status == MinesweeperGameStatus.IN_PROGRESS) {
                    startTimer()
                }
            } else if (!hasCustomDifficultySelected) {
                engine.startNewGame(diff)
                _engineState.value = engine
                preferences.saveMinesweeperSavedState(engine.toJson())
            }
        }
        _engineState.value = engine
    }

    fun setInteractionMode(mode: MinesweeperInteractionMode) {
        _interactionMode.value = mode
    }

    fun toggleInteractionMode() {
        val curr = _interactionMode.value ?: MinesweeperInteractionMode.DIG
        _interactionMode.value = if (curr == MinesweeperInteractionMode.DIG) {
            MinesweeperInteractionMode.FLAG
        } else {
            MinesweeperInteractionMode.DIG
        }
    }

    fun onCellClicked(row: Int, col: Int) {
        if (engine.status == MinesweeperGameStatus.WON || engine.status == MinesweeperGameStatus.LOST) return

        val mode = _interactionMode.value ?: MinesweeperInteractionMode.DIG
        if (mode == MinesweeperInteractionMode.FLAG) {
            engine.toggleFlag(row, col)
            _engineState.value = engine
            saveCurrentState()
            return
        }

        val wasNotStarted = (engine.status == MinesweeperGameStatus.NOT_STARTED)
        val changed = engine.revealCell(row, col)

        if (changed) {
            if (wasNotStarted && engine.status == MinesweeperGameStatus.IN_PROGRESS) {
                startTimer()
            }

            _engineState.value = engine
            handleGameEndIfAny()
            saveCurrentState()
        }
    }

    fun onCellLongClicked(row: Int, col: Int) {
        if (engine.status == MinesweeperGameStatus.WON || engine.status == MinesweeperGameStatus.LOST) return

        if (engine.toggleFlag(row, col)) {
            _engineState.value = engine
            saveCurrentState()
        }
    }

    private fun handleGameEndIfAny() {
        val mode = engine.difficulty.name
        val seconds = engine.elapsedTimeSeconds
        val metrics = mapOf(RoundMetric.SECONDS to seconds)
        if (engine.status == MinesweeperGameStatus.WON) {
            stopTimer()
            com.ryan.minigames.MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                preferences.saveMinesweeperSavedState(null)
                preferences.recordDailyCompletion()
                preferences.incrementMinesweeperGamesWon()
                preferences.recordMinesweeperWin(mode, seconds)
                com.ryan.minigames.MiniGamesApplication.instance.authAndSocialRepository.syncCurrentStreakToCloud()
            }
            _gameWonEvent.value = engine.elapsedTimeSeconds
        } else if (engine.status == MinesweeperGameStatus.LOST) {
            stopTimer()
            com.ryan.minigames.MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                preferences.gameResults.record(TrackedGame.MINES, RoundOutcome.LOST, mode, metrics)
                preferences.saveMinesweeperSavedState(null)
            }
            _gameOverEvent.value = true
        }
    }

    fun selectDifficulty(difficulty: MinesweeperDifficulty) {
        hasCustomDifficultySelected = true
        stopTimer()
        engine.startNewGame(difficulty)
        _timerSeconds.value = 0L
        _engineState.value = engine
        viewModelScope.launch {
            preferences.saveMinesweeperDifficulty(difficulty.name)
            preferences.saveMinesweeperSavedState(engine.toJson())
        }
    }

    fun restartGame() {
        stopTimer()
        engine.startNewGame(engine.difficulty)
        _timerSeconds.value = 0L
        _engineState.value = engine
        viewModelScope.launch {
            preferences.saveMinesweeperSavedState(engine.toJson())
        }
    }

    fun saveCurrentState() {
        if (engine.status == MinesweeperGameStatus.IN_PROGRESS || engine.status == MinesweeperGameStatus.NOT_STARTED) {
            engine.elapsedTimeSeconds = _timerSeconds.value ?: 0L
            val json = engine.toJson()
            com.ryan.minigames.MiniGamesApplication.instance.applicationScope.launch {
                preferences.saveMinesweeperSavedState(json)
            }
        }
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                val newTime = (_timerSeconds.value ?: 0L) + 1
                _timerSeconds.value = newTime
                engine.elapsedTimeSeconds = newTime
            }
        }
    }

    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    fun consumeWonEvent() {
        _gameWonEvent.value = null
    }

    fun consumeGameOverEvent() {
        _gameOverEvent.value = null
    }

    override fun onCleared() {
        super.onCleared()
        stopTimer()
    }
}
