package com.ryan.minigames.game.killersudoku

import com.ryan.minigames.game.sudoku.SudokuDifficulty
import com.ryan.minigames.game.sudoku.SudokuGenerator
import kotlin.random.Random

object KillerSudokuGenerator {

    // 3x3 Box partition templates where each partition contains contiguous cells (0..8)
    // 0: (0,0), 1: (0,1), 2: (0,2)
    // 3: (1,0), 4: (1,1), 5: (1,2)
    // 6: (2,0), 7: (2,1), 8: (2,2)
    private val BOX_TEMPLATES = listOf(
        // Template 1: sizes 2, 2, 2, 3
        listOf(listOf(0, 1), listOf(3, 4), listOf(6, 7), listOf(2, 5, 8)),
        // Template 2: sizes 2, 2, 2, 3
        listOf(listOf(0, 3), listOf(1, 4), listOf(2, 5), listOf(6, 7, 8)),
        // Template 3: sizes 3, 3, 3 (horizontal)
        listOf(listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8)),
        // Template 4: sizes 3, 3, 3 (vertical)
        listOf(listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8)),
        // Template 5: sizes 4 (2x2), 2, 3
        listOf(listOf(0, 1, 3, 4), listOf(2, 5), listOf(6, 7, 8)),
        // Template 6: sizes 4 (2x2), 3, 2
        listOf(listOf(4, 5, 7, 8), listOf(3, 6), listOf(0, 1, 2)),
        // Template 7: sizes 3, 2, 2, 2
        listOf(listOf(0, 1, 2), listOf(3, 6), listOf(4, 7), listOf(5, 8)),
        // Template 8: sizes 2, 2, 2, 3 (corner L)
        listOf(listOf(0, 1), listOf(2, 5), listOf(3, 6), listOf(4, 7, 8)),
        // Template 9: sizes 1, 2, 3, 3 (provides instant single-cell anchor)
        listOf(listOf(0), listOf(1, 2), listOf(3, 4, 5), listOf(6, 7, 8)),
        // Template 10: sizes 1, 2, 2, 4 (single center cell anchor)
        listOf(listOf(4), listOf(0, 1), listOf(2, 5), listOf(3, 6, 7, 8))
    )

    fun generate(difficulty: KillerSudokuDifficulty): KillerSudokuPuzzle {
        // Step 1: Obtain a guaranteed 100% complete, fully solved 9x9 Sudoku solution
        val baseSudoku = SudokuGenerator.generate(SudokuDifficulty.EASY)
        val solution = baseSudoku.solutionBoard.copyOf()

        // Double check solution validity (must contain 1..9 in all 81 positions)
        for (i in 0 until 81) {
            if (solution[i] !in 1..9) {
                val defaultSol = intArrayOf(
                    5, 3, 4, 6, 7, 8, 9, 1, 2,
                    6, 7, 2, 1, 9, 5, 3, 4, 8,
                    1, 9, 8, 3, 4, 2, 5, 6, 7,
                    8, 5, 9, 7, 6, 1, 4, 2, 3,
                    4, 2, 6, 8, 5, 3, 7, 9, 1,
                    7, 1, 3, 9, 2, 4, 8, 5, 6,
                    9, 6, 1, 5, 3, 7, 2, 8, 4,
                    2, 8, 7, 4, 1, 9, 6, 3, 5,
                    3, 4, 5, 2, 8, 6, 1, 7, 9
                )
                System.arraycopy(defaultSol, 0, solution, 0, 81)
                break
            }
        }

        // Step 2: Partition each 3x3 box using contiguous templates
        val initialCages = mutableListOf<MutableList<Pair<Int, Int>>>()

        for (boxRow in 0 until 3) {
            for (boxCol in 0 until 3) {
                val startR = boxRow * 3
                val startC = boxCol * 3

                val template = BOX_TEMPLATES.random()

                for (cageGroup in template) {
                    val coords = cageGroup.map { idx ->
                        val localR = idx / 3
                        val localC = idx % 3
                        Pair(startR + localR, startC + localC)
                    }
                    initialCages.add(coords.toMutableList())
                }
            }
        }

        // Step 3: For Medium & Hard, randomly merge some adjacent cages across box boundaries
        val mergeAttempts = when (difficulty) {
            KillerSudokuDifficulty.EASY -> 0
            KillerSudokuDifficulty.MEDIUM -> 3
            KillerSudokuDifficulty.HARD -> 6
        }

        for (attempt in 0 until mergeAttempts) {
            if (initialCages.size <= 20) break
            val idx1 = Random.nextInt(initialCages.size)
            val c1 = initialCages[idx1]
            if (c1.size >= 4) continue

            // Find an adjacent cage that can merge without duplicate solution digits
            for (idx2 in initialCages.indices) {
                if (idx1 == idx2) continue
                val c2 = initialCages[idx2]
                if (c1.size + c2.size > 5) continue

                // Check adjacency
                val isAdjacent = c1.any { p1 ->
                    c2.any { p2 ->
                        (kotlin.math.abs(p1.first - p2.first) == 1 && p1.second == p2.second) ||
                        (kotlin.math.abs(p1.second - p2.second) == 1 && p1.first == p2.first)
                    }
                }
                if (!isAdjacent) continue

                // Check if combined digits have duplicates
                val digits1 = c1.map { solution[it.first * 9 + it.second] }
                val digits2 = c2.map { solution[it.first * 9 + it.second] }
                val combined = digits1 + digits2
                if (combined.toSet().size == combined.size) {
                    // Safe to merge!
                    c1.addAll(c2)
                    initialCages.removeAt(idx2)
                    break
                }
            }
        }

        // Step 4: Construct KillerCage objects with exact mathematically verified sums
        val finalCages = mutableListOf<KillerCage>()
        var cageIdCounter = 0

        for (cells in initialCages) {
            val sum = cells.sumOf { solution[it.first * 9 + it.second] }
            finalCages.add(
                KillerCage(
                    id = cageIdCounter++,
                    sum = sum,
                    cells = cells
                )
            )
        }

        // Step 5: Distribute starting given numbers according to difficulty
        val initialGiven = IntArray(81) { 0 }

        if (difficulty == KillerSudokuDifficulty.HARD) {
            // Hardest difficulty: completely empty board without any initial givens
            return KillerSudokuPuzzle(
                solution = solution,
                cages = finalCages,
                initialGiven = initialGiven
            )
        }

        val targetGivenCount = difficulty.givenCount

        val cageRemainingCount = finalCages.associate { it.id to it.cells.size }.toMutableMap()
        var givenAdded = 0

        // 1. Guarantee 1 given per 3x3 box
        val boxCoords = mutableListOf<List<Pair<Int, Int>>>()
        for (br in 0..2) {
            for (bc in 0..2) {
                val boxCells = mutableListOf<Pair<Int, Int>>()
                for (r in 0..2) {
                    for (c in 0..2) {
                        boxCells.add(Pair(br * 3 + r, bc * 3 + c))
                    }
                }
                boxCoords.add(boxCells)
            }
        }

        for (box in boxCoords.shuffled(Random)) {
            val candidates = box.shuffled(Random)
            for (coord in candidates) {
                val idx = coord.first * 9 + coord.second
                val cage = finalCages.firstOrNull { it.cells.contains(coord) }
                if (cage != null) {
                    val rem = cageRemainingCount[cage.id] ?: 0
                    if (rem > 1) {
                        initialGiven[idx] = solution[idx]
                        cageRemainingCount[cage.id] = rem - 1
                        givenAdded++
                        break
                    }
                }
            }
        }

        // 2. Distribute remaining givens randomly across eligible cells
        val remainingIndices = (0 until 81).filter { initialGiven[it] == 0 }.shuffled(Random)
        for (idx in remainingIndices) {
            if (givenAdded >= targetGivenCount) break
            val r = idx / 9
            val c = idx % 9
            val coord = Pair(r, c)
            val cage = finalCages.firstOrNull { it.cells.contains(coord) }
            if (cage != null) {
                val rem = cageRemainingCount[cage.id] ?: 0
                if (rem > 1) {
                    initialGiven[idx] = solution[idx]
                    cageRemainingCount[cage.id] = rem - 1
                    givenAdded++
                }
            }
        }

        return KillerSudokuPuzzle(
            solution = solution,
            cages = finalCages,
            initialGiven = initialGiven
        )
    }
}
