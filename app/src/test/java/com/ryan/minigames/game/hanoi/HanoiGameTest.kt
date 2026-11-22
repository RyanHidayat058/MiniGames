package com.ryan.minigames.game.hanoi

import org.junit.Assert.*
import org.junit.Test

class HanoiGameTest {
    @Test fun minimalSolutionsAndIllegalPlacements() {
        for (count in 3..5) {
            val game = HanoiGame(count)
            assertTrue(game.move(0,2) >= 0)
            assertEquals(-1,game.move(0,2))
            assertTrue(game.move(2,0) >= 0)
            fun transfer(n: Int, from: Int, via: Int, to: Int) {
                if (n == 0) return
                transfer(n-1,from,to,via)
                assertTrue(game.move(from,to) >= 0)
                transfer(n-1,via,from,to)
            }
            transfer(count,0,1,2)
            assertEquals(game.minimum+2,game.moves)
            assertTrue(game.won)
        }
    }
}
