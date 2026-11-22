package com.ryan.minigames.data.repository

import com.ryan.minigames.data.dao.SudokuDao
import com.ryan.minigames.data.entity.SudokuGameEntity
import kotlinx.coroutines.flow.Flow

class SudokuRepository(private val sudokuDao: SudokuDao) {
    val activeGame: Flow<SudokuGameEntity?> = sudokuDao.getActiveGame()
    val completedGames: Flow<List<SudokuGameEntity>> = sudokuDao.getCompletedGames()
    val totalGamesCount: Flow<Int> = sudokuDao.getTotalCompletedCount()
    val winsCount: Flow<Int> = sudokuDao.getWinsCount()

    fun getWinsCountForDifficulty(diff: String): Flow<Int> = sudokuDao.getWinsCountForDifficulty(diff)
    fun getTotalGamesForDifficulty(diff: String): Flow<Int> = sudokuDao.getTotalGamesForDifficulty(diff)
    fun getBestTimeForDifficulty(diff: String): Flow<Long?> = sudokuDao.getBestTimeForDifficulty(diff)

    suspend fun getActiveGameSync(): SudokuGameEntity? = sudokuDao.getActiveGameSync()

    suspend fun saveGame(game: SudokuGameEntity): Long = sudokuDao.insertOrUpdate(game)

    suspend fun clearActiveGames() = sudokuDao.clearActiveGames()
}
