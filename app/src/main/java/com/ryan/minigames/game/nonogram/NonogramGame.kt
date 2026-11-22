package com.ryan.minigames.game.nonogram

import com.ryan.minigames.ui.common.ArcadeResult
import com.ryan.minigames.ui.common.toIntArray
import com.ryan.minigames.ui.common.toJsonArray
import org.json.JSONObject
import kotlin.random.Random

internal fun nonogramClue(mask: Int, size: Int): List<Int> = buildList {
    var run = 0
    for (i in 0 until size) {
        if (mask and (1 shl i) != 0) run++
        else if (run > 0) { add(run); run = 0 }
    }
    if (run > 0) add(run)
    if (isEmpty()) add(0)
}

internal fun solveNonogram(rows: List<List<Int>>, columns: List<List<Int>>): IntArray? {
    val size = rows.size
    val patterns = (0 until (1 shl size)).groupBy { nonogramClue(it, size) }
    val cells = IntArray(size * size) { -1 }
    var changed: Boolean
    do {
        changed = false
        for (line in 0 until size * 2) {
            fun index(pos: Int) = if (line < size) line * size + pos else pos * size + line - size
            var known = 0
            var filled = 0
            for (i in 0 until size) {
                if (cells[index(i)] >= 0) known = known or (1 shl i)
                if (cells[index(i)] == 1) filled = filled or (1 shl i)
            }
            val clue = if (line < size) rows[line] else columns[line - size]
            var all = (1 shl size) - 1
            var any = 0
            var matches = 0
            for (mask in patterns[clue].orEmpty()) if ((mask and known) == filled) {
                all = all and mask
                any = any or mask
                matches++
            }
            if (matches == 0) return null
            for (i in 0 until size) if (cells[index(i)] == -1) {
                val bit = 1 shl i
                val value = if ((all and bit) != 0) 1 else if ((any and bit) == 0) 0 else continue
                cells[index(i)] = value
                changed = true
            }
        }
    } while (changed)
    return cells.takeIf { it.none { value -> value == -1 } }
}

internal class NonogramGame(val size: Int, private val random: Random = Random.Default, saved: JSONObject? = null) {
    val solution = saved?.getJSONArray("solution")?.toIntArray() ?: generate()
    val rowClues = clues(solution, true)
    val columnClues = clues(solution, false)
    val marks = saved?.getJSONArray("marks")?.toIntArray() ?: IntArray(size * size)
    var moves = saved?.getInt("moves") ?: 0
        private set
    var cross = saved?.getBoolean("cross") ?: false

    init {
        require(solution.size == size * size && solution.all { it in 0..1 } && solution.any { it == 1 })
        require(marks.size == size * size && marks.all { it in 0..2 } && moves >= 0)
    }

    val result get() = if (marks.indices.all { (marks[it] == 1) == (solution[it] == 1) }) ArcadeResult.WON else ArcadeResult.PLAYING

    fun tap(index: Int): Boolean {
        if (index !in marks.indices || result != ArcadeResult.PLAYING) return false
        val value = if (cross) 2 else 1
        marks[index] = if (marks[index] == value) 0 else value
        moves++
        return true
    }

    fun snapshot(): JSONObject = JSONObject().put("solution", solution.toJsonArray())
        .put("marks", marks.toJsonArray()).put("moves", moves).put("cross", cross)

    private fun clues(cells: IntArray, horizontal: Boolean): List<List<Int>> {
        require(cells.size == size * size)
        return List(size) { line ->
            var mask = 0
            for (i in 0 until size) {
                if (cells[if (horizontal) line * size + i else i * size + line] == 1) mask = mask or (1 shl i)
            }
            nonogramClue(mask, size)
        }
    }

    private fun generate(): IntArray {
        repeat(120) {
            val picture = IntArray(size * size) { if (random.nextFloat() < .52f) 1 else 0 }
            if (picture.any { it == 1 } && solveNonogram(clues(picture, true), clues(picture, false)) != null) return picture
        }
        // Every row is flush with the same edge, so even the fallback can be deduced from its clues.
        val widths = IntArray(size) { random.nextInt(1, size + 1) }
        val flip = random.nextBoolean()
        return IntArray(size * size) { index ->
            val column = if (flip) size - 1 - index % size else index % size
            if (column < widths[index / size]) 1 else 0
        }
    }
}
