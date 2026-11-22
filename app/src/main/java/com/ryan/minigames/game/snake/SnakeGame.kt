package com.ryan.minigames.game.snake

import com.ryan.minigames.ui.common.ArcadeResult

import kotlin.random.Random
import org.json.JSONArray
import org.json.JSONObject

internal data class SnakeCell(val x: Int, val y: Int)

internal enum class SnakeDirection(val dx: Int, val dy: Int) {
    UP(0, -1), RIGHT(1, 0), DOWN(0, 1), LEFT(-1, 0);

    fun opposes(other: SnakeDirection) = dx == -other.dx && dy == -other.dy
}

internal data class SnakeFruit(val cell: SnakeCell, val kind: Int)

internal class SnakeGame(
    val wraps: Boolean,
    private val random: Random = Random.Default,
    val columns: Int = 14,
    val rows: Int = 17,
    val goal: Int = 18
) {
    private val body = ArrayDeque<SnakeCell>()
    val segments: List<SnakeCell> get() = body
    private val availableFruit = mutableListOf<SnakeFruit>()
    val fruits: List<SnakeFruit> get() = availableFruit
    private val turns = ArrayDeque<SnakeDirection>()

    var direction = SnakeDirection.RIGHT
        private set
    var eaten = 0
        private set
    var result = ArcadeResult.PLAYING
        private set
    val nextDirection: SnakeDirection get() = turns.firstOrNull() ?: direction
    val tickSeconds: Float get() = (0.226f - eaten * 0.006f).coerceAtLeast(0.108f)

    init {
        for (i in 0..2) body.add(SnakeCell(columns / 2 - i, rows / 2))
        fillFruit()
    }

    fun turn(next: SnakeDirection) {
        val previous = turns.lastOrNull() ?: direction
        if (turns.size < 2 && next != previous && !next.opposes(previous)) turns.add(next)
    }

    fun advance(): SnakeFruit? {
        if (result != ArcadeResult.PLAYING) return null
        direction = turns.removeFirstOrNull() ?: direction
        val head = body.first()
        val x = head.x + direction.dx
        val y = head.y + direction.dy
        if (!wraps && (x !in 0 until columns || y !in 0 until rows)) {
            result = ArcadeResult.LOST
            return null
        }
        val next = SnakeCell(Math.floorMod(x, columns), Math.floorMod(y, rows))
        val fruit = availableFruit.firstOrNull { it.cell == next }
        val occupies = body.indexOf(next)
        if (occupies >= 0 && (fruit != null || occupies < body.lastIndex)) {
            result = ArcadeResult.LOST
            return null
        }
        if (fruit == null) body.removeLast()
        body.addFirst(next)
        if (fruit != null) {
            availableFruit.remove(fruit)
            eaten++
            if (eaten == goal || body.size == columns * rows) {
                availableFruit.clear()
                result = ArcadeResult.WON
            } else {
                fillFruit()
            }
        }
        return fruit
    }

    private fun fillFruit() {
        val onBoard = minOf(2, goal - eaten)
        while (availableFruit.size < onBoard) {
            val empty = buildList {
                for (y in 0 until rows) for (x in 0 until columns) {
                    val cell = SnakeCell(x, y)
                    if (cell !in body && availableFruit.none { it.cell == cell }) add(cell)
                }
            }
            val cell = empty.randomOrNull(random) ?: return
            availableFruit.add(SnakeFruit(cell, random.nextInt(3)))
        }
    }

    fun snapshot(): JSONObject = JSONObject()
        .put("eaten", eaten)
        .put("direction", direction.name)
        .put("turns", JSONArray(turns.map { it.name }))
        .put("body", JSONArray(body.map { it.y * columns + it.x }))
        .put("fruit", JSONArray(availableFruit.map { fruit ->
            JSONArray().put(fruit.cell.y * columns + fruit.cell.x).put(fruit.kind)
        }))

    fun restore(state: JSONObject) {
        fun cell(index: Int): SnakeCell {
            require(index in 0 until columns * rows)
            return SnakeCell(index % columns, index / columns)
        }
        val count = state.getInt("eaten")
        require(count in 0 until goal)
        val savedBody = state.getJSONArray("body")
        require(savedBody.length() == count + 3)
        val segments = List(savedBody.length()) { cell(savedBody.getInt(it)) }
        require(segments.toSet().size == segments.size)
        val savedFruit = state.getJSONArray("fruit")
        require(savedFruit.length() == minOf(2, goal - count))
        val fruits = List(savedFruit.length()) {
            val item = savedFruit.getJSONArray(it)
            val position = cell(item.getInt(0))
            val kind = item.getInt(1)
            require(position !in segments && kind in 0..2)
            SnakeFruit(position, kind)
        }
        require(fruits.map { it.cell }.toSet().size == fruits.size)
        val savedTurns = state.getJSONArray("turns")
        require(savedTurns.length() <= 2)
        eaten = count
        direction = SnakeDirection.valueOf(state.getString("direction"))
        body.clear()
        body.addAll(segments)
        availableFruit.clear()
        availableFruit.addAll(fruits)
        turns.clear()
        repeat(savedTurns.length()) { turn(SnakeDirection.valueOf(savedTurns.getString(it))) }
    }
}
