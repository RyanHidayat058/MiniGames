package com.ryan.minigames.game.tictactoe

import com.ryan.minigames.game.tictactoe.TicTacToeEngine
import org.junit.Assert.*
import org.junit.Test

class TicTacToeEngineTest {

    @Test
    fun testWinDetection() {
        // Horizontal win
        val boardRow = listOf("X", "X", "X", "", "O", "", "O", "", "")
        assertEquals("X", TicTacToeEngine.checkWinner(boardRow))

        // Diagonal win
        val boardDiag = listOf("O", "X", "", "X", "O", "", "", "", "O")
        assertEquals("O", TicTacToeEngine.checkWinner(boardDiag))

        // Draw
        val boardDraw = listOf(
            "X", "O", "X",
            "X", "O", "O",
            "O", "X", "X"
        )
        assertEquals("DRAW", TicTacToeEngine.checkWinner(boardDraw))

        // In progress
        val inProgress = listOf("X", "O", "", "", "", "", "", "", "")
        assertNull(TicTacToeEngine.checkWinner(inProgress))
    }

    @Test
    fun testBotBlocksWinningMove() {
        // Human "X" has cells 0 and 1, threatening cell 2
        val board = listOf("X", "X", "", "", "O", "", "", "", "")
        val botMove = TicTacToeEngine.getBestBotMove(board, "O")
        // Bot must block at 2
        assertEquals(2, botMove)
    }

    @Test
    fun testBotTakesWinningMove() {
        // Bot "O" has cells 3 and 4, can win at 5
        val board = listOf("X", "X", "", "O", "O", "", "X", "", "")
        val botMove = TicTacToeEngine.getBestBotMove(board, "O")
        // Bot should take 5 to win rather than blocking
        assertEquals(5, botMove)
    }
}

