package com.ryan.minigames.game.snake

import com.ryan.minigames.ui.common.ArcadeResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SnakeGameTest {
    @Test
    fun eachWallModeAppliesItsRule() {
        val closed = SnakeGame(wraps = false, random = Random(55))
        val open = SnakeGame(wraps = true, random = Random(55))
        val steps = open.columns - open.segments.first().x
        repeat(steps) {
            closed.advance()
            open.advance()
        }
        assertEquals(ArcadeResult.LOST, closed.result)
        assertEquals(0, open.segments.first().x)
        assertEquals(ArcadeResult.PLAYING, open.result)
    }

    @Test
    fun lastFruitGrowsTheSnakeAndLeavesNoFruitOnTheBoard() {
        val game = SnakeGame(wraps = false, random = Random(176), goal = 1)
        val fruit = game.fruits.single().cell
        val origin = game.segments.first()
        if (fruit.y == origin.y && fruit.x < origin.x) {
            game.turn(SnakeDirection.UP)
            game.advance()
        }
        val head = game.segments.first()
        if (fruit.y != head.y && head == origin) {
            game.turn(if (fruit.y < head.y) SnakeDirection.UP else SnakeDirection.DOWN)
            repeat(kotlin.math.abs(fruit.y - head.y)) { game.advance() }
        }
        val x = game.segments.first().x
        if (fruit.x != x) {
            game.turn(if (fruit.x < x) SnakeDirection.LEFT else SnakeDirection.RIGHT)
            repeat(kotlin.math.abs(fruit.x - x)) { game.advance() }
        }
        if (fruit.y != game.segments.first().y) {
            game.turn(SnakeDirection.DOWN)
            game.advance()
        }
        assertEquals(ArcadeResult.WON, game.result)
        assertEquals(4, game.segments.size)
        assertTrue(game.fruits.isEmpty())
    }

    @Test
    fun reverseTurnIsIgnored() {
        val game = SnakeGame(wraps = false, random = Random(3))
        val x = game.segments.first().x
        game.turn(SnakeDirection.LEFT)
        game.advance()
        assertEquals(x + 1, game.segments.first().x)
    }

    @Test
    fun turnPreviewRespondsWithoutChangingTheGridUntilTheNextStep() {
        val game = SnakeGame(wraps = true, random = Random(9))
        val start = game.segments.first()
        game.turn(SnakeDirection.UP)
        game.turn(SnakeDirection.LEFT)
        assertEquals(SnakeDirection.UP, game.nextDirection)
        assertEquals(start, game.segments.first())
        game.advance()
        assertEquals(SnakeCell(start.x, start.y - 1), game.segments.first())
        assertEquals(SnakeDirection.LEFT, game.nextDirection)
        game.advance()
        assertEquals(SnakeCell(start.x - 1, start.y - 1), game.segments.first())
    }

    @Test
    fun turnsHaveSmoothEntryAndWrapAcrossTheAdjacentEdge() {
        val from = SnakeCell(4, 4)
        val to = SnakeCell(4, 3)
        val behind = SnakeCell(3, 4)
        assertEquals(SnakePosition(4.5f, 4.5f), snakePosition(from, to, behind, 0f, 14, 17))
        val curve = snakePosition(from, to, behind, .3f, 14, 17)
        assertTrue(curve.x > 4.5f && curve.y in 3.5f..4.5f)
        assertEquals(SnakePosition(4.5f, 3.5f), snakePosition(from, to, behind, 1f, 14, 17))
        assertEquals(SnakePosition(14f, 8.5f),
            snakePosition(SnakeCell(13, 8), SnakeCell(0, 8), SnakeCell(12, 8), .5f, 14, 17))
    }
}
