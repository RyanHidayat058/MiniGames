package com.ryan.minigames.game.sokoban

import com.ryan.minigames.ui.common.toIntArray
import com.ryan.minigames.ui.common.toJsonArray
import org.json.JSONObject
import kotlin.random.Random

internal data class SokobanLayout(val walls: IntArray, val goals: IntArray, val boxes: IntArray, val player: Int)

internal class SokobanGame(count: Int, random: Random = Random.Default, saved: JSONObject? = null) {
    companion object {
        const val SIZE = 8
        private val directions = intArrayOf(1,-1,SIZE,-SIZE)

        fun generate(count: Int, random: Random): SokobanLayout {
            val border = (0 until SIZE*SIZE).filter { it % SIZE in listOf(0,SIZE-1) || it / SIZE in listOf(0,SIZE-1) }
            repeat(15) {
                val inside = (0 until SIZE*SIZE).filterNot { it in border }.shuffled(random)
                val walls = (border + inside.take(count + 2)).toIntArray()
                val goals = inside.drop(count + 2).take(count).toIntArray()
                var player = inside[count * 2 + 2]
                val boxes = goals.copyOf()
                var best: SokobanLayout? = null
                var mostMoved = 0
                // Reverse a push by stepping away from a box and pulling it into the vacated square.
                repeat(150) {
                    val free = directions.filter { player + it !in walls && player + it !in boxes }
                    if (free.isNotEmpty()) {
                        val pulls = free.filter { player - it in boxes }
                        val delta = if (pulls.isNotEmpty() && random.nextFloat() < .80f) pulls.random(random)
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
            val goals = (2 until 2+count).map { it*SIZE+x }.toIntArray()
            return SokobanLayout(border.toIntArray(), goals, goals.map { it + step }.toIntArray(), 2*SIZE+x+2*step)
        }
    }

    private val start = if (saved == null) generate(count, random) else SokobanLayout(
        saved.getJSONArray("walls").toIntArray(), saved.getJSONArray("goals").toIntArray(),
        saved.getJSONArray("startBoxes").toIntArray(), saved.getInt("startPlayer"))
    val walls = start.walls
    val goals = start.goals
    val boxes = saved?.getJSONArray("boxes")?.toIntArray() ?: start.boxes.copyOf()
    var player = saved?.getInt("player") ?: start.player
        private set
    var moves = saved?.getInt("moves") ?: 0
        private set
    val covered get() = boxes.count { it in goals }
    val won get() = covered == boxes.size

    init {
        require(boxes.size == count && start.boxes.size == count && goals.size == count)
        require((boxes.toList() + start.boxes.toList() + goals.toList() + listOf(player,start.player))
            .all { it in 0 until SIZE*SIZE && it !in walls })
        require(boxes.toSet().size == count && player !in boxes && moves >= 0)
        require((0 until SIZE*SIZE).all { index ->
            (index % SIZE !in listOf(0,SIZE-1) && index / SIZE !in listOf(0,SIZE-1)) || index in walls
        })
    }

    fun move(delta: Int): Boolean {
        if (won || delta !in directions) return false
        val next = player + delta
        if (next in walls) return false
        val box = boxes.indexOf(next)
        if (box >= 0) {
            val destination = next + delta
            if (destination in walls || destination in boxes) return false
            boxes[box] = destination
        }
        player = next
        moves++
        return true
    }

    fun restart() {
        start.boxes.copyInto(boxes)
        player = start.player
        moves = 0
    }

    fun snapshot(): JSONObject = JSONObject().put("walls",walls.toJsonArray()).put("goals",goals.toJsonArray())
        .put("startBoxes",start.boxes.toJsonArray()).put("startPlayer",start.player)
        .put("boxes",boxes.toJsonArray()).put("player",player).put("moves",moves)
}
