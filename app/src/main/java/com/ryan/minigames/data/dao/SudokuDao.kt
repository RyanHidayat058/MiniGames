package com.ryan.minigames.data.dao

import androidx.room.*
import com.ryan.minigames.data.entity.SudokuGameEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SudokuDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(game: SudokuGameEntity): Long

    @Query("SELECT * FROM sudoku_games WHERE status IN ('IN_PROGRESS', 'PAUSED') ORDER BY id DESC LIMIT 1")
    fun getActiveGame(): Flow<SudokuGameEntity?>

    @Query("SELECT * FROM sudoku_games WHERE status IN ('IN_PROGRESS', 'PAUSED') ORDER BY id DESC LIMIT 1")
    suspend fun getActiveGameSync(): SudokuGameEntity?

    @Query("SELECT * FROM sudoku_games WHERE status NOT IN ('IN_PROGRESS', 'PAUSED') ORDER BY completedAt DESC")
    fun getCompletedGames(): Flow<List<SudokuGameEntity>>

    @Query("SELECT COUNT(*) FROM sudoku_games WHERE status NOT IN ('IN_PROGRESS', 'PAUSED')")
    fun getTotalCompletedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM sudoku_games WHERE status = 'WON'")
    fun getWinsCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM sudoku_games WHERE status = 'WON' AND difficulty = :difficulty")
    fun getWinsCountForDifficulty(difficulty: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM sudoku_games WHERE difficulty = :difficulty")
    fun getTotalGamesForDifficulty(difficulty: String): Flow<Int>

    @Query("SELECT MIN(elapsedTimeSeconds) FROM sudoku_games WHERE status = 'WON' AND difficulty = :difficulty")
    fun getBestTimeForDifficulty(difficulty: String): Flow<Long?>

    @Query("DELETE FROM sudoku_games WHERE status IN ('IN_PROGRESS', 'PAUSED')")
    suspend fun clearActiveGames()
}
