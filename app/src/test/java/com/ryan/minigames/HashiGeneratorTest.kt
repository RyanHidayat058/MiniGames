package com.ryan.minigames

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
}
