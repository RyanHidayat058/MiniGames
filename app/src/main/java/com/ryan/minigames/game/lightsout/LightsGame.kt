package com.ryan.minigames.game.lightsout

import org.json.JSONObject
import kotlin.random.Random

internal class LightsGame(shuffles: Int, random: Random = Random.Default, saved: JSONObject? = null) {
    companion object {
        const val SIZE = 5
        private val toggles = IntArray(25) { index ->
            val x = index % SIZE
            val y = index / SIZE
            var mask = 1 shl index
            if (x > 0) mask = mask or (1 shl (index - 1))
            if (x < SIZE - 1) mask = mask or (1 shl (index + 1))
            if (y > 0) mask = mask or (1 shl (index - SIZE))
            if (y < SIZE - 1) mask = mask or (1 shl (index + SIZE))
            mask
        }
        fun toggleMask(index: Int) = toggles[index]
    }

    var bits = saved?.getInt("bits") ?: (0..24).shuffled(random).take(shuffles)
        .fold(0) { mask, tile -> mask xor toggleMask(tile) }
        .let { if (it == 0) toggleMask(12) else it }
        private set
    var moves = saved?.getInt("moves") ?: 0
        private set
    val won get() = bits == 0
    val lit get() = Integer.bitCount(bits)

    init { require(bits in 0 until (1 shl 25) && moves >= 0) }

    fun press(index: Int) {
        if (won) return
        bits = bits xor toggleMask(index)
        moves++
    }

    fun snapshot(): JSONObject = JSONObject().put("bits", bits).put("moves", moves)
}
