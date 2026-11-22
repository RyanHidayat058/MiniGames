package com.ryan.minigames.game.memorygrid

import com.ryan.minigames.ui.common.ArcadeResult
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class MemoryGridGameTest {
    @Test fun difficultyChangesPreviewAndSequenceLengthAndAllLayoutsCanBeCompleted() {
        val difficulties = MemoryDifficulty.entries
        assertEquals(listOf(5,8,12), difficulties.map { it.count })
        for ((index, difficulty) in difficulties.withIndex()) {
            val first = MemoryGridGame(difficulty, Random(1))
            val second = MemoryGridGame(difficulty, Random(2))
            assertEquals(2f - index * .5f, first.preview, .0001f)
            assertFalse(first.positions.contentEquals(second.positions))
            assertFalse(first.select(first.positions.first()))
            first.advance(3f)
            first.positions.forEach { assertTrue(first.select(it)) }
            assertEquals(ArcadeResult.WON, first.result)
        }
    }
    @Test fun tappingTheWrongNumberEndsTheRound() {
        val game = MemoryGridGame(MemoryDifficulty.HARD, Random(8))
        game.advance(1f)
        assertTrue(game.select(game.positions[1]))
        assertEquals(ArcadeResult.LOST, game.result)
        assertEquals(0, game.next)
    }
}
