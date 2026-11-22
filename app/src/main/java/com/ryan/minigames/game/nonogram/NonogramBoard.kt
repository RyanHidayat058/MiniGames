package com.ryan.minigames.game.nonogram

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.core.graphics.ColorUtils
import com.ryan.minigames.ui.common.ArcadeResult
import com.ryan.minigames.ui.common.PuzzleGridBoard

internal class NonogramBoard(context: Context, private val game: NonogramGame) : PuzzleGridBoard(context, game.size) {
    override val result get() = game.result
    override val resultDelay = .92f
    override val grid = RectF(225f, 225f, 972f, 972f)
    private val ink = 0xFF243046.toInt()
    private var changedCell = -1
    private var changedAt = -1f

    init { contentDescription = "Papan Nonogram. Baca petunjuk di atas dan di kiri." }

    fun chooseCross(cross: Boolean) {
        game.cross = cross
        onProgress?.invoke()
    }

    override fun advance(dt: Float) = Unit

    override fun tapCell(index: Int) {
        if (!game.tap(index)) return
        changedCell = index
        changedAt = elapsed
        if (result == ArcadeResult.WON) {
            val cell = tileRect(index)
            burst(cell.centerX(), cell.centerY(), 0xFFFFD88F.toInt(), 14)
        }
        onProgress?.invoke()
    }

    override fun drawArena(canvas: Canvas) {
        val won = result == ArcadeResult.WON
        rect(canvas, 3f, 3f, 997f, 997f, 32f, ink)
        rect(canvas, 12f, 12f, 988f, 988f, 26f, 0xFFF5EFE8.toInt())
        for (i in 0 until game.size) {
            val x = grid.left + i * tile
            val y = grid.top + i * tile
            val clueShade = if (i % 2 == 0) 0xFFEBDFD2.toInt() else 0xFFF5EFE8.toInt()
            rect(canvas, x + 2f, 19f, x + tile - 2f, grid.top - 9f, 9f, clueShade)
            rect(canvas, 19f, y + 2f, grid.left - 9f, y + tile - 2f, 9f, clueShade)
            val font = minOf(52f, tile * .47f)
            val stride = minOf(51f, 182f / maxOf(game.rowClues[i].size, game.columnClues[i].size))
            game.rowClues[i].asReversed().forEachIndexed { offset, value ->
                label(canvas, value.toString(), grid.left - 35f - offset * stride, y + tile * .5f, font, ink)
            }
            game.columnClues[i].asReversed().forEachIndexed { offset, value ->
                label(canvas, value.toString(), x + tile * .5f, grid.top - 35f - offset * stride, font, ink)
            }
        }

        for (index in game.marks.indices) {
            val bounds = tileRect(index)
            val state = game.marks[index]
            val fraction = if (index == changedCell) ((elapsed + endTime - changedAt) / .19f).coerceIn(0f, 1f) else 1f
            val motion = 1f - (1f - fraction) * (1f - fraction)
            val ripple = if (won) {
                pulse(endTime - (index / game.size + index % game.size) * .037f, .38f)
            } else 0f
            paint.color = ColorUtils.blendARGB(0xFFFFFCF7.toInt(), 0xFFF3D6AB.toInt(), ripple * .60f)
            canvas.drawRect(bounds, paint)
            if (state == 1) {
                paint.color = ColorUtils.blendARGB(0xFF3C9494.toInt(), 0xFF93EDC4.toInt(), ripple)
                val inset = tile * .43f * (1f - motion)
                canvas.drawRect(bounds.left + inset, bounds.top + inset, bounds.right - inset, bounds.bottom - inset, paint)
            }
            if (state == 2) {
                val c = tile * .19f * motion
                paint.color = 0xFFA75D55.toInt()
                paint.strokeCap = Paint.Cap.ROUND
                paint.strokeWidth = 6f
                canvas.drawLine(bounds.centerX() - c, bounds.centerY() - c, bounds.centerX() + c, bounds.centerY() + c, paint)
                canvas.drawLine(bounds.centerX() - c, bounds.centerY() + c, bounds.centerX() + c, bounds.centerY() - c, paint)
            }
            if (index == changedCell && fraction < 1f) {
                rect(canvas, bounds.left + 3f, bounds.top + 3f, bounds.right - 3f, bounds.bottom - 3f, 8f,
                    ColorUtils.setAlphaComponent(0xFFFFD599.toInt(), ((1f - fraction) * 100).toInt()))
            }
        }
        paint.color = ink
        paint.strokeCap = Paint.Cap.BUTT
        for (i in 0..game.size) {
            paint.strokeWidth = if (i == 0 || i == game.size || i == 5) 5f else 2.4f
            val shift = i * tile
            canvas.drawLine(grid.left + shift, grid.top, grid.left + shift, grid.bottom, paint)
            canvas.drawLine(grid.left, grid.top + shift, grid.right, grid.top + shift, paint)
        }
    }
}
