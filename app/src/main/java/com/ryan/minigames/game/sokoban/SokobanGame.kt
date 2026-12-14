package com.ryan.minigames.game.sokoban

import com.ryan.minigames.ui.common.toIntArray
import com.ryan.minigames.ui.common.toJsonArray
import org.json.JSONObject
import kotlin.random.Random

internal data class SokobanLayout(val walls: IntArray, val goals: IntArray, val boxes: IntArray, val player: Int)

internal data class SokobanMoveOutcome(
    val moved: Boolean,
    val pushedBox: Boolean,
    val boxEnteredGoal: Boolean,
    val boxDestination: Int = -1,
    val won: Boolean = false
)

internal class SokobanGame(
    count: Int,
    random: Random = Random.Default,
    saved: JSONObject? = null,
    val size: Int = SIZE,
    val stageNumber: Int = 0,
    explicitLayout: SokobanLayout? = null
) {
    companion object {
        const val SIZE = 8

        fun generate(count: Int, random: Random, size: Int = SIZE): SokobanLayout {
            val directions = intArrayOf(1, -1, size, -size)
            val border = (0 until size * size).filter { it % size in listOf(0, size - 1) || it / size in listOf(0, size - 1) }
            repeat(15) {
                val inside = (0 until size * size).filterNot { it in border }.shuffled(random)
                val walls = (border + inside.take(count + 2)).toIntArray()
                val goals = inside.drop(count + 2).take(count).toIntArray()
                var player = inside[count * 2 + 2]
                val boxes = goals.copyOf()
                var best: SokobanLayout? = null
                var mostMoved = 0
                repeat(150) {
                    val free = directions.filter { player + it !in walls && player + it !in boxes }
                    if (free.isNotEmpty()) {
                        val pulls = free.filter { player - it in boxes }
                        val delta = if (pulls.isNotEmpty() && random.nextFloat() < 0.80f) pulls.random(random)
                        else free.random(random)
                        val box = boxes.indexOf(player - delta)
                        if (box >= 0) boxes[box] = player
                        player += delta
                        val moved = boxes.count { it !in goals }
                        if (moved > mostMoved) {
                            mostMoved = moved
                            best = SokobanLayout(walls, goals, boxes.copyOf(), player)
                        }
                    }
                }
                if (mostMoved == count) return checkNotNull(best)
            }
            val x = if (random.nextBoolean()) 2 else 5
            val step = if (x == 2) 1 else -1
            val goals = (2 until 2 + count).map { it * size + x }.toIntArray()
            return SokobanLayout(border.toIntArray(), goals, goals.map { it + step }.toIntArray(), 2 * size + x + 2 * step)
        }

        fun forStage(stage: Int): SokobanGame {
            val spec = SokobanStages.get(stage)
            return SokobanGame(
                count = spec.layout.boxes.size,
                size = spec.size,
                stageNumber = spec.stage,
                explicitLayout = spec.layout
            )
        }

        fun fromSavedJson(json: String): SokobanGame? {
            return try {
                val obj = JSONObject(json)
                val stage = obj.optInt("stage", 0)
                if (stage !in 1..SokobanStages.TOTAL_STAGES) return null
                val spec = SokobanStages.get(stage)
                SokobanGame(
                    count = spec.layout.boxes.size,
                    saved = obj,
                    size = spec.size,
                    stageNumber = spec.stage,
                    explicitLayout = spec.layout
                )
            } catch (_: Exception) {
                null
            }
        }
    }

    private val directions = intArrayOf(1, -1, size, -size)

    private val start: SokobanLayout = explicitLayout ?: if (saved == null) {
        generate(count, random, size)
    } else {
        SokobanLayout(
            saved.getJSONArray("walls").toIntArray(),
            saved.getJSONArray("goals").toIntArray(),
            saved.getJSONArray("startBoxes").toIntArray(),
            saved.getInt("startPlayer")
        )
    }

    val walls: IntArray = start.walls
    val goals: IntArray = start.goals
    val boxes: IntArray = saved?.optJSONArray("boxes")?.toIntArray() ?: start.boxes.copyOf()
    var player: Int = saved?.optInt("player", start.player) ?: start.player
        private set
    var moves: Int = saved?.optInt("moves", 0) ?: 0
        private set

    private val undoStack = ArrayDeque<Pair<Int, IntArray>>()

    val covered: Int get() = boxes.count { it in goals }
    val won: Boolean get() = covered == boxes.size
    val canUndo: Boolean get() = undoStack.isNotEmpty() && !won

    init {
        require(boxes.size == count && start.boxes.size == count && goals.size == count)
        require(
            (boxes.toList() + start.boxes.toList() + goals.toList() + listOf(player, start.player))
                .all { it in 0 until size * size && it !in walls }
        )
        require(boxes.toSet().size == count && player !in boxes && moves >= 0)
        require(
            (0 until size * size).all { index ->
                (index % size !in listOf(0, size - 1) && index / size !in listOf(0, size - 1)) || index in walls
            }
        )
    }

    fun move(delta: Int): Boolean = moveDetailed(delta).moved

    fun moveDetailed(delta: Int): SokobanMoveOutcome {
        if (won || delta !in directions) {
            return SokobanMoveOutcome(moved = false, pushedBox = false, boxEnteredGoal = false)
        }
        val next = player + delta
        if (next in walls) {
            return SokobanMoveOutcome(moved = false, pushedBox = false, boxEnteredGoal = false)
        }
        val box = boxes.indexOf(next)
        var pushed = false
        var enteredGoal = false
        var destCell = -1

        if (box >= 0) {
            val destination = next + delta
            if (destination in walls || destination in boxes) {
                return SokobanMoveOutcome(moved = false, pushedBox = false, boxEnteredGoal = false)
            }
            undoStack.addLast(player to boxes.copyOf())
            boxes[box] = destination
            pushed = true
            destCell = destination
            enteredGoal = destination in goals && next !in goals
        } else {
            undoStack.addLast(player to boxes.copyOf())
        }

        player = next
        moves++
        return SokobanMoveOutcome(
            moved = true,
            pushedBox = pushed,
            boxEnteredGoal = enteredGoal,
            boxDestination = destCell,
            won = won
        )
    }

    fun undo(): Boolean {
        if (!canUndo) return false
        val (prevPlayer, prevBoxes) = undoStack.removeLast()
        player = prevPlayer
        prevBoxes.copyInto(boxes)
        moves = (moves - 1).coerceAtLeast(0)
        return true
    }

    fun restart() {
        start.boxes.copyInto(boxes)
        player = start.player
        moves = 0
        undoStack.clear()
    }

    fun snapshot(): JSONObject = JSONObject()
        .put("stage", stageNumber)
        .put("size", size)
        .put("walls", walls.toJsonArray())
        .put("goals", goals.toJsonArray())
        .put("startBoxes", start.boxes.toJsonArray())
        .put("startPlayer", start.player)
        .put("boxes", boxes.toJsonArray())
        .put("player", player)
        .put("moves", moves)
}
