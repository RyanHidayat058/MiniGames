package com.ryan.minigames.game.cardmemory

import com.ryan.minigames.ui.common.ArcadeResult
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class CardMemoryGameTest {
    @Test fun hardHasAllFourteenRanksIncludingSingleJokerPair() {
        val game = CardMemoryGame(14, Random(21))
        val pairs = game.cards.indices.groupBy(game::rank)
        assertEquals(28, game.cards.size)
        assertEquals((0..13).toSet(), pairs.keys)
        assertEquals(-1, game.opened)
        for (pair in pairs.values) {
            assertEquals(2, pair.size)
            assertEquals(game.cards[pair[0]], game.cards[pair[1]])
            assertTrue(game.select(pair[0]))
            assertTrue(game.select(pair[1]))
        }
        assertEquals(ArcadeResult.WON, game.result)
        assertEquals(14, game.tries)
    }

    @Test fun mediumHasTwentyCardsAndWrongPairClosesAgain() {
        val game = CardMemoryGame(10, Random(26))
        assertEquals(20, game.cards.size)
        val second = game.cards.indexOfFirst { it / 4 != game.cards[0] / 4 }
        assertTrue(game.select(0))
        assertTrue(game.select(second))
        assertEquals(1, game.mistakes)
        assertFalse(game.select(2))
        game.advance(.8f)
        assertEquals(-1, game.opened)
        assertEquals(-1, game.second)
        assertTrue(game.select(2))
    }
}
