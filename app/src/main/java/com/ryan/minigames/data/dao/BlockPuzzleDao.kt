package com.ryan.minigames.data.dao

import androidx.room.*
import com.ryan.minigames.data.entity.BlockPuzzleGameEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BlockPuzzleDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(game: BlockPuzzleGameEntity): Long

    @Query("SELECT * FROM block_puzzle_games WHERE status != 'GAME_OVER' ORDER BY id DESC LIMIT 1")
    fun getActiveGame(): Flow<BlockPuzzleGameEntity?>

    @Query("SELECT * FROM block_puzzle_games WHERE status != 'GAME_OVER' ORDER BY id DESC LIMIT 1")
    suspend fun getActiveGameSync(): BlockPuzzleGameEntity?

    @Query("SELECT MAX(score) FROM block_puzzle_games")
    fun getBestScore(): Flow<Int?>

    @Query("SELECT SUM(linesCleared) FROM block_puzzle_games")
    fun getTotalLinesCleared(): Flow<Int?>

    @Query("SELECT * FROM block_puzzle_games WHERE status = 'GAME_OVER' ORDER BY completedAt DESC")
    fun getCompletedGames(): Flow<List<BlockPuzzleGameEntity>>

    @Query("DELETE FROM block_puzzle_games WHERE status != 'GAME_OVER'")
    suspend fun clearActiveGames()
}
