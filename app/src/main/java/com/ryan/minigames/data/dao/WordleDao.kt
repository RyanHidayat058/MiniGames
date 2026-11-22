package com.ryan.minigames.data.dao

import androidx.room.*
import com.ryan.minigames.data.entity.WordleGameEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WordleDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(game: WordleGameEntity): Long

    @Query("SELECT * FROM wordle_games WHERE status = 'IN_PROGRESS' ORDER BY id DESC LIMIT 1")
    fun getActiveGame(): Flow<WordleGameEntity?>

    @Query("SELECT * FROM wordle_games WHERE status = 'IN_PROGRESS' ORDER BY id DESC LIMIT 1")
    suspend fun getActiveGameSync(): WordleGameEntity?

    @Query("SELECT * FROM wordle_games WHERE status != 'IN_PROGRESS' ORDER BY completedAt DESC")
    fun getCompletedGames(): Flow<List<WordleGameEntity>>

    @Query("SELECT COUNT(*) FROM wordle_games WHERE status != 'IN_PROGRESS'")
    fun getTotalCompletedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM wordle_games WHERE status = 'WON'")
    fun getWinsCount(): Flow<Int>

    @Query("SELECT MIN(elapsedTimeSeconds) FROM wordle_games WHERE status = 'WON'")
    fun getBestTime(): Flow<Long?>

    @Query("DELETE FROM wordle_games WHERE status = 'IN_PROGRESS'")
    suspend fun clearActiveGames()
}
