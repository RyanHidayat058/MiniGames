package com.ryan.minigames.game.queens

import org.junit.Assert.*
import org.junit.Test

class QueensGameTest {

    @Test
    fun all100StagesAreUniqueHaveAnchorAndAreSolvable() {
        val seen = HashSet<String>()
        for (stage in 1..QueensStages.TOTAL_STAGES) {
            val spec = QueensStages.get(stage)
            assertEquals(spec.size * spec.size, spec.regions.size)
            val key = "${spec.size}:" + spec.regions.joinToString(",")
            assertTrue("Duplicate stage layout at stage $stage", seen.add(key))

            // Verify at least 1 small anchor region (1-2 cells)
            val counts = IntArray(spec.size)
            for (r in spec.regions) counts[r]++
            assertTrue("Stage $stage missing small anchor region", counts.min() <= 2)

            // Verify at least 1 valid solution wins via tapCell
            val sol = queensSolutions(spec.size, spec.regions, limit = 1)
            assertEquals("Stage $stage has no solution", 1, sol.size)
            val game = QueensGame.forStage(stage)
            sol[0].forEachIndexed { row, col ->
                val outcome = game.tapCell(row * spec.size + col)
                assertEquals(QueensTapOutcome.PLACED, outcome)
            }
            assertTrue("Stage $stage should be won", game.won)
        }
    }

    @Test
    fun autoCrossCoversRowColAnd3x3AndPreservesOverlapsOnRemove() {
        val game = QueensGame.forStage(1) // 5x5
        // Place Queen A at (1, 1) -> index 6
        assertEquals(QueensTapOutcome.PLACED, game.tapCell(6))
        // Row 1, Col 1, and 3x3 around (1,1) should be auto-crossed
        assertTrue(game.isAutoCrossed(0))  // (0,0) diagonal 3x3
        assertTrue(game.isAutoCrossed(1))  // (0,1) same col
        assertTrue(game.isAutoCrossed(2))  // (0,2) diagonal 3x3
        assertTrue(game.isAutoCrossed(5))  // (1,0) same row
        assertTrue(game.isAutoCrossed(12)) // (2,2) diagonal 3x3
        assertTrue(game.isAutoCrossed(21)) // (4,1) same col

        // Tapping an auto-crossed cell is blocked
        assertEquals(QueensTapOutcome.BLOCKED, game.tapCell(12))
        assertEquals(0, game.marks[12])

        // Place Queen B at (3, 3) -> index 18 (not blocked by Queen A)
        assertEquals(QueensTapOutcome.PLACED, game.tapCell(18))
        // Cell (1, 3) = index 8 is covered by BOTH Queen A (row 1) and Queen B (col 3)
        assertTrue(game.isAutoCrossed(8))
        // Cell (3, 1) = index 16 is covered by BOTH Queen A (col 1) and Queen B (row 3)
        assertTrue(game.isAutoCrossed(16))
        // Cell (2, 2) = index 12 is covered by BOTH Queen A (3x3) and Queen B (3x3)
        assertTrue(game.isAutoCrossed(12))

        // Remove Queen B -> Queen B's exclusive cells uncross, but shared cells with Queen A MUST stay crossed!
        assertEquals(QueensTapOutcome.REMOVED, game.tapCell(18))
        assertTrue("Shared row/col cell must remain crossed", game.isAutoCrossed(8))
        assertTrue("Shared col/row cell must remain crossed", game.isAutoCrossed(16))
        assertTrue("Shared 3x3 cell must remain crossed", game.isAutoCrossed(12))
        assertFalse("Queen B exclusive cell should clear", game.isAutoCrossed(19))

        // Undo restores Queen B, Reset clears all
        assertTrue(game.undo())
        assertEquals(1, game.marks[18])
        assertTrue(game.reset())
        assertEquals(0, game.placed)
        assertFalse(game.isAutoCrossed(8))
    }
}
