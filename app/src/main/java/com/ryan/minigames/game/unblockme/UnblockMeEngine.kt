package com.ryan.minigames.game.unblockme

import org.json.JSONArray
import org.json.JSONObject

class UnblockMeEngine(initialLevel: Int = 1) {
    companion object {
        const val EXIT_ANIMATION_MS = 650L
        const val TOTAL_STAGES = 100
    }

    private val generator = UnblockMeGenerator()
    private val board = mutableListOf<UnblockBlock>()
    private var startingBlocks = emptyList<UnblockBlock>()
    private val history = mutableListOf<List<UnblockBlock>>()

    val blocks: List<UnblockBlock> get() = board
    var currentLevel: Int = 1
        private set
    var movesCount: Int = 0
        private set
    var isWon: Boolean = false
        private set
    internal var boardVersion: Int = 0
        private set
    val nextLevel: Int get() = if (currentLevel >= TOTAL_STAGES) 1 else currentLevel + 1

    init {
        loadLevel(initialLevel)
    }

    fun loadLevel(levelNum: Int) {
        currentLevel = levelNum.coerceIn(1, TOTAL_STAGES)
        startingBlocks = generator.generateForStage(currentLevel)
        restart()
    }

    fun restart() {
        board.clear()
        board.addAll(startingBlocks)
        movesCount = 0
        isWon = false
        history.clear()
        boardVersion++
    }

    fun canUndo(): Boolean = history.isNotEmpty() && !isWon

    fun undo(): Boolean {
        if (!canUndo()) return false
        val previous = history.removeAt(history.lastIndex)
        board.clear()
        board.addAll(previous)
        movesCount--
        boardVersion++
        return true
    }

    fun getValidRange(blockId: Int): IntRange {
        val block = board.firstOrNull { it.id == blockId } ?: return IntRange.EMPTY
        val occupied = board.fold(0L) { used, other ->
            if (other.id == blockId) used else used or UnblockMeRules.mask(other)
        }
        return UnblockMeRules.validRange(block, block.coordinate, occupied)
    }

    fun moveBlock(blockId: Int, newCoord: Int): Boolean {
        if (isWon) return false
        val index = board.indexOfFirst { it.id == blockId }
        if (index < 0) return false
        val block = board[index]
        if (newCoord == block.coordinate || newCoord !in getValidRange(blockId)) return false

        history.add(board.toList())
        if (history.size > 50) history.removeAt(0)
        board[index] = block.at(newCoord)
        movesCount++
        isWon = UnblockMeRules.isAtExit(block, newCoord)
        return true
    }

    fun toJson(): String = JSONObject()
        .put("level", currentLevel)
        .put("moves", movesCount)
        .put("isWon", isWon)
        .put("blocks", encodeBlocks(board))
        .put("startingBlocks", encodeBlocks(startingBlocks))
        .toString()

    fun restoreFromJson(jsonStr: String): Boolean {
        return try {
            val obj = JSONObject(jsonStr)
            val level = obj.getInt("level")
            val moves = obj.getInt("moves")
            if (obj.getBoolean("isWon") || level < 1 || moves < 0) return false
            val savedBlocks = decodeBlocks(obj.getJSONArray("blocks"))
            if (!UnblockMeRules.isValid(savedBlocks) || savedBlocks.any { UnblockMeRules.isAtExit(it) }) {
                return false
            }
            val initial = obj.optJSONArray("startingBlocks")?.let(::decodeBlocks)
            if (initial == null) {
                if (!UnblockMeRules.hasSolution(savedBlocks)) return false
            } else {
                if (!UnblockMeRules.isValid(initial) || initial.any { UnblockMeRules.isAtExit(it) } ||
                    initial.size != savedBlocks.size ||
                    initial.zip(savedBlocks).any { (start, saved) -> start.at(saved.coordinate) != saved }
                ) return false
            }

            startingBlocks = initial ?: savedBlocks
            currentLevel = level
            restart()
            board.clear()
            board.addAll(savedBlocks)
            movesCount = moves
            true
        } catch (_: org.json.JSONException) {
            false
        }
    }

    private fun encodeBlocks(blocks: List<UnblockBlock>): JSONArray = JSONArray().apply {
        for (block in blocks) {
            put(JSONObject()
                .put("id", block.id)
                .put("row", block.row)
                .put("col", block.col)
                .put("length", block.length)
                .put("isHorizontal", block.isHorizontal)
                .put("isTarget", block.isTarget)
                .put("colorIndex", block.colorIndex))
        }
    }

    private fun decodeBlocks(array: JSONArray): List<UnblockBlock> = List(array.length()) { index ->
        val obj = array.getJSONObject(index)
        UnblockBlock(
            id = obj.getInt("id"),
            row = obj.getInt("row"),
            col = obj.getInt("col"),
            length = obj.getInt("length"),
            isHorizontal = obj.getBoolean("isHorizontal"),
            isTarget = obj.getBoolean("isTarget"),
            colorIndex = obj.getInt("colorIndex")
        )
    }
}
