package com.ryan.minigames.game.minesweeper

import org.json.JSONArray
import org.json.JSONObject
import java.util.ArrayDeque

class MinesweeperEngine(var difficulty: MinesweeperDifficulty = MinesweeperDifficulty.MEDIUM) {

    var rows: Int = difficulty.rows
        private set
    var cols: Int = difficulty.cols
        private set
    var totalMines: Int = difficulty.mines
        private set

    lateinit var board: Array<Array<MinesweeperCell>>
    var status: MinesweeperGameStatus = MinesweeperGameStatus.NOT_STARTED
    var firstTapDone: Boolean = false
    var elapsedTimeSeconds: Long = 0

    val flagsPlaced: Int
        get() = board.sumOf { row -> row.count { it.state == CellState.FLAGGED } }

    val remainingMines: Int
        get() = (totalMines - flagsPlaced).coerceAtLeast(0)

    init {
        startNewGame(difficulty)
    }

    fun startNewGame(diff: MinesweeperDifficulty) {
        difficulty = diff
        rows = diff.rows
        cols = diff.cols
        totalMines = diff.mines
        status = MinesweeperGameStatus.NOT_STARTED
        firstTapDone = false
        elapsedTimeSeconds = 0

        board = Array(rows) { r ->
            Array(cols) { c ->
                MinesweeperCell(r, c)
            }
        }
    }

    /**
     * Generates mines safely after the first user tap.
     * The first-tapped cell and all its 8 immediate neighbors are GUARANTEED mine-free.
     */
    private fun generateMines(safeRow: Int, safeCol: Int) {
        val safeZone = mutableSetOf<Pair<Int, Int>>()
        for (dr in -1..1) {
            for (dc in -1..1) {
                val nr = safeRow + dr
                val nc = safeCol + dc
                if (nr in 0 until rows && nc in 0 until cols) {
                    safeZone.add(Pair(nr, nc))
                }
            }
        }

        val allPositions = mutableListOf<Pair<Int, Int>>()
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                if (Pair(r, c) !in safeZone) {
                    allPositions.add(Pair(r, c))
                }
            }
        }
        allPositions.shuffle()

        val minesToPlace = minOf(totalMines, allPositions.size)
        for (i in 0 until minesToPlace) {
            val (mr, mc) = allPositions[i]
            board[mr][mc].isMine = true
        }

        // Calculate adjacent mine counts for each cell
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                if (!board[r][c].isMine) {
                    var count = 0
                    for (dr in -1..1) {
                        for (dc in -1..1) {
                            if (dr == 0 && dc == 0) continue
                            val nr = r + dr
                            val nc = c + dc
                            if (nr in 0 until rows && nc in 0 until cols && board[nr][nc].isMine) {
                                count++
                            }
                        }
                    }
                    board[r][c].adjacentMines = count
                }
            }
        }
    }

    /**
     * Reveals the cell at (row, col). Returns true if state changed.
     */
    fun revealCell(row: Int, col: Int): Boolean {
        if (row !in 0 until rows || col !in 0 until cols) return false
        if (status == MinesweeperGameStatus.WON || status == MinesweeperGameStatus.LOST) return false

        val cell = board[row][col]
        if (cell.state == CellState.FLAGGED || cell.state == CellState.REVEALED) return false

        // First tap guarantee: safe generation
        if (!firstTapDone) {
            generateMines(row, col)
            firstTapDone = true
            status = MinesweeperGameStatus.IN_PROGRESS
        }

        if (cell.isMine) {
            // Hit a mine! Game Over
            cell.isExploded = true
            cell.state = CellState.REVEALED
            status = MinesweeperGameStatus.LOST

            // Reveal all other mines
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val other = board[r][c]
                    if (other.isMine) {
                        other.state = CellState.REVEALED
                    }
                }
            }
            return true
        }

        // Flood-fill reveal using BFS
        val queue = ArrayDeque<Pair<Int, Int>>()
        queue.add(Pair(row, col))
        cell.state = CellState.REVEALED

        while (queue.isNotEmpty()) {
            val (cr, cc) = queue.poll() ?: break
            val current = board[cr][cc]

            if (current.adjacentMines == 0) {
                for (dr in -1..1) {
                    for (dc in -1..1) {
                        if (dr == 0 && dc == 0) continue
                        val nr = cr + dr
                        val nc = cc + dc
                        if (nr in 0 until rows && nc in 0 until cols) {
                            val neighbor = board[nr][nc]
                            if (neighbor.state == CellState.HIDDEN && !neighbor.isMine) {
                                neighbor.state = CellState.REVEALED
                                if (neighbor.adjacentMines == 0) {
                                    queue.add(Pair(nr, nc))
                                }
                            }
                        }
                    }
                }
            }
        }

        checkVictory()
        return true
    }

    /**
     * Toggles flag on (row, col).
     */
    fun toggleFlag(row: Int, col: Int): Boolean {
        if (row !in 0 until rows || col !in 0 until cols) return false
        if (status == MinesweeperGameStatus.WON || status == MinesweeperGameStatus.LOST) return false

        val cell = board[row][col]
        if (cell.state == CellState.REVEALED) return false

        cell.state = if (cell.state == CellState.FLAGGED) CellState.HIDDEN else CellState.FLAGGED
        return true
    }

    /**
     * Chord action: If a revealed numbered cell has exactly [adjacentMines] flags around it,
     * clicking it reveals all other non-flagged adjacent cells.
     */
    fun chordCell(row: Int, col: Int): Boolean {
        if (row !in 0 until rows || col !in 0 until cols) return false
        val cell = board[row][col]
        if (cell.state != CellState.REVEALED || cell.adjacentMines <= 0) return false

        var adjacentFlags = 0
        for (dr in -1..1) {
            for (dc in -1..1) {
                if (dr == 0 && dc == 0) continue
                val nr = row + dr
                val nc = col + dc
                if (nr in 0 until rows && nc in 0 until cols && board[nr][nc].state == CellState.FLAGGED) {
                    adjacentFlags++
                }
            }
        }

        if (adjacentFlags == cell.adjacentMines) {
            var anyRevealed = false
            for (dr in -1..1) {
                for (dc in -1..1) {
                    if (dr == 0 && dc == 0) continue
                    val nr = row + dr
                    val nc = col + dc
                    if (nr in 0 until rows && nc in 0 until cols) {
                        val neighbor = board[nr][nc]
                        if (neighbor.state == CellState.HIDDEN) {
                            revealCell(nr, nc)
                            anyRevealed = true
                        }
                    }
                }
            }
            return anyRevealed
        }
        return false
    }

    private fun checkVictory() {
        if (status == MinesweeperGameStatus.LOST) return

        var allSafeRevealed = true
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val cell = board[r][c]
                if (!cell.isMine && cell.state != CellState.REVEALED) {
                    allSafeRevealed = false
                    break
                }
            }
            if (!allSafeRevealed) break
        }

        if (allSafeRevealed) {
            status = MinesweeperGameStatus.WON
            // Auto-flag all remaining mines for satisfying finish
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val cell = board[r][c]
                    if (cell.isMine) {
                        cell.state = CellState.FLAGGED
                    }
                }
            }
        }
    }

    fun toJson(): String {
        val json = JSONObject()
        json.put("difficulty", difficulty.name)
        json.put("rows", rows)
        json.put("cols", cols)
        json.put("totalMines", totalMines)
        json.put("status", status.name)
        json.put("firstTapDone", firstTapDone)
        json.put("elapsedTimeSeconds", elapsedTimeSeconds)

        val boardArr = JSONArray()
        for (r in 0 until rows) {
            val rowArr = JSONArray()
            for (c in 0 until cols) {
                val cell = board[r][c]
                val cObj = JSONObject()
                cObj.put("isMine", cell.isMine)
                cObj.put("adj", cell.adjacentMines)
                cObj.put("state", cell.state.name)
                cObj.put("exploded", cell.isExploded)
                rowArr.put(cObj)
            }
            boardArr.put(rowArr)
        }
        json.put("board", boardArr)
        return json.toString()
    }

    fun restoreFromJson(jsonStr: String): Boolean {
        return try {
            val json = JSONObject(jsonStr)
            val st = json.getString("status")
            if (st == MinesweeperGameStatus.WON.name || st == MinesweeperGameStatus.LOST.name) {
                return false
            }

            difficulty = MinesweeperDifficulty.fromName(json.getString("difficulty"))
            rows = json.getInt("rows")
            cols = json.getInt("cols")
            totalMines = json.getInt("totalMines")
            status = MinesweeperGameStatus.valueOf(st)
            firstTapDone = json.getBoolean("firstTapDone")
            elapsedTimeSeconds = json.optLong("elapsedTimeSeconds", 0L)

            val boardArr = json.getJSONArray("board")
            board = Array(rows) { r ->
                val rowArr = boardArr.getJSONArray(r)
                Array(cols) { c ->
                    val cObj = rowArr.getJSONObject(c)
                    MinesweeperCell(
                        row = r,
                        col = c,
                        isMine = cObj.getBoolean("isMine"),
                        adjacentMines = cObj.getInt("adj"),
                        state = CellState.valueOf(cObj.getString("state")),
                        isExploded = cObj.optBoolean("exploded", false)
                    )
                }
            }
            true
        } catch (e: Exception) {
            false
        }
    }
}

