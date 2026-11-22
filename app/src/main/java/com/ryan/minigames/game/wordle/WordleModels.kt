package com.ryan.minigames.game.wordle

enum class TileEvaluation {
    EMPTY,
    UNCHECKED,
    CORRECT,
    PRESENT,
    ABSENT
}

enum class KeyEvaluation {
    UNUSED,
    ABSENT,
    PRESENT,
    CORRECT
}

data class WordleLetter(
    val char: Char,
    val evaluation: TileEvaluation
)

enum class WordleGameStatus {
    IN_PROGRESS,
    WON,
    LOST
}

sealed class GuessResult {
    data class Success(val evaluations: List<TileEvaluation>, val isWin: Boolean, val isGameOver: Boolean) : GuessResult()
    object NotEnoughLetters : GuessResult()
    object WordNotInDictionary : GuessResult()
    object AlreadyFinished : GuessResult()
}
