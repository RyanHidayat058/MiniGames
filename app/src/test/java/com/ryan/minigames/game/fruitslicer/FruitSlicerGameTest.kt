package com.ryan.minigames.game.fruitslicer

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class FruitSlicerGameTest {
    @Test fun aSwipeScoresOnceAndATapDoesNotCut() {
        val game=FruitSlicerGame(false,Random(5))
        repeat(70) { game.advance(1f/120f) }
        val fruit=game.targets.first()
        assertTrue(game.cut(fruit.x,fruit.y,fruit.x,fruit.y).isEmpty())
        val hit=game.cut(fruit.x-.2f,fruit.y,fruit.x+.2f,fruit.y)
        assertEquals(listOf(fruit),hit)
        assertEquals(10,game.score)
        assertEquals(1,game.sliced)
        assertEquals(1,game.bestCombo)
        assertTrue(game.cut(fruit.x-.2f,fruit.y,fruit.x+.2f,fruit.y).isEmpty())
    }

    @Test fun easyHasThreeLivesAndHardEndsOnFirstBomb() {
        val easyGame = FruitSlicerGame(false, Random(2))
        repeat(FruitSlicerGame.MAX_LIVES) { index ->
            val bomb = awaitTarget(easyGame) { it.bomb }
            val missedBeforeHit = easyGame.missed
            assertTrue(bomb in cut(easyGame, bomb))
            assertEquals(FruitSlicerGame.MAX_LIVES - index - 1, easyGame.lives)
            assertEquals(missedBeforeHit, easyGame.missed)
            assertEquals(index == FruitSlicerGame.MAX_LIVES - 1, easyGame.lost)
            cut(easyGame, bomb)
            assertEquals(index + 1, easyGame.bombHits)
        }

        val hardGame = FruitSlicerGame(true, Random(2))
        assertEquals(1, hardGame.lives)
        val bomb = awaitTarget(hardGame) { it.bomb }
        assertTrue(bomb in cut(hardGame, bomb))
        assertEquals(0, hardGame.lives)
        assertTrue(hardGame.lost)
    }

    @Test fun missedFruitResetsTheComboButNeverCostsLives() {
        val game = FruitSlicerGame(false, Random(5))
        repeat(1600) { game.advance(1f / 120f) }
        assertTrue(game.missed > 3)
        assertEquals(3, game.lives)
        assertFalse(game.lost)
    }

    @Test fun consecutiveCutsMultiplyScoreAcrossSwipesUntilAFruitFalls() {
        val game = FruitSlicerGame(false, Random(5))
        cut(game, awaitTarget(game) { !it.bomb })
        cut(game, awaitTarget(game) { !it.bomb })
        assertEquals(30, game.score)
        assertEquals(2, game.combo)
        assertEquals(2, game.multiplier)

        val beginningMisses = game.missed
        repeat(330) {
            if (game.missed == beginningMisses) game.advance(1f / 120f)
        }
        assertTrue(game.missed > beginningMisses)
        assertEquals(0, game.combo)
        assertEquals(1, game.multiplier)
        assertEquals(2, game.bestCombo)
        assertEquals(3, game.lives)
        cut(game, awaitTarget(game) { !it.bomb })
        assertEquals(40, game.score)
        assertEquals(1, game.combo)
    }

    private fun awaitTarget(game: FruitSlicerGame, matches: (AirFruit) -> Boolean): AirFruit {
        repeat(3600) {
            game.targets.firstOrNull { fruit ->
                fruit.y in .20f.. .89f && matches(fruit) && game.targets.none { other ->
                    other !== fruit && kotlin.math.hypot(other.x - fruit.x, other.y - fruit.y) < .065f
                }
            }?.let { return it }
            game.advance(1f / 120f)
        }
        error("No target appeared")
    }

    private fun cut(game: FruitSlicerGame, fruit: AirFruit) =
        game.cut(fruit.x - .012f, fruit.y, fruit.x + .012f, fruit.y)
}
