package com.ryan.minigames.game.blockpuzzle

import com.ryan.minigames.data.entity.BlockPuzzleGameEntity
import kotlin.random.Random

class BlockPuzzleEngine {

    companion object {
        const val BOARD_WIDTH = 15
        const val BOARD_HEIGHT = 15
        const val RISE_INTERVAL_SECONDS = 14
        const val COLOR_RISING_ROW = 0xFF64748B.toInt() // Slate stone color
    }

    // 15x15 board: 0 = empty, else ARGB color
    val board = Array(BOARD_HEIGHT) { IntArray(BOARD_WIDTH) { 0 } }

    var currentPiece: Tetromino? = null
    var nextPieceType: TetrominoType = TetrominoType.random()

    var state: BlockPuzzleState = BlockPuzzleState.FALLING
    var score: Int = 0
    var bestScore: Int = 0
    var linesCleared: Int = 0
    var level: Int = 1
    var timeUntilNextRiseSeconds: Int = RISE_INTERVAL_SECONDS
    var elapsedTimeSeconds: Long = 0

    // Callback listeners for UI animations/sound
    var onPieceLockedListener: (() -> Unit)? = null
    var onLineClearListener: ((LineClearEvent) -> Unit)? = null
    var onRisingRowListener: (() -> Unit)? = null
    var onGameOverListener: (() -> Unit)? = null

    init {
        startNewGame()
    }

    fun startNewGame() {
        for (r in 0 until BOARD_HEIGHT) {
            for (c in 0 until BOARD_WIDTH) {
                board[r][c] = 0
            }
        }
        score = 0
        linesCleared = 0
        level = 1
        timeUntilNextRiseSeconds = RISE_INTERVAL_SECONDS
        elapsedTimeSeconds = 0
        state = BlockPuzzleState.FALLING
        nextPieceType = TetrominoType.random()
        spawnNextPiece()
    }

    fun spawnNextPiece(): Boolean {
        val type = nextPieceType
        nextPieceType = TetrominoType.random()
        val piece = Tetromino(type = type, x = 6, y = 0, rotation = 0)

        // Check if spawn position is blocked
        if (!isValidPosition(piece.getBlockCoordinates())) {
            currentPiece = null
            triggerGameOver()
            return false
        }

        currentPiece = piece
        state = BlockPuzzleState.FALLING
        return true
    }

    fun isValidPosition(points: List<Point>): Boolean {
        for (p in points) {
            if (p.x !in 0 until BOARD_WIDTH) return false
            if (p.y >= BOARD_HEIGHT) return false
            if (p.y >= 0 && board[p.y][p.x] != 0) return false
        }
        return true
    }

    fun moveLeft(): Boolean {
        if (state != BlockPuzzleState.FALLING) return false
        val piece = currentPiece ?: return false
        val newPoints = piece.getBlockCoordinates(posX = piece.x - 1)
        if (isValidPosition(newPoints)) {
            piece.x--
            return true
        }
        return false
    }

    fun moveRight(): Boolean {
        if (state != BlockPuzzleState.FALLING) return false
        val piece = currentPiece ?: return false
        val newPoints = piece.getBlockCoordinates(posX = piece.x + 1)
        if (isValidPosition(newPoints)) {
            piece.x++
            return true
        }
        return false
    }

    fun rotate(): Boolean {
        if (state != BlockPuzzleState.FALLING) return false
        val piece = currentPiece ?: return false
        val newRot = (piece.rotation + 1) % 4

        // Try standard rotation
        if (isValidPosition(piece.getBlockCoordinates(rot = newRot))) {
            piece.rotation = newRot
            return true
        }
        // Wall kick left 1
        if (isValidPosition(piece.getBlockCoordinates(rot = newRot, posX = piece.x - 1))) {
            piece.rotation = newRot
            piece.x--
            return true
        }
        // Wall kick right 1
        if (isValidPosition(piece.getBlockCoordinates(rot = newRot, posX = piece.x + 1))) {
            piece.rotation = newRot
            piece.x++
            return true
        }
        // Wall kick left 2 (for I piece)
        if (isValidPosition(piece.getBlockCoordinates(rot = newRot, posX = piece.x - 2))) {
            piece.rotation = newRot
            piece.x -= 2
            return true
        }
        return false
    }

    fun softDrop(): Boolean {
        if (state != BlockPuzzleState.FALLING) return false
        val piece = currentPiece ?: return false

        val newPoints = piece.getBlockCoordinates(posY = piece.y + 1)
        if (isValidPosition(newPoints)) {
            piece.y++
            return true
        } else {
            lockPiece()
            return false
        }
    }

    fun hardDrop(): Boolean {
        if (state != BlockPuzzleState.FALLING) return false
        val piece = currentPiece ?: return false

        var dropY = piece.y
        while (isValidPosition(piece.getBlockCoordinates(posY = dropY + 1))) {
            dropY++
        }
        piece.y = dropY
        lockPiece()
        return true
    }

    fun getGhostCoordinates(): List<Point> {
        val piece = currentPiece ?: return emptyList()
        var dropY = piece.y
        while (isValidPosition(piece.getBlockCoordinates(posY = dropY + 1))) {
            dropY++
        }
        return piece.getBlockCoordinates(posY = dropY)
    }

    fun lockPiece() {
        val piece = currentPiece ?: return
        state = BlockPuzzleState.LOCKING

        val points = piece.getBlockCoordinates()
        for (p in points) {
            if (p.y in 0 until BOARD_HEIGHT && p.x in 0 until BOARD_WIDTH) {
                board[p.y][p.x] = piece.type.colorHex
            }
        }
        currentPiece = null
        onPieceLockedListener?.invoke()

        // Process line clears and per-cell gravity chain reactions
        processLineClearsAndGravity()

        if (state != BlockPuzzleState.GAME_OVER) {
            spawnNextPiece()
        }
    }

    fun processLineClearsAndGravity() {
        var chainCount = 0
        while (true) {
            val fullRows = mutableListOf<Int>()
            for (r in 0 until BOARD_HEIGHT) {
                var isFull = true
                for (c in 0 until BOARD_WIDTH) {
                    if (board[r][c] == 0) {
                        isFull = false
                        break
                    }
                }
                if (isFull) {
                    fullRows.add(r)
                }
            }

            if (fullRows.isEmpty()) {
                break
            }

            state = BlockPuzzleState.CLEARING
            chainCount++

            // Calculate score
            val basePoints = when (fullRows.size) {
                1 -> 100
                2 -> 250
                3 -> 450
                else -> 700 + (fullRows.size - 4) * 200
            } * level

            val multiplier = 1.0 + (chainCount - 1) * 0.5
            val totalPoints = (basePoints * multiplier).toInt()
            score += totalPoints
            if (score > bestScore) {
                bestScore = score
            }
            linesCleared += fullRows.size
            level = (linesCleared / 10) + 1

            // Clear rows
            for (r in fullRows) {
                for (c in 0 until BOARD_WIDTH) {
                    board[r][c] = 0
                }
            }

            onLineClearListener?.invoke(LineClearEvent(fullRows, totalPoints, chainCount))

            // Apply per-cell gravity
            state = BlockPuzzleState.GRAVITY
            applyPerCellGravity()
        }
        state = BlockPuzzleState.FALLING
    }

    /**
     * Individual per-cell gravity.
     * Evaluates each column independently. Any floating blocks fall to the lowest available empty slots.
     */
    fun applyPerCellGravity() {
        for (c in 0 until BOARD_WIDTH) {
            var writeRow = BOARD_HEIGHT - 1
            for (r in BOARD_HEIGHT - 1 downTo 0) {
                if (board[r][c] != 0) {
                    if (writeRow != r) {
                        board[writeRow][c] = board[r][c]
                        board[r][c] = 0
                    }
                    writeRow--
                }
            }
        }
    }

    /**
     * Periodic rising row from the bottom.
     * Pushes all locked blocks up 1 row, shifts active piece up 1 row,
     * and inserts a row at the bottom with random blocks and holes.
     */
    fun riseNewRow() {
        if (state == BlockPuzzleState.PAUSED || state == BlockPuzzleState.GAME_OVER) return

        // Check if top row contains any locked block -> Game Over!
        for (c in 0 until BOARD_WIDTH) {
            if (board[0][c] != 0) {
                triggerGameOver()
                return
            }
        }

        // Shift all rows UP by 1
        for (r in 0 until BOARD_HEIGHT - 1) {
            for (c in 0 until BOARD_WIDTH) {
                board[r][c] = board[r + 1][c]
            }
        }

        // Generate new bottom row with 9 to 11 filled cells, 4 to 6 empty cells
        val emptySlotsCount = Random.nextInt(4, 7) // 4, 5, or 6 holes
        val emptyIndices = (0 until BOARD_WIDTH).shuffled().take(emptySlotsCount).toSet()

        for (c in 0 until BOARD_WIDTH) {
            if (c in emptyIndices) {
                board[BOARD_HEIGHT - 1][c] = 0
            } else {
                board[BOARD_HEIGHT - 1][c] = COLOR_RISING_ROW
            }
        }

        // Adjust active piece position up by 1 if present
        currentPiece?.let { piece ->
            piece.y--
            if (!isValidPosition(piece.getBlockCoordinates())) {
                piece.y--
                if (!isValidPosition(piece.getBlockCoordinates())) {
                    triggerGameOver()
                    return
                }
            }
        }

        timeUntilNextRiseSeconds = RISE_INTERVAL_SECONDS
        onRisingRowListener?.invoke()

        // Check if the pushed rows created full lines
        processLineClearsAndGravity()
    }

    private fun triggerGameOver() {
        state = BlockPuzzleState.GAME_OVER
        onGameOverListener?.invoke()
    }

    fun loadFromEntity(entity: BlockPuzzleGameEntity) {
        val values = entity.boardState.split(",").filter { it.isNotEmpty() }.map { it.toInt() }
        for (r in 0 until BOARD_HEIGHT) {
            for (c in 0 until BOARD_WIDTH) {
                val idx = r * BOARD_WIDTH + c
                board[r][c] = if (idx < values.size) values[idx] else 0
            }
        }

        score = entity.score
        bestScore = entity.bestScore
        linesCleared = entity.linesCleared
        level = entity.level
        timeUntilNextRiseSeconds = entity.timeUntilNextRiseSeconds
        elapsedTimeSeconds = entity.elapsedTimeSeconds

        nextPieceType = try {
            TetrominoType.valueOf(entity.nextPieceType)
        } catch (e: Exception) {
            TetrominoType.random()
        }

        currentPiece = entity.activePieceType?.let { typeStr ->
            try {
                Tetromino(
                    type = TetrominoType.valueOf(typeStr),
                    rotation = entity.activePieceRotation,
                    x = entity.activePieceX,
                    y = entity.activePieceY
                )
            } catch (e: Exception) {
                null
            }
        }

        state = when (entity.status) {
            "GAME_OVER" -> BlockPuzzleState.GAME_OVER
            "PAUSED" -> BlockPuzzleState.PAUSED
            else -> BlockPuzzleState.FALLING
        }
    }

    fun toEntity(id: Long = 0, startedAt: Long, completedAt: Long? = null): BlockPuzzleGameEntity {
        val boardFlattened = board.flatMap { it.toList() }.joinToString(",")
        return BlockPuzzleGameEntity(
            id = id,
            boardState = boardFlattened,
            activePieceType = currentPiece?.type?.name,
            activePieceX = currentPiece?.x ?: 6,
            activePieceY = currentPiece?.y ?: 0,
            activePieceRotation = currentPiece?.rotation ?: 0,
            nextPieceType = nextPieceType.name,
            score = score,
            bestScore = bestScore,
            linesCleared = linesCleared,
            level = level,
            timeUntilNextRiseSeconds = timeUntilNextRiseSeconds,
            elapsedTimeSeconds = elapsedTimeSeconds,
            status = state.name,
            startedAt = startedAt,
            completedAt = completedAt
        )
    }
}
