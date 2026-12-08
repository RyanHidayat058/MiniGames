package com.ryan.minigames.ui.blockblast

import com.ryan.minigames.data.preferences.RoundMetric
import com.ryan.minigames.data.preferences.RoundOutcome
import com.ryan.minigames.data.preferences.TrackedGame
import androidx.lifecycle.*
import com.ryan.minigames.data.preferences.GamePreferences
import com.ryan.minigames.game.blockblast.BlockBlastEngine
import com.ryan.minigames.game.blockblast.BlockBlastPiece
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class BlockBlastViewModel(
    private val preferences: GamePreferences
) : ViewModel() {

    val engine = BlockBlastEngine()

    private val _engineState = MutableLiveData<BlockBlastEngine>()
    val engineState: LiveData<BlockBlastEngine> = _engineState

    private val _selectedDockIndex = MutableLiveData<Int>(-1)
    val selectedDockIndex: LiveData<Int> = _selectedDockIndex

    private val _bestScore = MutableLiveData<Int>(0)
    val bestScore: LiveData<Int> = _bestScore

    private val _gameOverEvent = MutableLiveData<Int?>()
    val gameOverEvent: LiveData<Int?> = _gameOverEvent

    private val _lastClearMessage = MutableLiveData<String?>()
    val lastClearMessage: LiveData<String?> = _lastClearMessage

    private val _clearedCellsEvent = MutableLiveData<List<BlockBlastEngine.ClearedCell>?>()
    val clearedCellsEvent: LiveData<List<BlockBlastEngine.ClearedCell>?> = _clearedCellsEvent

    private var isRestored = false

    init {
        viewModelScope.launch {
            val best = preferences.blockBlastBestScore.firstOrNull() ?: 0
            _bestScore.value = best

            val saved = preferences.blockBlastSavedState.firstOrNull()
            if (!saved.isNullOrEmpty() && engine.restoreFromJson(saved)) {
                isRestored = true
                _engineState.value = engine
            } else {
                engine.startNewGame()
                isRestored = true
                _engineState.value = engine
                preferences.saveBlockBlastSavedState(engine.toJson())
            }
        }
    }

    fun saveCurrentState() {
        if (!isRestored) return
        if (!engine.isGameOver) {
            val json = engine.toJson()
            com.ryan.minigames.MiniGamesApplication.instance.applicationScope.launch {
                preferences.saveBlockBlastSavedState(json)
            }
        }
    }

    fun selectDockPiece(index: Int) {
        val current = _selectedDockIndex.value ?: -1
        if (current == index) {
            _selectedDockIndex.value = -1
        } else {
            val piece = engine.dock.getOrNull(index)
            if (piece != null) {
                _selectedDockIndex.value = index
                com.ryan.minigames.MiniGamesApplication.instance.soundManager.playBlockPickup()
            }
        }
    }

    fun placePiece(dockIndex: Int, row: Int, col: Int) {
        val result = engine.placePiece(dockIndex, row, col)
        if (result.success) {
            _selectedDockIndex.value = -1

            if (result.linesCleared > 0) {
                com.ryan.minigames.MiniGamesApplication.instance.soundManager.playBlockClear(result.combo)
            } else {
                com.ryan.minigames.MiniGamesApplication.instance.soundManager.playBlockPlace()
            }

            if (result.clearedCells.isNotEmpty()) {
                _clearedCellsEvent.value = result.clearedCells
            }

            if (result.themeChangedTo != null) {
                _lastClearMessage.value = "TEMA BARU: ${result.themeChangedTo.displayName.uppercase()}!"
            } else if (result.combo > 1) {
                _lastClearMessage.value = "COMBO x${result.combo}!"
            } else if (result.linesCleared > 1) {
                _lastClearMessage.value = "CLEARED ${result.linesCleared} LINES!"
            } else {
                _lastClearMessage.value = null
            }

            val finalMetrics = mapOf(
                RoundMetric.SCORE to engine.score.toLong(),
                RoundMetric.LINES to engine.linesClearedTotal.toLong(),
                RoundMetric.COMBO to engine.bestCombo.toLong()
            )
            viewModelScope.launch {
                val currentBest = _bestScore.value ?: 0
                if (engine.score > currentBest) {
                    _bestScore.value = engine.score
                    preferences.saveBlockBlastBestScore(engine.score)
                }

                if (result.isGameOver) {
                    com.ryan.minigames.MiniGamesApplication.instance.applicationScope.launch {
                        preferences.gameResults.record(TrackedGame.BLOCK_BLAST, RoundOutcome.FINISHED, metrics = finalMetrics)
                        preferences.saveBlockBlastSavedState(null)
                    }
                    if (engine.score > 0) {
                        viewModelScope.launch {
                            preferences.recordDailyCompletion()
                            com.ryan.minigames.MiniGamesApplication.instance.authAndSocialRepository.syncCurrentStreakToCloud()
                        }
                    }
                    _gameOverEvent.value = engine.score
                } else {
                    val json = engine.toJson()
                    com.ryan.minigames.MiniGamesApplication.instance.applicationScope.launch {
                        preferences.saveBlockBlastSavedState(json)
                    }
                }
            }
            _engineState.value = engine
        }
    }

    fun consumeGameOverEvent() {
        _gameOverEvent.value = null
    }

    fun consumeClearedCellsEvent() {
        _clearedCellsEvent.value = null
    }

    fun restartGame() {
        engine.startNewGame()
        _selectedDockIndex.value = -1
        _lastClearMessage.value = null
        _engineState.value = engine
        val json = engine.toJson()
        com.ryan.minigames.MiniGamesApplication.instance.applicationScope.launch {
            preferences.saveBlockBlastSavedState(json)
        }
    }
}

