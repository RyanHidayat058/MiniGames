package com.ryan.minigames.game.killersudoku

enum class KillerSudokuDifficulty(val displayName: String, val givenCount: Int) {
    EASY("Mudah", 28),
    MEDIUM("Sedang", 18),
    HARD("Sulit", 0)
}

data class KillerCage(
    val id: Int,
    val sum: Int,
    val cells: List<Pair<Int, Int>>
)

data class KillerCell(
    val row: Int,
    val col: Int,
    var value: Int = 0,
    var isGiven: Boolean = false,
    var isHint: Boolean = false,
    var isError: Boolean = false,
    val pencilNotes: MutableSet<Int> = mutableSetOf()
) {
    fun copy(): KillerCell {
        val c = KillerCell(row, col, value, isGiven, isHint, isError)
        c.pencilNotes.addAll(pencilNotes)
        return c
    }
}

data class KillerSudokuPuzzle(
    val solution: IntArray,
    val cages: List<KillerCage>,
    val initialGiven: IntArray
)
