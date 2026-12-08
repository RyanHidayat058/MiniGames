package com.ryan.minigames.ui.hashi

import androidx.lifecycle.*
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.data.preferences.GamePreferences
import com.ryan.minigames.game.hashi.HashiDifficulty
import com.ryan.minigames.game.hashi.HashiEngine
import com.ryan.minigames.game.hashi.HashiStages
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class HashiViewModel(
    private val preferences: GamePreferences
) : ViewModel() {

    val engine = HashiEngine(HashiDifficulty.EASY)

    private val _engineState = MutableLiveData<HashiEngine>()
    val engineState: LiveData<HashiEngine> = _engineState

    private val _gameWonEvent = MutableLiveData<Boolean?>()
    val gameWonEvent: LiveData<Boolean?> = _gameWonEvent

    private var isRestored = false
    private var recordedVictory = false
    private var isInitialized = false

    fun initializeStage(stageNumber: Int, continueExisting: Boolean, showcaseCompleted: Boolean) {
        if (isInitialized && continueExisting) return
        isInitialized = true
        recordedVictory = showcaseCompleted
        _gameWonEvent.value = null

        viewModelScope.launch {
            var restored = false
            if (showcaseCompleted) {
                engine.loadStage(stageNumber, showcase = true)
                restored = true
            } else if (continueExisting) {
                val savedState = preferences.hashiSavedState.firstOrNull()
                if (!savedState.isNullOrEmpty()) {
                    val ok = engine.restoreFromJson(savedState)
                    if (ok && engine.stageNumber == stageNumber) {
                        restored = true
                    }
                }
            }

            if (!restored) {
                engine.loadStage(stageNumber, showcase = false)
                preferences.saveHashiSavedState(null)
            }

            isRestored = true
            _engineState.value = engine
        }
    }

    fun onBridgeToggled() {
        _engineState.value = engine
        saveCurrentState()

        if (engine.isWon && !engine.isShowcaseMode && !recordedVictory) {
            recordedVictory = true
            val stageNum = engine.stageNumber
            val statMode = engine.difficulty.name
            val bridgeCount = engine.bridges.values.sum().toLong()
            MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                preferences.saveHashiCompletedStage(stageNum)
                preferences.saveHashiSavedState(null)
                preferences.recordDailyCompletion()
                preferences.recordHashiWin(statMode, bridgeCount)
                MiniGamesApplication.instance.authAndSocialRepository.syncCurrentStreakToCloud()
            }
            _gameWonEvent.value = true
        }
    }

    fun undo() {
        if (engine.isShowcaseMode) return
        if (engine.undo()) {
            _engineState.value = engine
            saveCurrentState()
        }
    }

    fun restart() {
        recordedVictory = false
        _gameWonEvent.value = null
        if (engine.isShowcaseMode) {
            engine.loadStage(engine.stageNumber, showcase = false)
            MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                preferences.saveHashiSavedState(null)
            }
        } else {
            engine.restart()
            saveCurrentState()
        }
        _engineState.value = engine
    }

    fun nextStage() {
        recordedVictory = false
        _gameWonEvent.value = null
        val next = if (engine.stageNumber < HashiStages.TOTAL_STAGES) engine.stageNumber + 1 else 1
        engine.loadStage(next, showcase = false)
        _engineState.value = engine
        MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            preferences.saveHashiSavedState(null)
        }
    }

    fun clearGameWonEvent() {
        _gameWonEvent.value = null
    }

    fun saveCurrentState() {
        if (!isRestored || engine.isShowcaseMode) return
        if (!engine.isWon && engine.bridges.isNotEmpty()) {
            val json = engine.toJson()
            MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                preferences.saveHashiSavedState(json)
            }
        }
    }
}
