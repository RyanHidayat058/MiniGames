package com.ryan.minigames.game.sudoku

import com.ryan.minigames.game.sudoku.SudokuSolver
import org.junit.Assert.*
import org.junit.Test

class SudokuSolverTest {

    @Test
    fun testValidPlacement() {
        val board = IntArray(81) { 0 }
        board[0] = 5 // Row 0, col 0

        // Same row should fail
        assertFalse(SudokuSolver.isValidPlacement(board, 1, 5))
        // Same col should fail
        assertFalse(SudokuSolver.isValidPlacement(board, 9, 5))
        // Same 3x3 box should fail
        assertFalse(SudokuSolver.isValidPlacement(board, 10, 5))

        // Different box, row, col should succeed
        assertTrue(SudokuSolver.isValidPlacement(board, 30, 5))
    }

    @Test
    fun testSolveAndUniqueCount() {
        val basePuzzle = "000000010400000000020000000000050407008000300001090000300400200050100000000806000"
        val board = IntArray(81) { basePuzzle[it].digitToInt() }

        val count = SudokuSolver.countSolutions(board, maxCount = 2)
        assertEquals(1, count)

        val solved = board.copyOf()
        assertTrue(SudokuSolver.solve(solved))
        assertFalse(solved.contains(0))
    }
}
