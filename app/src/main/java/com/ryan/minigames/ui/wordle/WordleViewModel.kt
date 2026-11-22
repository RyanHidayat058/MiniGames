package com.ryan.minigames.ui.wordle

import androidx.lifecycle.*
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.data.entity.WordleGameEntity
import com.ryan.minigames.data.repository.WordleRepository
import com.ryan.minigames.game.wordle.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class WordleViewModel(
    private val repository: WordleRepository,
    private val dictionaryManager: DictionaryManager
) : ViewModel() {

    private val _engineState = MutableLiveData<WordleEngine>()
    val engineState: LiveData<WordleEngine> = _engineState

    private val _guessEvent = MutableLiveData<GuessResult?>()
    val guessEvent: LiveData<GuessResult?> = _guessEvent

    private val _timerText = MutableLiveData("00:00")
    val timerText: LiveData<String> = _timerText

    private var activeGameId: Long = 0
    private var gameStartedAt: Long = System.currentTimeMillis()
    private var timerJob: Job? = null

    val engine: WordleEngine = WordleEngine(
        language = "id",
        wordLength = 5,
        dictionaryManager = dictionaryManager
    )

    init {
        _engineState.value = engine
    }

    fun initGame(language: String, wordLength: Int, continueExisting: Boolean = true) {
        viewModelScope.launch {
            if (continueExisting) {
                val existing = repository.getActiveGameSync()
                if (existing != null && existing.status == "IN_PROGRESS") {
                    activeGameId = existing.id
                    gameStartedAt = existing.startedAt
                    engine.loadFromEntity(existing)
                    _engineState.value = engine
                    updateTimerDisplay()
                    startTimer()
                    return@launch
                }
            }

            // Clear any lingering active games before starting fresh
            repository.clearActiveGames()

            // Start new game
            activeGameId = 0
            gameStartedAt = System.currentTimeMillis()
            engine.startNewGame(language, wordLength)
            _engineState.value = engine
            updateTimerDisplay()
            startTimer()
            saveCurrentState()
        }
    }

    fun addLetter(char: Char) {
        if (engine.addLetter(char)) {
            _engineState.value = engine
        }
    }

    fun deleteLetter() {
        if (engine.deleteLetter()) {
            _engineState.value = engine
        }
    }

    fun submitGuess() {
        val result = engine.submitGuess()
        _guessEvent.value = result
        _engineState.value = engine

        if (result is GuessResult.Success) {
            if (result.isGameOver) {
                stopTimer()
                val entity = engine.toEntity(
                    id = activeGameId,
                    startedAt = gameStartedAt,
                    completedAt = System.currentTimeMillis()
                )
                viewModelScope.launch(NonCancellable) {
                    repository.saveGame(entity)
                    repository.clearActiveGames()
                }
            } else {
                saveCurrentState()
            }
        }
    }

    fun clearGuessEvent() {
        _guessEvent.value = null
    }

    fun pauseAndSaveSync() {
        stopTimer()
        saveCurrentState(sync = true)
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive && engine.status == WordleGameStatus.IN_PROGRESS) {
                delay(1000)
                engine.elapsedTimeSeconds++
                updateTimerDisplay()
                if (engine.elapsedTimeSeconds % 10L == 0L) {
                    saveCurrentState(sync = false)
                }
            }
        }
    }

    private fun stopTimer() {
        timerJob?.cancel()
    }

    private fun updateTimerDisplay() {
        val totalSecs = engine.elapsedTimeSeconds
        val mins = totalSecs / 60
        val secs = totalSecs % 60
        _timerText.postValue(String.format("%02d:%02d", mins, secs))
    }

    fun saveCurrentState(sync: Boolean = false) {
        if (engine.status != WordleGameStatus.IN_PROGRESS) {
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
        stopTimer()
        if (engine.status == WordleGameStatus.IN_PROGRESS) {
            saveCurrentState(sync = true)
        }
    }
}
