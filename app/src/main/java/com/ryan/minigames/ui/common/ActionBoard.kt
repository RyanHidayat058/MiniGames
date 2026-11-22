package com.ryan.minigames.ui.common

import android.content.Context

internal abstract class ActionBoard(context: Context) : ArcadeBoard(context) {
    final override val boardRatio = 1f
    final override val result get() = if (lost) ArcadeResult.LOST else ArcadeResult.PLAYING
    override val resultDelay = .72f
    protected abstract val lost: Boolean

    final override fun advance(dt: Float) {
        // Bound the distance traveled each step so fast actors cannot cross a hitbox in one frame.
        var remaining = dt
        while (remaining > 0f && !lost) {
            val step = minOf(remaining, 1f / 120f)
            simulate(step)
            remaining -= step
        }
        if (lost) onImpact()
        afterFrame()
    }

    protected abstract fun simulate(dt: Float)
    protected abstract fun onImpact()
    protected open fun afterFrame() = Unit
}
