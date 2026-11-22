package com.ryan.minigames.game.dinorunner

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class DinoGameTest {
    @Test fun rocksCauseCollisionsAndJumpingClearsThem() {
        val idle=DinoGame(false,Random(7))
        repeat(360) { idle.advance(1f/120f) }
        assertTrue(idle.lost)
        assertEquals(0,idle.passed)

        val runner=DinoGame(false,Random(7))
        repeat(360) {
            val first=runner.course.first()
            if (!first.passed && first.x < .42f && first.x > .3f && !runner.airborne) runner.jump()
            runner.advance(1f/120f)
            if (runner.passed > 0) {
                assertFalse(runner.lost)
                assertTrue(runner.speed > .43f)
                return
            }
        }
        fail("Dino did not clear the rock.")
    }

    @Test fun heldDuckCanStayActiveAndReleasingLetsTheDinoStand() {
        val game=DinoGame(false,Random(2))
        game.duck(true)
        repeat(60) { game.advance(1f/120f) }
        assertTrue(game.ducking)
        game.duck(false)
        repeat(45) { game.advance(1f/120f) }
        assertFalse(game.ducking)
    }

    @Test fun duckingLetsTheRunnerPassAnOverheadObstacle() {
        val game=DinoGame(true,Random(3))
        repeat(3600) {
            val obstacle=game.course.first { !it.passed }
            game.duck(obstacle.flying && obstacle.x < .54f)
            if (!obstacle.flying && obstacle.x < .43f && obstacle.x > .29f && !game.airborne) game.jump()
            game.advance(1f/120f)
            assertFalse("Collision before clearing an overhead obstacle.",game.lost)
            if (obstacle.flying && obstacle.passed) return
        }
        fail("No overhead obstacle was cleared.")
    }
}
