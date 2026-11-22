package com.ryan.minigames.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "wordle_games")
data class WordleGameEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val language: String,
    val wordLength: Int,
    val answer: String,
    val guesses: List<String>,
    val currentAttempt: Int,
    val elapsedTimeSeconds: Long,
    val status: String, // "IN_PROGRESS", "WON", "LOST"
    val startedAt: Long,
    val completedAt: Long? = null
)
