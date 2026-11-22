package com.ryan.minigames.game.wordle

object WordleEvaluator {

    /**
     * Two-pass evaluation handling duplicate letters correctly.
     * Green (CORRECT): right letter at right position.
     * Yellow (PRESENT): letter is in answer, but position is wrong, up to available occurrences.
     * Grey (ABSENT): letter is not in answer, or already fully accounted for by other greens/yellows.
     */
    fun evaluate(guess: String, answer: String): List<TileEvaluation> {
        val upperGuess = guess.uppercase()
        val upperAnswer = answer.uppercase()
        val n = upperAnswer.length
        require(upperGuess.length == n) { "Guess and answer must have the same length" }

        val result = MutableList(n) { TileEvaluation.ABSENT }
        val remainingLetterCounts = mutableMapOf<Char, Int>()

        for (c in upperAnswer) {
            remainingLetterCounts[c] = (remainingLetterCounts[c] ?: 0) + 1
        }

        // Pass 1: Find all exact matches (Green)
        for (i in 0 until n) {
            val g = upperGuess[i]
            if (g == upperAnswer[i]) {
                result[i] = TileEvaluation.CORRECT
                remainingLetterCounts[g] = remainingLetterCounts[g]!! - 1
            }
        }

        // Pass 2: Find misplaced matches (Yellow)
        for (i in 0 until n) {
            if (result[i] == TileEvaluation.CORRECT) continue

            val g = upperGuess[i]
            val available = remainingLetterCounts[g] ?: 0
            if (available > 0) {
                result[i] = TileEvaluation.PRESENT
                remainingLetterCounts[g] = available - 1
            } else {
                result[i] = TileEvaluation.ABSENT
            }
        }

        return result
    }

    /**
     * Determines the updated keyboard evaluation given current state and new tile status.
     * Priority: CORRECT > PRESENT > ABSENT > UNUSED.
     */
    fun updateKeyEvaluation(current: KeyEvaluation, newEval: TileEvaluation): KeyEvaluation {
        return when (newEval) {
            TileEvaluation.CORRECT -> KeyEvaluation.CORRECT
            TileEvaluation.PRESENT -> {
                if (current == KeyEvaluation.CORRECT) KeyEvaluation.CORRECT else KeyEvaluation.PRESENT
            }
            TileEvaluation.ABSENT -> {
                if (current == KeyEvaluation.CORRECT || current == KeyEvaluation.PRESENT) current else KeyEvaluation.ABSENT
            }
            else -> current
        }
    }
}
