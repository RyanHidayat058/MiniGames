package com.ryan.minigames.game.sudoku

object SudokuSolver {

    fun isValidPlacement(board: IntArray, index: Int, num: Int): Boolean {
        val row = index / 9
        val col = index % 9

        // Check row
        val rowStart = row * 9
        for (c in 0 until 9) {
            val idx = rowStart + c
            if (idx != index && board[idx] == num) return false
        }

        // Check column
        for (r in 0 until 9) {
            val idx = r * 9 + col
            if (idx != index && board[idx] == num) return false
        }

        // Check 3x3 box
        val boxRowStart = (row / 3) * 3
        val boxColStart = (col / 3) * 3
        for (r in 0 until 3) {
            for (c in 0 until 3) {
                val idx = (boxRowStart + r) * 9 + (boxColStart + c)
                if (idx != index && board[idx] == num) return false
            }
        }

        return true
    }

    /**
     * Solves the board and returns true if solvable.
     * The board is filled in-place with the solution.
     */
    fun solve(board: IntArray, randomize: Boolean = false): Boolean {
        val emptyIndex = board.indexOfFirst { it == 0 }
        if (emptyIndex == -1) return true

        val digits = if (randomize) (1..9).shuffled() else (1..9).toList()
        for (num in digits) {
            if (isValidPlacement(board, emptyIndex, num)) {
                board[emptyIndex] = num
                if (solve(board, randomize)) return true
                board[emptyIndex] = 0
            }
        }
        return false
    }

    /**
     * Counts solutions up to maxCount.
     * Useful for verifying unique solution (maxCount = 2).
     */
    fun countSolutions(board: IntArray, maxCount: Int = 2): Int {
        var count = 0

        fun backtrack(board: IntArray): Boolean {
            val emptyIndex = board.indexOfFirst { it == 0 }
            if (emptyIndex == -1) {
                count++
                return count >= maxCount
            }

            for (num in 1..9) {
                if (isValidPlacement(board, emptyIndex, num)) {
                    board[emptyIndex] = num
                    if (backtrack(board)) return true
                    board[emptyIndex] = 0
                }
            }
            return false
        }

        backtrack(board.copyOf())
        return count
    }
}
