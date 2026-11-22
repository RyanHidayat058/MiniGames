package com.ryan.minigames.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sudoku_games")
data class SudokuGameEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val difficulty: String,
    val initialBoard: String,
    val currentBoard: String,
    val solutionBoard: String,
    val pencilNotes: List<List<Int>>,
    val mistakes: Int,
    val hintsUsed: Int,
    val elapsedTimeSeconds: Long,
    val status: String, // "IN_PROGRESS", "WON", "LOST"
    val startedAt: Long,
    val completedAt: Long? = null
)
