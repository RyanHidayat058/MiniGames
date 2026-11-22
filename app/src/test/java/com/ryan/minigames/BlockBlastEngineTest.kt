package com.ryan.minigames

import com.ryan.minigames.game.blockblast.BlockBlastEngine
import com.ryan.minigames.game.blockblast.BlockBlastPiece
import org.junit.Assert.*
import org.junit.Test

class BlockBlastEngineTest {

    @Test
    fun testInitialState() {
        val engine = BlockBlastEngine()
        assertEquals(0, engine.score)
        assertEquals(0, engine.comboCount)
        assertFalse(engine.isGameOver)
        assertEquals(3, engine.dock.filterNotNull().size)
    }

    @Test
    fun testPlacementAndLineClear() {
        val engine = BlockBlastEngine()
        // Clear board
        for (r in 0 until 8) {
            for (c in 0 until 8) {
                engine.board[r][c] = 0
            }
        }

        // Fill 7 cells of row 0
        for (c in 0 until 7) {
            engine.board[0][c] = 0xFF00FF00.toInt()
        }

        // Provide 1x1 dot piece in dock slot 0
        engine.dock[0] = BlockBlastPiece("dot", arrayOf(intArrayOf(1)), 0xFF00FF00.toInt())

        // Place at (0, 7) to complete the row
        val res = engine.placePiece(0, 0, 7)
        assertTrue(res.success)
        assertEquals(1, res.linesCleared)
        assertTrue(res.pointsEarned > 0)
        assertEquals(1, res.combo)

        // Row 0 should now be cleared
        for (c in 0 until 8) {
            assertEquals(0, engine.board[0][c])
        }
    }

    @Test
    fun testCannotPlaceOutOfBoundsOrOverlap() {
        val engine = BlockBlastEngine()
        val piece2x2 = BlockBlastPiece("sq", arrayOf(intArrayOf(1, 1), intArrayOf(1, 1)), 0xFF00FF00.toInt())
        engine.dock[0] = piece2x2

        // Out of bounds
        assertFalse(engine.canPlace(piece2x2, 7, 7))

        // In bounds
        assertTrue(engine.canPlace(piece2x2, 0, 0))

        // Place piece
        engine.placePiece(0, 0, 0)

        // Overlapping placement should fail
        assertFalse(engine.canPlace(piece2x2, 0, 0))
    }
}


