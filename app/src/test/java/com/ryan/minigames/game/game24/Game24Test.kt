package com.ryan.minigames.game.game24

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class Game24Test {
    @Test fun flatEvaluationRespectsOperatorPrecedenceAndFractions() {
        // 2 + 4 * 6 - 2 = 2 + 24 - 2 = 24
        val res = evaluateFlat(
            listOf(Fraction.of(2), Fraction.of(4), Fraction.of(6), Fraction.of(2)),
            listOf(Operation.ADD, Operation.MULTIPLY, Operation.SUBTRACT)
        )
        assertEquals(Fraction.of(24), res)

        // Division by zero returns null
        val divZero = evaluateFlat(
            listOf(Fraction.of(8), Fraction.of(0)),
            listOf(Operation.DIVIDE)
        )
        assertNull(divZero)
    }

    @Test fun bracketPatternsEvaluateNestedAndFractionalSolutions() {
        // ((2 + 4) * 4) / 1 = 24
        val nestedLeft = evaluateWithPattern(
            listOf(Fraction.of(2), Fraction.of(4), Fraction.of(4), Fraction.of(1)),
            listOf(Operation.ADD, Operation.MULTIPLY, Operation.DIVIDE),
            BracketPattern.NESTED_LEFT
        )
        assertEquals(Fraction.of(24), nestedLeft)

        // 8 / (3 - (8 / 3)) = 24
        val nestedRight = evaluateWithPattern(
            listOf(Fraction.of(8), Fraction.of(3), Fraction.of(8), Fraction.of(3)),
            listOf(Operation.DIVIDE, Operation.SUBTRACT, Operation.DIVIDE),
            BracketPattern.NESTED_RIGHT
        )
        assertEquals(Fraction.of(24), nestedRight)

        // (8 - 2) * (3 + 1) = 24
        val twoGroups = evaluateWithPattern(
            listOf(Fraction.of(8), Fraction.of(2), Fraction.of(3), Fraction.of(1)),
            listOf(Operation.SUBTRACT, Operation.MULTIPLY, Operation.ADD),
            BracketPattern.TWO_GROUPS
        )
        assertEquals(Fraction.of(24), twoGroups)
    }

    @Test fun allRandomHandsAreSolvable() {
        for (max in listOf(9, 13)) repeat(30) { seed ->
            val game = Game24(max, Random(seed))
            assertTrue(game.numbers.all { it in 1..max })
            assertTrue(canMake24(game.numbers.map { Fraction.of(it.toLong()) }))
        }
    }

    @Test fun placingSwappingAndClearingBracketsWorks() {
        val game = Game24(9, fixedNumbers = intArrayOf(2, 4, 4, 1))

        assertTrue(game.placeNumber(0, 0))
        assertTrue(game.placeNumber(1, 1))
        assertTrue(game.placeNumber(2, 2))
        assertTrue(game.placeNumber(3, 3))
        assertTrue(game.placeOperator(Operation.ADD, 0))
        assertTrue(game.placeOperator(Operation.MULTIPLY, 1))
        assertTrue(game.placeOperator(Operation.DIVIDE, 2))

        // Without brackets: 2 + 4 * 4 / 1 = 18 != 24
        assertTrue(game.isEquationComplete)
        assertFalse(game.won)
        assertEquals(Fraction.of(18), game.evaluatedResult)

        // With NESTED_LEFT: ((2 + 4) * 4) / 1 = 24
        assertTrue(game.setBracketPattern(BracketPattern.NESTED_LEFT))
        assertTrue(game.won)
        assertEquals(Fraction.of(24), game.evaluatedResult)
        assertEquals("((2 + 4) \u00D7 4) \u00F7 1", game.expressionString)

        // Clearing brackets returns to NONE
        assertTrue(game.clearBrackets())
        assertEquals(BracketPattern.NONE, game.bracketPattern)
        assertFalse(game.won)

        // Restart clears slots and brackets
        game.cycleBracketPattern(1)
        assertNotEquals(BracketPattern.NONE, game.bracketPattern)
        game.restart()
        assertEquals(BracketPattern.NONE, game.bracketPattern)
        assertNull(game.numberCardInSlot(0))
        assertNull(game.opInSlot(0))
    }

    @Test fun all100StagesAreUniqueAndVerifiedSolvable() {
        val stages = Game24Stages.allStages()
        assertEquals(100, stages.size)

        val uniqueHands = HashSet<List<Int>>()
        for (def in stages) {
            val sorted = def.numbers.sorted()
            assertTrue("Duplicate hand at stage ${def.stageNumber}: $sorted", uniqueHands.add(sorted))

            val expectedDiff = when (def.stageNumber % 10) {
                1, 2, 3 -> Game24Difficulty.EASY
                0 -> Game24Difficulty.HARD
                else -> Game24Difficulty.MEDIUM
            }
            assertEquals(expectedDiff, def.difficulty)

            val showcase = Game24.forStage(def.stageNumber, showcase = true)
            assertTrue("Stage ${def.stageNumber} showcase must equal 24", showcase.won)
            assertEquals(Fraction.of(24), showcase.evaluatedResult)
        }
    }
}
