package com.ryan.minigames.game.memorygrid

import android.content.Context
import android.graphics.Canvas
import androidx.core.graphics.ColorUtils
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.audio.HasCustomTouchSound
import com.ryan.minigames.ui.common.ArcadeResult
import com.ryan.minigames.ui.common.PuzzleGridBoard
import kotlin.math.sin

internal class MemoryGridBoard(context: Context, private val game: MemoryGridGame) : PuzzleGridBoard(context, game.size), HasCustomTouchSound {
    private val sound by lazy { (context.applicationContext as MiniGamesApplication).soundManager }
    override val result get() = game.result
    override val resultDelay get() = if (result == ArcadeResult.LOST) .72f else .84f
    private var lastCorrectCell = -1
    private var lastCorrectAt = -1f

    init { contentDescription = "Papan Memory Grid. Ketuk lokasi angka sesuai urutan." }

    override fun advance(dt: Float) {
        if (game.advance(dt)) onProgress?.invoke()
    }

    override fun tapCell(index: Int) {
        val before = game.next
        if (!game.select(index)) return
        if (game.next > before) {
            lastCorrectCell = index
            lastCorrectAt = elapsed
            val bounds = tileRect(index)
            burst(bounds.centerX(), bounds.centerY(), 0xFFBDF0CF.toInt(), 8)
            if (game.result == ArcadeResult.WON) {
                sound.playMgWin()
            } else {
                sound.playMgCorrect(game.next)
            }
        } else if (game.result == ArcadeResult.LOST) {
            sound.playMgWrong()
        }
        onProgress?.invoke()
    }

    override fun drawArena(canvas: Canvas) {
        val dark = 0xFF251D3C.toInt()
        rect(canvas, 3f, 3f, 997f, 997f, 33f, 0xFF1C152C.toInt())
        rect(canvas, 12f, 12f, 988f, 988f, 26f, dark)
        for (i in 0 until game.size * game.size) {
            val cell = tileRect(i, 8f)
            val order = game.positions.indexOf(i)
            val cleared = order in 0 until game.next
            val peeking = acceptsInput && game.preview > 0f && order >= 0
            val reveal = result == ArcadeResult.LOST && order >= 0
            val previewOpacity = if (peeking) {
                minOf((game.previewDuration - game.preview) / .11f, game.preview / .09f).coerceIn(0f, 1f)
            } else 0f
            val wave = if (result == ArcadeResult.WON && cleared) {
                pulse(endTime - order * .034f, .37f)
            } else 0f
            val hit = if (i == lastCorrectCell) pulse(elapsed + endTime - lastCorrectAt, .28f) else 0f
            val failure = if (i == game.wrong) (1f - endTime / .46f).coerceIn(0f, 1f) else 0f
            val scale = 1f + hit * .09f + wave * .10f
            val fill = when {
                i == game.wrong -> 0xFFFF9F9F.toInt()
                cleared -> ColorUtils.blendARGB(0xFFA3E4BC.toInt(), 0xFFFFE5A2.toInt(), wave)
                peeking -> ColorUtils.blendARGB(0xFF45355F.toInt(), 0xFFFFE5A2.toInt(), previewOpacity)
                reveal -> 0xFFD4BDFF.toInt()
                else -> 0xFF45355F.toInt()
            }
            canvas.save()
            if (failure > 0f) canvas.translate(sin(endTime * 54f) * failure * tile * .10f, 0f)
            canvas.scale(scale, scale, cell.centerX(), cell.centerY())
            rect(canvas, cell.left, cell.top, cell.right, cell.bottom, 18f, fill)
            if (peeking || cleared || reveal) {
                val ink = if (peeking) ColorUtils.setAlphaComponent(dark, (previewOpacity * 255).toInt()) else dark
                label(canvas, (order + 1).toString(), cell.centerX(), cell.centerY(), tile * .43f, ink)
            } else if (i != game.wrong) {
                paint.color = 0xFF5D4B78.toInt()
                canvas.drawCircle(cell.centerX(), cell.centerY(), tile * .036f, paint)
            }
            canvas.restore()
        }
    }
}
