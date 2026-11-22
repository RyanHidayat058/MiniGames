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

internal class QueensGame(val size: Int, random: Random = Random.Default, saved: JSONObject? = null) {
    val regions = saved?.getJSONArray("regions")?.toIntArray() ?: generate(size, random)
    val marks = saved?.getJSONArray("marks")?.toIntArray() ?: IntArray(size * size)
    var moves = saved?.getInt("moves") ?: 0
        private set
    var cross = saved?.optBoolean("cross") ?: false
    val placed get() = marks.count { it == 1 }

    init {
        require(regions.size == size * size && regions.all { it in 0 until size } )
        require(marks.size == regions.size && marks.all { it in 0..2 } && moves >= 0)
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
                dx == 0 || dy == 0 || regions[index] == regions[other] || (dx == 1 && dy == 1)
            }
        }
    }

    val won get() = placed == size && marks.indices.none(::clashes)

    fun tap(index: Int, cross: Boolean) {
        if (won) return
        val mark = if (cross) 2 else 1
        marks[index] = if (marks[index] == mark) 0 else mark
        moves++
    }

    fun snapshot(): JSONObject = JSONObject().put("regions",regions.toJsonArray())
        .put("marks",marks.toJsonArray()).put("moves",moves).put("cross",cross)

    private fun generate(n: Int, random: Random): IntArray {
        val rows = IntArray(n*n) { it / n }
        val solutions = queensSolutions(n, rows, Int.MAX_VALUE)
        var fallback = rows
        repeat(180) {
            val columns = solutions.random(random)
            val colors = (0 until n).shuffled(random)
            val grid = IntArray(n*n) { -1 }
            val frontier = mutableListOf<Int>()
            fun grow(cell: Int) {
                if (cell >= n) frontier.add((cell - n) * n*n + grid[cell])
                if (cell < n*(n-1)) frontier.add((cell + n) * n*n + grid[cell])
                if (cell % n > 0) frontier.add((cell - 1) * n*n + grid[cell])
                if (cell % n < n-1) frontier.add((cell + 1) * n*n + grid[cell])
            }
            for (row in 0 until n) {
                val cell = row*n + columns[row]
                grid[cell] = colors[row]
                grow(cell)
            }
            while (frontier.isNotEmpty()) {
                val link = frontier.removeAt(random.nextInt(frontier.size))
                val cell = link / (n*n)
                if (grid[cell] >= 0) continue
                grid[cell] = link % (n*n)
                grow(cell)
            }
            if (queensSolutions(n, grid).size == 1) return grid
            fallback = grid
        }
        return fallback
    }
}
