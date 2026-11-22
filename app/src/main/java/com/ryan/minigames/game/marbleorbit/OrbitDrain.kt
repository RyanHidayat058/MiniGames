package com.ryan.minigames.game.marbleorbit

internal const val ORBIT_LOSS_REVEAL_SECONDS = 1.28f

internal data class DrainingBall(val distance: Float, val scale: Float)

internal fun drainBall(start: Float, exit: Float, index: Int, seconds: Float): DrainingBall {
    val origin = minOf(start, exit)
    val progress = ((seconds - index.coerceAtMost(30) * .0105f) / .94f).coerceIn(0f, 1f)
    val gap = exit - origin
    val distance = origin + gap * progress * progress
    val scale = if (gap < .001f) {
        (1f - seconds / .22f).coerceIn(0f, 1f)
    } else {
        ((exit - distance) / minOf(.115f, gap)).coerceIn(0f, 1f)
    }
    return DrainingBall(distance, scale)
}
