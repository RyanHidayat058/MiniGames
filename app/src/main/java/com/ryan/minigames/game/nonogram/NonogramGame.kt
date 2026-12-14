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

internal class NonogramGame(
    val size: Int,
    private val random: Random = Random.Default,
    saved: JSONObject? = null,
    val stageNumber: Int = 1,
    val stageDef: NonogramStageDef? = null,
    val isShowcaseMode: Boolean = false
) {
    val solution: IntArray = saved?.optJSONArray("solution")?.toIntArray()
        ?: stageDef?.toSolutionArray()
        ?: generate()
    val rowClues = clues(solution, true)
    val columnClues = clues(solution, false)
    val marks: IntArray = saved?.optJSONArray("marks")?.toIntArray()
        ?: if (isShowcaseMode) solution.copyOf() else IntArray(size * size)
    var moves = saved?.optInt("moves", 0) ?: 0
        private set
    var cross = saved?.optBoolean("cross", false) ?: false

    init {
        require(solution.size == size * size && solution.all { it in 0..1 } && solution.any { it == 1 })
        require(marks.size == size * size && marks.all { it in 0..2 } && moves >= 0)
    }

    val isSolved: Boolean
        get() = (0 until size).all { isRowSatisfied(it) && isColSatisfied(it) }

    val result: ArcadeResult
        get() = if (!isShowcaseMode && isSolved) ArcadeResult.WON else ArcadeResult.PLAYING

    fun isRowSatisfied(row: Int): Boolean {
        var mask = 0
        for (c in 0 until size) {
            if (marks[row * size + c] == 1) mask = mask or (1 shl c)
        }
        return nonogramClue(mask, size) == rowClues[row]
    }

    fun isColSatisfied(col: Int): Boolean {
        var mask = 0
        for (r in 0 until size) {
            if (marks[r * size + col] == 1) mask = mask or (1 shl r)
        }
        return nonogramClue(mask, size) == columnClues[col]
    }

    fun tap(index: Int): Boolean {
        if (isShowcaseMode || index !in marks.indices || result != ArcadeResult.PLAYING) return false
        val value = if (cross) 2 else 1
        marks[index] = if (marks[index] == value) 0 else value
        moves++
        return true
    }

    fun setCell(index: Int, value: Int): Boolean {
        if (isShowcaseMode || index !in marks.indices || result != ArcadeResult.PLAYING) return false
        if (value !in 0..2 || marks[index] == value) return false
        marks[index] = value
        moves++
        return true
    }

    fun restart() {
        for (i in marks.indices) marks[i] = 0
        moves = 0
    }

    fun snapshot(): JSONObject = JSONObject()
        .put("stage", stageNumber)
        .put("size", size)
        .put("solution", solution.toJsonArray())
        .put("marks", marks.toJsonArray())
        .put("moves", moves)
        .put("cross", cross)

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
        val widths = IntArray(size) { random.nextInt(1, size + 1) }
        val flip = random.nextBoolean()
        return IntArray(size * size) { index ->
            val column = if (flip) size - 1 - index % size else index % size
            if (column < widths[index / size]) 1 else 0
        }
    }

    companion object {
        fun forStage(stageNumber: Int, showcase: Boolean = false): NonogramGame {
            val def = NonogramStages.getStage(stageNumber)
            return NonogramGame(
                size = def.size,
                stageNumber = def.stageNumber,
                stageDef = def,
                isShowcaseMode = showcase
            )
        }

        fun fromSavedJson(json: String): NonogramGame? {
            return try {
                val obj = JSONObject(json)
                val stageNum = obj.optInt("stage", 1).coerceIn(1, NonogramStages.TOTAL_STAGES)
                val def = NonogramStages.getStage(stageNum)
                if (obj.optInt("size", def.size) != def.size) return null
                NonogramGame(
                    size = def.size,
                    saved = obj,
                    stageNumber = def.stageNumber,
                    stageDef = def,
                    isShowcaseMode = false
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}
