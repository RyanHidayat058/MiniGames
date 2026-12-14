package com.ryan.minigames.game.queens

import com.ryan.minigames.ui.common.toIntArray
import com.ryan.minigames.ui.common.toJsonArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.random.Random

internal fun queensSolutions(size: Int, regions: IntArray, limit: Int = 2): List<IntArray> {
    val completed = mutableListOf<IntArray>()
    val placement = IntArray(size)
    fun search(row: Int, columns: Int, colors: Int) {
        if (completed.size >= limit) return
        if (row == size) {
            completed.add(placement.copyOf())
            return
        }
        for (column in 0 until size) {
            val columnBit = 1 shl column
            val colorBit = 1 shl regions[row * size + column]
            if (columns and columnBit != 0 || colors and colorBit != 0) continue
            if (row > 0 && abs(placement[row - 1] - column) <= 1) continue
            placement[row] = column
            search(row + 1, columns or columnBit, colors or colorBit)
        }
    }
    search(0, 0, 0)
    return completed
}

internal enum class QueensTapOutcome {
    PLACED,
    REMOVED,
    BLOCKED,
    IGNORED
}

internal class QueensGame(
    val size: Int,
    random: Random = Random.Default,
    saved: JSONObject? = null,
    val stageNumber: Int = 0,
    explicitRegions: IntArray? = null
) {
    val regions: IntArray = explicitRegions
        ?: saved?.optJSONArray("regions")?.toIntArray()
        ?: generate(size, random)
    val marks: IntArray = saved?.optJSONArray("marks")?.toIntArray()?.let { arr ->
        // Normalize legacy saved marks (any old manual cross = 2 becomes 0; crosses are now auto-computed)
        IntArray(arr.size) { if (arr[it] == 1) 1 else 0 }
    } ?: IntArray(size * size)
    var moves: Int = saved?.optInt("moves", 0) ?: 0
        private set

    // History entries encoded as: positive (index + 1) = queen placed; negative -(index + 1) = queen removed
    private val undoStack = ArrayDeque<Int>()

    val placed: Int get() = marks.count { it == 1 }
    val canUndo: Boolean get() = undoStack.isNotEmpty() && !won

    init {
        require(regions.size == size * size && regions.all { it in 0 until size })
        require(marks.size == regions.size && marks.all { it in 0..1 } && moves >= 0)
    }

    /**
     * Returns true if [index] is NOT a queen itself, and is covered by at least one queen's
     * row, column, or 3x3 neighborhood. Same color region is intentionally NOT auto-crossed.
     */
    fun isAutoCrossed(index: Int): Boolean {
        if (index !in marks.indices || marks[index] == 1) return false
        val x = index % size
        val y = index / size
        for (q in marks.indices) {
            if (marks[q] != 1) continue
            val qx = q % size
            val qy = q / size
            if (qx == x || qy == y || (abs(qx - x) <= 1 && abs(qy - y) <= 1)) {
                return true
            }
        }
        return false
    }

    /** Returns all queen indices whose row, column, or 3x3 neighborhood blocks [index]. */
    fun blockingQueens(index: Int): List<Int> {
        if (index !in marks.indices) return emptyList()
        val x = index % size
        val y = index / size
        val result = mutableListOf<Int>()
        for (q in marks.indices) {
            if (marks[q] != 1 || q == index) continue
            val qx = q % size
            val qy = q / size
            if (qx == x || qy == y || (abs(qx - x) <= 1 && abs(qy - y) <= 1)) {
                result.add(q)
            }
        }
        return result
    }

    /** Returns all cells in the row, column, or 3x3 neighborhood of [queenIndex]. */
    fun affectedByQueen(queenIndex: Int): List<Int> {
        if (queenIndex !in marks.indices) return emptyList()
        val qx = queenIndex % size
        val qy = queenIndex / size
        val result = mutableListOf<Int>()
        for (i in marks.indices) {
            if (i == queenIndex) continue
            val x = i % size
            val y = i / size
            if (x == qx || y == qy || (abs(x - qx) <= 1 && abs(y - qy) <= 1)) {
                result.add(i)
            }
        }
        return result
    }

    fun clashes(index: Int): Boolean {
        if (marks[index] != 1) return false
        val x = index % size
        val y = index / size
        return marks.indices.any { other ->
            if (index == other || marks[other] != 1) false
            else {
                val dx = abs(x - other % size)
                val dy = abs(y - other / size)
                dx == 0 || dy == 0 || regions[index] == regions[other] || (dx <= 1 && dy <= 1)
            }
        }
    }

    val won: Boolean get() = placed == size && marks.indices.none(::clashes)

    fun tapCell(index: Int): QueensTapOutcome {
        if (won || index !in marks.indices) return QueensTapOutcome.IGNORED
        return when {
            marks[index] == 1 -> {
                marks[index] = 0
                undoStack.addLast(-(index + 1))
                moves++
                QueensTapOutcome.REMOVED
            }
            isAutoCrossed(index) -> {
                QueensTapOutcome.BLOCKED
            }
            else -> {
                marks[index] = 1
                undoStack.addLast(index + 1)
                moves++
                QueensTapOutcome.PLACED
            }
        }
    }

    fun undo(): Boolean {
        if (!canUndo) return false
        val entry = undoStack.removeLast()
        if (entry > 0) {
            marks[entry - 1] = 0
        } else {
            marks[-entry - 1] = 1
        }
        return true
    }

    fun reset(): Boolean {
        if (won || placed == 0) return false
        marks.fill(0)
        undoStack.clear()
        return true
    }

    fun snapshot(): JSONObject = JSONObject()
        .put("stage", stageNumber)
        .put("size", size)
        .put("regions", regions.toJsonArray())
        .put("marks", marks.toJsonArray())
        .put("moves", moves)

    private fun generate(n: Int, random: Random): IntArray {
        val rows = IntArray(n * n) { it / n }
        val solutions = queensSolutions(n, rows, Int.MAX_VALUE)
        var fallback = rows
        repeat(180) {
            val columns = solutions.random(random)
            val colors = (0 until n).shuffled(random)
            val grid = IntArray(n * n) { -1 }
            val frontier = mutableListOf<Int>()
            fun grow(cell: Int) {
                if (cell >= n) frontier.add((cell - n) * n * n + grid[cell])
                if (cell < n * (n - 1)) frontier.add((cell + n) * n * n + grid[cell])
                if (cell % n > 0) frontier.add((cell - 1) * n * n + grid[cell])
                if (cell % n < n - 1) frontier.add((cell + 1) * n * n + grid[cell])
            }
            for (row in 0 until n) {
                val cell = row * n + columns[row]
                grid[cell] = colors[row]
                grow(cell)
            }
            while (frontier.isNotEmpty()) {
                val link = frontier.removeAt(random.nextInt(frontier.size))
                val cell = link / (n * n)
                if (grid[cell] >= 0) continue
                grid[cell] = link % (n * n)
                grow(cell)
            }
            if (queensSolutions(n, grid).size == 1) return grid
            fallback = grid
        }
        return fallback
    }

    companion object {
        fun forStage(stage: Int): QueensGame {
            val spec = QueensStages.get(stage)
            return QueensGame(
                size = spec.size,
                stageNumber = spec.stage,
                explicitRegions = spec.regions.copyOf()
            )
        }

        fun fromSavedJson(json: String): QueensGame? {
            return try {
                val obj = JSONObject(json)
                val stage = obj.optInt("stage", 0)
                if (stage !in 1..QueensStages.TOTAL_STAGES) return null
                val spec = QueensStages.get(stage)
                QueensGame(
                    size = spec.size,
                    saved = obj,
                    stageNumber = spec.stage,
                    explicitRegions = spec.regions.copyOf()
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}
