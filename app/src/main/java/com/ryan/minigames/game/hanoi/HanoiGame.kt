package com.ryan.minigames.game.hanoi

import com.ryan.minigames.ui.common.toIntArray
import com.ryan.minigames.ui.common.toJsonArray
import org.json.JSONObject

internal class HanoiGame(val count: Int, saved: JSONObject? = null) {
    val poles = saved?.getJSONArray("poles")?.toIntArray() ?: IntArray(count)
    var moves = saved?.getInt("moves") ?: 0
        private set
    val won get() = poles.all { it == 2 }
    val minimum get() = (1 shl count) - 1

    init { require(poles.size == count && poles.all { it in 0..2 } && moves >= 0) }

    fun top(pole: Int) = poles.indexOf(pole)

    fun move(from: Int, to: Int): Int {
        if (from == to || from !in 0..2 || to !in 0..2 || won) return -1
        val disc = top(from)
        val destinationTop = top(to)
        if (disc < 0 || destinationTop in 0 until disc) return -1
        poles[disc] = to
        moves++
        return disc
    }

    fun snapshot(): JSONObject = JSONObject().put("poles",poles.toJsonArray()).put("moves",moves)
}
