package com.ryan.minigames.game.blockpuzzle

enum class BlockPuzzleState {
    FALLING,
    LOCKING,
    RISING,
    CLEARING,
    GRAVITY,
    PAUSED,
    GAME_OVER
}

data class LineClearEvent(
    val clearedRows: List<Int>,
    val pointsAwarded: Int,
    val chainReactionCount: Int
)
