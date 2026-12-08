package com.ryan.minigames.game.circuitrotate

import com.ryan.minigames.ui.common.ArcadeResult
import com.ryan.minigames.ui.common.toIntArray
import com.ryan.minigames.ui.common.toJsonArray
import org.json.JSONObject
import kotlin.random.Random

internal class CircuitGame(
    val size: Int,
    private val random: Random = Random.Default,
    saved: JSONObject? = null,
    val stageNumber: Int = 1,
    val isShowcaseMode: Boolean = false,
    val scrambleSeed: Int = 0,
    fixedSolution: IntArray? = null,
    initialTiles: IntArray? = null
) {
    companion object {
        private val dx = intArrayOf(0, 1, 0, -1)
        private val dy = intArrayOf(-1, 0, 1, 0)
        fun rotate(mask: Int): Int = (mask shl 1 and 15) or (mask shr 3)

        fun forStage(
            stageNumber: Int,
            scrambleSeed: Int? = null,
            showcase: Boolean = false
        ): CircuitGame {
            val def = CircuitStages.getStage(stageNumber)
            val effSeed = scrambleSeed ?: def.defaultScrambleSeed
            val startTiles = if (showcase) {
                def.solution.copyOf()
            } else {
                CircuitStages.scrambleRotations(def.solution, def.scrambleRatio, effSeed)
            }
            return CircuitGame(
                size = def.size,
                stageNumber = def.stageNumber,
                isShowcaseMode = showcase,
                scrambleSeed = effSeed,
                fixedSolution = def.solution.copyOf(),
                initialTiles = startTiles
            )
        }

        fun fromSavedJson(jsonStr: String): CircuitGame? {
            return try {
                val obj = JSONObject(jsonStr)
                val stage = obj.optInt("stageNumber", 1).coerceIn(1, CircuitStages.TOTAL_STAGES)
                val def = CircuitStages.getStage(stage)
                val savedSeed = obj.optInt("scrambleSeed", def.defaultScrambleSeed)
                val savedSize = obj.optInt("size", def.size)
                if (savedSize != def.size) return null
                CircuitGame(
                    size = savedSize,
                    saved = obj,
                    stageNumber = stage,
                    isShowcaseMode = false,
                    scrambleSeed = savedSeed
                )
            } catch (_: Exception) {
                null
            }
        }
    }

    val source = size * (size / 2) + size / 2
    val solution = fixedSolution ?: saved?.getJSONArray("solution")?.toIntArray() ?: generateTree()
    val tiles = initialTiles ?: saved?.getJSONArray("tiles")?.toIntArray() ?: scramble()
    var moves = saved?.getInt("moves") ?: 0
        private set
    val powered = BooleanArray(size * size)
    val leaks = BooleanArray(size * size)
    val terminals = solution.indices.filter { it != source && Integer.bitCount(solution[it]) == 1 }
    val activeTerminals get() = terminals.count { powered[it] }
    val leakCount get() = leaks.count { it }
    val result get() = if (powered.all { it } && leakCount == 0) ArcadeResult.WON else ArcadeResult.PLAYING

    init {
        require(solution.size == size * size && tiles.size == solution.size && moves >= 0)
        require(solution.all { it in 1..15 } && tiles.all { it in 1..15 })
        analyze()
        if (saved == null && !isShowcaseMode && result == ArcadeResult.WON) {
            val terminal = terminals.first()
            tiles[terminal] = rotate(tiles[terminal])
            analyze()
        }
    }

    fun turn(index: Int): Boolean {
        if (isShowcaseMode) return false
        if (index !in tiles.indices || result == ArcadeResult.WON) return false
        val next = rotate(tiles[index])
        if (next == tiles[index]) return false
        tiles[index] = next
        moves++
        analyze()
        return true
    }

    fun snapshot(): JSONObject = JSONObject()
        .put("stageNumber", stageNumber)
        .put("size", size)
        .put("scrambleSeed", scrambleSeed)
        .put("solution", solution.toJsonArray())
        .put("tiles", tiles.toJsonArray())
        .put("moves", moves)

    private fun nearby(cell: Int, direction: Int): Int {
        val x = cell % size + dx[direction]
        val y = cell / size + dy[direction]
        return if (x in 0 until size && y in 0 until size) y * size + x else -1
    }

    private fun analyze() {
        powered.fill(false)
        leaks.fill(false)
        for (cell in tiles.indices) for (dir in 0..3) {
            if (tiles[cell] and (1 shl dir) == 0) continue
            val other = nearby(cell, dir)
            if (other < 0 || tiles[other] and (1 shl ((dir + 2) % 4)) == 0) leaks[cell] = true
        }
        val queue = ArrayDeque<Int>()
        queue.add(source)
        powered[source] = true
        while (queue.isNotEmpty()) {
            val cell = queue.removeFirst()
            for (dir in 0..3) {
                if (tiles[cell] and (1 shl dir) == 0) continue
                val other = nearby(cell, dir)
                if (other < 0 || powered[other] || tiles[other] and (1 shl ((dir + 2) % 4)) == 0) continue
                powered[other] = true
                queue.add(other)
            }
        }
    }

    private fun generateTree(): IntArray {
        val board = IntArray(size * size)
        val visited = BooleanArray(board.size)
        val frontier = mutableListOf<Pair<Int, Int>>()
        fun visit(cell: Int) {
            visited[cell] = true
            for (dir in 0..3) {
                val other = nearby(cell, dir)
                if (other >= 0 && !visited[other]) frontier.add(cell to dir)
            }
        }
        visit(source)
        while (frontier.isNotEmpty()) {
            val (cell, dir) = frontier.removeAt(random.nextInt(frontier.size))
            val other = nearby(cell, dir)
            if (visited[other]) continue
            board[cell] = board[cell] or (1 shl dir)
            board[other] = board[other] or (1 shl ((dir + 2) % 4))
            visit(other)
        }
        return board
    }

    private fun scramble(): IntArray = IntArray(solution.size) { index ->
        var tile = solution[index]
        repeat(random.nextInt(4)) { tile = rotate(tile) }
        tile
    }
}
