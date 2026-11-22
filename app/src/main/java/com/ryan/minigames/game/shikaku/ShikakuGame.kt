package com.ryan.minigames.game.shikaku

import com.ryan.minigames.ui.common.toIntArray
import com.ryan.minigames.ui.common.toJsonArray
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

internal data class ShikakuRect(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width get() = right - left + 1
    val height get() = bottom - top + 1
    val area get() = width * height
    fun contains(x: Int, y: Int) = x in left..right && y in top..bottom
    fun intersects(other: ShikakuRect) = left <= other.right && right >= other.left &&
        top <= other.bottom && bottom >= other.top
}

internal class ShikakuGame(val size: Int, random: Random = Random.Default, saved: JSONObject? = null) {
    val clues = saved?.getJSONArray("clues")?.toIntArray() ?: generate(random)
    private val placed = mutableListOf<ShikakuRect>()
    val rectangles: List<ShikakuRect> get() = placed
    var moves = saved?.getInt("moves") ?: 0
        private set
    val won get() = placed.sumOf { it.area } == size*size
    val clueCount get() = clues.count { it > 0 }

    init {
        require(clues.size == size*size && clues.all { it >= 0 } && clues.sum() == size*size && moves >= 0)
        saved?.getJSONArray("rects")?.let { array ->
            for (i in 0 until array.length()) {
                val r = array.getJSONArray(i)
                val rect = ShikakuRect(r.getInt(0), r.getInt(1), r.getInt(2), r.getInt(3))
                require(valid(rect) && placed.none { it.intersects(rect) })
                placed.add(rect)
            }
        }
    }

    fun corners(start: Int, end: Int) = ShikakuRect(
        minOf(start % size, end % size), minOf(start / size, end / size),
        maxOf(start % size, end % size), maxOf(start / size, end / size))

    fun remove(index: Int): Boolean {
        if (won) return false
        val rectangle = placed.firstOrNull { it.contains(index % size, index / size) } ?: return false
        placed.remove(rectangle)
        moves++
        return true
    }

    fun place(rect: ShikakuRect): Boolean {
        if (won || !valid(rect) || placed.any { it.intersects(rect) }) return false
        placed.add(rect)
        moves++
        return true
    }

    private fun valid(rect: ShikakuRect): Boolean {
        if (rect.left !in 0 until size || rect.right !in rect.left until size ||
            rect.top !in 0 until size || rect.bottom !in rect.top until size) return false
        var value = 0
        for (y in rect.top..rect.bottom) for (x in rect.left..rect.right) {
            val clue = clues[y*size+x]
            if (clue == 0) continue
            if (value != 0) return false
            value = clue
        }
        return value == rect.area
    }

    fun snapshot(): JSONObject = JSONObject().put("clues",clues.toJsonArray()).put("moves",moves)
        .put("rects", JSONArray().apply {
            for (r in placed) put(intArrayOf(r.left,r.top,r.right,r.bottom).toJsonArray())
        })

    private fun generate(random: Random): IntArray {
        val clues = IntArray(size*size)
        fun divide(r: ShikakuRect) {
            if (r.area <= 3 || (r.area <= size && random.nextBoolean())) {
                clues[random.nextInt(r.top,r.bottom+1)*size + random.nextInt(r.left,r.right+1)] = r.area
                return
            }
            if (r.height > 1 && (r.width == 1 || random.nextBoolean())) {
                val y = random.nextInt(r.top,r.bottom)
                divide(r.copy(bottom=y))
                divide(r.copy(top=y+1))
            } else {
                val x = random.nextInt(r.left,r.right)
                divide(r.copy(right=x))
                divide(r.copy(left=x+1))
            }
        }
        divide(ShikakuRect(0,0,size-1,size-1))
        return clues
    }
}
