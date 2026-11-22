package com.ryan.minigames.game.game24

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class Game24Test {
    @Test fun exactFractionsFindTheClassicFractionalSolution() {
        val three = Fraction.of(3)
        val eight = Fraction.of(8)
        val part = Operation.DIVIDE.apply(eight,three)!!
        val denominator = Operation.SUBTRACT.apply(three,part)!!
        assertEquals(Fraction.of(24),Operation.DIVIDE.apply(eight,denominator))
        assertNull(Operation.DIVIDE.apply(eight,Fraction.of(0)))
    }
    @Test fun allRandomHandsHaveASolution() {
        for (max in listOf(9,13)) repeat(30) { seed ->
            val game = Game24(max,Random(seed))
            assertTrue(game.numbers.all { it in 1..max })
            assertTrue(canMake24(game.numbers.map { Fraction.of(it.toLong()) }))
        }
    }
}
