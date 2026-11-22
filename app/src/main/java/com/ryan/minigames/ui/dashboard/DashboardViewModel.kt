package com.ryan.minigames.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.asLiveData
import com.ryan.minigames.data.preferences.GamePreferences
import com.ryan.minigames.data.repository.BlockPuzzleRepository
import com.ryan.minigames.data.repository.SudokuRepository
import com.ryan.minigames.data.repository.WordleRepository

class DashboardViewModel(
    wordleRepository: WordleRepository,
    sudokuRepository: SudokuRepository,
    blockPuzzleRepository: BlockPuzzleRepository,
    preferences: GamePreferences
) : ViewModel() {

    val activeWordle = wordleRepository.activeGame.asLiveData()
    val activeSudoku = sudokuRepository.activeGame.asLiveData()
    val activeBlockPuzzle = blockPuzzleRepository.activeGame.asLiveData()
    val streakInfo = preferences.streakInfo.asLiveData()
}
