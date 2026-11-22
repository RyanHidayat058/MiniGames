package com.ryan.minigames.game.lightsout

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class LightsGameTest {
    @Test fun pressChangesOnlyTheLampAndOrthogonalNeighbors() {
        assertEquals(3, Integer.bitCount(LightsGame.toggleMask(0)))
        assertEquals(setOf(7,11,12,13,17), (0..24).filter { LightsGame.toggleMask(12) and (1 shl it) != 0 }.toSet())
    }
    @Test fun generatedScramblesHaveAReversibleSolution() {
        for (count in listOf(5,9,14)) repeat(15) { seed ->
            val game = LightsGame(count, Random(seed))
            assertFalse(game.won)
            val presses = (0..24).shuffled(Random(seed)).take(count)
            val mask = presses.fold(0) { bits, tile -> bits xor LightsGame.toggleMask(tile) }
            (if (mask == 0) listOf(12) else presses).forEach(game::press)
            assertTrue(game.won)
        }
    }
}
