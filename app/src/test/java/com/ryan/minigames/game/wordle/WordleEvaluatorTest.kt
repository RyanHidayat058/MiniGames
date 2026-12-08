package com.ryan.minigames.game.wordle

import com.ryan.minigames.game.wordle.KeyEvaluation
import com.ryan.minigames.game.wordle.TileEvaluation
import com.ryan.minigames.game.wordle.WordleEvaluator
import org.junit.Assert.assertEquals
import org.junit.Test

class WordleEvaluatorTest {

    @Test
    fun testExactMatchAllCorrect() {
        val result = WordleEvaluator.evaluate("HOUSE", "HOUSE")
        assertEquals(listOf(
            TileEvaluation.CORRECT,
            TileEvaluation.CORRECT,
            TileEvaluation.CORRECT,
            TileEvaluation.CORRECT,
            TileEvaluation.CORRECT
        ), result)
    }

    @Test
    fun testAllAbsent() {
        val result = WordleEvaluator.evaluate("BLACK", "WHITE")
        assertEquals(listOf(
            TileEvaluation.ABSENT,
            TileEvaluation.ABSENT,
            TileEvaluation.ABSENT,
            TileEvaluation.ABSENT,
            TileEvaluation.ABSENT
        ), result)
    }

    @Test
    fun testRepeatedLetterInAnswerAndGuess() {
        // Answer: SPEED (E at 2, 3)
        // Guess:  ERASE (E at 0, 4)
        // Pass 1: no exact matches
        // Pass 2: E at 0 -> PRESENT (1 E left in answer)
        //         R -> ABSENT
        //         A -> ABSENT
        //         S -> PRESENT
        //         E at 4 -> PRESENT (0 E left in answer)
        val result = WordleEvaluator.evaluate("ERASE", "SPEED")
        assertEquals(listOf(
            TileEvaluation.PRESENT,
            TileEvaluation.ABSENT,
            TileEvaluation.ABSENT,
            TileEvaluation.PRESENT,
            TileEvaluation.PRESENT
        ), result)
    }

    @Test
    fun testSingleLetterInAnswerMultipleInGuess() {
        // Answer: ROBOT (one B)
        // Guess:  BOBBY (three B's)
        // Pass 1: B at 2 is exact match (CORRECT) -> 0 B's remaining
        // Pass 2: B at 0 -> ABSENT, B at 3 -> ABSENT
        val result = WordleEvaluator.evaluate("BOBBY", "ROBOT")
        assertEquals(TileEvaluation.ABSENT, result[0])
        assertEquals(TileEvaluation.CORRECT, result[1]) // 'O' matches 'O' at index 1
        assertEquals(TileEvaluation.CORRECT, result[2]) // 'B' matches 'B' at index 2
        assertEquals(TileEvaluation.ABSENT, result[3])  // extra 'B' is ABSENT
        assertEquals(TileEvaluation.ABSENT, result[4])  // 'Y' is ABSENT
    }

    @Test
    fun testKeyboardPriority() {
        var key = KeyEvaluation.UNUSED
        key = WordleEvaluator.updateKeyEvaluation(key, TileEvaluation.ABSENT)
        assertEquals(KeyEvaluation.ABSENT, key)

        key = WordleEvaluator.updateKeyEvaluation(key, TileEvaluation.PRESENT)
        assertEquals(KeyEvaluation.PRESENT, key)

        key = WordleEvaluator.updateKeyEvaluation(key, TileEvaluation.CORRECT)
        assertEquals(KeyEvaluation.CORRECT, key)

        // Cannot downgrade from CORRECT
        key = WordleEvaluator.updateKeyEvaluation(key, TileEvaluation.PRESENT)
        assertEquals(KeyEvaluation.CORRECT, key)
    }
}
