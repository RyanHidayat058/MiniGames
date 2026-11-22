package com.ryan.minigames.game.nonogram

import com.ryan.minigames.ui.common.ArcadeResult
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class NonogramGameTest {
    @Test fun generatedCluesDetermineEveryCell() {
        for (size in listOf(5,7,8)) {
            val layouts = mutableSetOf<List<Int>>()
            repeat(18) { seed ->
                val game = NonogramGame(size, Random(seed))
                assertArrayEquals(game.solution, solveNonogram(game.rowClues, game.columnClues))
                layouts.add(game.solution.toList())
            }
            assertEquals(18, layouts.size)
        }
    }

    @Test fun crossedCellsAreNotFilledAndCorrectPictureWins() {
        val game = NonogramGame(5, Random(19))
        val filled = game.solution.indices.filter { game.solution[it] == 1 }
        game.cross = true
        game.tap(filled.first())
        assertEquals(ArcadeResult.PLAYING, game.result)
        game.cross = false
        filled.forEach { game.tap(it) }
        assertEquals(ArcadeResult.WON, game.result)
    }
}
