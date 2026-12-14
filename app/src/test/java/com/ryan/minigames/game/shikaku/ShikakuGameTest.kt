package com.ryan.minigames.game.shikaku

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class ShikakuGameTest {
    @Test fun generatedPuzzlesCanBePartitionedExactly() {
        for (n in 5..7) repeat(12) { seed ->
            val game = ShikakuGame(n, Random(seed))
            assertFalse(game.place(ShikakuRect(0,0,n-1,n-1)))
            fun search(): Boolean {
                if (game.won) return true
                val cell = game.clues.indices.first { i ->
                    game.rectangles.none { it.contains(i%n,i/n) }
                }
                for (x in 0..cell%n) for (y in 0..cell/n) {
                    for (right in cell%n until n) for (bottom in cell/n until n) {
                        val rect = ShikakuRect(x,y,right,bottom)
                        if (!game.place(rect)) continue
                        if (search()) return true
                        assertTrue(game.remove(cell))
                    }
                }
                return false
            }
            assertTrue(search())
            assertEquals(n*n, game.rectangles.sumOf { it.area })
            assertEquals(game.clueCount,game.rectangles.size)
        }
    }

    @Test fun all100StagesAreUniqueAndValid() {
        val seen = HashSet<String>()
        for (stage in 1..ShikakuStages.TOTAL_STAGES) {
            val spec = ShikakuStages.get(stage)
            assertEquals(spec.size * spec.size, spec.clues.size)
            assertEquals(spec.size * spec.size, spec.clues.sum())
            val key = "${spec.size}:" + spec.clues.joinToString(",")
            assertTrue("Duplicate Shikaku stage $stage", seen.add(key))
            val game = ShikakuGame.forStage(stage)
            assertEquals(stage, game.stageNumber)
            assertTrue(game.clueCount >= 2)
        }
    }
}
