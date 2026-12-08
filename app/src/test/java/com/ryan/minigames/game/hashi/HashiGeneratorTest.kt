package com.ryan.minigames.game.hashi

import com.ryan.minigames.game.hashi.HashiDifficulty
import com.ryan.minigames.game.hashi.HashiEngine
import com.ryan.minigames.game.hashi.HashiGenerator
import org.junit.Assert.*
import org.junit.Test

class HashiGeneratorTest {

    @Test
    fun testGenerateEasy() {
        val level = HashiGenerator.generate(HashiDifficulty.EASY)
        assertNotNull(level)
        assertTrue(level.islands.size in 4..6)
        assertTrue(level.islands.all { it.requiredBridges in 1..8 })

        val solutions = HashiGenerator.countSolutions(level, maxCount = 2)
        assertEquals("Level should have exactly 1 unique solution", 1, solutions)
    }

    @Test
    fun testGenerateMedium() {
        val level = HashiGenerator.generate(HashiDifficulty.MEDIUM)
        assertNotNull(level)
        assertTrue(level.islands.size in 7..10)
        assertTrue(level.islands.all { it.requiredBridges in 1..8 })

        val solutions = HashiGenerator.countSolutions(level, maxCount = 2)
        assertEquals("Level should have exactly 1 unique solution", 1, solutions)
    }

    @Test
    fun testGenerateHard() {
        val level = HashiGenerator.generate(HashiDifficulty.HARD)
        assertNotNull(level)
        assertTrue(level.islands.size in 10..15)
        assertTrue(level.islands.all { it.requiredBridges in 1..8 })

        val solutions = HashiGenerator.countSolutions(level, maxCount = 2)
        assertEquals("Level should have exactly 1 unique solution", 1, solutions)
    }

    @Test
    fun testEngineWithGeneratedBoard() {
        val engine = HashiEngine(HashiDifficulty.EASY)
        assertNotNull(engine.level)
        assertTrue(engine.level.islands.isNotEmpty())
        assertFalse(engine.isWon)
        assertEquals(0, engine.bridges.size)
    }

    @Test
    fun testAll100StagesAreUniqueAndVerifiedSolvable() {
        val stages = HashiStages.allStages()
        assertEquals(100, stages.size)

        val uniqueLayouts = HashSet<List<Triple<Int, Int, Int>>>()
        val engine = HashiEngine(HashiDifficulty.EASY)

        for (def in stages) {
            val sig = def.level.islands.map { Triple(it.row, it.col, it.requiredBridges) }
                .sortedWith(compareBy({ it.first }, { it.second }, { it.third }))
            assertTrue("Duplicate layout at stage ${def.stageNumber}", uniqueLayouts.add(sig))

            if (def.stageNumber % 10 == 0) {
                assertEquals(HashiDifficulty.EXTREME, def.difficulty)
                assertTrue("Extreme stage ${def.stageNumber} should be portrait", def.level.rows > def.level.cols)
                if (def.stageNumber >= 50) {
                    assertTrue(
                        "Stage ${def.stageNumber} should have 22..30 islands, got ${def.level.islands.size}",
                        def.level.islands.size in 22..30
                    )
                }
            }

            // Replay every bridge through real engine rules (enforces canConnect / no blocked sight / no crossing)
            engine.loadStage(def.stageNumber, showcase = false)
            for ((pair, count) in def.solutionBridges) {
                repeat(count) {
                    assertTrue(
                        "Stage ${def.stageNumber} failed toggleBridge(${pair.first}, ${pair.second})",
                        engine.toggleBridge(pair.first, pair.second)
                    )
                }
            }
            assertTrue("Stage ${def.stageNumber} must be won after replaying solution", engine.isWon)
            assertTrue("Stage ${def.stageNumber} solution must satisfy win condition", engine.checkWinCondition())
        }
    }
}
