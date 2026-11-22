package com.ryan.minigames.game.snake

internal data class SnakePosition(val x: Float, val y: Float)

internal fun snakePosition(
    from: SnakeCell,
    to: SnakeCell,
    behind: SnakeCell?,
    fraction: Float,
    columns: Int,
    rows: Int
): SnakePosition {
    fun step(delta: Int, extent: Int): Int = when {
        delta > 1 -> delta - extent
        delta < -1 -> delta + extent
        else -> delta
    }

    val dx = step(to.x - from.x, columns)
    val dy = step(to.y - from.y, rows)
    val startX = from.x + .5f
    val startY = from.y + .5f
    if (behind == null || (dx == 0 && dy == 0)) {
        return SnakePosition(startX + dx * fraction, startY + dy * fraction)
    }
    val incomingX = step(from.x - behind.x, columns)
    val incomingY = step(from.y - behind.y, rows)
    if (incomingX == dx && incomingY == dy) {
        return SnakePosition(startX + dx * fraction, startY + dy * fraction)
    }

    // A short curve joins the two headings while the endpoints stay on their grid cells.
    val t = fraction
    val u = 1f - t
    val entry = .64f * u * u * t
    val travel = 2f * u * t * t + t * t * t
    return SnakePosition(startX + incomingX * entry + dx * travel,
        startY + incomingY * entry + dy * travel)
}
