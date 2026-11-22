package com.ryan.minigames.game.sudoku

enum class SudokuDifficulty(val displayName: String, val cluesCount: Int) {
    EASY("Easy", 40),
    MEDIUM("Medium", 34),
    HARD("Hard", 29),
    EXPERT("Expert", 25),
    MASTER("Master", 23),
    EXTREME("Extreme", 20)
}

enum class SudokuGameStatus {
    IN_PROGRESS,
    WON,
    LOST,
    PAUSED
}

data class SudokuCell(
    val row: Int,
    val col: Int,
    var value: Int = 0,
    var isGiven: Boolean = false,
    var isHint: Boolean = false,
    var isError: Boolean = false,
    val pencilNotes: MutableSet<Int> = mutableSetOf()
) {
    fun copy(): SudokuCell {
        val cell = SudokuCell(row, col, value, isGiven, isHint, isError)
        cell.pencilNotes.addAll(pencilNotes)
        return cell
    }
}
