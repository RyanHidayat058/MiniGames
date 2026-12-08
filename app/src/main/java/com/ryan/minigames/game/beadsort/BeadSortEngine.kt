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

    val trays: Array<BeadTray> = arrayOf(BeadTray(0), BeadTray(1))

    var selectedTrayIndex: Int = -1
        private set

    var selectedBoardCells: List<Pair<Int, Int>> = emptyList()
        private set

    var selectedBoardColor: Int = 0
        private set

    private fun clearSelections() {
        selectedTrayIndex = -1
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
        get() = totalCells > 0 && solvedCellsCount == totalCells && trays[0].isEmpty && trays[1].isEmpty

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
        trays[0].clear()
        trays[1].clear()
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
        trays[0].clear()
        trays[1].clear()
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
            if (selectedTrayIndex != -1 || selectedBoardCells.isNotEmpty()) {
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
                    selectedTrayIndex = -1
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

            // 1b: Place beads from tray into matching open sockets ONLY if that tray was explicitly selected
            val trayIdx = if (
                selectedTrayIndex in 0..1 &&
                trays[selectedTrayIndex].count > 0 &&
                trays[selectedTrayIndex].color == targetColor
            ) {
                selectedTrayIndex
            } else {
                -1
            }

            if (trayIdx == -1) {
                if (selectedTrayIndex != -1) {
                    clearSelections()
                    return BeadMoveResult.SelectionChanged
                }
                return BeadMoveResult.Invalid
            }

            val tray = trays[trayIdx]
            val openSockets = findBfsOpenSockets(tapped, targetColor, tray.count)
            if (openSockets.isEmpty()) return BeadMoveResult.Invalid

            val moveCount = openSockets.size
            val startSlot = tray.count - 1
            for (dst in openSockets) {
                dst.beadColor = targetColor
                dst.isLocked = true
            }
            tray.count -= moveCount
            if (tray.count <= 0) {
                tray.clear()
                clearSelections()
            } else {
                selectedTrayIndex = trayIdx
                selectedBoardCells = emptyList()
                selectedBoardColor = 0
            }
            movesCount++
            return BeadMoveResult.TrayToBoard(
                trayIndex = trayIdx,
                startTraySlot = startSlot,
                toCells = openSockets.map { it.row to it.col },
                color = targetColor
            )
        }

        // Case 2: Tapped a WRONG bead on the board -> lift connected same-color cluster in place (don't move yet!)
        selectedTrayIndex = -1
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

    fun onTrayTapped(trayIndex: Int): BeadMoveResult {
        if (isShowcaseMode) return BeadMoveResult.Invalid
        if (trayIndex !in 0..1) return BeadMoveResult.Invalid
        val tappedTray = trays[trayIndex]

        // Case A: Lifted board cluster -> place into this tray
        if (selectedBoardCells.isNotEmpty()) {
            if (tappedTray.isEmpty || (tappedTray.color == selectedBoardColor && !tappedTray.isFull)) {
                val moveCount = minOf(selectedBoardCells.size, tappedTray.remainingSpace)
                val fromCells = selectedBoardCells.take(moveCount)
                val startSlot = tappedTray.count
                val col = selectedBoardColor
                for ((fr, fc) in fromCells) {
                    getCellAt(fr, fc)?.beadColor = null
                }
                tappedTray.color = col
                tappedTray.count += moveCount
                val remaining = selectedBoardCells.drop(moveCount)
                if (remaining.isNotEmpty()) {
                    selectedBoardCells = remaining
                    selectedBoardColor = col
                    selectedTrayIndex = -1
                } else {
                    clearSelections()
                }
                movesCount++
                return BeadMoveResult.BoardToTray(
                    fromCells = fromCells,
                    color = col,
                    trayIndex = trayIndex,
                    startTraySlot = startSlot
                )
            }
            if (!tappedTray.isEmpty) {
                clearSelections()
                selectedTrayIndex = trayIndex
                return BeadMoveResult.SelectionChanged
            }
            clearSelections()
            return BeadMoveResult.SelectionChanged
        }

        // Case B: No board cluster lifted -> select/deselect/transfer tray
        if (selectedTrayIndex == trayIndex) {
            selectedTrayIndex = -1
            return BeadMoveResult.SelectionChanged
        }

        if (selectedTrayIndex in 0..1) {
            val fromTray = trays[selectedTrayIndex]
            if (tappedTray.isEmpty && !fromTray.isEmpty) {
                val moved = fromTray.count
                val col = fromTray.color
                tappedTray.color = col
                tappedTray.count = moved
                fromTray.clear()
                selectedTrayIndex = -1
                movesCount++
                return BeadMoveResult.TrayTransfer(
                    fromTrayIndex = fromTray.index,
                    toTrayIndex = tappedTray.index,
                    startFromSlot = moved - 1,
                    startToSlot = 0,
                    movedCount = moved,
                    color = col
                )
            }
            if (!fromTray.isEmpty && tappedTray.color == fromTray.color && !tappedTray.isFull) {
                val moveCount = minOf(fromTray.count, tappedTray.remainingSpace)
                val col = fromTray.color
                val startFromSlot = fromTray.count - 1
                val startToSlot = tappedTray.count
                tappedTray.count += moveCount
                fromTray.count -= moveCount
                if (fromTray.count <= 0) fromTray.clear()
                selectedTrayIndex = -1
                movesCount++
                return BeadMoveResult.TrayTransfer(
                    fromTrayIndex = fromTray.index,
                    toTrayIndex = tappedTray.index,
                    startFromSlot = startFromSlot,
                    startToSlot = startToSlot,
                    movedCount = moveCount,
                    color = col
                )
            }
        }

        if (!tappedTray.isEmpty) {
            selectedTrayIndex = trayIndex
            return BeadMoveResult.SelectionChanged
        }

        selectedTrayIndex = -1
        return BeadMoveResult.Invalid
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

        for (t in trays) {
            if (t.count > 0 && t.color in openColors) return true
        }

        if (trays[0].count > 0 && trays[1].count > 0 &&
            trays[0].color == trays[1].color &&
            (trays[0].count + trays[1].count) <= BeadTray.CAPACITY
        ) {
            return true
        }

        for (c in cells) {
            val bc = c.beadColor
            if (bc != null && !c.isLocked) {
                if (bc in openColors || findTargetTrayForColor(bc) != -1) return true
            }
        }
        return false
    }

    private fun findTargetTrayForColor(color: Int): Int {
        val sameIdx = trays.indexOfFirst { it.count > 0 && it.color == color && !it.isFull }
        if (sameIdx != -1) return sameIdx
        return trays.indexOfFirst { it.isEmpty }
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
        sb.append("{\"version\":2,")
        sb.append("\"stageNumber\":").append(stageNumber).append(",")
        sb.append("\"seed\":").append(currentSeed).append(",")
        sb.append("\"movesCount\":").append(movesCount).append(",")
        sb.append("\"elapsedSeconds\":").append(elapsedSeconds).append(",")
        sb.append("\"selectedTrayIndex\":").append(selectedTrayIndex).append(",")
        sb.append("\"t0c\":").append(trays[0].color).append(",\"t0n\":").append(trays[0].count).append(",")
        sb.append("\"t1c\":").append(trays[1].color).append(",\"t1n\":").append(trays[1].count).append(",")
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
            if (verMatch.groupValues[1].toInt() != 2) return false

            val stageMatch = Regex("\"stageNumber\":\\s*(\\d+)").find(jsonStr) ?: return false
            val savedStage = stageMatch.groupValues[1].toInt().coerceIn(1, BeadSortStages.TOTAL_STAGES)
            val savedSeed = Regex("\"seed\":\\s*(-?\\d+)").find(jsonStr)?.groupValues?.get(1)?.toInt()
            stageNumber = savedStage
            isShowcaseMode = false
            currentSeed = savedSeed ?: BeadSortStages.getDefaultSeed(savedStage)
            stage = BeadSortStages.getStage(savedStage, currentSeed)

            movesCount = Regex("\"movesCount\":\\s*(\\d+)").find(jsonStr)?.groupValues?.get(1)?.toInt() ?: 0
            elapsedSeconds = Regex("\"elapsedSeconds\":\\s*(\\d+)").find(jsonStr)?.groupValues?.get(1)?.toLong() ?: 0L
            selectedTrayIndex = Regex("\"selectedTrayIndex\":\\s*(-?\\d+)").find(jsonStr)?.groupValues?.get(1)?.toInt() ?: -1

            trays[0].color = Regex("\"t0c\":\\s*(-?\\d+)").find(jsonStr)?.groupValues?.get(1)?.toInt() ?: 0
            trays[0].count = Regex("\"t0n\":\\s*(\\d+)").find(jsonStr)?.groupValues?.get(1)?.toInt() ?: 0
            trays[1].color = Regex("\"t1c\":\\s*(-?\\d+)").find(jsonStr)?.groupValues?.get(1)?.toInt() ?: 0
            trays[1].count = Regex("\"t1n\":\\s*(\\d+)").find(jsonStr)?.groupValues?.get(1)?.toInt() ?: 0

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
