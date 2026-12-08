package com.ryan.minigames.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.ui.blockpuzzle.BlockPuzzleViewModel
import com.ryan.minigames.ui.dashboard.DashboardViewModel
import com.ryan.minigames.ui.sudoku.SudokuViewModel
import com.ryan.minigames.ui.wordle.WordleViewModel

class ViewModelFactory(private val application: MiniGamesApplication) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(DashboardViewModel::class.java) -> {
                DashboardViewModel(
                    application.wordleRepository,
                    application.sudokuRepository,
                    application.blockPuzzleRepository,
                    application.preferences
                ) as T
            }
            modelClass.isAssignableFrom(WordleViewModel::class.java) -> {
                WordleViewModel(
                    application.wordleRepository,
                    application.dictionaryManager
                ) as T
            }
            modelClass.isAssignableFrom(SudokuViewModel::class.java) -> {
                SudokuViewModel(
                    application.sudokuRepository,
                    application.applicationScope
                ) as T
            }
            modelClass.isAssignableFrom(BlockPuzzleViewModel::class.java) -> {
                BlockPuzzleViewModel(
                    application.blockPuzzleRepository
                ) as T
            }
            modelClass.isAssignableFrom(com.ryan.minigames.ui.blockblast.BlockBlastViewModel::class.java) -> {
                com.ryan.minigames.ui.blockblast.BlockBlastViewModel(
                    application.preferences
                ) as T
            }
            modelClass.isAssignableFrom(com.ryan.minigames.ui.sandsort.SandSortViewModel::class.java) -> {
                com.ryan.minigames.ui.sandsort.SandSortViewModel(
                    application.preferences
                ) as T
            }
            modelClass.isAssignableFrom(com.ryan.minigames.ui.minesweeper.MinesweeperViewModel::class.java) -> {
                com.ryan.minigames.ui.minesweeper.MinesweeperViewModel(
                    application.preferences
                ) as T
            }
            modelClass.isAssignableFrom(com.ryan.minigames.ui.unblockme.UnblockMeViewModel::class.java) -> {
                com.ryan.minigames.ui.unblockme.UnblockMeViewModel(
                    application.preferences
                ) as T
            }
            modelClass.isAssignableFrom(com.ryan.minigames.ui.flowfree.FlowFreeViewModel::class.java) -> {
                com.ryan.minigames.ui.flowfree.FlowFreeViewModel(
                    application.preferences
                ) as T
            }
            modelClass.isAssignableFrom(com.ryan.minigames.ui.hashi.HashiViewModel::class.java) -> {
                com.ryan.minigames.ui.hashi.HashiViewModel(
                    application.preferences
                ) as T
            }
            modelClass.isAssignableFrom(com.ryan.minigames.ui.mahjong.MahjongViewModel::class.java) -> {
                com.ryan.minigames.ui.mahjong.MahjongViewModel(
                    application.preferences
                ) as T
            }
            modelClass.isAssignableFrom(com.ryan.minigames.ui.killersudoku.KillerSudokuViewModel::class.java) -> {
                com.ryan.minigames.ui.killersudoku.KillerSudokuViewModel(
                    application.preferences
                ) as T
            }
            modelClass.isAssignableFrom(com.ryan.minigames.ui.beadsort.BeadSortViewModel::class.java) -> {
                com.ryan.minigames.ui.beadsort.BeadSortViewModel(
                    application.preferences
                ) as T
            }
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
