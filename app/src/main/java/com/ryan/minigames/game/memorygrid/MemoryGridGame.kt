package com.ryan.minigames.game.memorygrid

import com.ryan.minigames.ui.common.ArcadeResult
import com.ryan.minigames.ui.common.toIntArray
import com.ryan.minigames.ui.common.toJsonArray
import org.json.JSONObject
import kotlin.random.Random

internal enum class MemoryDifficulty(val size: Int, val count: Int, val seconds: Float) {
    EASY(5, 5, 2.5f), MEDIUM(5, 8, 3.2f), HARD(6, 12, 4.5f)
}

internal class MemoryGridGame(difficulty: MemoryDifficulty, random: Random = Random.Default, saved: JSONObject? = null) {
    val size = difficulty.size
    val count = difficulty.count
    val previewDuration = difficulty.seconds
    val positions = saved?.getJSONArray("positions")?.toIntArray()
        ?: (0 until size * size).shuffled(random).take(count).toIntArray()
    var preview = saved?.getDouble("preview")?.toFloat() ?: previewDuration
        private set
    var next = saved?.getInt("next") ?: 0
        private set
    var wrong = -1
        private set
    var result = ArcadeResult.PLAYING
        private set

    init {
        require(positions.size == count && positions.toSet().size == count)
        require(positions.all { it in 0 until size * size } && next in 0 until count && preview in 0f..previewDuration)
    }

    fun advance(dt: Float): Boolean {
        if (preview <= 0f) return false
        preview = (preview - dt).coerceAtLeast(0f)
        return preview == 0f
    }

    fun select(index: Int): Boolean {
        if (result != ArcadeResult.PLAYING || preview > 0f || index !in 0 until size * size) return false
        val order = positions.indexOf(index)
        if (order in 0 until next) return false
        if (order != next) {
            wrong = index
            result = ArcadeResult.LOST
        } else if (++next == count) {
            result = ArcadeResult.WON
        }
        return true
    }

    fun snapshot(): JSONObject = JSONObject().put("positions", positions.toJsonArray())
        .put("preview", preview.toDouble()).put("next", next)
}
