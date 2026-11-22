package com.ryan.minigames.ui.killersudoku

import com.ryan.minigames.data.preferences.RoundMetric
import com.ryan.minigames.data.preferences.RoundOutcome
import com.ryan.minigames.data.preferences.TrackedGame
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ryan.minigames.data.preferences.GamePreferences
import com.ryan.minigames.game.killersudoku.KillerSudokuDifficulty
import com.ryan.minigames.game.killersudoku.KillerSudokuEngine
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class KillerSudokuViewModel(
    private val preferences: GamePreferences
) : ViewModel() {

    private val _engineState = MutableLiveData<KillerSudokuEngine>()
    val engineState: LiveData<KillerSudokuEngine> = _engineState

    private val _timerText = MutableLiveData("00:00")
    val timerText: LiveData<String> = _timerText

    private val _gameWonEvent = MutableLiveData<Boolean>()
    val gameWonEvent: LiveData<Boolean> = _gameWonEvent

    private var timerJob: Job? = null
    lateinit var engine: KillerSudokuEngine
        private set

    fun initializeGame(difficulty: KillerSudokuDifficulty, continueExisting: Boolean) {
        viewModelScope.launch {
            engine = KillerSudokuEngine(difficulty)
            var restored = false

            if (continueExisting) {
                val savedJson = preferences.killerSudokuSavedState.firstOrNull()
                if (!savedJson.isNullOrEmpty()) {
                    restored = engine.restoreFromJson(savedJson)
                }
            }

            if (!restored) {
                engine.startNewGame(difficulty)
                persistState()
            }

            _engineState.value = engine
            startTimer()
        }
    }

    private fun startTimer() {
        timerJob?.cancel()
        updateTimerDisplay()
        if (engine.isFinished) return
        timerJob = viewModelScope.launch {
            while (isActive && !engine.isFinished) {
                delay(1000L)
                engine.elapsedTimeSeconds++
                updateTimerDisplay()
                if (engine.elapsedTimeSeconds % 5 == 0L) {
                    persistState()
                }
            }
        }
    }

    private fun updateTimerDisplay() {
        val totalSec = engine.elapsedTimeSeconds
        val m = totalSec / 60
        val s = totalSec % 60
        _timerText.postValue(String.format("%02d:%02d", m, s))
    }

    fun inputDigit(num: Int): Boolean {
        if (!engine.inputDigit(num)) return false
        if (engine.isLost) {
            timerJob?.cancel()
            val mode = engine.difficulty.name
            val metrics = roundMetrics()
            com.ryan.minigames.MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                preferences.gameResults.record(TrackedGame.KILLER, RoundOutcome.LOST, mode, metrics)
            }
        }
        _engineState.value = engine
        if (engine.isWon) {
            onGameWon()
        } else {
            persistState()
        }
        return true
    }

    fun clearCell() {
        if (engine.isWon) return
        if (engine.clearCell()) {
            _engineState.value = engine
            persistState()
        }
    }

    fun togglePencilMode() {
        if (engine.isFinished) return
        engine.isPencilMode = !engine.isPencilMode
        _engineState.value = engine
    }

    fun useHint() {
        if (engine.useHint()) {
            _engineState.value = engine
            if (engine.isWon) {
                onGameWon()
            } else {
                persistState()
            }
        }
    }

    fun restartGame() {
        val diff = engine.difficulty
        engine.startNewGame(diff)
        _engineState.value = engine
        _gameWonEvent.value = false
        startTimer()
        persistState()
    }

    private fun onGameWon() {
        timerJob?.cancel()
        _gameWonEvent.value = true
        val mode = engine.difficulty.name
        val seconds = engine.elapsedTimeSeconds
        val mistakes = engine.mistakes.toLong()
        val hints = engine.hintsUsed.toLong()
        com.ryan.minigames.MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            preferences.saveKillerSudokuSavedState(null)
            preferences.recordDailyCompletion()
            preferences.recordKillerSudokuWin(mode, seconds, mistakes, hints)
            com.ryan.minigames.MiniGamesApplication.instance.authAndSocialRepository.syncCurrentStreakToCloud()
        }
    }

    private fun roundMetrics() = mapOf(
        RoundMetric.SECONDS to engine.elapsedTimeSeconds,
        RoundMetric.MISTAKES to engine.mistakes.toLong(),
        RoundMetric.HINTS to engine.hintsUsed.toLong()
    )

    private fun persistState() {
        viewModelScope.launch {
            if (!engine.isWon) {
                preferences.saveKillerSudokuSavedState(engine.toJson())
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
    }
}

