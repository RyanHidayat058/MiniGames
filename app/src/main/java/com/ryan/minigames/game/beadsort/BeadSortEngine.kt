package com.ryan.minigames.game.beadsort

import java.util.ArrayDeque

class BeadSortEngine(initialStage: Int = 1) {

    var stageNumber: Int = initialStage.coerceIn(1, BeadSortStages.TOTAL_STAGES)
        private set

    lateinit var stage: StageDefinition
        private set

    var cells: List<BeadCell> = emptyList()
        private set

    private val cellLookup = HashMap<Pair<Int, Int>, BeadCell>()

    val tray: BeadTray = BeadTray()

    var selectedTrayColor: Int = 0
        private set

    var selectedBoardCells: List<Pair<Int, Int>> = emptyList()
        private set

    var selectedBoardColor: Int = 0
        private set

    private fun clearSelections() {
        selectedTrayColor = 0
        selectedBoardCells = emptyList()
        selectedBoardColor = 0
    }

    var movesCount: Int = 0

    var elapsedSeconds: Long = 0

    var isShowcaseMode: Boolean = false
        private set

    var currentSeed: Int = 0
        private set

    val totalCells: Int
        get() = cells.size

    val solvedCellsCount: Int
        get() = cells.count { it.isSolved }

    val progressPercent: Int
        get() = if (totalCells == 0) 100 else (solvedCellsCount * 100) / totalCells

    val isWon: Boolean
        get() = totalCells > 0 && solvedCellsCount == totalCells && tray.isEmpty

    val nextStageNumber: Int
        get() = if (stageNumber < BeadSortStages.TOTAL_STAGES) stageNumber + 1 else 1

    init {
        loadStage(stageNumber)
    }

    fun loadStage(number: Int, customSeed: Int? = null) {
        stageNumber = number.coerceIn(1, BeadSortStages.TOTAL_STAGES)
        isShowcaseMode = false
        currentSeed = customSeed ?: BeadSortStages.getDefaultSeed(stageNumber)
        stage = BeadSortStages.getStage(stageNumber, currentSeed)
        cells = stage.cells.map { it.copyCell() }
        rebuildLookup()
        tray.clear()
        clearSelections()
        movesCount = 0
        elapsedSeconds = 0
    }

    fun loadCompletedShowcase(number: Int) {
        stageNumber = number.coerceIn(1, BeadSortStages.TOTAL_STAGES)
        isShowcaseMode = true
        currentSeed = BeadSortStages.getDefaultSeed(stageNumber)
        stage = BeadSortStages.getCompletedShowcaseStage(stageNumber)
        cells = stage.cells.map { it.copyCell() }
        rebuildLookup()
        tray.clear()
        clearSelections()
        movesCount = 0
        elapsedSeconds = 0
    }

    fun startRandomRetry() {
        val nextSeed = BeadSortStages.pickRandomSeed(stageNumber, currentSeed)
        loadStage(stageNumber, customSeed = nextSeed)
    }

    fun restartStage() {
        loadStage(stageNumber, customSeed = currentSeed)
    }

    private fun rebuildLookup() {
        cellLookup.clear()
        for (c in cells) {
            cellLookup[c.row to c.col] = c
        }
    }

    fun getCellAt(row: Int, col: Int): BeadCell? = cellLookup[row to col]

    fun getOpenTargetColors(): Set<Int> {
        val set = HashSet<Int>()
        for (c in cells) {
            if (c.isEmpty) set.add(c.targetColor)
        }
        return set
    }

    fun onCellTapped(row: Int, col: Int): BeadMoveResult {
        if (isShowcaseMode) return BeadMoveResult.Invalid
        val tapped = getCellAt(row, col) ?: return BeadMoveResult.Invalid
        if (tapped.isSolved) {
            if (selectedTrayColor != 0 || selectedBoardCells.isNotEmpty()) {
                clearSelections()
                return BeadMoveResult.SelectionChanged
            }
            return BeadMoveResult.Invalid
        }

        // Case 1: Tapped an EMPTY socket
        if (tapped.isEmpty) {
            val targetColor = tapped.targetColor

            // 1a: Place lifted board cluster directly into matching open sockets
            if (selectedBoardCells.isNotEmpty()) {
                if (selectedBoardColor != targetColor) {
                    clearSelections()
                    return BeadMoveResult.SelectionChanged
                }
                val openSockets = findBfsOpenSockets(tapped, targetColor, selectedBoardCells.size)
                if (openSockets.isEmpty()) return BeadMoveResult.Invalid

                val moveCount = minOf(selectedBoardCells.size, openSockets.size)
                val fromCells = selectedBoardCells.take(moveCount)
                val toCells = openSockets.take(moveCount)
                for ((fr, fc) in fromCells) {
                    getCellAt(fr, fc)?.beadColor = null
                }
                for (dst in toCells) {
                    dst.beadColor = targetColor
                    dst.isLocked = true
                }
                val remaining = selectedBoardCells.drop(moveCount)
                if (remaining.isNotEmpty()) {
                    selectedBoardCells = remaining
                    selectedBoardColor = targetColor
                    selectedTrayColor = 0
                } else {
                    clearSelections()
                }
                movesCount++
                return BeadMoveResult.BoardToBoard(
                    fromCells = fromCells,
                    toCells = toCells.map { it.row to it.col },
                    color = targetColor
                )
            }

            // 1b: Place selected color beads from unified tray into matching open sockets
            if (selectedTrayColor != targetColor || tray.countOfColor(targetColor) <= 0) {
                if (selectedTrayColor != 0) {
                    clearSelections()
                    return BeadMoveResult.SelectionChanged
                }
                return BeadMoveResult.Invalid
            }

            val availCount = tray.countOfColor(targetColor)
            val openSockets = findBfsOpenSockets(tapped, targetColor, availCount)
            if (openSockets.isEmpty()) return BeadMoveResult.Invalid

            val moveCount = openSockets.size
            val removedSlots = tray.removeBeadsOfColor(targetColor, moveCount)
            for (dst in openSockets) {
                dst.beadColor = targetColor
                dst.isLocked = true
            }
            if (tray.countOfColor(targetColor) <= 0) {
                clearSelections()
            } else {
                selectedTrayColor = targetColor
                selectedBoardCells = emptyList()
                selectedBoardColor = 0
            }
            movesCount++
            return BeadMoveResult.TrayToBoard(
                fromSlots = removedSlots,
                toCells = openSockets.map { it.row to it.col },
                color = targetColor
            )
        }

        // Case 2: Tapped a WRONG bead on the board -> select connected same-color cluster
        selectedTrayColor = 0
        if ((row to col) in selectedBoardCells) {
            clearSelections()
            return BeadMoveResult.SelectionChanged
        }

        val beadColor = tapped.beadColor ?: return BeadMoveResult.Invalid
        val cluster = findBfsWrongCluster(tapped, beadColor, cells.size)
        if (cluster.isEmpty()) return BeadMoveResult.Invalid

        selectedBoardCells = cluster.map { it.row to it.col }
        selectedBoardColor = beadColor
        return BeadMoveResult.SelectionChanged
    }

    fun onTraySlotTapped(slotIndex: Int): BeadMoveResult {
        if (isShowcaseMode) return BeadMoveResult.Invalid

        // Case A: Lifted board cluster -> pour into unified 18-slot tray (auto-groups by color, overflows seamlessly!)
        if (selectedBoardCells.isNotEmpty()) {
            if (!tray.isFull) {
                val moveCount = minOf(selectedBoardCells.size, tray.remainingSpace)
                val fromCells = selectedBoardCells.take(moveCount)
                val col = selectedBoardColor
                for ((fr, fc) in fromCells) {
                    getCellAt(fr, fc)?.beadColor = null
                }
                val destSlots = tray.addBeadsAutoGroup(col, moveCount)
                val remaining = selectedBoardCells.drop(moveCount)
                if (remaining.isNotEmpty()) {
                    selectedBoardCells = remaining
                    selectedBoardColor = col
                    selectedTrayColor = 0
                } else {
                    clearSelections()
                }
                movesCount++
                return BeadMoveResult.BoardToTray(
                    fromCells = fromCells,
                    color = col,
                    destSlots = destSlots
                )
            }
            val tappedColor = tray.colorAt(slotIndex)
            clearSelections()
            if (tappedColor != null) {
                selectedTrayColor = tappedColor
            }
            return BeadMoveResult.SelectionChanged
        }

        // Case B: No board cluster lifted -> select/deselect ONLY the tapped bead's color in the unified tray
        val tappedColor = tray.colorAt(slotIndex)
        if (tappedColor == null) {
            if (selectedTrayColor != 0) {
                selectedTrayColor = 0
                return BeadMoveResult.SelectionChanged
            }
            return BeadMoveResult.Invalid
        }
        selectedTrayColor = if (selectedTrayColor == tappedColor) 0 else tappedColor
        return BeadMoveResult.SelectionChanged
    }

    fun isColorCompleted(color: Int): Boolean {
        var hasColor = false
        for (c in cells) {
            if (c.targetColor == color) {
                hasColor = true
                if (!c.isSolved) return false
            }
        }
        return hasColor
    }

    fun hasAnyValidMove(): Boolean {
        if (isWon) return true
        val openColors = getOpenTargetColors()

        for (c in tray.slots) {
            if (c in openColors) return true
        }

        for (c in cells) {
            val bc = c.beadColor
            if (bc != null && !c.isLocked) {
                if (bc in openColors || !tray.isFull) return true
            }
        }
        return false
    }

    private fun findBfsWrongCluster(start: BeadCell, beadColor: Int, maxCount: Int): List<BeadCell> {
        val result = ArrayList<BeadCell>(maxCount)
        val visited = HashSet<Pair<Int, Int>>()
        val q = ArrayDeque<BeadCell>()
        q.add(start)
        visited.add(start.row to start.col)

        // 3x3 neighborhood (8-directional including diagonals)
        val dirs = arrayOf(
            -1 to -1, -1 to 0, -1 to 1,
            0 to -1,           0 to 1,
            1 to -1,  1 to 0,  1 to 1
        )
        while (q.isNotEmpty() && result.size < maxCount) {
            val cur = q.removeFirst()
            result.add(cur)
            if (result.size >= maxCount) break
            for ((dr, dc) in dirs) {
                val pos = (cur.row + dr) to (cur.col + dc)
                if (pos !in visited) {
                    val nb = cellLookup[pos]
                    if (nb != null && !nb.isLocked && nb.beadColor == beadColor) {
                        visited.add(pos)
                        q.add(nb)
                    }
                }
            }
        }
        return result
    }

    private fun findBfsOpenSockets(start: BeadCell, targetColor: Int, maxCount: Int): List<BeadCell> {
        val result = ArrayList<BeadCell>(maxCount)
        val visited = HashSet<Pair<Int, Int>>()
        val q = ArrayDeque<BeadCell>()
        q.add(start)
        visited.add(start.row to start.col)

        // 3x3 neighborhood (8-directional including diagonals)
        val dirs = arrayOf(
            -1 to -1, -1 to 0, -1 to 1,
            0 to -1,           0 to 1,
            1 to -1,  1 to 0,  1 to 1
        )
        while (q.isNotEmpty() && result.size < maxCount) {
            val cur = q.removeFirst()
            if (cur.isEmpty && cur.targetColor == targetColor) {
                result.add(cur)
                if (result.size >= maxCount) break
            }
            for ((dr, dc) in dirs) {
                val pos = (cur.row + dr) to (cur.col + dc)
                if (pos !in visited) {
                    val nb = cellLookup[pos]
                    if (nb != null && nb.isEmpty && nb.targetColor == targetColor) {
                        visited.add(pos)
                        q.add(nb)
                    }
                }
            }
        }

        return result
    }

    fun toJson(): String {
        val sb = StringBuilder()
        sb.append("{\"version\":3,")
        sb.append("\"stageNumber\":").append(stageNumber).append(",")
        sb.append("\"seed\":").append(currentSeed).append(",")
        sb.append("\"movesCount\":").append(movesCount).append(",")
        sb.append("\"elapsedSeconds\":").append(elapsedSeconds).append(",")
        sb.append("\"traySlots\":[").append(tray.slots.joinToString(",")).append("],")
        sb.append("\"cells\":[")
        cells.forEachIndexed { i, c ->
            if (i > 0) sb.append(",")
            sb.append("[").append(c.beadColor ?: 0).append(",").append(if (c.isLocked) 1 else 0).append("]")
        }
        sb.append("]}")
        return sb.toString()
    }

    fun restoreFromJson(jsonStr: String): Boolean {
        return try {
            val verMatch = Regex("\"version\":\\s*(\\d+)").find(jsonStr) ?: return false
            if (verMatch.groupValues[1].toInt() != 3) return false

            val stageMatch = Regex("\"stageNumber\":\\s*(\\d+)").find(jsonStr) ?: return false
            val savedStage = stageMatch.groupValues[1].toInt().coerceIn(1, BeadSortStages.TOTAL_STAGES)
            val savedSeed = Regex("\"seed\":\\s*(-?\\d+)").find(jsonStr)?.groupValues?.get(1)?.toInt()
            stageNumber = savedStage
            isShowcaseMode = false
            currentSeed = savedSeed ?: BeadSortStages.getDefaultSeed(savedStage)
            stage = BeadSortStages.getStage(savedStage, currentSeed)

            movesCount = Regex("\"movesCount\":\\s*(\\d+)").find(jsonStr)?.groupValues?.get(1)?.toInt() ?: 0
            elapsedSeconds = Regex("\"elapsedSeconds\":\\s*(\\d+)").find(jsonStr)?.groupValues?.get(1)?.toLong() ?: 0L

            tray.clear()
            val trayMatch = Regex("\"traySlots\":\\[([^\\]]*)\\]").find(jsonStr)
            if (trayMatch != null) {
                val nums = trayMatch.groupValues[1].split(",").mapNotNull { it.trim().toIntOrNull() }
                for (c in nums.take(BeadTray.CAPACITY)) {
                    tray.slots.add(c)
                }
            }

            val baseCells = stage.cells.map { it.copyCell() }
            val cellMatches = Regex("\\[(-?\\d+),(\\d+)\\]").findAll(jsonStr).toList()
            if (cellMatches.size != baseCells.size) return false

            for (i in baseCells.indices) {
                val bc = cellMatches[i].groupValues[1].toInt()
                val locked = cellMatches[i].groupValues[2].toInt() == 1
                baseCells[i].beadColor = if (bc == 0) null else bc
                baseCells[i].isLocked = locked
            }

            cells = baseCells
            clearSelections()
            rebuildLookup()
            true
        } catch (_: Exception) {
            false
        }
    }
}
