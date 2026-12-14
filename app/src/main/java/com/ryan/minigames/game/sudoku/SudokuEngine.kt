package com.ryan.minigames.game.sudoku

import com.ryan.minigames.data.entity.SudokuGameEntity

class SudokuEngine(var difficulty: SudokuDifficulty = SudokuDifficulty.MEDIUM) {

    val cells = Array(81) { idx -> SudokuCell(row = idx / 9, col = idx % 9) }
    var solution = IntArray(81)
        private set
    var initial = IntArray(81)
        private set

    var selectedRow: Int = -1
    var selectedCol: Int = -1
    var isPencilMode: Boolean = false
    var mistakes: Int = 0
    var hintsUsed: Int = 0
    val maxHints = 2
    var status: SudokuGameStatus = SudokuGameStatus.IN_PROGRESS
    var elapsedTimeSeconds: Long = 0

    val canEnterNumber: Boolean
        get() {
            if (status != SudokuGameStatus.IN_PROGRESS || selectedRow !in 0..8 || selectedCol !in 0..8) return false
            val cell = cells[selectedRow * 9 + selectedCol]
            return !cell.isGiven && !cell.isHint && (!isPencilMode || cell.value == 0)
        }

    // Set of numbers 1..9 that have been completely and correctly solved (9 occurrences)
    val completedNumbers = mutableSetOf<Int>()

    val completedRows = mutableSetOf<Int>()
    val completedCols = mutableSetOf<Int>()
    val completedBoxes = mutableSetOf<Int>()

    var onStructureCompletedListener: ((newlyCompletedCells: Set<Pair<Int, Int>>, isBoardComplete: Boolean) -> Unit)? = null

    init {
        startNewGame(difficulty)
    }

    fun startNewGame(diff: SudokuDifficulty) {
        difficulty = diff
        val puzzle = SudokuGenerator.generate(diff)
        initial = puzzle.initialBoard
        solution = puzzle.solutionBoard
        mistakes = 0
        hintsUsed = 0
        selectedRow = -1
        selectedCol = -1
        isPencilMode = false
        status = SudokuGameStatus.IN_PROGRESS
        elapsedTimeSeconds = 0
        completedRows.clear()
        completedCols.clear()
        completedBoxes.clear()

        for (i in 0 until 81) {
            val r = i / 9
            val c = i % 9
            val v = initial[i]
            cells[i] = SudokuCell(
                row = r,
                col = c,
                value = v,
                isGiven = v != 0,
                isHint = false,
                isError = false
            )
        }

        updateCompletedNumbers()
        checkInitialCompletedStructures()
    }

    private fun checkInitialCompletedStructures() {
        completedRows.clear()
        completedCols.clear()
        completedBoxes.clear()
        for (r in 0..8) {
            if (isRowFullyCorrect(r)) completedRows.add(r)
        }
        for (c in 0..8) {
            if (isColFullyCorrect(c)) completedCols.add(c)
        }
        for (b in 0..8) {
            if (isBoxFullyCorrect(b)) completedBoxes.add(b)
        }
    }

    private fun isRowFullyCorrect(r: Int): Boolean {
        return (0..8).all { c ->
            val cell = cells[r * 9 + c]
            cell.value != 0 && !cell.isError && cell.value == solution[r * 9 + c]
        }
    }

    private fun isColFullyCorrect(c: Int): Boolean {
        return (0..8).all { r ->
            val cell = cells[r * 9 + c]
            cell.value != 0 && !cell.isError && cell.value == solution[r * 9 + c]
        }
    }

    private fun isBoxFullyCorrect(b: Int): Boolean {
        val startR = (b / 3) * 3
        val startC = (b % 3) * 3
        for (dr in 0..2) {
            for (dc in 0..2) {
                val r = startR + dr
                val c = startC + dc
                val cell = cells[r * 9 + c]
                if (cell.value == 0 || cell.isError || cell.value != solution[r * 9 + c]) {
                    return false
                }
            }
        }
        return true
    }

    var lastCompletedStructureCount: Int = 0
        private set

    fun checkAndNotifyCompletedStructures() {
        val newCells = mutableSetOf<Pair<Int, Int>>()
        var count = 0
        for (r in 0..8) {
            if (r !in completedRows && isRowFullyCorrect(r)) {
                completedRows.add(r)
                count++
                for (c in 0..8) newCells.add(Pair(r, c))
            }
        }
        for (c in 0..8) {
            if (c !in completedCols && isColFullyCorrect(c)) {
                completedCols.add(c)
                count++
                for (r in 0..8) newCells.add(Pair(r, c))
            }
        }
        for (b in 0..8) {
            if (b !in completedBoxes && isBoxFullyCorrect(b)) {
                completedBoxes.add(b)
                count++
                val startR = (b / 3) * 3
                val startC = (b % 3) * 3
                for (dr in 0..2) {
                    for (dc in 0..2) {
                        newCells.add(Pair(startR + dr, startC + dc))
                    }
                }
            }
        }
        lastCompletedStructureCount = count

        val isVictory = checkVictory()
        if (newCells.isNotEmpty() || isVictory) {
            onStructureCompletedListener?.invoke(newCells, isVictory)
        }
    }

    fun selectCell(row: Int, col: Int) {
        if (row in 0..8 && col in 0..8) {
            selectedRow = row
            selectedCol = col
        }
    }

    fun inputNumber(num: Int): Boolean {
        if (num !in 1..9 || !canEnterNumber) return false
        val idx = selectedRow * 9 + selectedCol
        val cell = cells[idx]

        if (isPencilMode) {
            if (!cell.pencilNotes.remove(num)) {
                cell.pencilNotes.add(num)
            }
            return true
        } else {
            // Normal input mode
            if (cell.value == num && !cell.isError) {
                // Already correct number
                return false
            }

            val isCorrect = (num == solution[idx])
            cell.value = num
            cell.pencilNotes.clear()

            if (isCorrect) {
                cell.isError = false
                // Auto-remove pencil notes in same row, col, and 3x3 box
                autoRemoveNotes(selectedRow, selectedCol, num)
                updateCompletedNumbers()

                // Check victory & completed lines/boxes
                if (checkVictory()) {
                    status = SudokuGameStatus.WON
                }
                checkAndNotifyCompletedStructures()
            } else {
                cell.isError = true
                mistakes++
                updateCompletedNumbers()
                if (mistakes >= 3) {
                    status = SudokuGameStatus.LOST
                }
            }
            return true
        }
    }

    fun erase(): Boolean {
        if (status != SudokuGameStatus.IN_PROGRESS) return false
        if (selectedRow !in 0..8 || selectedCol !in 0..8) return false
        val idx = selectedRow * 9 + selectedCol
        val cell = cells[idx]

        if (cell.isGiven || cell.isHint) return false

        if (cell.value != 0 || cell.pencilNotes.isNotEmpty()) {
            cell.value = 0
            cell.isError = false
            cell.pencilNotes.clear()
            updateCompletedNumbers()
            return true
        }
        return false
    }

    fun useHint(): Int? {
        if (status != SudokuGameStatus.IN_PROGRESS) return null
        if (hintsUsed >= maxHints) return null

        // Find empty or errored cell
        val candidateIndices = cells.indices.filter { idx ->
            val c = cells[idx]
            !c.isGiven && !c.isHint && (c.value == 0 || c.isError)
        }

        if (candidateIndices.isEmpty()) return null

        // Prefer selected cell if eligible, otherwise first candidate
        val targetIdx = if (selectedRow in 0..8 && selectedCol in 0..8) {
            val currIdx = selectedRow * 9 + selectedCol
            if (candidateIndices.contains(currIdx)) currIdx else candidateIndices.random()
        } else {
            candidateIndices.random()
        }

        val cell = cells[targetIdx]
        val correctValue = solution[targetIdx]
        cell.value = correctValue
        cell.isHint = true
        cell.isError = false
        cell.pencilNotes.clear()
        hintsUsed++

        selectedRow = targetIdx / 9
        selectedCol = targetIdx % 9

        autoRemoveNotes(selectedRow, selectedCol, correctValue)
        updateCompletedNumbers()

        if (checkVictory()) {
            status = SudokuGameStatus.WON
        }
        checkAndNotifyCompletedStructures()

        return targetIdx
    }

    private fun autoRemoveNotes(row: Int, col: Int, num: Int) {
        // Row & Column
        for (i in 0 until 9) {
            cells[row * 9 + i].pencilNotes.remove(num)
            cells[i * 9 + col].pencilNotes.remove(num)
        }
        // 3x3 box
        val boxR = (row / 3) * 3
        val boxC = (col / 3) * 3
        for (r in 0 until 3) {
            for (c in 0 until 3) {
                cells[(boxR + r) * 9 + (boxC + c)].pencilNotes.remove(num)
            }
        }
    }

    fun updateCompletedNumbers() {
        completedNumbers.clear()
        val counts = IntArray(10)
        for (i in 0 until 81) {
            val c = cells[i]
            if (c.value in 1..9 && c.value == solution[i] && !c.isError) {
                counts[c.value]++
            }
        }
        for (num in 1..9) {
            if (counts[num] == 9) {
                completedNumbers.add(num)
            }
        }
    }

    fun isNumberCompleted(num: Int): Boolean {
        return completedNumbers.contains(num)
    }

    private fun checkVictory(): Boolean {
        if (mistakes >= 3) return false
        for (i in 0 until 81) {
            val c = cells[i]
            if (c.value == 0 || c.isError || c.value != solution[i]) {
                return false
            }
        }
        return true
    }

    fun loadFromEntity(entity: SudokuGameEntity) {
        difficulty = try {
            SudokuDifficulty.valueOf(entity.difficulty)
        } catch (e: Exception) {
            SudokuDifficulty.MEDIUM
        }

        initial = IntArray(81) { entity.initialBoard[it].digitToInt() }
        solution = IntArray(81) { entity.solutionBoard[it].digitToInt() }
        mistakes = entity.mistakes
        hintsUsed = entity.hintsUsed
        elapsedTimeSeconds = entity.elapsedTimeSeconds
        status = when (entity.status) {
            "WON" -> SudokuGameStatus.WON
            "LOST" -> SudokuGameStatus.LOST
            "PAUSED" -> SudokuGameStatus.PAUSED
            else -> SudokuGameStatus.IN_PROGRESS
        }

        for (i in 0 until 81) {
            val r = i / 9
            val c = i % 9
            val currentVal = entity.currentBoard[i].digitToInt()
            val initVal = initial[i]
            val isGiven = initVal != 0
            val isError = currentVal != 0 && currentVal != solution[i]

            val cell = SudokuCell(
                row = r,
                col = c,
                value = currentVal,
                isGiven = isGiven,
                isHint = false,
                isError = isError
            )

            if (i < entity.pencilNotes.size) {
                cell.pencilNotes.addAll(entity.pencilNotes[i])
            }
            cells[i] = cell
        }

        updateCompletedNumbers()
    }

    fun toEntity(id: Long = 0, startedAt: Long, completedAt: Long? = null): SudokuGameEntity {
        val currentBoardStr = cells.map { it.value.toString() }.joinToString("")
        val initialBoardStr = initial.map { it.toString() }.joinToString("")
        val solutionBoardStr = solution.map { it.toString() }.joinToString("")
        val notesList = cells.map { it.pencilNotes.toList().sorted() }

        return SudokuGameEntity(
            id = id,
            difficulty = difficulty.name,
            initialBoard = initialBoardStr,
            currentBoard = currentBoardStr,
            solutionBoard = solutionBoardStr,
            pencilNotes = notesList,
            mistakes = mistakes,
            hintsUsed = hintsUsed,
            elapsedTimeSeconds = elapsedTimeSeconds,
            status = status.name,
            startedAt = startedAt,
            completedAt = completedAt
        )
    }
}
