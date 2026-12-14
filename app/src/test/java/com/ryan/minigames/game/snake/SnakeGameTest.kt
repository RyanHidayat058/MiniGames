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

    @Test
    fun all200StagesAreUniqueHaveSafeSpawnAndConnectedEmptySpace() {
        val seen = HashSet<String>()
        for (wraps in listOf(true, false)) {
            for (stage in 1..SnakeStages.TOTAL_STAGES) {
                val spec = SnakeStages.get(wraps, stage)
                val key = spec.obstacles.entries
                    .sortedBy { it.key.y * SnakeStages.COLUMNS + it.key.x }
                    .joinToString(",") { "${it.value.name[0]}${it.key.x}:${it.key.y}" }
                assertTrue("Duplicate Snake stage wraps=$wraps stage=$stage", seen.add(key))

                val game = SnakeGame.forStage(wraps, stage, Random(stage))
                assertTrue(game.segments.none { it in game.obstacles })
                assertTrue(game.fruits.none { it.cell in game.obstacles })

                // BFS connectivity check
                val start = game.segments.first()
                val visited = HashSet<SnakeCell>()
                val queue = ArrayDeque<SnakeCell>()
                visited.add(start)
                queue.addLast(start)
                while (queue.isNotEmpty()) {
                    val cur = queue.removeFirst()
                    for (dir in SnakeDirection.values()) {
                        val nx = cur.x + dir.dx
                        val ny = cur.y + dir.dy
                        val next = if (wraps) {
                            SnakeCell(Math.floorMod(nx, game.columns), Math.floorMod(ny, game.rows))
                        } else {
                            if (nx !in 0 until game.columns || ny !in 0 until game.rows) continue
                            SnakeCell(nx, ny)
                        }
                        if (next !in game.obstacles && visited.add(next)) {
                            queue.addLast(next)
                        }
                    }
                }
                assertEquals(
                    "Unreachable cells in wraps=$wraps stage=$stage",
                    game.playableCells,
                    visited.size
                )
            }
        }
    }

    @Test
    fun lossReasonDistinguishesWallAndObstacle() {
        val wallGame = SnakeGame(wraps = false, random = Random(55))
        repeat(wallGame.columns) { wallGame.advance() }
        assertEquals(ArcadeResult.LOST, wallGame.result)
        assertEquals(SnakeLossReason.WALL_OR_OBSTACLE, wallGame.lossReason)

        val head = SnakeCell(7, 8)
        val obsGame = SnakeGame(
            wraps = true,
            random = Random(7),
            obstacles = mapOf(SnakeCell(head.x + 1, head.y) to SnakeTerrain.ROCK)
        )
        obsGame.advance()
        assertEquals(ArcadeResult.LOST, obsGame.result)
        assertEquals(SnakeLossReason.WALL_OR_OBSTACLE, obsGame.lossReason)
    }

    @Test
    fun infiniteModeDoesNotWinUntilEntireBoardIsFull() {
        val game = SnakeGame.forInfinite(wraps = true, random = Random(11))
        assertEquals(14 * 17 - 3, game.goal)
        // Moving in a 4-cell loop where head follows tail should stay PLAYING, never WON
        game.turn(SnakeDirection.UP)
        game.advance()
        game.turn(SnakeDirection.LEFT)
        game.advance()
        game.turn(SnakeDirection.DOWN)
        game.advance()
        assertEquals(ArcadeResult.PLAYING, game.result)
    }
}
