package com.ryan.minigames.game.sandsort

import com.ryan.minigames.game.sandsort.SandBottle
import com.ryan.minigames.game.sandsort.SandSortEngine
import org.junit.Assert.*
import org.junit.Test

class SandSortEngineTest {
    @Test
    fun changingBottleCountKeepsASolvableMix() {
        val engine = SandSortEngine(totalBottles = 5)
        for (count in listOf(5, 9, 7, 5)) {
            engine.startNewGame(count)
            assertEquals(count, engine.bottles.size)
            assertTrue(engine.bottles.any { it.layers.distinct().size > 1 })
            assertTrue(engine.bottles.all { it.layers.size <= it.capacity })
            val units = engine.bottles.flatMap { it.layers }.groupingBy { it }.eachCount()
            assertEquals(count - 2, units.size)
            assertTrue(units.values.all { it == 4 })
            if (count == 5) assertTrue(canSolve(engine.bottles.map { it.layers.toList() }))
        }
    }

    private fun canSolve(start: List<List<Int>>): Boolean {
        val seen = mutableSetOf<List<String>>()
        fun visit(board: List<List<Int>>): Boolean {
            if (board.all { it.isEmpty() || (it.size == 4 && it.distinct().size == 1) }) return true
            if (!seen.add(board.map { it.joinToString(",") }.sorted())) return false
            for ((sourceIndex, source) in board.withIndex()) {
                val color = source.lastOrNull() ?: continue
                for ((targetIndex, target) in board.withIndex()) {
                    if (targetIndex == sourceIndex || target.size == 4) continue
                    if (target.isNotEmpty() && target.last() != color) continue
                    val amount = minOf(4 - target.size, source.asReversed().takeWhile { it == color }.size)
                    if (target.isEmpty() && amount == source.size) continue
                    val next = board.toMutableList()
                    next[sourceIndex] = source.dropLast(amount)
                    next[targetIndex] = target + List(amount) { color }
                    if (visit(next)) return true
                }
            }
            return false
        }
        return visit(start)
    }

    @Test
    fun testTransferRules() {
        val engine = SandSortEngine(totalBottles = 5)
        // Set up deterministic test bottles:
        // Bottle 0: [0, 0, 1] (top is 1)
        // Bottle 1: [1, 1] (top is 1)
        // Bottle 2: [2, 2, 2, 2] (full)
        // Bottle 3: [] (empty)
        // Bottle 4: [] (empty)
        engine.bottles = mutableListOf(
            SandBottle(0, mutableListOf(0, 0, 1)),
            SandBottle(1, mutableListOf(1, 1)),
            SandBottle(2, mutableListOf(2, 2, 2, 2)),
            SandBottle(3, mutableListOf()),
            SandBottle(4, mutableListOf())
        )

        // Transfer from 0 to 1 should succeed because top colors match (1 == 1)
        assertTrue(engine.canTransfer(0, 1))
        assertTrue(engine.transfer(0, 1))
        assertEquals(listOf(0, 0), engine.bottles[0].layers)
        assertEquals(listOf(1, 1, 1), engine.bottles[1].layers)

        // Transfer into full bottle 2 should fail
        assertFalse(engine.canTransfer(0, 2))

        // Transfer from 0 into empty bottle 3 should succeed
        assertTrue(engine.canTransfer(0, 3))
        assertTrue(engine.transfer(0, 3))
        // Both units of 0 should pour over
        assertEquals(emptyList<Int>(), engine.bottles[0].layers)
        assertEquals(listOf(0, 0), engine.bottles[3].layers)

        // Test Undo
        assertTrue(engine.canUndo())
        assertTrue(engine.undo())
        assertEquals(listOf(0, 0), engine.bottles[0].layers)
    }

    @Test
    fun testWinCondition() {
        val engine = SandSortEngine(totalBottles = 5)
        engine.bottles = mutableListOf(
            SandBottle(0, mutableListOf(0, 0, 0, 0)),
            SandBottle(1, mutableListOf(1, 1, 1, 1)),
            SandBottle(2, mutableListOf(2, 2, 2, 2)),
            SandBottle(3, mutableListOf()),
            SandBottle(4, mutableListOf())
        )
        // Trigger check
        assertTrue(engine.bottles.all { it.isEmpty() || it.isCompleted() })
    }

    @Test
    fun all100StagesAreUniqueAndValid() {
        val seen = HashSet<String>()
        val engine = SandSortEngine()
        for (stage in 1..SandSortStages.TOTAL_STAGES) {
            engine.startStage(stage)
            assertEquals(stage, engine.currentStage)
            val key = engine.bottles.joinToString("|") { it.layers.joinToString(",") }
            assertTrue("Duplicate stage $stage", seen.add(key))
            assertEquals(2, engine.bottles.count { it.isEmpty() })
            assertTrue("Stage $stage has pre-completed bottle", engine.bottles.none { it.isCompleted() })
            val colorCounts = engine.bottles.flatMap { it.layers }.groupingBy { it }.eachCount()
            assertEquals(engine.totalBottles - 2, colorCounts.size)
            assertTrue(colorCounts.values.all { it == 4 })
        }
    }
}


