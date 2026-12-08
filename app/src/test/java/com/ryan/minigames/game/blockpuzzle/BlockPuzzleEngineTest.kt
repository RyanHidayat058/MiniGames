package com.ryan.minigames.game.blockpuzzle

import com.ryan.minigames.game.blockpuzzle.BlockPuzzleEngine
import org.junit.Assert.assertEquals
import org.junit.Test

class BlockPuzzleEngineTest {

    @Test
    fun testLineClearAndPerCellGravity() {
        val engine = BlockPuzzleEngine()

        // Clear board completely
        for (r in 0 until 15) {
            for (c in 0 until 15) {
                engine.board[r][c] = 0
            }
        }

        // Fill bottom row (row 14) with 15 blocks
        for (c in 0 until 15) {
            engine.board[14][c] = 0xFFFFFFFF.toInt()
        }

        // Place floating blocks in column 5 at row 10 and 11
        engine.board[10][5] = 0xFF38BDF8.toInt()
        engine.board[11][5] = 0xFF38BDF8.toInt()

        // Trigger line clear and gravity
        engine.processLineClearsAndGravity()

        // Row 14 should have been cleared, and the floating blocks at row 10,11 should drop down to rows 13 and 14!
        assertEquals(0, engine.board[10][5])
        assertEquals(0, engine.board[11][5])
        assertEquals(0xFF38BDF8.toInt(), engine.board[13][5])
        assertEquals(0xFF38BDF8.toInt(), engine.board[14][5])
        assertEquals(1, engine.linesCleared)
    }

    @Test
    fun testRisingRowPushesUp() {
        val engine = BlockPuzzleEngine()
        // Clear board
        for (r in 0 until 15) {
            for (c in 0 until 15) {
                engine.board[r][c] = 0
            }
        }

        // Set a block at row 10, col 3
        engine.board[10][3] = 0xFFFBBF24.toInt()

        // Trigger rise
        engine.riseNewRow()

        // Block should now be at row 9, col 3
        assertEquals(0, engine.board[10][3])
        assertEquals(0xFFFBBF24.toInt(), engine.board[9][3])
    }
}
