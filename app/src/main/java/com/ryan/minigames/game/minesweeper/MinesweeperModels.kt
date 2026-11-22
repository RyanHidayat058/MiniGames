package com.ryan.minigames.game.minesweeper

enum class MinesweeperDifficulty(
    val rows: Int,
    val cols: Int,
    val mines: Int,
    val label: String
) {
    EASY(8, 8, 10, "Mudah"),
    MEDIUM(12, 9, 20, "Sedang"),
    HARD(16, 10, 35, "Sulit");

    companion object {
        fun fromName(name: String?): MinesweeperDifficulty {
            return entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: MEDIUM
        }
    }
}

enum class CellState {
    HIDDEN,
    REVEALED,
    FLAGGED
}

data class MinesweeperCell(
    val row: Int,
    val col: Int,
    var isMine: Boolean = false,
    var adjacentMines: Int = 0,
    var state: CellState = CellState.HIDDEN,
    var isExploded: Boolean = false
) {
    fun copy(): MinesweeperCell = MinesweeperCell(row, col, isMine, adjacentMines, state, isExploded)
}

enum class MinesweeperGameStatus {
    NOT_STARTED,
    IN_PROGRESS,
    WON,
    LOST
}

enum class MinesweeperInteractionMode {
    DIG,
    FLAG
}

