package com.ryan.minigames.data.repository

import com.ryan.minigames.data.dao.BlockPuzzleDao
import com.ryan.minigames.data.entity.BlockPuzzleGameEntity
import kotlinx.coroutines.flow.Flow

class BlockPuzzleRepository(private val blockPuzzleDao: BlockPuzzleDao) {
    val activeGame: Flow<BlockPuzzleGameEntity?> = blockPuzzleDao.getActiveGame()
    val bestScore: Flow<Int?> = blockPuzzleDao.getBestScore()
    val totalLinesCleared: Flow<Int?> = blockPuzzleDao.getTotalLinesCleared()
    val completedGames: Flow<List<BlockPuzzleGameEntity>> = blockPuzzleDao.getCompletedGames()

    suspend fun getActiveGameSync(): BlockPuzzleGameEntity? = blockPuzzleDao.getActiveGameSync()

    suspend fun saveGame(game: BlockPuzzleGameEntity): Long = blockPuzzleDao.insertOrUpdate(game)

    suspend fun clearActiveGames() = blockPuzzleDao.clearActiveGames()
}
