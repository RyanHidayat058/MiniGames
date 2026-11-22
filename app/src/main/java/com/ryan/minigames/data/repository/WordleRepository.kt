package com.ryan.minigames.data.repository

import com.ryan.minigames.data.dao.WordleDao
import com.ryan.minigames.data.entity.WordleGameEntity
import kotlinx.coroutines.flow.Flow

class WordleRepository(private val wordleDao: WordleDao) {
    val activeGame: Flow<WordleGameEntity?> = wordleDao.getActiveGame()
    val completedGames: Flow<List<WordleGameEntity>> = wordleDao.getCompletedGames()
    val totalGamesCount: Flow<Int> = wordleDao.getTotalCompletedCount()
    val winsCount: Flow<Int> = wordleDao.getWinsCount()
    val bestTime: Flow<Long?> = wordleDao.getBestTime()

    suspend fun getActiveGameSync(): WordleGameEntity? = wordleDao.getActiveGameSync()

    suspend fun saveGame(game: WordleGameEntity): Long = wordleDao.insertOrUpdate(game)

    suspend fun clearActiveGames() = wordleDao.clearActiveGames()
}
