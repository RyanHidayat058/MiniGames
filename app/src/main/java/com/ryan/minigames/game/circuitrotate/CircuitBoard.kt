package com.ryan.minigames.game.circuitrotate

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.core.graphics.ColorUtils
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.audio.HasCustomTouchSound
import com.ryan.minigames.ui.common.ArcadeResult
import com.ryan.minigames.ui.common.PuzzleGridBoard
import kotlin.math.exp
import kotlin.math.abs

internal class CircuitBoard(context: Context, private val game: CircuitGame) : PuzzleGridBoard(context, game.size), HasCustomTouchSound {
    override val result get() = game.result
    override val resultDelay = .92f
    private val offsets = FloatArray(game.tiles.size)
    private val litAt = FloatArray(game.tiles.size) { Float.NEGATIVE_INFINITY }
    private val dx = intArrayOf(0, 1, 0, -1)
    private val dy = intArrayOf(-1, 0, 1, 0)
    private val terminal = BooleanArray(game.tiles.size).apply { game.terminals.forEach { this[it] = true } }
    private val bg = 0xFF151E31.toInt()

    init { contentDescription = "Papan Circuit Rotate. Ketuk keping kabel untuk memutarnya." }

    override fun advance(dt: Float) {
        val factor = exp(-24f * dt)
        for (i in offsets.indices) offsets[i] *= factor
    }

    override fun tapCell(index: Int) {
        if (game.isShowcaseMode) return
        val before = game.powered.copyOf()
        if (!game.turn(index)) return
        offsets[index] -= 90f
        var litTerminal = false
        for (i in game.powered.indices) {
            if (game.powered[i] && !before[i]) {
                litAt[i] = elapsed
                if (terminal[i]) {
                    litTerminal = true
                    val bounds = tileRect(i)
                    burst(bounds.centerX(), bounds.centerY(), 0xFF78F0D1.toInt(), 5)
                }
            }
        }
        if (game.result == ArcadeResult.WON) {
            MiniGamesApplication.instance.soundManager.playCrWin()
        } else {
            MiniGamesApplication.instance.soundManager.playCrRotate(litTerminal)
        }
        onProgress?.invoke()
    }

    override fun drawArena(canvas: Canvas) {
        val won = result == ArcadeResult.WON
        rect(canvas, 3f, 3f, 997f, 997f, 32f, 0xFF10131E.toInt())
        rect(canvas, 12f, 12f, 988f, 988f, 26f, bg)
        for (i in game.tiles.indices) {
            val cell = tileRect(i, 4f)
            val wave = if (won) {
                val distance = abs(i % game.size - game.source % game.size) +
                    abs(i / game.size - game.source / game.size)
                pulse(endTime - distance * .064f, .39f)
            } else 0f
            val ignition = if (game.powered[i]) pulse(elapsed + endTime - litAt[i], .43f) else 0f
            val glow = maxOf(wave, ignition)
            val base = if (game.powered[i]) 0xFF26364A.toInt() else 0xFF202C40.toInt()
            rect(canvas, cell.left, cell.top, cell.right, cell.bottom, 13f,
                ColorUtils.blendARGB(base, 0xFF578984.toInt(), glow * .76f))
            val cx = cell.centerX()
            val cy = cell.centerY()
            val tint = if (game.powered[i]) ColorUtils.blendARGB(0xFF78F0D1.toInt(), 0xFFFBFFF1.toInt(), glow)
                else 0xFF8B9AAF.toInt()
            canvas.save()
            canvas.clipRect(cell.left - 4f, cell.top - 4f, cell.right + 4f, cell.bottom + 4f)
            val finishScale = if (won) (1f - endTime / .21f).coerceAtLeast(0f) else 1f
            canvas.rotate(offsets[i] * finishScale, cx, cy)
            paint.strokeCap = Paint.Cap.ROUND
            for (dir in 0..3) if (game.tiles[i] and (1 shl dir) != 0) {
                val endX = cx + dx[dir] * tile * .50f
                val endY = cy + dy[dir] * tile * .50f
                paint.color = bg
                paint.strokeWidth = tile * .22f
                canvas.drawLine(cx, cy, endX, endY, paint)
                paint.color = tint
                paint.strokeWidth = tile * .12f
                canvas.drawLine(cx, cy, endX, endY, paint)
            }
            paint.color = tint
            canvas.drawCircle(cx, cy, tile * .083f, paint)
            canvas.restore()

            if (i == game.source || terminal[i]) {
                if (glow > 0f) {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 4f
                    paint.color = ColorUtils.setAlphaComponent(tint, (glow * 220).toInt())
                    canvas.drawCircle(cx, cy, tile * (.22f + glow * .11f), paint)
                    paint.style = Paint.Style.FILL
                }
                paint.color = bg
                canvas.drawCircle(cx, cy, tile * .17f, paint)
                paint.color = if (i == game.source) 0xFFFFCD68.toInt() else tint
                canvas.drawCircle(cx, cy, tile * if (i == game.source) .135f else .115f, paint)
                if (i == game.source) {
                    val r = tile * .082f
                    val bolt = Path().apply {
                        moveTo(cx, cy - r); lineTo(cx - r * .73f, cy)
                        lineTo(cx - r * .17f, cy); lineTo(cx - r * .28f, cy + r)
                        lineTo(cx + r * .72f, cy - r * .28f); lineTo(cx + r * .12f, cy - r * .28f)
                        close()
                    }
                    paint.color = bg
                    canvas.drawPath(bolt, paint)
                } else {
                    paint.color = bg
                    canvas.drawCircle(cx, cy, tile * .045f, paint)
                }
            }
            if (game.leaks[i]) {
                paint.color = 0xFFFF987D.toInt()
                canvas.drawCircle(cell.right - tile * .12f, cell.top + tile * .12f, tile * .037f, paint)
            }
        }
    }
}
