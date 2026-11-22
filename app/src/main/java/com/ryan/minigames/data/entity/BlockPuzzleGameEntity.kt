package com.ryan.minigames.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "block_puzzle_games")
data class BlockPuzzleGameEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val boardState: String,
    val activePieceType: String?,
    val activePieceX: Int,
    val activePieceY: Int,
    val activePieceRotation: Int,
    val nextPieceType: String,
    val score: Int,
    val bestScore: Int,
    val linesCleared: Int,
    val level: Int,
    val timeUntilNextRiseSeconds: Int,
    val elapsedTimeSeconds: Long,
    val status: String,
    val startedAt: Long,
    val completedAt: Long? = null
)
