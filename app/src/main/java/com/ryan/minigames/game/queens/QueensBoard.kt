package com.ryan.minigames.game.queens

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.core.graphics.ColorUtils
import com.ryan.minigames.ui.common.ArcadeResult
import com.ryan.minigames.ui.common.PuzzleGridBoard

internal class QueensBoard(context: Context, private val game: QueensGame) : PuzzleGridBoard(context, game.size) {
    override val result get() = if (game.won) ArcadeResult.WON else ArcadeResult.PLAYING
    override val resultDelay = .94f
    private val colors = intArrayOf(0xFFF3C37E.toInt(),0xFFB9E49C.toInt(),0xFFC9C2F4.toInt(),
        0xFFF5B8C8.toInt(),0xFF97DDE9.toInt(),0xFFF5E59A.toInt(),0xFFC8DBB9.toInt(),0xFFF6AC8F.toInt())
    private val ink = 0xFF262936.toInt()
    private val stamps = FloatArray(game.marks.size) { Float.NEGATIVE_INFINITY }
    private val crown = Path().apply {
        moveTo(-.32f,.24f); lineTo(-.43f,-.24f); lineTo(-.20f,-.06f); lineTo(0f,-.34f)
        lineTo(.20f,-.06f); lineTo(.43f,-.24f); lineTo(.32f,.24f); close()
    }

    init { contentDescription = "Papan Queens. Tandai mahkota atau kotak kosong." }

    fun selectCross(value: Boolean) {
        if (!acceptsInput) return
        game.cross = value
        onProgress?.invoke()
    }

    val marking get() = if (game.cross) "Tanda X" else "Mahkota"

    override fun advance(dt: Float) = Unit

    override fun tapCell(index: Int) {
        game.tap(index, game.cross)
        stamps[index] = elapsed
        if (game.won) {
            val cell = tileRect(index)
            burst(cell.centerX(),cell.centerY(),0xFFF7CE79.toInt(),14)
        }
        onProgress?.invoke()
    }

    override fun drawArena(canvas: Canvas) {
        rect(canvas, 0f, 0f, 1000f, 1000f, 30f, ink)
        rect(canvas, 9f, 9f, 991f, 991f, 24f, 0xFFF8F0E0.toInt())
        val won = game.won
        for (i in game.regions.indices) {
            val cell = tileRect(i)
            val wave = if (won) pulse(endTime - (i / game.size) * .058f, .38f) else 0f
            val tapped = pulse(elapsed + endTime - stamps[i], .23f)
            paint.color = ColorUtils.blendARGB(colors[game.regions[i]], 0xFFFFFFFF.toInt(), wave * .50f + tapped * .20f)
            canvas.drawRect(cell, paint)
        }
        for (i in game.regions.indices) {
            val cell = tileRect(i)
            val x = i % game.size
            val y = i / game.size
            paint.color = ink
            paint.strokeWidth = if (x == 0 || game.regions[i-1] != game.regions[i]) 6f else 1.55f
            canvas.drawLine(cell.left,cell.top,cell.left,cell.bottom,paint)
            paint.strokeWidth = if (y == 0 || game.regions[i-game.size] != game.regions[i]) 6f else 1.55f
            canvas.drawLine(cell.left,cell.top,cell.right,cell.top,paint)
            paint.strokeWidth = 6f
            if (x == game.size-1) canvas.drawLine(cell.right,cell.top,cell.right,cell.bottom,paint)
            if (y == game.size-1) canvas.drawLine(cell.left,cell.bottom,cell.right,cell.bottom,paint)
            when (game.marks[i]) {
                1 -> {
                    canvas.save()
                    canvas.translate(cell.centerX(),cell.centerY())
                    val scale = tile * (.70f + .12f * pulse(elapsed + endTime - stamps[i], .24f) +
                        if (won) .14f * pulse(endTime - y * .057f, .36f) else 0f)
                    canvas.scale(scale, scale)
                    paint.color = if (game.clashes(i)) 0xFFB14152.toInt() else ink
                    canvas.drawPath(crown,paint)
                    canvas.restore()
                }
                2 -> label(canvas,"\u00D7",cell.centerX(),cell.centerY(),tile*.35f,0xFF5C586F.toInt())
            }
        }
    }
}
