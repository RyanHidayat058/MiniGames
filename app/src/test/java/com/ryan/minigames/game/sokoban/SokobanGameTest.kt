package com.ryan.minigames.game.sokoban

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class SokobanGameTest {
    @Test fun generatedLayoutsHaveAPushOnlySolution() {
        data class Search(val player: Int,val boxes: List<Int>,val moves: List<Int>)
        for (count in 2..4) {
            val game = SokobanGame(count, Random(42))
            val queue = ArrayDeque<Search>()
            val visited = mutableSetOf<Pair<Int,List<Int>>>()
            queue.add(Search(game.player,game.boxes.sorted(),emptyList()))
            var solution: List<Int>? = null
            while (queue.isNotEmpty() && visited.size < 100000) {
                val state = queue.removeFirst()
                if (state.boxes.all { it in game.goals }) {
                    solution=state.moves
                    break
                }
                for (delta in intArrayOf(1,-1,8,-8)) {
                    val next=state.player+delta
                    if (next in game.walls) continue
                    val pushed = if (next in state.boxes) {
                        val target = next+delta
                        if (target in game.walls || target in state.boxes) continue
                        (state.boxes-next+target).sorted()
                    } else state.boxes
                    if (visited.add(next to pushed)) queue.add(Search(next,pushed,state.moves+delta))
                }
            }
            assertNotNull("No solution for $count crates",solution)
            solution!!.forEach { assertTrue(game.move(it)) }
            assertTrue(game.won)
        }
    }

    @Test fun all100StagesAreUniqueAndValid() {
        val seen = HashSet<String>()
        for (stage in 1..SokobanStages.TOTAL_STAGES) {
            val game = SokobanGame.forStage(stage)
            assertEquals(stage, game.stageNumber)
            assertFalse("Stage $stage should not start won", game.won)
            val key = "${game.size}|${game.walls.joinToString(",")}|${game.goals.joinToString(",")}|${game.boxes.joinToString(",")}|${game.player}"
            assertTrue("Duplicate Sokoban stage $stage", seen.add(key))
        }
    }
}
