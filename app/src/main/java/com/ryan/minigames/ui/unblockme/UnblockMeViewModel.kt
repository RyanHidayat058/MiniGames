package com.ryan.minigames.ui.unblockme

import com.ryan.minigames.data.preferences.RoundMetric
import com.ryan.minigames.data.preferences.RoundOutcome
import com.ryan.minigames.data.preferences.TrackedGame
import androidx.lifecycle.*
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.data.preferences.GamePreferences
import com.ryan.minigames.game.unblockme.UnblockMeEngine
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class UnblockMeViewModel(
    private val preferences: GamePreferences
) : ViewModel() {

    val engine = UnblockMeEngine(1)

    private val _engineState = MutableLiveData<UnblockMeEngine>()
    val engineState: LiveData<UnblockMeEngine> = _engineState

    private val _gameWonEvent = MutableLiveData<Int?>()
    val gameWonEvent: LiveData<Int?> = _gameWonEvent

    private var isRestored = false
    private var recordedVictory = false
    private var requestedLevel: Int? = null

    init {
        viewModelScope.launch {
            val savedLevel = preferences.unblockMeLevel.firstOrNull() ?: 1
            val savedState = preferences.unblockMeSavedState.firstOrNull()

            val restored = withContext(Dispatchers.Default) {
                savedState != null && engine.restoreFromJson(savedState)
            }
            val selected = requestedLevel
            if (selected != null || !restored) engine.loadLevel(selected ?: savedLevel)
            isRestored = true
            saveCurrentState()
            _engineState.value = engine
        }
    }

    fun onMoveMade() {
        _engineState.value = engine
        saveCurrentState()
        MiniGamesApplication.instance.soundManager.playUnblockSlide(isTargetBlock = engine.isWon)

        if (engine.isWon && !recordedVictory) {
            recordedVictory = true
            MiniGamesApplication.instance.soundManager.playUnblockWin()
            val moves = engine.movesCount
            val completedStage = engine.currentLevel
            val statMetrics = mapOf(RoundMetric.MOVES to moves.toLong())
            val nextLevel = engine.nextLevel
            MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                preferences.saveUnblockMeCompletedStage(completedStage)
                preferences.saveUnblockMeProgress(nextLevel, null)
                preferences.gameResults.record(TrackedGame.UNBLOCK, RoundOutcome.WON, "", statMetrics)
                preferences.recordDailyCompletion()
                MiniGamesApplication.instance.authAndSocialRepository.syncCurrentStreakToCloud()
            }
        }
    }

    fun showVictory() {
        if (engine.isWon && recordedVictory && _gameWonEvent.value == null) {
            _gameWonEvent.value = engine.movesCount
        }
    }

    fun undo() {
        if (engine.undo()) {
            _engineState.value = engine
            saveCurrentState()
        }
    }

    fun restart() {
        if (!isRestored) return
        recordedVictory = false
        _gameWonEvent.value = null
        engine.restart()
        _engineState.value = engine
        saveCurrentState()
    }

    fun nextLevel() {
        if (!isRestored) return
        selectLevel(engine.nextLevel)
    }

    fun selectLevel(level: Int) {
        if (!isRestored) {
            requestedLevel = level
            return
        }
        recordedVictory = false
        _gameWonEvent.value = null
        engine.loadLevel(level)
        _engineState.value = engine
        saveCurrentState()
    }

    fun saveCurrentState() {
        if (!isRestored) return
        if (!engine.isWon) {
            val json = engine.toJson()
            val level = engine.currentLevel
            MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                preferences.saveUnblockMeProgress(level, json)
            }
        }
    }
}

