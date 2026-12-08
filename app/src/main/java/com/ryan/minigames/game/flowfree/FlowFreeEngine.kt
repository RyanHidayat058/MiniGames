package com.ryan.minigames.game.flowfree

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.sign

class FlowFreeEngine(initialLevel: Int = 1) {

    var currentLevel: Int = initialLevel
        private set

    lateinit var level: FlowLevel
        private set

    // Map from colorId -> List of FlowCells representing the continuous pipe
    val paths = mutableMapOf<Int, MutableList<FlowCell>>()

    var activeColorId: Int? = null
        private set

    var isWon: Boolean = false
        private set

    var isShowcaseMode: Boolean = false
        private set

    private val undoStack = mutableListOf<Map<Int, List<FlowCell>>>()

    init {
        loadLevel(initialLevel)
    }

    fun loadLevel(levelNum: Int) {
        currentLevel = levelNum.coerceIn(1, FlowFreeLevels.TOTAL_STAGES)
        level = FlowFreeLevels.getLevel(currentLevel)
        isShowcaseMode = false
        paths.clear()
        val distinctColors = level.dots.map { it.colorId }.distinct()
        for (c in distinctColors) {
            paths[c] = mutableListOf()
        }
        activeColorId = null
        isWon = false
        undoStack.clear()
    }

    fun loadCompletedShowcase(levelNum: Int) {
        currentLevel = levelNum.coerceIn(1, FlowFreeLevels.TOTAL_STAGES)
        level = FlowFreeLevels.getLevel(currentLevel)
        isShowcaseMode = true
        paths.clear()
        for ((cId, solPath) in level.solutionPaths) {
            paths[cId] = solPath.toMutableList()
        }
        activeColorId = null
        isWon = true
        undoStack.clear()
    }

    fun restart() {
        loadLevel(currentLevel)
    }

    fun canUndo(): Boolean = undoStack.isNotEmpty() && !isWon && !isShowcaseMode

    fun undo(): Boolean {
        if (!canUndo()) return false
        val snapshot = undoStack.removeAt(undoStack.size - 1)
        paths.clear()
        for ((c, p) in snapshot) {
            paths[c] = p.toMutableList()
        }
        isWon = checkWinCondition()
        return true
    }

    fun getDotAt(r: Int, c: Int): FlowDot? {
        return level.dots.firstOrNull { it.row == r && it.col == c }
    }

    fun getColorAt(r: Int, c: Int): Int? {
        getDotAt(r, c)?.let { return it.colorId }
        for ((colorId, path) in paths) {
            if (path.any { it.row == r && it.col == c }) {
                return colorId
            }
        }
        return null
    }

    fun isConnected(colorId: Int): Boolean {
        val path = paths[colorId] ?: return false
        if (path.size < 2) return false
        val dots = level.dots.filter { it.colorId == colorId }
        if (dots.size != 2) return false

        val first = path.first()
        val last = path.last()
        val d1 = dots[0]
        val d2 = dots[1]

        return (first.row == d1.row && first.col == d1.col && last.row == d2.row && last.col == d2.col) ||
                (first.row == d2.row && first.col == d2.col && last.row == d1.row && last.col == d1.col)
    }

    fun startPath(r: Int, c: Int): Boolean {
        if (isWon || isShowcaseMode) return false
        val dot = getDotAt(r, c)
        val colorId = dot?.colorId ?: getColorAt(r, c) ?: return false

        saveSnapshot()
        activeColorId = colorId

        val path = paths.getOrPut(colorId) { mutableListOf() }
        val existingIndex = path.indexOfFirst { it.row == r && it.col == c }

        if (dot != null) {
            path.clear()
            path.add(FlowCell(r, c))
        } else if (existingIndex >= 0) {
            path.subList(existingIndex + 1, path.size).clear()
        }
        return true
    }

    fun extendPath(targetR: Int, targetC: Int): Boolean {
        if (isWon || isShowcaseMode) return false
        val colorId = activeColorId ?: return false
        val path = paths[colorId] ?: return false
        if (path.isEmpty()) return false

        val clampedR = targetR.coerceIn(0, level.size - 1)
        val clampedC = targetC.coerceIn(0, level.size - 1)

        // 1. Check if user is backtracking to a cell already in path
        val backIndex = path.indexOfFirst { it.row == clampedR && it.col == clampedC }
        if (backIndex >= 0) {
            while (path.size > backIndex + 1) {
                path.removeAt(path.size - 1)
            }
            return true
        }

        // 2. Step iteratively towards (clampedR, clampedC) so fast drags never skip cells
        var moved = false
        var safetyLimit = 30 // prevent infinite loops
        while (safetyLimit-- > 0) {
            val head = path.last()
            if (head.row == clampedR && head.col == clampedC) break

            // If head is already the other endpoint dot, cannot extend beyond it
            val headDot = getDotAt(head.row, head.col)
            if (headDot != null && headDot.colorId == colorId && path.size >= 2) {
                break
            }

            val dr = clampedR - head.row
            val dc = clampedC - head.col
            if (dr == 0 && dc == 0) break

            // Determine candidate next steps
            val stepRow = if (dr != 0) FlowCell(head.row + dr.sign, head.col) else null
            val stepCol = if (dc != 0) FlowCell(head.row, head.col + dc.sign) else null

            val candidates = mutableListOf<FlowCell>()
            if (abs(dr) >= abs(dc)) {
                stepRow?.let { candidates.add(it) }
                stepCol?.let { candidates.add(it) }
            } else {
                stepCol?.let { candidates.add(it) }
                stepRow?.let { candidates.add(it) }
            }

            // Find first valid candidate
            var nextCell: FlowCell? = null
            for (cand in candidates) {
                // Must be within bounds
                if (cand.row !in 0 until level.size || cand.col !in 0 until level.size) continue
                val occupant = getColorAt(cand.row, cand.col)
                if (occupant != null && occupant != colorId) continue

                nextCell = cand
                break
            }

            if (nextCell == null) {
                // Cannot advance
                break
            }

            // If nextCell is already in this path, trim back to it
            val existingIdx = path.indexOfFirst { it.row == nextCell.row && it.col == nextCell.col }
            if (existingIdx >= 0) {
                while (path.size > existingIdx + 1) {
                    path.removeAt(path.size - 1)
                }
                moved = true
                break
            }

            path.add(nextCell)
            moved = true

            // If we reached the target dot for this color, path is connected
            val targetDot = getDotAt(nextCell.row, nextCell.col)
            if (targetDot != null && targetDot.colorId == colorId && path.size >= 2) {
                isWon = checkWinCondition()
                break
            }
        }

        return moved
    }

    fun endPath() {
        activeColorId = null
        isWon = checkWinCondition()
    }

    fun getGridCoverage(): Float {
        val totalCells = level.size * level.size
        val covered = mutableSetOf<Pair<Int, Int>>()
        for ((_, path) in paths) {
            for (cell in path) {
                covered.add(Pair(cell.row, cell.col))
            }
        }
        return (covered.size.toFloat() / totalCells.toFloat()).coerceIn(0f, 1f)
    }

    fun checkWinCondition(): Boolean {
        val distinctColors = level.dots.map { it.colorId }.distinct()
        if (!distinctColors.all { isConnected(it) }) return false
        val totalCells = level.size * level.size
        val covered = HashSet<Pair<Int, Int>>(totalCells * 2)
        for ((_, path) in paths) {
            for (cell in path) {
                covered.add(cell.row to cell.col)
            }
        }
        return covered.size == totalCells
    }

    private fun saveSnapshot() {
        val snapshot = paths.mapValues { it.value.map { cell -> FlowCell(cell.row, cell.col) } }
        undoStack.add(snapshot)
        if (undoStack.size > 40) undoStack.removeAt(0)
    }

    fun toJson(): String {
        val obj = JSONObject()
        obj.put("level", currentLevel)
        obj.put("isWon", isWon)

        val pathsObj = JSONObject()
        for ((c, path) in paths) {
            val arr = JSONArray()
            for (cell in path) {
                val cObj = JSONObject()
                cObj.put("r", cell.row)
                cObj.put("c", cell.col)
                arr.put(cObj)
            }
            pathsObj.put(c.toString(), arr)
        }
        obj.put("paths", pathsObj)
        return obj.toString()
    }

    fun restoreFromJson(jsonStr: String): Boolean {
        return try {
            val obj = JSONObject(jsonStr)
            val lvl = obj.getInt("level")
            val won = obj.getBoolean("isWon")
            if (won) return false

            loadLevel(lvl)
            val pathsObj = obj.getJSONObject("paths")
            val occupied = mutableSetOf<FlowCell>()
            for ((colorId, path) in paths) {
                val arr = pathsObj.optJSONArray(colorId.toString()) ?: continue
                val cellList = mutableListOf<FlowCell>()
                for (i in 0 until arr.length()) {
                    val cObj = arr.getJSONObject(i)
                    cellList.add(FlowCell(cObj.getInt("r"), cObj.getInt("c")))
                }
                fun isEndpoint(cell: FlowCell) = getDotAt(cell.row, cell.col)?.colorId == colorId
                if (cellList.firstOrNull()?.let(::isEndpoint) != true) cellList.reverse()
                if (cellList.firstOrNull()?.let(::isEndpoint) != true) continue
                for (cell in cellList) {
                    if (cell.row !in 0 until level.size || cell.col !in 0 until level.size) break
                    val dot = getDotAt(cell.row, cell.col)
                    if (dot != null && dot.colorId != colorId) break
                    val previous = path.lastOrNull()
                    if (previous != null && abs(previous.row - cell.row) + abs(previous.col - cell.col) != 1) break
                    if (!occupied.add(cell)) break
                    path.add(cell)
                    if (previous != null && dot != null) break
                }
            }
            isWon = checkWinCondition()
            true
        } catch (e: Exception) {
            false
        }
    }
}
