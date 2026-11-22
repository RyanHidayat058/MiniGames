package com.ryan.minigames.game.sudoku

import kotlin.random.Random

object SudokuGenerator {

    data class GeneratedPuzzle(
        val initialBoard: IntArray,
        val solutionBoard: IntArray
    )

    // Curated high quality verified templates for all difficulties
    private val EASY_TEMPLATES = listOf(
        "003020600900305001001806400008102900700000008006708200002609500800203009005010300",
        "200080300060070084030500209000105408000000000402706000301007040720040060004010003"
    )

    private val MEDIUM_TEMPLATES = listOf(
        "000260701680070090190004500820100040004602900050003028009300074040050036703018000",
        "020608000580009700000040000370000500600000004008000013000020000009800036000306090"
    )

    private val HARD_TEMPLATES = listOf(
        "020000000000600003074080000000003002080040010600500000000010780500009000000000040",
        "100007090030020008009600500005300900010080002600004000300000010040000007007000300"
    )

    private val EXPERT_TEMPLATES = listOf(
        "000000012000000003002300400001800005060070800000009000008500000900040500470006000",
        "000000000000003085001020000000507000004000100090000000500000073002010000000040009"
    )

    // Master base template with unique solution
    private val MASTER_TEMPLATES = listOf(
        "000000010400000000020000000000050407008000300001090000300400200050100000000806000"
    )

    // Extreme base template with 17 clues (minimal mathematical clues)
    private val EXTREME_TEMPLATES = listOf(
        "000801000000000043500000000000070800000000100020030000600000075003400000000200600"
    )

    fun generate(difficulty: SudokuDifficulty): GeneratedPuzzle {
        val template = when (difficulty) {
            SudokuDifficulty.EASY -> EASY_TEMPLATES.random()
            SudokuDifficulty.MEDIUM -> MEDIUM_TEMPLATES.random()
            SudokuDifficulty.HARD -> HARD_TEMPLATES.random()
            SudokuDifficulty.EXPERT -> EXPERT_TEMPLATES.random()
            SudokuDifficulty.MASTER -> MASTER_TEMPLATES.random()
            SudokuDifficulty.EXTREME -> EXTREME_TEMPLATES.random()
        }
        return generateFromTemplate(template)
    }

    private fun generateRandomPuzzle(difficulty: SudokuDifficulty): GeneratedPuzzle {
        // Step 1: Generate a complete valid board
        val solution = IntArray(81)
        SudokuSolver.solve(solution, randomize = true)

        // Step 2: Dig holes while preserving unique solution
        val puzzle = solution.copyOf()
        val indices = (0..80).shuffled().toMutableList()
        val targetClues = difficulty.cluesCount
        var currentClues = 81

        for (idx in indices) {
            if (currentClues <= targetClues) break

            val backup = puzzle[idx]
            puzzle[idx] = 0

            // Check if still uniquely solvable
            if (SudokuSolver.countSolutions(puzzle, maxCount = 2) == 1) {
                currentClues--
            } else {
                puzzle[idx] = backup // Restore
            }
        }

        return GeneratedPuzzle(puzzle, solution)
    }

    /**
     * Applies isomorphic transformations to a known valid puzzle.
     * Preserves uniqueness and difficulty rating while giving infinite variations.
     */
    private fun generateFromTemplate(templateString: String): GeneratedPuzzle {
        val initial = IntArray(81) { templateString[it].digitToInt() }
        val solution = initial.copyOf()
        SudokuSolver.solve(solution, randomize = false)

        // Transform: digit permutation (shuffle mapping of 1..9)
        val digitMap = (1..9).shuffled()
        for (i in 0 until 81) {
            if (initial[i] != 0) {
                initial[i] = digitMap[initial[i] - 1]
            }
            if (solution[i] != 0) {
                solution[i] = digitMap[solution[i] - 1]
            }
        }

        // Transform: random block band swaps and row/column swaps within 3x3 blocks
        swapRowsAndCols(initial, solution)

        return GeneratedPuzzle(initial, solution)
    }

    private fun swapRowsAndCols(initial: IntArray, solution: IntArray) {
        val random = Random.Default

        // Swap rows within each 3x3 band
        for (band in 0 until 3) {
            val r1 = band * 3 + random.nextInt(3)
            val r2 = band * 3 + random.nextInt(3)
            if (r1 != r2) {
                for (col in 0 until 9) {
                    val idx1 = r1 * 9 + col
                    val idx2 = r2 * 9 + col
                    val tempI = initial[idx1]
                    initial[idx1] = initial[idx2]
                    initial[idx2] = tempI

                    val tempS = solution[idx1]
                    solution[idx1] = solution[idx2]
                    solution[idx2] = tempS
                }
            }
        }

        // Swap cols within each 3x3 stack
        for (stack in 0 until 3) {
            val c1 = stack * 3 + random.nextInt(3)
            val c2 = stack * 3 + random.nextInt(3)
            if (c1 != c2) {
                for (row in 0 until 9) {
                    val idx1 = row * 9 + c1
                    val idx2 = row * 9 + c2
                    val tempI = initial[idx1]
                    initial[idx1] = initial[idx2]
                    initial[idx2] = tempI

                    val tempS = solution[idx1]
                    solution[idx1] = solution[idx2]
                    solution[idx2] = tempS
                }
            }
        }
    }
}
