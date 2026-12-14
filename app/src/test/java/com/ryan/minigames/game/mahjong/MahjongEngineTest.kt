package com.ryan.minigames.game.mahjong

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MahjongEngineTest {
    @Test
    fun lastMatchKeepsOriginalPositionsAndWins() {
        val engine = MahjongEngine(1)
        engine.tiles.clear()
        engine.tiles.addAll(listOf(
            MahjongTile(18, 6, 0, 5f, 2f),
            MahjongTile(19, 6, 0, 5f, 3f)
        ))

        assertEquals(listOf(5f, 5f), engine.tiles.filterNot { it.isRemoved }.map { it.row })
        assertEquals(listOf(2f, 3f), engine.tiles.filterNot { it.isRemoved }.map { it.col })

        assertTrue(engine.selectTile(18))
        assertEquals(MahjongSelectOutcome.SELECTED, engine.lastSelectOutcome)
        assertFalse(engine.isWon)

        assertTrue(engine.selectTile(19))
        assertEquals(MahjongSelectOutcome.MATCHED, engine.lastSelectOutcome)
        assertEquals(0, engine.getRemainingTilesCount())
        assertTrue(engine.isWon)
    }

    @Test
    fun mismatchReportsOutcomeAndClearsSelection() {
        val engine = MahjongEngine(1)
        engine.tiles.clear()
        engine.tiles.addAll(listOf(
            MahjongTile(0, 1, 0, 0f, 0f),
            MahjongTile(1, 2, 0, 0f, 2f)
        ))

        assertTrue(engine.selectTile(0))
        assertEquals(MahjongSelectOutcome.SELECTED, engine.lastSelectOutcome)
        assertTrue(engine.selectTile(1))
        assertEquals(MahjongSelectOutcome.MISMATCH, engine.lastSelectOutcome)
        assertEquals(null, engine.selectedTileId)
        assertEquals(2, engine.getRemainingTilesCount())
    }

    @Test
    fun all100StagesHaveUniqueLayoutsAndAreSolvable() {
        val stages = MahjongStages.allStages()
        assertEquals(100, stages.size)

        val uniqueLayouts = mutableSetOf<Set<Triple<Int, Float, Float>>>()
        val engine = MahjongEngine(1)

        for (def in stages) {
            val positions = def.tiles.map { Triple(it.layer, it.row, it.col) }.toSet()
            assertEquals("Overlapping coords in stage ${def.stageNumber}", def.tiles.size, positions.size)
            assertTrue("Duplicate layout in stage ${def.stageNumber}", uniqueLayouts.add(positions))
            assertTrue("Even symbol counts required in stage ${def.stageNumber}",
                def.tiles.groupingBy { it.symbolId }.eachCount().values.all { it % 2 == 0 })

            if (def.stageNumber % 10 == 0) {
                assertEquals(MahjongDifficulty.HARD, def.difficulty)
                assertTrue("Boss stage ${def.stageNumber} should have >= 72 tiles", def.tiles.size >= 72)
            }

            engine.loadStage(def.stageNumber)
            assertTrue("Stage ${def.stageNumber} must have at least one opening pair", engine.findAvailablePairs().isNotEmpty())
            assertTrue("Stage ${def.stageNumber} must be solvable to 0 tiles", canSolveWithMemo(engine, 15000))
        }
    }

    private fun canSolveWithMemo(engine: MahjongEngine, maxSteps: Int): Boolean {
        var steps = 0
        val failedStates = HashSet<String>()
        fun stateKey(): String = buildString(engine.tiles.size) {
            for (t in engine.tiles) append(if (t.isRemoved) '1' else '0')
        }
        fun dfs(): Boolean {
            if (engine.isWon) return true
            if (++steps > maxSteps) return false
            val key = stateKey()
            if (key in failedStates) return false

            val free = engine.tiles.filter { engine.isTileFree(it) }
            val bySym = free.groupBy { it.symbolId }
            val pairs = mutableListOf<Pair<MahjongTile, MahjongTile>>()
            for ((_, list) in bySym) {
                if (list.size >= 2) {
                    val sorted = list.sortedByDescending { it.layer }
                    for (i in sorted.indices) {
                        for (j in i + 1 until sorted.size) {
                            pairs.add(sorted[i] to sorted[j])
                        }
                    }
                }
            }
            pairs.sortByDescending { it.first.layer + it.second.layer }
            for ((a, b) in pairs) {
                engine.selectTile(a.id)
                engine.selectTile(b.id)
                if (dfs()) return true
                engine.undo()
            }
            failedStates.add(key)
            return false
        }
        return dfs()
    }
}
