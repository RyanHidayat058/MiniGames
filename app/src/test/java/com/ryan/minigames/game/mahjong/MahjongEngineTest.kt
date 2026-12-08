package com.ryan.minigames.game.mahjong

import com.ryan.minigames.game.mahjong.MahjongEngine
import com.ryan.minigames.game.mahjong.MahjongTile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class MahjongEngineTest {
    @Test
    fun lastMatchOnBottomRowCountsAsVictory() {
        val engine = MahjongEngine(2)
        engine.tiles.clear()
        engine.tiles.addAll(listOf(
            MahjongTile(18, 6, 0, 5f, 2f),
            MahjongTile(19, 6, 0, 5f, 3f)
        ))

        assertEquals(listOf(5f, 5f), engine.tiles.filterNot { it.isRemoved }.map { it.row })
        val shown = requireNotNull(engine.finalPairDisplay())
        assertEquals(listOf(18, 19), shown.map { it.id })
        assertEquals(listOf(0f, 1f), shown.map { it.col })
        assertTrue(shown.all { it.row == 0f && it.layer == 0 })

        assertTrue(engine.selectTile(shown[0].id))
        assertFalse(engine.isWon)
        assertTrue(engine.selectTile(shown[1].id))
        assertEquals(0, engine.getRemainingTilesCount())
        assertTrue(engine.isWon)
    }

    @Test
    fun stackedLastPairCanStillBeSelectedAndMatched() {
        val engine = MahjongEngine()
        engine.tiles.clear()
        engine.tiles.addAll(listOf(
            MahjongTile(id = 0, symbolId = 6, layer = 0, row = 2f, col = 2f),
            MahjongTile(id = 1, symbolId = 6, layer = 1, row = 2f, col = 2f)
        ))

        assertEquals(1, engine.findAvailablePairs().size)
        assertTrue(engine.selectTile(0))
        assertTrue(engine.selectTile(1))
        assertTrue(engine.isWon)
    }

    @Test
    fun generatedRoundsVaryAndStaySolvablePastRoundThree() {
        val random = Random(241)
        val engine = MahjongEngine(random = random)
        val layouts = mutableSetOf<Set<Triple<Int, Float, Float>>>()

        for (round in 1..100) {
            engine.loadRound(round)
            assertEquals(round, engine.currentRound)
            val positions = engine.tiles.map { Triple(it.layer, it.row, it.col) }.toSet()
            assertEquals(engine.tiles.size, positions.size)
            layouts.add(positions)
            assertTrue(engine.tiles.groupingBy { it.symbolId }.eachCount().values.all { it == 2 })

            var matches = 0
            while (!engine.isWon) {
                if (matches == 2) assertTrue(engine.shuffleRemaining())
                val pairs = engine.findAvailablePairs()
                assertTrue("No remaining pair in round $round after $matches matches", pairs.isNotEmpty())
                val (first, second) = pairs.random(random)
                assertTrue(engine.selectTile(first.id))
                assertTrue(engine.selectTile(second.id))
                matches++
            }
            assertEquals(0, engine.getRemainingTilesCount())
        }
        assertTrue(layouts.size > 3)
    }
}
