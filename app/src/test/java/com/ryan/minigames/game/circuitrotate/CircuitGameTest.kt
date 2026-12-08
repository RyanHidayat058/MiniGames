package com.ryan.minigames.game.circuitrotate

import com.ryan.minigames.ui.common.ArcadeResult
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class CircuitGameTest {
    @Test fun everyGeneratedBoardCanBeSolvedByRotationAndHasNoLeaks() {
        for (size in 5..7) {
            val layouts = mutableSetOf<List<Int>>()
            repeat(20) { seed ->
                val game = CircuitGame(size, Random(seed))
                assertEquals(ArcadeResult.PLAYING, game.result)
                layouts.add(game.tiles.toList())
                for (index in game.tiles.indices) {
                    repeat(4) { if (game.tiles[index] != game.solution[index]) game.turn(index) }
                }
                assertEquals(ArcadeResult.WON, game.result)
                assertEquals(0, game.leakCount)
                assertEquals(game.terminals.size, game.activeTerminals)
            }
            assertEquals(20, layouts.size)
        }
    }

    @Test fun all100StagesAreUniqueSolvableAndFollowDifficultyCurve() {
        val seenSolutions = HashSet<String>()
        for (stage in 1..CircuitStages.TOTAL_STAGES) {
            val def = CircuitStages.getStage(stage)
            val pos = ((stage - 1) % 10) + 1
            when {
                pos == 10 -> assertEquals("Stage $stage should be HARD", CircuitDifficulty.HARD, def.difficulty)
                pos <= 3 -> assertEquals("Stage $stage should be EASY", CircuitDifficulty.EASY, def.difficulty)
                else -> assertEquals("Stage $stage should be MEDIUM", CircuitDifficulty.MEDIUM, def.difficulty)
            }

            val sig = "${def.size}:${def.solution.joinToString(",")}"
            assertTrue("Duplicate circuit solution at stage $stage", seenSolutions.add(sig))

            val game = CircuitGame.forStage(stage, showcase = false)
            assertEquals("Stage $stage should start PLAYING", ArcadeResult.PLAYING, game.result)
            for (index in game.tiles.indices) {
                repeat(4) { if (game.tiles[index] != game.solution[index]) game.turn(index) }
            }
            assertEquals("Stage $stage must be solvable", ArcadeResult.WON, game.result)
            assertEquals(0, game.leakCount)
            assertEquals(game.terminals.size, game.activeTerminals)
        }
        assertEquals(100, seenSolutions.size)
    }

    @Test fun showcaseIsSolvedAndRetryOnlyScramblesRotations() {
        val showcase = CircuitGame.forStage(2, showcase = true)
        assertTrue(showcase.isShowcaseMode)
        assertEquals(ArcadeResult.WON, showcase.result)
        assertEquals(0, showcase.leakCount)
        assertFalse(showcase.turn(0))

        val retry1Seed = CircuitStages.pickRandomScrambleSeed(2, showcase.scrambleSeed)
        val retry1 = CircuitGame.forStage(2, scrambleSeed = retry1Seed, showcase = false)
        val retry2Seed = CircuitStages.pickRandomScrambleSeed(2, retry1Seed)
        val retry2 = CircuitGame.forStage(2, scrambleSeed = retry2Seed, showcase = false)

        // Exact same solution circuit layout for Stage 2
        assertArrayEquals(showcase.solution, retry1.solution)
        assertArrayEquals(showcase.solution, retry2.solution)
        // Different initial scrambled rotations
        assertFalse(retry1.tiles.contentEquals(retry2.tiles))
        assertEquals(ArcadeResult.PLAYING, retry1.result)
        assertEquals(ArcadeResult.PLAYING, retry2.result)
    }
}
