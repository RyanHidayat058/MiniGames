package com.ryan.minigames.game.queens

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class QueensGameTest {
    @Test fun eachGeneratedRegionBoardHasAValidPlacement() {
        for (size in 6..8) repeat(10) { seed ->
            val game = QueensGame(size,Random(seed))
            val solution = queensSolutions(size,game.regions,1).single()
            solution.forEachIndexed { row,column -> game.tap(row*size+column,false) }
            assertTrue(game.won)
        }
    }
    @Test fun crownsTouchingDiagonallyConflict() {
        val game = QueensGame(6,Random(4))
        game.tap(0,false)
        game.tap(7,false)
        assertTrue(game.clashes(0))
        assertTrue(game.clashes(7))
    }
}
