package com.ryan.minigames.ui.sudoku

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ryan.minigames.data.repository.SudokuRepository
import com.ryan.minigames.game.sudoku.SudokuDifficulty
import com.ryan.minigames.game.sudoku.SudokuEngine
import com.ryan.minigames.game.sudoku.SudokuGameStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

class SudokuViewModel(
    private val repository: SudokuRepository,
    private val saveScope: CoroutineScope
) : ViewModel() {
    private val _engineState = MutableLiveData<SudokuEngine?>(null)
    val engineState: LiveData<SudokuEngine?> = _engineState
    val engine get() = _engineState.value

    private val _timerText = MutableLiveData("00:00")
    val timerText: LiveData<String> = _timerText

    private val _gameWonEvent = MutableLiveData<Boolean>()
    val gameWonEvent: LiveData<Boolean> = _gameWonEvent

    private val _gameOverEvent = MutableLiveData<Boolean>()
    val gameOverEvent: LiveData<Boolean> = _gameOverEvent

    private var activeGameId = 0L
    private var gameStartedAt = 0L
    private var screenResumed = false
    private var loadingJob: Job? = null
    private var timerJob: Job? = null
    private var pendingSave: Job? = null

    fun initGame(difficulty: SudokuDifficulty, continueExisting: Boolean = true) {
        if (loadingJob?.isActive == true) return
        timerJob?.cancel()
        _engineState.value = null
        _gameWonEvent.value = false
        _gameOverEvent.value = false
        loadingJob = viewModelScope.launch {
            pendingSave?.join()
            val existing = if (continueExisting) repository.getActiveGameSync() else null
            val loaded = if (existing != null) {
                activeGameId = existing.id
                gameStartedAt = existing.startedAt
                SudokuEngine(difficulty).apply { loadFromEntity(existing) }
            } else {
                repository.clearActiveGames()
                activeGameId = 0L
                gameStartedAt = System.currentTimeMillis()
                withContext(Dispatchers.Default) { SudokuEngine(difficulty) }
            }

            loaded.status = if (screenResumed) SudokuGameStatus.IN_PROGRESS else SudokuGameStatus.PAUSED
            _engineState.value = loaded
            updateTimerDisplay(loaded)
            if (screenResumed) startTimer(loaded)
            if (existing == null) save(loaded)
        }
    }

    fun selectCell(row: Int, col: Int) {
        val current = engine ?: return
        if (current.status != SudokuGameStatus.IN_PROGRESS) return
        current.selectCell(row, col)
        _engineState.value = current
    }

    fun inputNumber(num: Int) {
        val current = engine ?: return
        if (!current.isPencilMode && current.isNumberCompleted(num)) return
        if (current.inputNumber(num)) publishEdit(current)
    }

    fun erase() {
        val current = engine ?: return
        if (current.erase()) publishEdit(current)
    }

    fun togglePencilMode() {
        val current = engine ?: return
        if (current.status != SudokuGameStatus.IN_PROGRESS) return
        current.isPencilMode = !current.isPencilMode
        _engineState.value = current
    }

    fun useHint() {
        val current = engine ?: return
        if (current.useHint() != null) publishEdit(current)
    }

    fun onScreenResumed(pauseDialogShowing: Boolean) {
        screenResumed = true
        if (!pauseDialogShowing) resumeGame()
    }

    fun onScreenPaused() {
        screenResumed = false
        pauseGame()
        val save = pendingSave ?: return
        runBlocking { save.join() }
    }

    fun pauseGame() {
        val current = engine ?: return
        if (current.status == SudokuGameStatus.IN_PROGRESS) {
            current.status = SudokuGameStatus.PAUSED
            timerJob?.cancel()
            _engineState.value = current
            save(current)
        }
    }

    fun resumeGame() {
        val current = engine ?: return
        if (screenResumed && current.status == SudokuGameStatus.PAUSED) {
            current.status = SudokuGameStatus.IN_PROGRESS
            _engineState.value = current
            startTimer(current)
            save(current)
        }
    }

    private fun publishEdit(current: SudokuEngine) {
        _engineState.value = current
        val completed = current.status == SudokuGameStatus.WON || current.status == SudokuGameStatus.LOST
        save(current, completed)
        if (completed) {
            timerJob?.cancel()
            if (current.status == SudokuGameStatus.WON) _gameWonEvent.value = true
            else _gameOverEvent.value = true
        }
    }

    private fun startTimer(current: SudokuEngine) {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (current.status == SudokuGameStatus.IN_PROGRESS) {
                delay(1000)
                current.elapsedTimeSeconds++
                updateTimerDisplay(current)
                if (current.elapsedTimeSeconds % 10L == 0L) save(current)
            }
        }
    }

    private fun updateTimerDisplay(current: SudokuEngine) {
        val totalSeconds = current.elapsedTimeSeconds
        _timerText.value = String.format("%02d:%02d", totalSeconds / 60, totalSeconds % 60)
    }

    private fun save(current: SudokuEngine, completed: Boolean = false) {
        val snapshot = current.toEntity(
            startedAt = gameStartedAt,
            completedAt = if (completed) System.currentTimeMillis() else null
        )
        val previous = pendingSave
        pendingSave = saveScope.launch {
            previous?.join()
            try {
                // Resolve the ID after the previous write assigns it so fast edits update the same row.
                activeGameId = repository.saveGame(snapshot.copy(id = activeGameId))
                if (completed) repository.clearActiveGames()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
