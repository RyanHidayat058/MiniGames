package com.ryan.minigames.ui.blockpuzzle

import androidx.lifecycle.*
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.data.repository.BlockPuzzleRepository
import com.ryan.minigames.game.blockpuzzle.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class BlockPuzzleViewModel(private val repository: BlockPuzzleRepository) : ViewModel() {

    val engine = BlockPuzzleEngine()

    private val _engineState = MutableLiveData<BlockPuzzleEngine>()
    val engineState: LiveData<BlockPuzzleEngine> = _engineState

    private val _gameOverEvent = MutableLiveData<Boolean?>()
    val gameOverEvent: LiveData<Boolean?> = _gameOverEvent

    private var activeGameId: Long = 0
    private var gameStartedAt: Long = System.currentTimeMillis()
    private var fallLoopJob: Job? = null
    private var riseLoopJob: Job? = null
    private var isGameOverHandled = false

    init {
        engine.onGameOverListener = {
            if (!isGameOverHandled) {
                isGameOverHandled = true
                stopGameLoops()
                _gameOverEvent.postValue(true)
                val entity = engine.toEntity(
                    id = activeGameId,
                    startedAt = gameStartedAt,
                    completedAt = System.currentTimeMillis()
                )
                viewModelScope.launch(NonCancellable) {
                    repository.saveGame(entity)
                    repository.clearActiveGames()
                }
            }
        }
        _engineState.value = engine
    }

    fun consumeGameOverEvent() {
        _gameOverEvent.value = null
    }

    fun initGame(continueExisting: Boolean = true) {
        isGameOverHandled = false
        _gameOverEvent.value = null
        viewModelScope.launch {
            if (continueExisting) {
                val existing = repository.getActiveGameSync()
                if (existing != null && existing.status != "GAME_OVER") {
                    activeGameId = existing.id
                    gameStartedAt = existing.startedAt
                    engine.loadFromEntity(existing)
                    engine.state = BlockPuzzleState.FALLING
                    if (engine.currentPiece == null) {
                        engine.spawnNextPiece()
                    }
                    _engineState.value = engine
                    startGameLoops()
                    return@launch
                }
            }

            // Clear any lingering active games
            repository.clearActiveGames()

            // Start new game
            activeGameId = 0
            gameStartedAt = System.currentTimeMillis()
            engine.startNewGame()
            _engineState.value = engine
            startGameLoops()
            saveCurrentState()
        }
    }

    fun moveLeft() {
        if (engine.moveLeft()) {
            _engineState.value = engine
        }
    }

    fun moveRight() {
        if (engine.moveRight()) {
            _engineState.value = engine
        }
    }

    fun rotate() {
        if (engine.rotate()) {
            _engineState.value = engine
        }
    }

    fun softDrop() {
        engine.softDrop()
        _engineState.value = engine
    }

    fun hardDrop() {
        engine.hardDrop()
        _engineState.value = engine
        if (engine.state != BlockPuzzleState.GAME_OVER) {
            saveCurrentState()
        }
    }

    fun pauseGame(sync: Boolean = false) {
        if (engine.state != BlockPuzzleState.GAME_OVER && engine.state != BlockPuzzleState.PAUSED) {
            engine.state = BlockPuzzleState.PAUSED
            stopGameLoops()
            _engineState.value = engine
            saveCurrentState(sync = sync)
        }
    }

    fun pauseAndSaveSync() {
        if (engine.state != BlockPuzzleState.GAME_OVER && engine.state != BlockPuzzleState.PAUSED) {
            engine.state = BlockPuzzleState.PAUSED
            stopGameLoops()
            _engineState.value = engine
        }
        saveCurrentState(sync = true)
    }

    fun resumeGame() {
        if (engine.state == BlockPuzzleState.PAUSED) {
            engine.state = BlockPuzzleState.FALLING
            startGameLoops()
            _engineState.value = engine
            saveCurrentState(sync = false)
        }
    }

    private fun startGameLoops() {
        stopGameLoops()

        // 1. Falling Loop
        fallLoopJob = viewModelScope.launch {
            while (isActive && engine.state != BlockPuzzleState.GAME_OVER) {
                if (engine.state == BlockPuzzleState.FALLING) {
                    val fallSpeed = (1000L - (engine.level - 1) * 40L).coerceAtLeast(300L)
                    delay(fallSpeed)
                    if (engine.state == BlockPuzzleState.FALLING) {
                        engine.softDrop()
                        _engineState.postValue(engine)
                    }
                } else {
                    delay(100)
                }
            }
        }

        // 2. Rising & Second Timer Loop
        riseLoopJob = viewModelScope.launch {
            while (isActive && engine.state != BlockPuzzleState.GAME_OVER) {
                delay(1000)
                if (engine.state != BlockPuzzleState.PAUSED && engine.state != BlockPuzzleState.GAME_OVER) {
                    engine.elapsedTimeSeconds++
                    engine.timeUntilNextRiseSeconds--
                    if (engine.timeUntilNextRiseSeconds <= 0) {
                        engine.riseNewRow()
                        _engineState.postValue(engine)
                    } else {
                        _engineState.postValue(engine)
                    }
                    if (engine.elapsedTimeSeconds % 10L == 0L) {
                        saveCurrentState(sync = false)
                    }
                }
            }
        }
    }

    private fun stopGameLoops() {
        fallLoopJob?.cancel()
        riseLoopJob?.cancel()
    }

    fun saveCurrentState(sync: Boolean = false) {
        if (engine.state == BlockPuzzleState.GAME_OVER) {
            return
        }
        val entity = engine.toEntity(
            id = activeGameId,
            startedAt = gameStartedAt
        )
        if (sync) {
            try {
                runBlocking(Dispatchers.IO) {
                    val newId = repository.saveGame(entity)
                    if (activeGameId == 0L) {
                        activeGameId = newId
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        } else {
            MiniGamesApplication.instance.applicationScope.launch {
                try {
                    val newId = repository.saveGame(entity)
                    if (activeGameId == 0L) {
                        activeGameId = newId
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopGameLoops()
        if (engine.state != BlockPuzzleState.GAME_OVER) {
            saveCurrentState(sync = true)
        }
    }
}
