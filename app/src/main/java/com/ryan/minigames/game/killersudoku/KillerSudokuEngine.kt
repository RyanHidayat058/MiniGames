package com.ryan.minigames.game.killersudoku

import org.json.JSONArray
import org.json.JSONObject

class KillerSudokuEngine(var difficulty: KillerSudokuDifficulty = KillerSudokuDifficulty.MEDIUM) {

    val cells = Array(81) { idx -> KillerCell(row = idx / 9, col = idx % 9) }
    var cages: List<KillerCage> = emptyList()
        private set
    var solution = IntArray(81)
        private set

    var selectedRow: Int = -1
    var selectedCol: Int = -1
    var isPencilMode: Boolean = false
    var mistakes: Int = 0
        private set
    var hintsUsed: Int = 0
    val maxHints: Int = 2
    val hintsRemaining: Int get() = (maxHints - hintsUsed).coerceAtLeast(0)
    var isWon: Boolean = false
    val isLost: Boolean get() = !isWon && mistakes >= MAX_MISTAKES
    val isFinished: Boolean get() = isWon || isLost
    var elapsedTimeSeconds: Long = 0

    var onStructureCompletedListener: ((cells: Set<Pair<Int, Int>>) -> Unit)? = null
    var lastCompletedUnitsCount: Int = 0
        private set
    val completedRows = mutableSetOf<Int>()
    val completedCols = mutableSetOf<Int>()
    val completedBoxes = mutableSetOf<Int>()
    val completedCages = mutableSetOf<Int>()
    private val completedDigits = mutableSetOf<Int>()

    companion object {
        const val MAX_MISTAKES = 3
    }

    init {
        startNewGame(difficulty)
    }

    fun startNewGame(diff: KillerSudokuDifficulty) {
        difficulty = diff
        val puzzle = KillerSudokuGenerator.generate(diff)
        solution = puzzle.solution
        cages = puzzle.cages
        mistakes = 0
        hintsUsed = 0
        selectedRow = -1
        selectedCol = -1
        isPencilMode = false
        isWon = false
        elapsedTimeSeconds = 0
        completedRows.clear()
        completedCols.clear()
        completedBoxes.clear()
        completedCages.clear()
        completedDigits.clear()

        for (i in 0 until 81) {
            val r = i / 9
            val c = i % 9
            val v = puzzle.initialGiven[i]
            cells[i] = KillerCell(
                row = r,
                col = c,
                value = v,
                isGiven = v != 0,
                isHint = false,
                isError = false
            )
        }
        checkAndNotifyCompletedStructures(notify = false)
    }

    fun getCell(r: Int, c: Int): KillerCell? {
        if (r !in 0 until 9 || c !in 0 until 9) return null
        return cells[r * 9 + c]
    }

    fun getCageFor(r: Int, c: Int): KillerCage? {
        return cages.firstOrNull { it.cells.any { cell -> cell.first == r && cell.second == c } }
    }

    fun isCageSatisfied(cage: KillerCage): Boolean {
        var currentSum = 0
        val seen = mutableSetOf<Int>()
        for (coord in cage.cells) {
            val cell = getCell(coord.first, coord.second) ?: return false
            if (cell.value == 0 || cell.isError) return false
            if (seen.contains(cell.value)) return false
            seen.add(cell.value)
            currentSum += cell.value
        }
        return currentSum == cage.sum
    }

    fun isCageExceeded(cage: KillerCage): Boolean {
        var currentSum = 0
        val seen = mutableSetOf<Int>()
        for (coord in cage.cells) {
            val cell = getCell(coord.first, coord.second) ?: continue
            if (cell.value > 0) {
                if (seen.contains(cell.value)) return true
                seen.add(cell.value)
                currentSum += cell.value
            }
        }
        return currentSum > cage.sum
    }

    fun countSatisfiedCages(): Int {
        return cages.count { isCageSatisfied(it) }
    }

    fun isRowValid(r: Int): Boolean {
        val seen = BooleanArray(10)
        for (c in 0 until 9) {
            val cell = cells[r * 9 + c]
            val v = cell.value
            if (cell.isError || v !in 1..9 || seen[v]) return false
            seen[v] = true
        }
        return true
    }

    fun isColValid(c: Int): Boolean {
        val seen = BooleanArray(10)
        for (r in 0 until 9) {
            val cell = cells[r * 9 + c]
            val v = cell.value
            if (cell.isError || v !in 1..9 || seen[v]) return false
            seen[v] = true
        }
        return true
    }

    fun isBoxValid(b: Int): Boolean {
        val seen = BooleanArray(10)
        val startR = (b / 3) * 3
        val startC = (b % 3) * 3
        for (r in 0 until 3) {
            for (c in 0 until 3) {
                val cell = cells[(startR + r) * 9 + (startC + c)]
                val v = cell.value
                if (cell.isError || v !in 1..9 || seen[v]) return false
                seen[v] = true
            }
        }
        return true
    }

    private fun checkAndNotifyCompletedStructures(notify: Boolean = true) {
        val newCells = mutableSetOf<Pair<Int, Int>>()
        var newlyCompletedMajorUnits = 0
        for (r in 0..8) {
            if (r !in completedRows && isRowValid(r)) {
                completedRows.add(r)
                newlyCompletedMajorUnits++
                for (c in 0..8) newCells.add(Pair(r, c))
            }
        }
        for (c in 0..8) {
            if (c !in completedCols && isColValid(c)) {
                completedCols.add(c)
                newlyCompletedMajorUnits++
                for (r in 0..8) newCells.add(Pair(r, c))
            }
        }
        for (b in 0..8) {
            if (b !in completedBoxes && isBoxValid(b)) {
                completedBoxes.add(b)
                newlyCompletedMajorUnits++
                val startR = (b / 3) * 3
                val startC = (b % 3) * 3
                for (dr in 0..2) {
                    for (dc in 0..2) {
                        newCells.add(Pair(startR + dr, startC + dc))
                    }
                }
            }
        }
        for (cage in cages) {
            if (cage.id !in completedCages && isCageSatisfied(cage)) {
                completedCages.add(cage.id)
                newCells.addAll(cage.cells)
            }
        }

        for (digit in 1..9) {
            if (digit in completedDigits) continue
            val positions = cells.filter { it.value == digit && !it.isError }
            if (positions.size == 9) {
                completedDigits.add(digit)
                for (cell in positions) newCells.add(cell.row to cell.col)
            }
        }

        lastCompletedUnitsCount = if (notify) newlyCompletedMajorUnits else 0

        if (notify && newCells.isNotEmpty() && !isWon) {
            onStructureCompletedListener?.invoke(newCells)
        }
    }

    fun selectCell(r: Int, c: Int) {
        if (!isFinished && r in 0 until 9 && c in 0 until 9) {
            selectedRow = r
            selectedCol = c
        }
    }

    fun inputDigit(num: Int): Boolean {
        lastCompletedUnitsCount = 0
        if (isFinished || num !in 1..9) return false
        val cell = getCell(selectedRow, selectedCol) ?: return false
        if (cell.isGiven || cell.isHint) return false

        if (isPencilMode) {
            if (cell.pencilNotes.contains(num)) {
                cell.pencilNotes.remove(num)
            } else {
                cell.pencilNotes.add(num)
            }
        } else {
            cell.pencilNotes.clear()
            if (cell.value != num && !cell.isError) forgetCompletionsAt(cell)
            cell.value = num
            cell.isError = num != solution[cell.row * 9 + cell.col]
            if (cell.isError) {
                mistakes++
                return true
            }

            autoRemoveNotes(cell.row, cell.col, num)

            checkWinCondition()
            checkAndNotifyCompletedStructures()
        }
        return true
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
        // Same cage
        val cage = getCageFor(row, col)
        if (cage != null) {
            for (p in cage.cells) {
                cells[p.first * 9 + p.second].pencilNotes.remove(num)
            }
        }
    }

    fun clearCell(): Boolean {
        if (isFinished) return false
        val cell = getCell(selectedRow, selectedCol) ?: return false
        if (cell.isGiven || cell.isHint) return false

        if (!cell.isError) forgetCompletionsAt(cell)
        cell.value = 0
        cell.isError = false
        cell.pencilNotes.clear()
        return true
    }

    private fun forgetCompletionsAt(cell: KillerCell) {
        completedRows.remove(cell.row)
        completedCols.remove(cell.col)
        completedBoxes.remove((cell.row / 3) * 3 + cell.col / 3)
        getCageFor(cell.row, cell.col)?.let { completedCages.remove(it.id) }
        completedDigits.remove(cell.value)
    }

    fun useHint(): Boolean {
        lastCompletedUnitsCount = 0
        if (isFinished) return false
        if (hintsUsed >= maxHints) return false
        val candidates = cells.filter { !it.isGiven && (it.value == 0 || it.isError || it.value != solution[it.row * 9 + it.col]) }
        if (candidates.isEmpty()) return false

        val hintCell = candidates.random()

        hintCell.value = solution[hintCell.row * 9 + hintCell.col]
        hintCell.isHint = true
        hintCell.isError = false
        hintCell.pencilNotes.clear()
        hintsUsed++
        selectedRow = hintCell.row
        selectedCol = hintCell.col

        autoRemoveNotes(hintCell.row, hintCell.col, hintCell.value)

        checkWinCondition()
        checkAndNotifyCompletedStructures()
        return true
    }

    fun checkWinCondition(): Boolean {
        // 1. All cells must be filled with numbers 1..9 without errors
        for (i in 0 until 81) {
            if (cells[i].value <= 0 || cells[i].isError) {
                isWon = false
                return false
            }
        }

        // 2. Exact match with precomputed solution
        var matchesSolution = true
        for (i in 0 until 81) {
            if (cells[i].value != solution[i]) {
                matchesSolution = false
                break
            }
        }
        if (matchesSolution) {
            isWon = true
            return true
        }

        // 3. Dynamic mathematical validation
        // All rows 1..9
        for (r in 0 until 9) {
            if (!isRowValid(r)) {
                isWon = false
                return false
            }
        }
        // All columns 1..9
        for (c in 0 until 9) {
            if (!isColValid(c)) {
                isWon = false
                return false
            }
        }
        // All 3x3 boxes 1..9
        for (b in 0 until 9) {
            if (!isBoxValid(b)) {
                isWon = false
                return false
            }
        }
        // All cages satisfied
        for (cage in cages) {
            if (!isCageSatisfied(cage)) {
                isWon = false
                return false
            }
        }

        isWon = true
        return true
    }

    fun toJson(): String {
        val root = JSONObject()
        root.put("difficulty", difficulty.name)
        root.put("mistakes", mistakes)
        root.put("hintsUsed", hintsUsed)
        root.put("isWon", isWon)
        root.put("elapsedTimeSeconds", elapsedTimeSeconds)

        val solArr = JSONArray()
        for (s in solution) solArr.put(s)
        root.put("solution", solArr)

        val cagesArr = JSONArray()
        for (cage in cages) {
            val cObj = JSONObject()
            cObj.put("id", cage.id)
            cObj.put("sum", cage.sum)
            val cellsArr = JSONArray()
            for (p in cage.cells) {
                val pObj = JSONObject()
                pObj.put("r", p.first)
                pObj.put("c", p.second)
                cellsArr.put(pObj)
            }
            cObj.put("cells", cellsArr)
            cagesArr.put(cObj)
        }
        root.put("cages", cagesArr)

        val cellsArr = JSONArray()
        for (cell in cells) {
            val obj = JSONObject()
            obj.put("r", cell.row)
            obj.put("c", cell.col)
            obj.put("v", cell.value)
            obj.put("given", cell.isGiven)
            obj.put("hint", cell.isHint)
            obj.put("error", cell.isError)
            val notesArr = JSONArray()
            for (n in cell.pencilNotes) notesArr.put(n)
            obj.put("notes", notesArr)
            cellsArr.put(obj)
        }
        root.put("cells", cellsArr)

        return root.toString()
    }

    fun restoreFromJson(json: String): Boolean {
        return try {
            val root = JSONObject(json)
            difficulty = KillerSudokuDifficulty.valueOf(root.optString("difficulty", "MEDIUM"))
            mistakes = root.optInt("mistakes", 0)
            hintsUsed = root.optInt("hintsUsed", 0)
            isWon = root.optBoolean("isWon", false)
            elapsedTimeSeconds = root.optLong("elapsedTimeSeconds", 0L)

            val solArr = root.getJSONArray("solution")
            solution = IntArray(81) { solArr.getInt(it) }

            if (solution.any { it !in 1..9 }) {
                return false
            }

            val cagesArr = root.getJSONArray("cages")
            val cList = mutableListOf<KillerCage>()
            for (i in 0 until cagesArr.length()) {
                val cObj = cagesArr.getJSONObject(i)
                val id = cObj.getInt("id")
                val sum = cObj.getInt("sum")
                val cellCoords = mutableListOf<Pair<Int, Int>>()
                val cellsArr = cObj.getJSONArray("cells")
                for (j in 0 until cellsArr.length()) {
                    val pObj = cellsArr.getJSONObject(j)
                    cellCoords.add(Pair(pObj.getInt("r"), pObj.getInt("c")))
                }
                cList.add(KillerCage(id, sum, cellCoords))
            }
            cages = cList

            val cellsArr = root.getJSONArray("cells")
            for (i in 0 until cellsArr.length()) {
                val cObj = cellsArr.getJSONObject(i)
                val r = cObj.getInt("r")
                val c = cObj.getInt("c")
                val cell = cells[r * 9 + c]
                cell.value = cObj.getInt("v")
                cell.isGiven = cObj.getBoolean("given")
                cell.isHint = cObj.optBoolean("hint", false)
                cell.isError = cObj.optBoolean("error", false)
                cell.pencilNotes.clear()
                val nArr = cObj.optJSONArray("notes")
                if (nArr != null) {
                    for (k in 0 until nArr.length()) {
                        cell.pencilNotes.add(nArr.getInt(k))
                    }
                }
            }

            // Reject old broken state with 0 givens ONLY for non-HARD difficulties
            val givenCountInSave = cells.count { it.isGiven }
            if (difficulty != KillerSudokuDifficulty.HARD && givenCountInSave == 0) {
                return false
            }

            completedRows.clear()
            completedCols.clear()
            completedBoxes.clear()
            completedCages.clear()
            completedDigits.clear()
            checkAndNotifyCompletedStructures(notify = false)

            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
