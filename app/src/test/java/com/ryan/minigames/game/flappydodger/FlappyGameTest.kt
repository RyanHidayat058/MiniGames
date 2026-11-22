package com.ryan.minigames.game.flappydodger

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class FlappyGameTest {
    @Test fun gravityLosesWithoutInput() {
        val game=FlappyGame(false,Random(1))
        repeat(240) { game.advance(1f/120f) }
        assertTrue(game.lost)
        assertEquals(0,game.score)
    }

    @Test fun crossingAGapScoresOnce() {
        val game=FlappyGame(false,Random(8))
        repeat(470) {
            if (game.y > .53f && game.velocity > 0f) game.flap()
            game.advance(1f/120f)
            if (game.score == 1) {
                assertFalse(game.lost)
                repeat(15) {
                    if (game.y > .53f && game.velocity > 0f) game.flap()
                    game.advance(1f/120f)
                }
                assertEquals(1,game.score)
                return
            }
        }
        fail("No gate was crossed.")
    }
}
