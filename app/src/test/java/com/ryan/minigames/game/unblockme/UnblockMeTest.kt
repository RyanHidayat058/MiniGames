package com.ryan.minigames.game.unblockme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class UnblockMeTest {
    @Test
    fun generatedBoardsFitAndHaveAnExitSolution() {
        val generator = UnblockMeGenerator(Random(421))
        val layouts = mutableSetOf<List<UnblockBlock>>()
        val counts = mutableSetOf<Int>()
        var previous = emptyList<UnblockBlock>()
        repeat(100) {
            val blocks = generator.generate(previous)
            assertTrue("Invalid board: $blocks", UnblockMeRules.isValid(blocks))
            val target = blocks.single { it.isTarget }
            val occupied = blocks.filterNot { it.isTarget }.fold(0L) { used, block ->
                used or UnblockMeRules.mask(block)
            }
            assertFalse(UnblockMeRules.isAtExit(target))
            assertFalse(UnblockMeRules.isAtExit(
                target, UnblockMeRules.validRange(target, target.coordinate, occupied).last
            ))
            assertTrue("No solution: $blocks", UnblockMeRules.hasSolution(blocks))
            assertNotEquals(previous, blocks)
            layouts.add(blocks)
            counts.add(blocks.size)
            previous = blocks
        }
        assertEquals(100, layouts.size)
        assertTrue(counts.size >= 4)
    }

    @Test
    fun targetCannotCrossABlockerAndWinsAtTheRightEdge() {
        val target = UnblockBlock(0, UNBLOCK_EXIT_ROW, 0, 2, true, true)
        val blocker = UnblockBlock(1, 1, 3, 3, false)
        assertEquals(0..1, UnblockMeRules.validRange(target, 0, UnblockMeRules.mask(blocker)))
        assertTrue(3 in UnblockMeRules.validRange(blocker, 1, UnblockMeRules.mask(target)))
        assertEquals(0..4, UnblockMeRules.validRange(target, 0, UnblockMeRules.mask(blocker.at(3))))
        assertTrue(UnblockMeRules.isAtExit(target, 4))
        assertFalse(UnblockMeRules.isAtExit(target, 5))
    }

    @Test
    fun oldBoardsWithOverlapOrTrappedExitAreRejected() {
        val target = UnblockBlock(0, UNBLOCK_EXIT_ROW, 0, 2, true, true)
        val overlapping = UnblockBlock(1, 1, 1, 3, false)
        val stuck = UnblockBlock(1, UNBLOCK_EXIT_ROW, 4, 2, true)
        assertFalse(UnblockMeRules.isValid(listOf(target, overlapping)))
        assertTrue(UnblockMeRules.isValid(listOf(target, stuck)))
        assertFalse(UnblockMeRules.hasSolution(listOf(target, stuck)))
    }

    @Test
    fun restartKeepsTheLayoutAndNextRoundReplacesIt() {
        val engine = UnblockMeEngine(17)
        val start = engine.blocks.toList()
        val block = start.first { engine.getValidRange(it.id).let { range -> range.first != range.last } }
        val next = engine.getValidRange(block.id).first { it != block.coordinate }
        assertFalse(engine.moveBlock(block.id, UNBLOCK_GRID_SIZE))
        assertTrue(engine.moveBlock(block.id, next))
        assertEquals(1, engine.movesCount)
        engine.restart()
        assertEquals(start, engine.blocks)
        assertEquals(0, engine.movesCount)
        engine.loadLevel(engine.nextLevel)
        assertEquals(18, engine.currentLevel)
        assertNotEquals(start, engine.blocks)
    }
}
