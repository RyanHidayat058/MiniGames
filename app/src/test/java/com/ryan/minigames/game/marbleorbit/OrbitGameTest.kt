package com.ryan.minigames.game.marbleorbit

import com.ryan.minigames.ui.common.ArcadeResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class OrbitGameTest {
    @Test
    fun stagesKeepTheirTracksInsideTheBoardAndChangeTheCannon() {
        val maps = (0..2).map { stage -> orbitMap(stage, 2) }
        assertEquals(3, maps.map { it.cannon }.toSet().size)
        for (stage in 0..2) for (entrances in 1..2) {
            val map = orbitMap(stage, entrances)
            assertEquals(entrances, map.tracks.size)
            for (track in map.tracks) {
                assertTrue(track.length > .84f)
                assertTrue(track.samples.all { it.x in .04f.. .96f && it.y in .04f.. .96f })
            }
        }
    }

    @Test
    fun generatedTracksAreDistinctAndReplayFromTheirSeed() {
        val layouts = (1L..80L).map { seed ->
            val map = orbitMap(0, 2, seed)
            val paths = map.tracks.map { it.samples }
            assertEquals(paths, orbitMap(0, 2, seed).tracks.map { it.samples })
            assertTrue(paths.flatten().all { it.x in .04f.. .96f && it.y in .04f.. .96f })
            assertTrue(paths.flatten().all { (it - map.cannon).magnitude() > .29f })
            assertTrue(paths[0].all { first -> paths[1].all { second -> (first - second).magnitude() > .065f } })
            paths
        }
        assertEquals(80, layouts.toSet().size)
    }

    @Test
    fun unmatchedShotSlidesFromImpactToItsSlot() {
        val game = OrbitGame(0, 1, Random(61))
        val lane = game.lanes.single()
        lane.balls.clear()
        lane.balls.add(OrbitBall((game.ammo + 1) % OrbitGame.COLORS, .5f))
        assertTrue(game.fire(lane.track.at(.5f)))
        repeat(100) {
            if (game.shot != null) game.advance(.0125f)
        }
        val added = lane.balls.single { it.entry != null }
        val impact = checkNotNull(added.entry)
        assertTrue((impact - added.position(lane.track)).magnitude() < .00001f)
        repeat(26) { game.advance(.0125f) }
        assertEquals(1f, added.entryTime)
        assertTrue((added.position(lane.track) - impact).magnitude() > .025f)
        assertEquals(2, game.ballsLeft)
    }

    @Test
    fun aShotMatchesThreeAndOnlyClearingBothLanesWins() {
        val game = OrbitGame(0, 2, Random(30))
        val (target, other) = game.lanes
        target.balls.clear()
        other.balls.clear()
        target.balls.add(OrbitBall(game.ammo, .35f))
        target.balls.add(OrbitBall(game.ammo, .35f - OrbitGame.SPACING))
        other.balls.add(OrbitBall((game.ammo + 1) % OrbitGame.COLORS, .2f))
        assertTrue(game.fire(target.track.at(.35f)))
        repeat(80) { game.advance(.0125f) }
        assertEquals(3, game.popped)
        assertEquals(300, game.score)
        assertEquals(1, game.ballsLeft)
        assertEquals(ArcadeResult.PLAYING, game.result)
        other.balls.add(OrbitBall(other.balls.first().color, other.balls.first().distance - OrbitGame.SPACING))
        if (game.ammo != other.balls.first().color) game.swap()
        assertTrue(game.fire(other.track.at(other.balls.first().distance)))
        repeat(80) { game.advance(.0125f) }
        assertEquals(ArcadeResult.WON, game.result)
    }

    @Test
    fun eitherLaneReachingItsPortalEndsTheRound() {
        val game = OrbitGame(0, 2, Random(42))
        val lane = game.lanes[1]
        lane.balls.first().distance = lane.track.length
        game.advance(.0125f)
        assertEquals(ArcadeResult.LOST, game.result)
    }

    @Test
    fun ballsReachThePortalAndDisappearBeforeTheLossMessage() {
        val early = drainBall(.20f, 1.3f, 8, .30f)
        val late = drainBall(.20f, 1.3f, 8, .75f)
        assertTrue(early.distance in .20f..late.distance)
        assertEquals(1f, early.scale)
        assertTrue(drainBall(1.3f, 1.3f, 0, .11f).scale in .4f.. .6f)
        for (index in 0..45) {
            val ball = drainBall(-2f, 1.3f, index, ORBIT_LOSS_REVEAL_SECONDS)
            assertEquals(1.3f, ball.distance, .00001f)
            assertTrue(ball.scale < .01f)
        }
    }
}
