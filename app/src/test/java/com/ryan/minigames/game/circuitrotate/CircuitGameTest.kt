package com.ryan.minigames.game.circuitrotate

import com.ryan.minigames.ui.common.ArcadeResult
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class CircuitGameTest {
    @Test fun everyGeneratedBoardCanBeSolvedByRotationAndHasNoLeaks() {
        for (size in 5..7) {
            val layouts = mutableSetOf<List<Int>>()
            repeat(20) { seed ->
                val game = CircuitGame(size, Random(seed))
                assertEquals(ArcadeResult.PLAYING, game.result)
                layouts.add(game.tiles.toList())
                for (index in game.tiles.indices) {
                    repeat(4) { if (game.tiles[index] != game.solution[index]) game.turn(index) }
                }
                assertEquals(ArcadeResult.WON, game.result)
                assertEquals(0, game.leakCount)
                assertEquals(game.terminals.size, game.activeTerminals)
            }
            assertEquals(20, layouts.size)
        }
    }
}
