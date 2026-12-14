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

    @Test fun all100PixelArtStagesAreUniqueAndValid() {
        val stages = NonogramStages.allStages()
        assertEquals(100, stages.size)

        val uniqueMasks = HashSet<Pair<Int, List<Int>>>()
        for (def in stages) {
            assertEquals(def.size * def.size, def.colorGrid.length)
            assertTrue(def.title.isNotBlank())
            val sol = def.toSolutionArray()
            assertTrue("Stage ${def.stageNumber} must have filled pixels", sol.any { it == 1 })
            assertTrue("Duplicate silhouette at stage ${def.stageNumber}", uniqueMasks.add(def.size to sol.toList()))

            val game = NonogramGame.forStage(def.stageNumber, showcase = false)
            for (i in sol.indices) {
                if (sol[i] == 1) game.setCell(i, 1)
            }
            assertEquals("Stage ${def.stageNumber} must win when solution filled", ArcadeResult.WON, game.result)
        }
        assertEquals(5, NonogramStages.getStage(1).size)
        assertEquals(6, NonogramStages.getStage(11).size)
        assertEquals(12, NonogramStages.getStage(100).size)
    }
}
