package com.ryan.minigames.game.cardmemory

import com.ryan.minigames.ui.common.ArcadeResult
import com.ryan.minigames.ui.common.toIntArray
import com.ryan.minigames.ui.common.toJsonArray
import org.json.JSONObject
import kotlin.random.Random

internal class CardMemoryGame(
    val pairCount: Int, random: Random = Random.Default, saved: JSONObject? = null
) {
    val columns = if (pairCount == 15) 6 else 5
    val cards = saved?.getJSONArray("cards")?.toIntArray() ?: (0..14).shuffled(random).take(pairCount)
        .flatMap { rank ->
            // Keep the saved card encoding. The low two bits were previously the suit.
            val face = rank * 4
            listOf(face, face)
        }
        .shuffled(random).toIntArray()
    var opened = saved?.getInt("opened") ?: -1
        private set
    var second = saved?.getInt("second") ?: -1
        private set
    var coverDelay = saved?.getDouble("cover")?.toFloat() ?: 0f
        private set
    private var matchedMask = saved?.getInt("matched") ?: 0
    var tries = saved?.getInt("tries") ?: 0
        private set
    var mistakes = saved?.getInt("mistakes") ?: 0
        private set

    val pairs get() = Integer.bitCount(matchedMask) / 2
    val result get() = if (pairs == pairCount) ArcadeResult.WON else ArcadeResult.PLAYING

    init {
        require(pairCount in listOf(10, 15))
        require(cards.size == pairCount * 2 && cards.all { it in 0..59 })
        require(cards.groupBy { it / 4 }.values.all { it.size == 2 })
        require(opened in -1 until cards.size && second in -1 until cards.size)
        require(matchedMask in 0 until (1 shl cards.size))
        require(tries >= mistakes && mistakes >= 0 && coverDelay in 0f..0.78f)
    }

    fun matched(index: Int) = matchedMask and (1 shl index) != 0
    fun rank(index: Int) = cards[index] / 4

    fun advance(dt: Float): Boolean {
        if (coverDelay > 0f) {
            coverDelay = (coverDelay - dt).coerceAtLeast(0f)
            if (coverDelay == 0f) {
                opened = -1
                second = -1
                return true
            }
        }
        return false
    }

    fun select(index: Int): Boolean {
        if (index !in cards.indices || coverDelay > 0f || matched(index) || opened == index) return false
        if (opened == -1) {
            opened = index
        } else {
            tries++
            if (rank(opened) == rank(index)) {
                matchedMask = matchedMask or (1 shl opened) or (1 shl index)
                opened = -1
            } else {
                mistakes++
                second = index
                coverDelay = .78f
            }
        }
        return true
    }

    fun snapshot(): JSONObject = JSONObject().put("cards", cards.toJsonArray())
        .put("opened", opened).put("second", second)
        .put("cover", coverDelay.toDouble()).put("matched", matchedMask).put("tries", tries).put("mistakes", mistakes)
}

