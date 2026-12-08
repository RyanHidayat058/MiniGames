package com.ryan.minigames.game.blockblast

class BlockBlastEngine {

    companion object {
        const val GRID_SIZE = 8
    }

    // 8x8 Board: 0 = empty, else ARGB color
    val board = Array(GRID_SIZE) { IntArray(GRID_SIZE) { 0 } }

    // 3 dock slots
    val dock = arrayOfNulls<BlockBlastPiece>(3)

    var score: Int = 0
    var comboCount: Int = 0
    var bestCombo: Int = 0
        private set
    var linesClearedTotal: Int = 0
    var isGameOver: Boolean = false
    var currentTheme: BlockBlastTheme = BlockBlastTheme.MARBLE
        private set
    var currentThemeTier: Int = 0
        private set

    data class ClearedCell(
        val row: Int,
        val col: Int,
        val color: Int
    )

    data class PlaceResult(
        val success: Boolean,
        val linesCleared: Int,
        val pointsEarned: Int,
        val combo: Int,
        val isGameOver: Boolean,
        val clearedRows: List<Int>,
        val clearedCols: List<Int>,
        val clearedCells: List<ClearedCell> = emptyList(),
        val themeChangedTo: BlockBlastTheme? = null
    )

    init {
        startNewGame()
    }

    fun startNewGame() {
        for (r in 0 until GRID_SIZE) {
            for (c in 0 until GRID_SIZE) {
                board[r][c] = 0
            }
        }
        score = 0
        comboCount = 0
        bestCombo = 0
        linesClearedTotal = 0
        isGameOver = false
        currentTheme = BlockBlastTheme.MARBLE
        currentThemeTier = 0
        refillDock()
    }

    fun toJson(): String {
        val json = org.json.JSONObject()
        json.put("score", score)
        json.put("comboCount", comboCount)
        json.put("bestCombo", bestCombo)
        json.put("linesClearedTotal", linesClearedTotal)
        json.put("isGameOver", isGameOver)
        json.put("theme", currentTheme.name)
        json.put("themeTier", currentThemeTier)

        val boardArr = org.json.JSONArray()
        for (r in 0 until GRID_SIZE) {
            val rowArr = org.json.JSONArray()
            for (c in 0 until GRID_SIZE) {
                rowArr.put(board[r][c])
            }
            boardArr.put(rowArr)
        }
        json.put("board", boardArr)

        val dockArr = org.json.JSONArray()
        for (i in 0 until 3) {
            val piece = dock[i]
            if (piece == null) {
                dockArr.put(org.json.JSONObject.NULL)
            } else {
                val pObj = org.json.JSONObject()
                pObj.put("id", piece.id)
                pObj.put("width", piece.width)
                pObj.put("height", piece.height)
                pObj.put("color", piece.color)
                val matrixArr = org.json.JSONArray()
                for (r in 0 until piece.height) {
                    val rowArr = org.json.JSONArray()
                    for (c in 0 until piece.width) {
                        rowArr.put(piece.matrix[r][c])
                    }
                    matrixArr.put(rowArr)
                }
                pObj.put("matrix", matrixArr)
                dockArr.put(pObj)
            }
        }
        json.put("dock", dockArr)
        return json.toString()
    }

    fun restoreFromJson(jsonStr: String): Boolean {
        return try {
            val json = org.json.JSONObject(jsonStr)
            val over = json.getBoolean("isGameOver")
            if (over) return false

            score = json.getInt("score")
            comboCount = json.optInt("comboCount", 0)
            bestCombo = maxOf(comboCount, json.optInt("bestCombo", 0))
            linesClearedTotal = json.optInt("linesClearedTotal", 0)
            isGameOver = false
            currentTheme = BlockBlastTheme.fromNameOrDefault(json.optString("theme", null))
            currentThemeTier = json.optInt("themeTier", score / BlockBlastTheme.SCORE_STEP)

            val boardArr = json.getJSONArray("board")
            for (r in 0 until GRID_SIZE) {
                val rowArr = boardArr.getJSONArray(r)
                for (c in 0 until GRID_SIZE) {
                    board[r][c] = rowArr.getInt(c)
                }
            }

            val dockArr = json.getJSONArray("dock")
            for (i in 0 until 3) {
                if (dockArr.isNull(i)) {
                    dock[i] = null
                } else {
                    val pObj = dockArr.getJSONObject(i)
                    val id = pObj.optString("id", "piece_$i")
                    val w = pObj.getInt("width")
                    val h = pObj.getInt("height")
                    val color = pObj.getInt("color")
                    val matrixArr = pObj.getJSONArray("matrix")
                    val matrix = Array(h) { r ->
                        val rowArr = matrixArr.getJSONArray(r)
                        IntArray(w) { c -> rowArr.getInt(c) }
                    }
                    dock[i] = BlockBlastPiece(id, matrix, color)
                }
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    fun canPlaceAnywhere(piece: BlockBlastPiece): Boolean {
        for (r in 0 until GRID_SIZE) {
            for (c in 0 until GRID_SIZE) {
                if (canPlace(piece, r, c)) return true
            }
        }
        return false
    }

    fun wouldClearAnyLine(piece: BlockBlastPiece, startRow: Int, startCol: Int): Boolean {
        if (!canPlace(piece, startRow, startCol)) return false

        // Check if any row gets completed
        for (r in 0 until piece.height) {
            val boardRow = startRow + r
            var rowFull = true
            for (c in 0 until GRID_SIZE) {
                val isOccupied = board[boardRow][c] != 0 ||
                        (c in startCol until (startCol + piece.width) && piece.matrix[r][c - startCol] == 1)
                if (!isOccupied) {
                    rowFull = false
                    break
                }
            }
            if (rowFull) return true
        }

        // Check if any column gets completed
        for (c in 0 until piece.width) {
            val boardCol = startCol + c
            var colFull = true
            for (r in 0 until GRID_SIZE) {
                val isOccupied = board[r][boardCol] != 0 ||
                        (r in startRow until (startRow + piece.height) && piece.matrix[r - startRow][c] == 1)
                if (!isOccupied) {
                    colFull = false
                    break
                }
            }
            if (colFull) return true
        }

        return false
    }

    fun canClearAnyLineAnywhere(piece: BlockBlastPiece): Boolean {
        for (r in 0 until GRID_SIZE) {
            for (c in 0 until GRID_SIZE) {
                if (wouldClearAnyLine(piece, r, c)) return true
            }
        }
        return false
    }

    fun refillDock() {
        val fitTemplates = BlockBlastPiece.ALL_TEMPLATES.filter { canPlaceAnywhere(it) }
        val clearTemplates = fitTemplates.filter { canClearAnyLineAnywhere(it) }

        val emptyCells = board.sumOf { row -> row.count { it == 0 } }
        val isCrowded = emptyCells < 32 // Board is more than 50% occupied

        val selected = mutableListOf<BlockBlastPiece>()

        // 1. Piece 1: Provide high clearing chance if crowded
        if (isCrowded && clearTemplates.isNotEmpty() && kotlin.random.Random.nextFloat() < 0.65f) {
            selected.add(clearTemplates.random())
        } else if (fitTemplates.isNotEmpty()) {
            selected.add(fitTemplates.random())
        } else {
            selected.add(BlockBlastPiece.SMALL_TEMPLATES.random())
        }

        // 2. Piece 2: Guaranteed to fit without being overwhelmingly large
        if (fitTemplates.isNotEmpty()) {
            val fitNonLarge = fitTemplates.filter { it !in BlockBlastPiece.LARGE_TEMPLATES }
            if (fitNonLarge.isNotEmpty()) {
                selected.add(fitNonLarge.random())
            } else {
                selected.add(fitTemplates.random())
            }
        } else {
            selected.add(BlockBlastPiece.SMALL_TEMPLATES.random())
        }

        // 3. Piece 3: Small rescue or moderate shape
        if (isCrowded) {
            val smallOrMed = fitTemplates.filter { it in BlockBlastPiece.SMALL_TEMPLATES || it in BlockBlastPiece.MEDIUM_TEMPLATES }
            if (smallOrMed.isNotEmpty()) {
                selected.add(smallOrMed.random())
            } else {
                selected.add(BlockBlastPiece.SMALL_TEMPLATES.random())
            }
        } else {
            if (fitTemplates.isNotEmpty() && kotlin.random.Random.nextFloat() < 0.70f) {
                selected.add(fitTemplates.random())
            } else {
                selected.add(BlockBlastPiece.randomPiece())
            }
        }

        for (i in 0 until 3) {
            dock[i] = selected.getOrElse(i) { BlockBlastPiece.randomPiece() }
        }
    }

    fun canPlace(piece: BlockBlastPiece, startRow: Int, startCol: Int): Boolean {
        if (startRow < 0 || startRow + piece.height > GRID_SIZE) return false
        if (startCol < 0 || startCol + piece.width > GRID_SIZE) return false

        for (r in 0 until piece.height) {
            for (c in 0 until piece.width) {
                if (piece.matrix[r][c] == 1) {
                    if (board[startRow + r][startCol + c] != 0) {
                        return false
                    }
                }
            }
        }
        return true
    }

    fun placePiece(dockIndex: Int, startRow: Int, startCol: Int): PlaceResult {
        val piece = dock.getOrNull(dockIndex) ?: return PlaceResult(
            success = false,
            linesCleared = 0,
            pointsEarned = 0,
            combo = comboCount,
            isGameOver = isGameOver,
            clearedRows = emptyList(),
            clearedCols = emptyList()
        )

        if (!canPlace(piece, startRow, startCol)) {
            return PlaceResult(
                success = false,
                linesCleared = 0,
                pointsEarned = 0,
                combo = comboCount,
                isGameOver = isGameOver,
                clearedRows = emptyList(),
                clearedCols = emptyList()
            )
        }

        // 1. Place blocks onto board
        for (r in 0 until piece.height) {
            for (c in 0 until piece.width) {
                if (piece.matrix[r][c] == 1) {
                    board[startRow + r][startCol + c] = piece.color
                }
            }
        }

        // Base points for placing blocks
        var pointsEarned = piece.blockCount * 10

        // 2. Identify full rows and columns
        val fullRows = mutableListOf<Int>()
        for (r in 0 until GRID_SIZE) {
            if ((0 until GRID_SIZE).all { c -> board[r][c] != 0 }) {
                fullRows.add(r)
            }
        }

        val fullCols = mutableListOf<Int>()
        for (c in 0 until GRID_SIZE) {
            if ((0 until GRID_SIZE).all { r -> board[r][c] != 0 }) {
                fullCols.add(c)
            }
        }

        val totalLines = fullRows.size + fullCols.size
        val clearedCellsList = mutableListOf<ClearedCell>()

        if (totalLines > 0) {
            comboCount++
            bestCombo = maxOf(bestCombo, comboCount)
            linesClearedTotal += totalLines

            // Line clear score calculation
            val linePoints = when (totalLines) {
                1 -> 100
                2 -> 300
                3 -> 600
                4 -> 1000
                else -> 1000 + (totalLines - 4) * 400
            }

            val comboBonus = comboCount * 60 * totalLines
            pointsEarned += linePoints + comboBonus

            // Record cleared cells with their colors before clearing
            for (r in fullRows) {
                for (c in 0 until GRID_SIZE) {
                    val color = board[r][c]
                    if (color != 0 && clearedCellsList.none { it.row == r && it.col == c }) {
                        clearedCellsList.add(ClearedCell(r, c, color))
                    }
                }
            }
            for (c in fullCols) {
                for (r in 0 until GRID_SIZE) {
                    val color = board[r][c]
                    if (color != 0 && clearedCellsList.none { it.row == r && it.col == c }) {
                        clearedCellsList.add(ClearedCell(r, c, color))
                    }
                }
            }

            // Clear the cells
            for (r in fullRows) {
                for (c in 0 until GRID_SIZE) {
                    board[r][c] = 0
                }
            }
            for (c in fullCols) {
                for (r in 0 until GRID_SIZE) {
                    board[r][c] = 0
                }
            }
        } else {
            comboCount = 0
        }

        score += pointsEarned

        val newTier = score / BlockBlastTheme.SCORE_STEP
        var changedTheme: BlockBlastTheme? = null
        if (newTier > currentThemeTier) {
            currentThemeTier = newTier
            currentTheme = BlockBlastTheme.randomDifferentFrom(currentTheme)
            changedTheme = currentTheme
        }

        // 3. Remove piece from dock
        dock[dockIndex] = null

        // 4. Refill dock if all 3 pieces used
        if (dock.all { it == null }) {
            refillDock()
        }

        // 5. Check game over
        isGameOver = !hasAnyValidMove()

        return PlaceResult(
            success = true,
            linesCleared = totalLines,
            pointsEarned = pointsEarned,
            combo = comboCount,
            isGameOver = isGameOver,
            clearedRows = fullRows,
            clearedCols = fullCols,
            clearedCells = clearedCellsList,
            themeChangedTo = changedTheme
        )
    }

    fun hasAnyValidMove(): Boolean {
        for (piece in dock) {
            if (piece != null) {
                for (r in 0 until GRID_SIZE) {
                    for (c in 0 until GRID_SIZE) {
                        if (canPlace(piece, r, c)) {
                            return true
                        }
                    }
                }
            }
        }
        return false
    }
}

